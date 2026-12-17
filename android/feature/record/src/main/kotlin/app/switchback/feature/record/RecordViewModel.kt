package app.switchback.feature.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.switchback.core.data.HikeRepository
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.model.LatLng
import app.switchback.core.model.RecordedHike
import app.switchback.core.model.Trail
import app.switchback.core.model.Units
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Numbers shown while recording. */
data class LiveStats(
    val elapsedMillis: Long = 0,
    val distanceMeters: Double = 0.0,
    val elevationGainMeters: Double = 0.0,
    val currentPaceSecPerKm: Double? = null,
    val averagePaceSecPerKm: Double? = null,
)

data class RecordUiState(
    val phase: RecorderStatus = RecorderStatus.Idle,
    /** The trail being followed, once loaded. */
    val trail: Trail? = null,
    val units: Units = Units.METRIC,
    val stats: LiveStats = LiveStats(),
    val track: List<LatLng> = emptyList(),
    val myLocation: LatLng? = null,
    /** The notification's Stop action asked to finish. */
    val finishRequested: Boolean = false,
    /** Debug builds only: offer the "Simulate walk" option. */
    val simulateAvailable: Boolean = false,
    val notice: String? = null,
)

class RecordViewModel(
    private val trailId: String?,
    private val trails: TrailRepository,
    private val hikes: HikeRepository,
    preferences: PreferencesRepository,
    private val recorder: Recorder,
    /** Starts the foreground service that feeds [recorder]. */
    private val startService: () -> Unit,
    private val simulateAvailable: Boolean = false,
    /** Where a simulated free hike walks its loop, e.g. the last known location. */
    private val simulationCenter: () -> LatLng? = { null },
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val newId: () -> String = { UUID.randomUUID().toString() },
    /** Emits the current time once a second so the elapsed clock keeps moving. */
    private val ticker: Flow<Long> = flow {
        while (true) {
            emit(clock())
            delay(1_000)
        }
    },
) : ViewModel() {

    private val notice = MutableStateFlow<String?>(null)
    private val units: StateFlow<Units> = preferences.preferences.map { it.units }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Units.METRIC)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val followedTrail: Flow<Trail?> = recorder.state
        .map { if (it.isActive) it.trailId else trailId }
        .distinctUntilChanged()
        .flatMapLatest { id -> flow { emit(id?.let { trails.trail(it) }) } }

    val state: StateFlow<RecordUiState> = combine(
        recorder.state, ticker, followedTrail, preferences.preferences, notice,
    ) { rec, now, trail, prefs, note ->
        val moving = rec.stats.movingMillis
        val lastFixAge = rec.track.lastOrNull()?.let { now - it.timeMillis }
        RecordUiState(
            phase = rec.status,
            trail = trail,
            units = prefs.units,
            stats = LiveStats(
                elapsedMillis = rec.elapsedMillis(now),
                distanceMeters = rec.stats.distanceMeters,
                elevationGainMeters = rec.stats.elevationGainMeters,
                // A pace measured a while ago says nothing about now.
                currentPaceSecPerKm = rec.stats.currentPaceSecPerKm
                    ?.takeIf { rec.status == RecorderStatus.Recording && (lastFixAge ?: Long.MAX_VALUE) < STALE_PACE_MILLIS },
                averagePaceSecPerKm = Pace.average(rec.stats.distanceMeters, moving),
            ),
            track = rec.track.map { LatLng(it.lat, it.lng) },
            myLocation = rec.lastLocation,
            finishRequested = rec.finishRequested,
            simulateAvailable = simulateAvailable,
            notice = note,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecordUiState(simulateAvailable = simulateAvailable))

    fun start(simulate: Boolean = false) {
        if (recorder.state.value.isActive) return
        viewModelScope.launch {
            val trail = trailId?.let { trails.trail(it) }
            val route = if (!simulate) emptyList() else {
                trail?.path?.takeIf { it.size >= 2 }
                    ?: WalkSimulator.loop(simulationCenter() ?: FALLBACK_CENTER)
            }
            recorder.start(trailId, units.value, simulate, route)
            startService()
        }
    }

    fun pause() = recorder.pause()

    fun resume() = recorder.resume()

    fun dismissFinishRequest() = recorder.clearFinishRequest()

    fun discard() = recorder.discard()

    fun dismissNotice() {
        notice.value = null
    }

    /** Ends the hike, saves it and reports the new hike's id. */
    fun finish(onSaved: (hikeId: String) -> Unit) {
        viewModelScope.launch {
            val done = recorder.finish()
            if (done == null) {
                notice.value = "That track was too short to save."
                return@launch
            }
            val trail = done.trailId?.let { trails.trail(it) }
            val hike = RecordedHike(
                id = newId(),
                name = defaultHikeName(done.startedAtMillis, zone, trail?.name),
                trailId = done.trailId,
                startedAtMillis = done.startedAtMillis,
                endedAtMillis = done.endedAtMillis,
                movingMillis = done.movingMillis,
                distanceMeters = done.distanceMeters,
                elevationGainMeters = done.elevationGainMeters,
                points = done.points,
            )
            hikes.save(hike)
            onSaved(hike.id)
        }
    }

    private companion object {
        const val STALE_PACE_MILLIS = 20_000L
        val FALLBACK_CENTER = LatLng(37.8267, -122.4786)
    }
}

/** "Kestrel Ridge Loop" when following a trail, otherwise named after the time of day. */
fun defaultHikeName(startedAtMillis: Long, zone: ZoneId, trailName: String?): String {
    if (!trailName.isNullOrBlank()) return trailName
    val hour = Instant.ofEpochMilli(startedAtMillis).atZone(zone).hour
    return when (hour) {
        in 5..11 -> "Morning hike"
        in 12..16 -> "Afternoon hike"
        in 17..20 -> "Evening hike"
        else -> "Night hike"
    }
}
