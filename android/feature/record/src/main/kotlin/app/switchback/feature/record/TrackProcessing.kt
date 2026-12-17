package app.switchback.feature.record

import app.switchback.core.model.LatLng
import app.switchback.core.model.TrackPoint
import app.switchback.core.model.Units
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** One raw location fix as delivered by the platform (or the simulator). */
data class Fix(
    val lat: Double,
    val lng: Double,
    val timeMillis: Long,
    val altitudeMeters: Double? = null,
    val accuracyMeters: Float? = null,
    val speedMetersPerSecond: Float? = null,
)

/** Tuning knobs for [TrackProcessor]. */
data class TrackConfig(
    /** Fixes less accurate than this are dropped. */
    val maxAccuracyMeters: Float = 30f,
    /** Fixes closer than this to the last kept point are treated as jitter. */
    val minDistanceMeters: Double = 4.0,
    /** Below this speed the hiker counts as stopped (auto-pause). */
    val movingSpeedMetersPerSecond: Double = 0.5,
    /** Longest stretch of time a single fix may add to moving time. */
    val maxMovingGapMillis: Long = 30_000,
    /** An elevation change must exceed this before it counts as a climb. */
    val elevationHysteresisMeters: Double = 3.0,
    /** Window used for the current pace. */
    val paceWindowMillis: Long = 30_000,
)

object Geo {
    private const val EARTH_RADIUS_METERS = 6_371_008.8

    /** Great-circle distance in metres between two coordinates (haversine). */
    fun haversine(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dp = p2 - p1
        val dl = Math.toRadians(lng2 - lng1)
        val a = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
        return 2 * EARTH_RADIUS_METERS * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    fun distance(a: LatLng, b: LatLng) = haversine(a.lat, a.lng, b.lat, b.lng)

    fun length(path: List<LatLng>): Double = path.zipWithNext { a, b -> distance(a, b) }.sum()
}

/** Totals of a track so far. */
data class TrackStats(
    val distanceMeters: Double = 0.0,
    val movingMillis: Long = 0,
    val elevationGainMeters: Double = 0.0,
    /** Seconds per kilometre over the recent window, or null when standing still. */
    val currentPaceSecPerKm: Double? = null,
)

/**
 * Turns a stream of raw fixes into a clean track and running statistics. Pure Kotlin: no Android
 * types, no clock. Feed fixes in time order with [add]; call [markGap] when recording resumes
 * after a pause so the distance travelled while paused is not counted.
 */
class TrackProcessor(private val config: TrackConfig = TrackConfig()) {
    private val kept = ArrayList<TrackPoint>()
    private var distance = 0.0
    private var moving = 0L
    private var gain = 0.0
    private var elevationRef: Double? = null
    private var lastGoodFixTime: Long? = null
    private var gap = false

    val points: List<TrackPoint> get() = kept

    fun markGap() {
        gap = true
        lastGoodFixTime = null
    }

    /** Returns true when the fix became part of the track. */
    fun add(fix: Fix): Boolean {
        val accuracy = fix.accuracyMeters
        if (accuracy != null && accuracy > config.maxAccuracyMeters) return false
        val previous = kept.lastOrNull()
        if (previous != null && fix.timeMillis <= previous.timeMillis) return false

        val sinceGoodFix = lastGoodFixTime?.let { fix.timeMillis - it }
        lastGoodFixTime = fix.timeMillis

        if (previous != null && !gap) {
            val d = Geo.haversine(previous.lat, previous.lng, fix.lat, fix.lng)
            if (d < config.minDistanceMeters) return false
            val dt = fix.timeMillis - previous.timeMillis
            val speed = d / (dt / 1000.0)
            val movingNow = speed >= config.movingSpeedMetersPerSecond ||
                (fix.speedMetersPerSecond ?: 0f) >= config.movingSpeedMetersPerSecond
            if (movingNow) {
                moving += (sinceGoodFix ?: dt).coerceIn(0, config.maxMovingGapMillis)
            }
            distance += d
        }
        gap = false
        addElevation(fix.altitudeMeters)
        kept += TrackPoint(fix.lat, fix.lng, fix.altitudeMeters, fix.timeMillis, accuracy)
        return true
    }

    private fun addElevation(elevation: Double?) {
        if (elevation == null) return
        val ref = elevationRef
        if (ref == null) {
            elevationRef = elevation
            return
        }
        val threshold = config.elevationHysteresisMeters
        when {
            elevation - ref >= threshold -> {
                gain += elevation - ref
                elevationRef = elevation
            }
            ref - elevation >= threshold -> elevationRef = elevation
        }
    }

    fun stats(): TrackStats = TrackStats(distance, moving, gain, currentPace())

    private fun currentPace(): Double? {
        val last = kept.lastOrNull() ?: return null
        val windowStart = last.timeMillis - config.paceWindowMillis
        val firstIndex = kept.indexOfFirst { it.timeMillis >= windowStart }
        if (firstIndex < 0 || firstIndex >= kept.lastIndex) return null
        var d = 0.0
        for (i in firstIndex until kept.lastIndex) {
            d += Geo.haversine(kept[i].lat, kept[i].lng, kept[i + 1].lat, kept[i + 1].lng)
        }
        val seconds = (last.timeMillis - kept[firstIndex].timeMillis) / 1000.0
        if (d <= 0 || seconds <= 0) return null
        val speed = d / seconds
        return if (speed < config.movingSpeedMetersPerSecond) null else 1000.0 / speed
    }
}

/** Pace helpers. A pace is stored as seconds per kilometre. */
object Pace {
    private const val METERS_PER_MILE = 1609.344

    /** Average pace over [movingMillis], or null when no distance has been covered. */
    fun average(distanceMeters: Double, movingMillis: Long): Double? =
        if (distanceMeters < 10 || movingMillis <= 0) null else (movingMillis / 1000.0) / (distanceMeters / 1000.0)

    /** "9:42 /km" or "15:36 /mi"; "--:--" when unknown. */
    fun format(secPerKm: Double?, units: Units): String {
        if (secPerKm == null || secPerKm.isNaN() || secPerKm.isInfinite() || secPerKm > 99 * 60) {
            return "--:-- " + unit(units)
        }
        val seconds = when (units) {
            Units.METRIC -> secPerKm
            Units.IMPERIAL -> secPerKm * METERS_PER_MILE / 1000.0
        }.roundToInt()
        return "%d:%02d %s".format(Locale.US, seconds / 60, seconds % 60, unit(units))
    }

    fun unit(units: Units) = if (units == Units.METRIC) "/km" else "/mi"
}
