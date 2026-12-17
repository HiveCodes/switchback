package app.switchback.feature.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.switchback.core.data.HikeRepository
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.model.ElevationSample
import app.switchback.core.model.Format
import app.switchback.core.model.LatLng
import app.switchback.core.model.RecordedHike
import app.switchback.core.model.TrackPoint
import app.switchback.core.model.Trail
import app.switchback.core.model.Units
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SummaryUiState {
    data object Loading : SummaryUiState
    data object NotFound : SummaryUiState
    data class Content(
        val hike: RecordedHike,
        val trail: Trail?,
        val units: Units,
        val dateText: String,
        val totalMillis: Long,
        val averagePaceSecPerKm: Double?,
        val track: List<LatLng>,
        val elevation: List<ElevationSample>,
    ) : SummaryUiState
}

class HikeSummaryViewModel(
    private val hikeId: String,
    private val hikes: HikeRepository,
    trails: TrailRepository,
    preferences: PreferencesRepository,
    private val zone: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<SummaryUiState> = combine(
        hikes.hike(hikeId),
        hikes.hike(hikeId).flatMapLatest { hike ->
            flow { emit(hike?.trailId?.let { trails.trail(it) }) }
        },
        preferences.preferences.map { it.units },
    ) { hike, trail, units ->
        if (hike == null) {
            SummaryUiState.NotFound
        } else {
            SummaryUiState.Content(
                hike = hike,
                trail = trail,
                units = units,
                dateText = formatHikeDate(hike.startedAtMillis, zone),
                totalMillis = (hike.endedAtMillis - hike.startedAtMillis).coerceAtLeast(0),
                averagePaceSecPerKm = Pace.average(hike.distanceMeters, hike.movingMillis),
                track = hike.points.map { LatLng(it.lat, it.lng) },
                elevation = elevationSamples(hike.points),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SummaryUiState.Loading)

    fun rename(name: String) {
        val trimmed = name.trim()
        val current = (state.value as? SummaryUiState.Content)?.hike ?: return
        if (trimmed.isEmpty() || trimmed == current.name) return
        viewModelScope.launch { hikes.save(current.copy(name = trimmed)) }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            hikes.delete(hikeId)
            onDeleted()
        }
    }
}

fun formatHikeDate(millis: Long, zone: ZoneId): String =
    DateTimeFormatter.ofPattern("EEEE, MMM d · h:mm a", Locale.getDefault()).format(Instant.ofEpochMilli(millis).atZone(zone))

/**
 * Elevation over distance for the track, lightly smoothed and thinned to at most [maxSamples]
 * so the chart stays cheap for long hikes. Empty when the track has no elevation data.
 */
fun elevationSamples(points: List<TrackPoint>, maxSamples: Int = 120): List<ElevationSample> {
    val withElevation = points.filter { it.elevationMeters != null }
    if (withElevation.size < 2) return emptyList()
    var distance = 0.0
    val raw = withElevation.mapIndexed { i, p ->
        if (i > 0) distance += Geo.haversine(withElevation[i - 1].lat, withElevation[i - 1].lng, p.lat, p.lng)
        ElevationSample(distance, p.elevationMeters!!)
    }
    // Moving average over a few neighbours takes the worst GPS altitude noise out.
    val smoothed = raw.indices.map { i ->
        val from = (i - 2).coerceAtLeast(0)
        val to = (i + 2).coerceAtMost(raw.lastIndex)
        ElevationSample(raw[i].distanceMeters, (from..to).map { raw[it].elevationMeters }.average())
    }
    if (smoothed.size <= maxSamples) return smoothed
    val step = (smoothed.size - 1).toDouble() / (maxSamples - 1)
    return (0 until maxSamples).map { smoothed[(it * step).toInt().coerceAtMost(smoothed.lastIndex)] }
}

/** Plain-text summary for the share sheet. */
fun shareText(hike: RecordedHike, trailName: String?, units: Units): String = buildString {
    append("I just finished \"${hike.name}\"")
    if (trailName != null && trailName != hike.name) append(" on $trailName")
    append(".\n")
    append("Distance ${Format.distance(hike.distanceMeters, units)}")
    append(" · Moving time ${Format.durationMillis(hike.movingMillis)}")
    append(" · Climb ${Format.elevation(hike.elevationGainMeters, units)}")
    Pace.average(hike.distanceMeters, hike.movingMillis)?.let { append(" · Pace ${Pace.format(it, units)}") }
    append("\nRecorded with Switchback.")
}
