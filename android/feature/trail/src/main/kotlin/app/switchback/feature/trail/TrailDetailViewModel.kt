package app.switchback.feature.trail

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.SavedTrailsRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.model.Trail
import app.switchback.core.model.Units
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
sealed interface TrailDetailUiState {
    data object Loading : TrailDetailUiState
    data object NotFound : TrailDetailUiState

    @Immutable
    data class Content(
        val trail: Trail,
        val units: Units,
        val saved: Boolean,
        /** Data attribution to show with the trail, e.g. the OpenStreetMap credit. */
        val attribution: String,
    ) : TrailDetailUiState
}

class TrailDetailViewModel(
    private val trailId: String,
    trails: TrailRepository,
    private val saved: SavedTrailsRepository,
    preferences: PreferencesRepository,
) : ViewModel() {

    private class Loaded(val trail: Trail?, val attribution: String)

    private val loaded = MutableStateFlow<Loaded?>(null)

    init {
        viewModelScope.launch {
            loaded.value = Loaded(trails.trail(trailId), runCatching { trails.attribution() }.getOrDefault(""))
        }
    }

    val state: StateFlow<TrailDetailUiState> = combine(
        loaded,
        saved.savedTrailIds.map { trailId in it }.distinctUntilChanged(),
        preferences.preferences.map { it.units }.distinctUntilChanged(),
    ) { l, isSaved, units ->
        when {
            l == null -> TrailDetailUiState.Loading
            l.trail == null -> TrailDetailUiState.NotFound
            else -> TrailDetailUiState.Content(l.trail, units, isSaved, l.attribution)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrailDetailUiState.Loading)

    fun onToggleSaved() {
        viewModelScope.launch {
            val current = saved.savedTrailIds.first()
            saved.setSaved(trailId, trailId !in current)
        }
    }
}
