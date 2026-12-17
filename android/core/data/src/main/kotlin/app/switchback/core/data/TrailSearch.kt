package app.switchback.core.data

import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail
import app.switchback.core.model.TrailFilter
import app.switchback.core.model.TrailResult
import app.switchback.core.model.TrailSort
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Filtering and sorting of trails. Pure, so it is unit tested without Android. */
object TrailSearch {
    fun run(trails: List<Trail>, filter: TrailFilter): List<TrailResult> {
        val q = filter.query.trim().lowercase()
        val results = trails.asSequence()
            .filter { q.isEmpty() || q in it.name.lowercase() || q in it.region.lowercase() || it.tags.any { t -> q in t } }
            .filter { filter.difficulties.isEmpty() || it.difficulty in filter.difficulties }
            .filter { filter.routeTypes.isEmpty() || it.routeType in filter.routeTypes }
            .filter { filter.minLengthMeters.let { m -> m == null || it.lengthMeters >= m } }
            .filter { filter.maxLengthMeters.let { m -> m == null || it.lengthMeters <= m } }
            .filter { filter.maxElevationGainMeters.let { m -> m == null || it.elevationGainMeters <= m } }
            .filter { filter.tags.isEmpty() || it.tags.containsAll(filter.tags) }
            .map { TrailResult(it, filter.near?.let { c -> distanceMeters(c, it.trailhead) }) }
            .filter { r ->
                val radius = filter.radiusMeters
                val d = r.distanceMeters
                radius == null || d == null || d <= radius
            }
            .toList()
        return when (filter.sort) {
            TrailSort.RELEVANCE, TrailSort.DISTANCE ->
                if (filter.near != null) results.sortedBy { it.distanceMeters } else results.sortedBy { it.trail.name }
            TrailSort.LENGTH -> results.sortedBy { it.trail.lengthMeters }
            TrailSort.ELEVATION_GAIN -> results.sortedBy { it.trail.elevationGainMeters }
            TrailSort.NAME -> results.sortedBy { it.trail.name }
        }
    }

    /** Great-circle distance in metres (haversine). */
    fun distanceMeters(a: LatLng, b: LatLng): Double {
        val r = 6_371_008.8
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLng / 2).pow(2)
        return 2 * r * asin(sqrt(h))
    }
}
