package app.switchback.core.data

import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail

/** A latitude/longitude rectangle (no antimeridian wrapping). */
data class BoundingBox(val south: Double, val west: Double, val north: Double, val east: Double) {
    /** True if this box and the box from [sw] to [ne] share any area or edge. */
    fun overlaps(sw: LatLng, ne: LatLng): Boolean =
        south <= ne.lat && north >= sw.lat && west <= ne.lng && east >= sw.lng
}

/** The box around the trailhead and every point of the path. */
fun Trail.boundingBox(): BoundingBox {
    val points = path + trailhead
    return BoundingBox(points.minOf { it.lat }, points.minOf { it.lng }, points.maxOf { it.lat }, points.maxOf { it.lng })
}
