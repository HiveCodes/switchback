package app.switchback.core.map

import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail
import kotlin.math.max
import kotlin.math.min

/** A lat/lng rectangle. Kept free of MapLibre types so it can be unit-tested on the JVM. */
internal data class GeoBounds(val south: Double, val west: Double, val north: Double, val east: Double) {
    val center: LatLng get() = LatLng((south + north) / 2, (west + east) / 2)
    val latSpan: Double get() = north - south
    val lngSpan: Double get() = east - west

    fun union(other: GeoBounds) = GeoBounds(
        min(south, other.south), min(west, other.west), max(north, other.north), max(east, other.east),
    )

    /**
     * Grows the rectangle to at least [minSpan] degrees in each direction around its centre, so a
     * single point or a very short trail does not ask the camera for an infinite zoom.
     */
    fun withMinSpan(minSpan: Double): GeoBounds {
        val c = center
        val halfLat = max(latSpan, minSpan) / 2
        val halfLng = max(lngSpan, minSpan) / 2
        return GeoBounds(c.lat - halfLat, c.lng - halfLng, c.lat + halfLat, c.lng + halfLng)
    }

    companion object {
        const val MIN_SPAN_DEGREES = 0.004

        fun of(points: Iterable<LatLng>): GeoBounds? {
            var bounds: GeoBounds? = null
            for (p in points) {
                bounds = bounds?.let {
                    GeoBounds(min(it.south, p.lat), min(it.west, p.lng), max(it.north, p.lat), max(it.east, p.lng))
                } ?: GeoBounds(p.lat, p.lng, p.lat, p.lng)
            }
            return bounds
        }

        fun of(trail: Trail): GeoBounds? = of(trail.path.ifEmpty { listOf(trail.trailhead) })

        /** The box around every trail, or null when there are none. */
        fun of(trails: List<Trail>): GeoBounds? =
            trails.mapNotNull { of(it) }.reduceOrNull { a, b -> a.union(b) }
    }
}

/**
 * What the camera should frame: the selected trail if there is one, otherwise all trails, and
 * when there are no trails (a hike that followed none) the recorded [track].
 */
internal fun cameraTarget(trails: List<Trail>, selectedTrailId: String?, track: List<LatLng> = emptyList()): GeoBounds? {
    val selected = selectedTrailId?.let { id -> trails.firstOrNull { it.id == id } }
    val bounds = selected?.let { GeoBounds.of(it) } ?: GeoBounds.of(trails) ?: GeoBounds.of(track)
    return bounds?.withMinSpan(GeoBounds.MIN_SPAN_DEGREES)
}
