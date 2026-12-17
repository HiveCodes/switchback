package app.switchback.feature.record

import app.switchback.core.model.LatLng
import app.switchback.core.model.TrackPoint
import app.switchback.core.model.Units
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class RecorderStatus { Idle, Recording, Paused }

/** Everything the UI and the notification need to know about the hike in progress. */
data class RecorderState(
    val status: RecorderStatus = RecorderStatus.Idle,
    val trailId: String? = null,
    /** True when the track is fed by the debug "Simulate walk" option instead of GPS. */
    val simulated: Boolean = false,
    val units: Units = Units.METRIC,
    val startedAtMillis: Long = 0,
    val pausedTotalMillis: Long = 0,
    val pausedSinceMillis: Long? = null,
    val stats: TrackStats = TrackStats(),
    val track: List<TrackPoint> = emptyList(),
    val lastLocation: LatLng? = null,
    /** Set by the notification's Stop action; the screen then asks the user to confirm. */
    val finishRequested: Boolean = false,
) {
    val isActive get() = status != RecorderStatus.Idle

    /** Time since start without the time spent paused. */
    fun elapsedMillis(nowMillis: Long): Long {
        if (!isActive) return 0
        val pausedNow = pausedSinceMillis?.let { nowMillis - it } ?: 0
        return (nowMillis - startedAtMillis - pausedTotalMillis - pausedNow).coerceAtLeast(0)
    }
}

/** A hike the user finished, before it is given an id and a name. */
data class FinishedTrack(
    val trailId: String?,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val movingMillis: Long,
    val distanceMeters: Double,
    val elevationGainMeters: Double,
    val points: List<TrackPoint>,
)

/** The in-progress hike. The UI talks to this; the recording service feeds it fixes. */
interface Recorder {
    val state: StateFlow<RecorderState>

    /** [simulationRoute] is only used when [simulate] is true. */
    fun start(trailId: String?, units: Units, simulate: Boolean = false, simulationRoute: List<LatLng> = emptyList())
    fun pause()
    fun resume()
    fun requestFinish()
    fun clearFinishRequest()

    /** Ends the hike and returns it; null when nothing worth saving was recorded. */
    fun finish(): FinishedTrack?
    fun discard()
    fun onFix(fix: Fix)

    /** The route the simulator walks; empty when the hike is not simulated. */
    fun simulationRoute(): List<LatLng>
}

/** Default recorder. The clock is injectable so tests control time. */
open class RecorderCore(
    private val clock: () -> Long = System::currentTimeMillis,
    private val config: TrackConfig = TrackConfig(),
) : Recorder {
    private val lock = Any()
    private var processor = TrackProcessor(config)
    private var route: List<LatLng> = emptyList()
    private val mutableState = MutableStateFlow(RecorderState())

    override val state: StateFlow<RecorderState> = mutableState.asStateFlow()

    override fun start(trailId: String?, units: Units, simulate: Boolean, simulationRoute: List<LatLng>) {
        synchronized(lock) {
            if (mutableState.value.isActive) return
            processor = TrackProcessor(config)
            route = if (simulate) simulationRoute else emptyList()
            mutableState.value = RecorderState(
                status = RecorderStatus.Recording,
                trailId = trailId,
                simulated = simulate,
                units = units,
                startedAtMillis = clock(),
            )
        }
    }

    override fun pause() = synchronized(lock) {
        mutableState.update {
            if (it.status != RecorderStatus.Recording) it
            else it.copy(status = RecorderStatus.Paused, pausedSinceMillis = clock())
        }
    }

    override fun resume() = synchronized(lock) {
        val now = clock()
        mutableState.update {
            if (it.status != RecorderStatus.Paused) it
            else {
                processor.markGap()
                it.copy(
                    status = RecorderStatus.Recording,
                    pausedTotalMillis = it.pausedTotalMillis + (it.pausedSinceMillis?.let { s -> now - s } ?: 0),
                    pausedSinceMillis = null,
                    finishRequested = false,
                )
            }
        }
    }

    override fun requestFinish() = synchronized(lock) {
        mutableState.update { if (it.isActive) it.copy(finishRequested = true) else it }
    }

    override fun clearFinishRequest() = synchronized(lock) {
        mutableState.update { it.copy(finishRequested = false) }
    }

    override fun finish(): FinishedTrack? = synchronized(lock) {
        val current = mutableState.value
        if (!current.isActive) return null
        val now = clock()
        val stats = processor.stats()
        val points = processor.points.toList()
        mutableState.value = RecorderState()
        route = emptyList()
        if (points.size < 2) return null
        FinishedTrack(
            trailId = current.trailId,
            startedAtMillis = current.startedAtMillis,
            endedAtMillis = now,
            movingMillis = stats.movingMillis,
            distanceMeters = stats.distanceMeters,
            elevationGainMeters = stats.elevationGainMeters,
            points = points,
        )
    }

    override fun discard() = synchronized(lock) {
        mutableState.value = RecorderState()
        route = emptyList()
    }

    override fun onFix(fix: Fix) {
        synchronized(lock) { addFix(fix) }
    }

    private fun addFix(fix: Fix) {
        val current = mutableState.value
        if (current.status != RecorderStatus.Recording) return
        val added = processor.add(fix)
        val usable = (fix.accuracyMeters ?: 0f) <= config.maxAccuracyMeters
        if (!added && !usable) return
        mutableState.update {
            it.copy(
                stats = if (added) processor.stats() else it.stats,
                track = if (added) processor.points.toList() else it.track,
                lastLocation = if (usable) LatLng(fix.lat, fix.lng) else it.lastLocation,
            )
        }
    }

    override fun simulationRoute(): List<LatLng> = synchronized(lock) { route }
}

/** The process-wide recorder shared by the recording service and every screen. */
object HikeRecorder : RecorderCore()
