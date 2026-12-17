package app.switchback.feature.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.model.Difficulty
import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail
import app.switchback.core.model.TrailFilter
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
    /** Trails matching [query] and [difficulties]; these are drawn on the map and in the carousel. */
    val trails: List<Trail> = emptyList(),
    /** Null until the user picks one, in which case the map frames every trail. */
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

class MapViewModel(
    private val trails: TrailRepository,
    preferences: PreferencesRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(MapUiState())
    val state: StateFlow<MapUiState> = _state.asStateFlow()

    private val filter = MutableStateFlow(TrailFilter())

    init {
        viewModelScope.launch {
            preferences.preferences.map { it.units }.distinctUntilChanged().collect { units ->
                _state.update { it.copy(units = units) }
            }
        }
        viewModelScope.launch {
            filter.collectLatest { filter ->
                val matches = trails.search(filter).map { it.trail }
                _state.update { s ->
                    s.copy(
                        isLoading = false,
                        trails = matches,
                        selectedTrailId = s.selectedTrailId?.takeIf { id -> matches.any { it.id == id } },
                    )
                }
            }
        }
    }

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
        filter.update { it.copy(query = query) }
    }

    fun onToggleDifficulty(difficulty: Difficulty) {
        val next = _state.value.difficulties.let { if (difficulty in it) it - difficulty else it + difficulty }
        _state.update { it.copy(difficulties = next) }
        filter.update { it.copy(difficulties = next) }
    }

    fun onClearFilters() {
        _state.update { it.copy(query = "", difficulties = emptySet()) }
        filter.value = TrailFilter()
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
}
