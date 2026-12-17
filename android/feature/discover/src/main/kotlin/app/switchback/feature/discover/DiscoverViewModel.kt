package app.switchback.feature.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.SavedTrailsRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail
import app.switchback.core.model.TrailFilter
import app.switchback.core.model.TrailResult
import app.switchback.core.model.TrailSort
import app.switchback.core.model.Units
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.ceil

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class DiscoverViewModel(
    private val trails: TrailRepository,
    private val saved: SavedTrailsRepository,
    preferences: PreferencesRepository,
    private val locationSource: LocationSource,
    private val debounceMillis: Long = SEARCH_DEBOUNCE_MILLIS,
) : ViewModel() {

    private class Catalog(val trails: List<Trail>) {
        val tags = trails.flatMap { it.tags }.distinct().sorted()
        val bounds = FilterBounds(
            maxLengthMeters = niceCeil(trails.maxOfOrNull { it.lengthMeters } ?: 0.0, 1_000.0, 5_000.0),
            maxGainMeters = niceCeil(trails.maxOfOrNull { it.elevationGainMeters } ?: 0.0, 100.0, 500.0),
        )

        private fun niceCeil(value: Double, step: Double, minimum: Double) =
            maxOf(minimum, ceil(value / step) * step)
    }

    private class Outcome(val query: String, val results: List<TrailResult>)
    private class Home(val catalog: Catalog?, val nearby: List<TrailResult>, val sections: List<TrailSection>)
    private class Env(val units: Units, val savedIds: Set<String>, val locationStatus: LocationStatus)

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(FilterState())
    private val location = MutableStateFlow<LatLng?>(null)
    private val locationStatus = MutableStateFlow(LocationStatus.PERMISSION_NEEDED)
    private val catalog = MutableStateFlow<Catalog?>(null)
    private var locationJob: Job? = null

    init {
        viewModelScope.launch { catalog.value = Catalog(trails.trails()) }
    }

    private val outcome = combine(
        // Typing waits for a pause; clearing the box does not.
        query.debounce { if (it.isBlank()) 0L else debounceMillis }.distinctUntilChanged(),
        filter,
        location,
    ) { q, f, l -> Triple(q, f, l) }
        .mapLatest { (q, f, l) -> Outcome(q, trails.search(toTrailFilter(q, f, l))) }

    private val home = combine(
        catalog,
        location,
        location.mapLatest { l ->
            if (l == null) {
                emptyList()
            } else {
                trails.search(
                    TrailFilter(near = l, radiusMeters = NEARBY_RADIUS_METERS, sort = TrailSort.DISTANCE),
                ).take(NEARBY_COUNT)
            }
        },
    ) { c, l, nearby -> Home(c, nearby, c?.let { CuratedSections.build(it.trails, l) }.orEmpty()) }

    private val env = combine(
        preferences.preferences.map { it.units }.distinctUntilChanged(),
        saved.savedTrailIds,
        locationStatus,
    ) { units, ids, status -> Env(units, ids, status) }

    val state: StateFlow<DiscoverUiState> = combine(query, filter, outcome, home, env) { q, f, out, h, e ->
        DiscoverUiState(
            loading = h.catalog == null,
            query = q,
            searching = q.trim() != out.query.trim(),
            filter = f,
            bounds = h.catalog?.bounds ?: FilterBounds(),
            availableTags = h.catalog?.tags.orEmpty(),
            units = e.units,
            savedIds = e.savedIds,
            totalTrails = h.catalog?.trails?.size ?: 0,
            results = out.results,
            locationStatus = e.locationStatus,
            nearby = h.nearby,
            sections = h.sections,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DiscoverUiState())

    private fun toTrailFilter(q: String, f: FilterState, near: LatLng?) = TrailFilter(
        query = q,
        difficulties = f.difficulties,
        routeTypes = f.routeTypes,
        minLengthMeters = f.minLengthMeters,
        maxLengthMeters = f.maxLengthMeters,
        maxElevationGainMeters = f.maxGainMeters,
        tags = f.tags,
        near = near,
        sort = if (f.sort == SortOption.NEAREST && near == null) TrailSort.RELEVANCE else f.sort.sort,
    )

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun onFilterChange(value: FilterState) {
        val bounds = state.value.bounds
        // A slider pushed to its ends means "no limit".
        filter.value = value.copy(
            minLengthMeters = value.minLengthMeters?.takeIf { it > 0.0 },
            maxLengthMeters = value.maxLengthMeters?.takeIf { it < bounds.maxLengthMeters },
            maxGainMeters = value.maxGainMeters?.takeIf { it < bounds.maxGainMeters },
        )
    }

    fun onClearFilters() {
        filter.value = FilterState()
    }

    fun onClearAll() {
        query.value = ""
        filter.value = FilterState()
    }

    fun onToggleSaved(trailId: String) {
        viewModelScope.launch {
            val current = saved.savedTrailIds.first()
            saved.setSaved(trailId, trailId !in current)
        }
    }

    /** Call with the current permission state on start and after the system dialog answers. */
    fun onLocationPermission(granted: Boolean) {
        if (!granted) {
            locationJob?.cancel()
            locationJob = null
            location.value = null
            locationStatus.value = LocationStatus.PERMISSION_NEEDED
            filter.update { if (it.sort == SortOption.NEAREST) it.copy(sort = SortOption.RELEVANCE) else it }
            return
        }
        if (locationJob?.isActive == true || locationStatus.value == LocationStatus.AVAILABLE) return
        locationStatus.value = LocationStatus.LOCATING
        locationJob = viewModelScope.launch {
            var found = false
            locationSource.locations().catch { }.collect {
                found = true
                location.value = it
                locationStatus.value = LocationStatus.AVAILABLE
            }
            if (!found) locationStatus.value = LocationStatus.UNAVAILABLE
        }
    }

    companion object {
        const val SEARCH_DEBOUNCE_MILLIS = 250L
        const val NEARBY_RADIUS_METERS = 100_000.0
        const val NEARBY_COUNT = 12
    }
}
