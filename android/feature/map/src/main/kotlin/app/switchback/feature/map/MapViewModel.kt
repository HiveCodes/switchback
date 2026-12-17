package app.switchback.feature.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.data.TrailSearch
import app.switchback.core.model.Difficulty
import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail
import app.switchback.core.model.TrailFilter
import app.switchback.core.model.TrailSort
import app.switchback.core.model.Units
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A one-off notice the screen shows in a snackbar. */
enum class MapMessage { LocationPermissionDenied, LocationOff }

/** Everything the Map tab draws. */
data class MapUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val difficulties: Set<Difficulty> = emptySet(),
    /** Every region in the dataset, in dataset order. The trails span continents, so the map shows one at a time. */
    val regions: List<String> = emptyList(),
    /** The region on screen: the user's pick, else the one nearest them, else the first. */
    val region: String? = null,
    /**
     * The current region's trails matching [query] and [difficulties]; these are drawn on the map
     * and in the carousel. Nearest first when the user's location is known and the region is
     * near them, otherwise by name.
     */
    val trails: List<Trail> = emptyList(),
    /** Distance from the user to each trail in [trails], by id, when they are near this region. */
    val distances: Map<String, Double> = emptyMap(),
    /** When [trails] is empty because of the filters: another region that does have matches. */
    val matchesElsewhere: String? = null,
    /** Null until the user picks one, in which case the map frames the region's trails. */
    val selectedTrailId: String? = null,
    val units: Units = Units.METRIC,
    /** Whether location updates are wanted. The route owns the actual subscription. */
    val locationEnabled: Boolean = false,
    val myLocation: LatLng? = null,
    /** Incremented each time the user asks to centre on their location. */
    val locateRequests: Int = 0,
    val message: MapMessage? = null,
) {
    val hasActiveFilter: Boolean get() = query.isNotBlank() || difficulties.isNotEmpty()
}

/**
 * @param knownLocation where the device last was, if the route already knows (permission granted
 *   earlier). Used only to pick the starting region and sort the carousel; it is not drawn.
 */
class MapViewModel(
    private val trails: TrailRepository,
    preferences: PreferencesRepository,
    knownLocation: LatLng? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(MapUiState())
    val state: StateFlow<MapUiState> = _state.asStateFlow()

    /** What the visible trails depend on. */
    private data class Inputs(
        val filter: TrailFilter = TrailFilter(),
        val near: LatLng? = null,
        /** The region the user chose from the menu; once set, location no longer moves the map elsewhere. */
        val pickedRegion: String? = null,
    )

    private val inputs = MutableStateFlow(Inputs(near = knownLocation))

    init {
        viewModelScope.launch {
            preferences.preferences.map { it.units }.distinctUntilChanged().collect { units ->
                _state.update { it.copy(units = units) }
            }
        }
        viewModelScope.launch {
            val all = trails.trails()
            val regions = all.map { it.region }.distinct()
            inputs.collectLatest { (filter, near, picked) ->
                val region = picked?.takeIf { it in regions }
                    ?: near?.let { here -> all.minByOrNull { TrailSearch.distanceMeters(here, it.trailhead) }?.region }
                    ?: regions.firstOrNull()
                val matches = trails.search(filter.copy(near = near, sort = if (near != null) TrailSort.DISTANCE else TrailSort.NAME))
                // Distances only mean something near the user: in a region on another continent
                // the cards are listed by name and show no "km away".
                val inRegion = matches.filter { it.trail.region == region }.let { list ->
                    val nearest = list.minOfOrNull { it.distanceMeters ?: Double.MAX_VALUE }
                    if (nearest == null || nearest <= NEARBY_METERS) list
                    else list.map { it.copy(distanceMeters = null) }.sortedBy { it.trail.name }
                }
                val elsewhere = if (inRegion.isEmpty()) {
                    matches.groupingBy { it.trail.region }.eachCount().maxByOrNull { it.value }?.key
                } else {
                    null
                }
                _state.update { s ->
                    s.copy(
                        isLoading = false,
                        regions = regions,
                        region = region,
                        trails = inRegion.map { it.trail },
                        distances = inRegion.mapNotNull { r -> r.distanceMeters?.let { r.trail.id to it } }.toMap(),
                        matchesElsewhere = elsewhere,
                        selectedTrailId = s.selectedTrailId?.takeIf { id -> inRegion.any { it.trail.id == id } },
                    )
                }
            }
        }
    }

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
        inputs.update { it.copy(filter = it.filter.copy(query = query)) }
    }

    fun onToggleDifficulty(difficulty: Difficulty) {
        val next = _state.value.difficulties.let { if (difficulty in it) it - difficulty else it + difficulty }
        _state.update { it.copy(difficulties = next) }
        inputs.update { it.copy(filter = it.filter.copy(difficulties = next)) }
    }

    fun onClearFilters() {
        _state.update { it.copy(query = "", difficulties = emptySet()) }
        inputs.update { it.copy(filter = TrailFilter()) }
    }

    /** Shows another region's trails, clearing the selection. The choice sticks for the life of the screen. */
    fun onSelectRegion(region: String) {
        _state.update { it.copy(selectedTrailId = null) }
        inputs.update { it.copy(pickedRegion = region) }
    }

    /** Selects a trail (flying the map to it), or clears the selection with null. */
    fun onSelectTrail(id: String?) {
        _state.update { it.copy(selectedTrailId = id) }
    }

    /** The user asked to see themselves; permission has been granted. */
    fun onLocateRequested() {
        _state.update { it.copy(locationEnabled = true, locateRequests = it.locateRequests + 1, message = null) }
    }

    fun onLocation(location: LatLng) {
        _state.update { it.copy(myLocation = location) }
        inputs.update { it.copy(near = location) }
    }

    fun onLocationPermissionDenied() {
        _state.update { it.copy(message = MapMessage.LocationPermissionDenied) }
    }

    fun onLocationOff() {
        _state.update { it.copy(locationEnabled = false, message = MapMessage.LocationOff) }
    }

    fun onMessageShown() {
        _state.update { it.copy(message = null) }
    }

    private companion object {
        /** How far the nearest trail in a region may be for distances to be shown and sorted by. */
        const val NEARBY_METERS = 200_000.0
    }
}
