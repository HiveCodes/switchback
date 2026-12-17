package app.switchback.feature.record

import app.switchback.core.model.LatLng
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates fixes for a hiker walking along [route] at [speedMetersPerSecond], one per second.
 * At the end of the route the walker turns around. Used by the debug-only "Simulate walk" option
 * so emulators and demos show a real recording.
 */
class WalkSimulator(
    route: List<LatLng>,
    private val startMillis: Long,
    private val speedMetersPerSecond: Double = 1.4,
) {
    private val path = route
    private val cumulative: DoubleArray
    private val total: Double

    init {
        require(route.size >= 2) { "A simulated route needs at least two points" }
        cumulative = DoubleArray(route.size)
        for (i in 1 until route.size) cumulative[i] = cumulative[i - 1] + Geo.distance(route[i - 1], route[i])
        total = cumulative.last().coerceAtLeast(1.0)
    }

    /** The fix [elapsedMillis] after the start of the walk. */
    fun fixAt(elapsedMillis: Long): Fix {
        val travelled = speedMetersPerSecond * elapsedMillis / 1000.0
        val lap = travelled % (2 * total)
        val along = if (lap <= total) lap else 2 * total - lap
        val position = pointAt(along)
        val altitude = 150.0 + 25.0 * sin(along / 120.0) + 8.0 * sin(along / 31.0)
        return Fix(
            lat = position.lat,
            lng = position.lng,
            timeMillis = startMillis + elapsedMillis,
            altitudeMeters = altitude,
            accuracyMeters = 5f,
            speedMetersPerSecond = speedMetersPerSecond.toFloat(),
        )
    }

    private fun pointAt(distance: Double): LatLng {
        var i = cumulative.indexOfFirst { it >= distance }
        if (i <= 0) return path.first()
        if (i > path.lastIndex) i = path.lastIndex
        val span = cumulative[i] - cumulative[i - 1]
        val f = if (span <= 0) 0.0 else (distance - cumulative[i - 1]) / span
        val a = path[i - 1]
        val b = path[i]
        return LatLng(a.lat + (b.lat - a.lat) * f, a.lng + (b.lng - a.lng) * f)
    }

    companion object {
        private const val METERS_PER_DEGREE_LAT = 111_320.0

        /** A small closed loop around [center], used when no trail is being followed. */
        fun loop(center: LatLng, radiusMeters: Double = 220.0, steps: Int = 48): List<LatLng> {
            val metersPerDegreeLng = METERS_PER_DEGREE_LAT * cos(Math.toRadians(center.lat))
            return (0..steps).map { i ->
                val a = 2 * PI * i / steps
                LatLng(
                    center.lat + radiusMeters * 0.8 * sin(a) / METERS_PER_DEGREE_LAT,
                    center.lng + radiusMeters * cos(a) * (1 + 0.25 * sin(2 * a)) / metersPerDegreeLng,
                )
            }
        }
    }
}
