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

        /**
         * A small walk from [center] and back, used when no trail is being followed: a wandering
         * stem out to a lopsided loop, so the recorded track looks like a path rather than a circle.
         */
        fun loop(center: LatLng, radiusMeters: Double = 220.0, steps: Int = 72): List<LatLng> {
            val metersPerDegreeLng = METERS_PER_DEGREE_LAT * cos(Math.toRadians(center.lat))
            fun at(east: Double, north: Double) =
                LatLng(center.lat + north / METERS_PER_DEGREE_LAT, center.lng + east / metersPerDegreeLng)

            val stemLength = radiusMeters * 1.2
            val stem = (0..12).map { i ->
                val f = i / 12.0
                at(radiusMeters * 0.25 * sin(PI * f * 1.5) * f, stemLength * f)
            }
            // The loop starts and ends at the top of the stem; its radius swells and pinches so
            // it has bays and corners, plus a short-wavelength wobble for the path itself.
            val hub = Pair(0.0, stemLength + radiusMeters)
            val ring = (0..steps).map { i ->
                val a = 2 * PI * i / steps
                val r = radiusMeters * (
                    1 + 0.28 * sin(2 * a + 0.7) + 0.16 * sin(3 * a + 2.1) + 0.05 * sin(11 * a)
                    ) * sin(a / 2).let { 0.15 + 0.85 * it }
                val theta = -PI / 2 + a
                at(hub.first + r * cos(theta) * 1.3, hub.second + r * sin(theta))
            }
            val out = stem.last()
            val shift = LatLng(out.lat - ring.first().lat, out.lng - ring.first().lng)
            val joined = ring.map { LatLng(it.lat + shift.lat, it.lng + shift.lng) }
            return stem + joined.drop(1) + stem.reversed().drop(1)
        }
    }
}
