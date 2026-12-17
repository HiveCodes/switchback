package app.switchback.feature.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.model.ThemeMode
import app.switchback.core.model.Units
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val units: Units = Units.METRIC,
    /** From [TrailRepository.attribution]; empty until loaded. */
    val dataAttribution: String = "",
    val versionName: String = "",
)

internal class SettingsViewModel(
    private val preferences: PreferencesRepository,
    trails: TrailRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state

    init {
        viewModelScope.launch {
            preferences.preferences.collect { p -> _state.update { it.copy(themeMode = p.themeMode, units = p.units) } }
        }
        viewModelScope.launch {
            val attribution = trails.attribution()
            _state.update { it.copy(dataAttribution = attribution) }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setUnits(units: Units) {
        viewModelScope.launch { preferences.setUnits(units) }
    }
}
