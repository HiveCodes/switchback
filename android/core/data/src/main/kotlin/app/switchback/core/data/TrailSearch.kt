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

/**
 * Filtering and sorting of trails. Pure, so it is unit tested without Android.
 *
 * With [TrailFilter.near] set, a trail's distance is measured to the closest point of its line (see
 * [TrailGeometry.distanceToTrail]). When a radius is also given and a [TrailSpatialIndex] over the
 * same list is passed in, the index narrows the trails first; without one every trail is measured.
 * Both paths return the same results.
 *
 * [TrailSort.RELEVANCE] ranks text matches with [TextRelevance] (name prefix, name word, region,
 * tag), then by distance when [TrailFilter.near] is set, then by name.
 */
object TrailSearch {
    fun run(trails: List<Trail>, filter: TrailFilter, index: TrailSpatialIndex? = null): List<TrailResult> {
        val tokens = TextRelevance.tokens(filter.query)
        val distances = distancesNear(trails, filter, index)
        val scored = trails.indices.asSequence()
            .filter { distances == null || it in distances }
            .map { trails[it] to it }
            .filter { (t, _) -> filter.difficulties.isEmpty() || t.difficulty in filter.difficulties }
            .filter { (t, _) -> filter.routeTypes.isEmpty() || t.routeType in filter.routeTypes }
            .filter { (t, _) -> filter.minLengthMeters.let { m -> m == null || t.lengthMeters >= m } }
            .filter { (t, _) -> filter.maxLengthMeters.let { m -> m == null || t.lengthMeters <= m } }
            .filter { (t, _) -> filter.maxElevationGainMeters.let { m -> m == null || t.elevationGainMeters <= m } }
            .filter { (t, _) -> filter.tags.isEmpty() || t.tags.containsAll(filter.tags) }
            .mapNotNull { (t, i) -> TextRelevance.score(t, tokens)?.let { Scored(TrailResult(t, distances?.get(i)), it) } }
            .toList()
        val byName = compareBy<Scored> { it.result.trail.name }
        val byDistance = compareBy<Scored, Double?>(nullsLast()) { it.result.distanceMeters }
        val order: Comparator<Scored> = when (filter.sort) {
            TrailSort.RELEVANCE -> compareByDescending<Scored> { it.score }.then(byDistance).then(byName)
            TrailSort.DISTANCE -> byDistance.then(byName)
            TrailSort.LENGTH -> compareBy<Scored> { it.result.trail.lengthMeters }.then(byName)
            TrailSort.ELEVATION_GAIN -> compareBy<Scored> { it.result.trail.elevationGainMeters }.then(byName)
            TrailSort.NAME -> byName
        }
        return scored.sortedWith(order).map { it.result }
    }

    /** Trail index to distance for every trail within the radius, or null when the filter has no [TrailFilter.near]. */
    private fun distancesNear(trails: List<Trail>, filter: TrailFilter, index: TrailSpatialIndex?): Map<Int, Double>? {
        val center = filter.near ?: return null
        val radius = filter.radiusMeters
        if (radius != null && index != null) return index.nearby(center, radius).associate { it.trailIndex to it.distanceMeters }
        return trails.indices.associateWith { TrailGeometry.distanceToTrail(center, trails[it]) }
            .filterValues { radius == null || it <= radius }
    }

    private class Scored(val result: TrailResult, val score: Int)

    /** Great-circle distance in metres (haversine). */
    fun distanceMeters(a: LatLng, b: LatLng): Double {
        val r = 6_371_008.8
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLng / 2).pow(2)
        return 2 * r * asin(sqrt(h))
    }
}
