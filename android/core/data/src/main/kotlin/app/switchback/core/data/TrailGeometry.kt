package app.switchback.core.data

import app.switchback.core.data.s2.S2
import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail
import kotlin.math.cos
import kotlin.math.hypot

/** Distance helpers shared by the spatial index and the brute-force search path. */
object TrailGeometry {
    private const val METERS_PER_DEGREE = Math.PI / 180 * S2.EARTH_RADIUS_M

    /**
     * Distance in metres from [p] to the closest point of the trail's line (not merely its closest
     * vertex), or to the trailhead for a trail with no path. Segments are measured in a local
     * flat projection centred on [p], which is accurate to well under a metre at hiking distances.
     */
    fun distanceToTrail(p: LatLng, trail: Trail): Double {
        val line = trail.path
        if (line.isEmpty()) return TrailSearch.distanceMeters(p, trail.trailhead)
        if (line.size == 1) return TrailSearch.distanceMeters(p, line[0])
        val kx = cos(Math.toRadians(p.lat)) * METERS_PER_DEGREE
        var best = Double.MAX_VALUE
        for (i in 0 until line.size - 1) {
            // Offset the far end relative to the near end so both stay in one longitude frame.
            val ax = wrapLng(line[i].lng - p.lng)
            val bx = ax + wrapLng(line[i + 1].lng - line[i].lng)
            val d = segmentDistance(
                ax * kx, (line[i].lat - p.lat) * METERS_PER_DEGREE,
                bx * kx, (line[i + 1].lat - p.lat) * METERS_PER_DEGREE,
            )
            if (d < best) best = d
        }
        return best
    }

    /** Wraps a longitude difference into [-180, 180] so segments crossing the antimeridian stay short. */
    private fun wrapLng(deg: Double): Double = when {
        deg > 180.0 -> deg - 360.0
        deg < -180.0 -> deg + 360.0
        else -> deg
    }

    /** Distance from the origin to the segment (ax, ay)-(bx, by). */
    private fun segmentDistance(ax: Double, ay: Double, bx: Double, by: Double): Double {
        val dx = bx - ax
        val dy = by - ay
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared == 0.0) return hypot(ax, ay)
        val t = (-(ax * dx + ay * dy) / lengthSquared).coerceIn(0.0, 1.0)
        return hypot(ax + t * dx, ay + t * dy)
    }

    /** Points along [line], vertices included, no more than [maxSpacingMeters] apart. */
    fun densify(line: List<LatLng>, maxSpacingMeters: Double): List<LatLng> {
        if (line.isEmpty()) return emptyList()
        val out = ArrayList<LatLng>(line.size)
        out += line[0]
        for (i in 1 until line.size) {
            val a = line[i - 1]
            val b = line[i]
            val steps = (TrailSearch.distanceMeters(a, b) / maxSpacingMeters).toInt()
            for (s in 1..steps) {
                val f = s.toDouble() / (steps + 1)
                out += LatLng(a.lat + f * (b.lat - a.lat), wrapLng(a.lng + f * wrapLng(b.lng - a.lng)))
            }
            out += b
        }
        return out
    }
}
