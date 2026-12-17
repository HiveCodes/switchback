package app.switchback.feature.saved

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.switchback.core.data.HikeRepository
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.SavedTrailsRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.model.RecordedHike
import app.switchback.core.model.Trail
import app.switchback.core.model.Units
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One row of the history list. */
data class HikeRow(val hike: RecordedHike, val dateText: String)

/** Hikes of one calendar month, newest first. */
data class MonthGroup(val title: String, val hikes: List<HikeRow>)

/** Lifetime totals over every recorded hike. */
data class LifetimeTotals(
    val hikeCount: Int = 0,
    val distanceMeters: Double = 0.0,
    val movingMillis: Long = 0,
    val elevationGainMeters: Double = 0.0,
)

data class SavedUiState(
    val loading: Boolean = true,
    val units: Units = Units.METRIC,
    val savedTrails: List<Trail> = emptyList(),
    val groups: List<MonthGroup> = emptyList(),
    val totals: LifetimeTotals = LifetimeTotals(),
)

class SavedViewModel(
    trails: TrailRepository,
    private val saved: SavedTrailsRepository,
    hikes: HikeRepository,
    preferences: PreferencesRepository,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val locale: Locale = Locale.getDefault(),
) : ViewModel() {

    private val allTrails = flow { emit(trails.trails()) }

    val state: StateFlow<SavedUiState> = combine(
        allTrails,
        saved.savedTrailIds,
        hikes.hikes,
        preferences.preferences.map { it.units },
    ) { all, ids, history, units ->
        SavedUiState(
            loading = false,
            units = units,
            savedTrails = all.filter { it.id in ids }.sortedBy { it.name },
            groups = groupByMonth(history, zone, locale),
            totals = lifetimeTotals(history),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SavedUiState())

    fun setSaved(trailId: String, isSaved: Boolean) {
        viewModelScope.launch { saved.setSaved(trailId, isSaved) }
    }
}

/** Groups hikes by calendar month in [zone], newest month and newest hike first. */
fun groupByMonth(hikes: List<RecordedHike>, zone: ZoneId, locale: Locale = Locale.getDefault()): List<MonthGroup> {
    val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
    val dayFormat = DateTimeFormatter.ofPattern("EEE, MMM d", locale)
    return hikes
        .sortedByDescending { it.startedAtMillis }
        .groupBy { YearMonth.from(Instant.ofEpochMilli(it.startedAtMillis).atZone(zone)) }
        .map { (month, list) ->
            MonthGroup(
                title = monthFormat.format(month),
                hikes = list.map { HikeRow(it, dayFormat.format(Instant.ofEpochMilli(it.startedAtMillis).atZone(zone))) },
            )
        }
}

fun lifetimeTotals(hikes: List<RecordedHike>) = LifetimeTotals(
    hikeCount = hikes.size,
    distanceMeters = hikes.sumOf { it.distanceMeters },
    movingMillis = hikes.sumOf { it.movingMillis },
    elevationGainMeters = hikes.sumOf { it.elevationGainMeters },
)
