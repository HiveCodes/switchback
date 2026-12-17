package app.switchback.core.model

enum class TrailSort { RELEVANCE, DISTANCE, LENGTH, ELEVATION_GAIN, NAME }

/**
 * A trail search. Empty sets and null bounds mean "no constraint".
 * When [near] is set, results carry a distance and [radiusMeters] limits them.
 */
data class TrailFilter(
    val query: String = "",
    val difficulties: Set<Difficulty> = emptySet(),
    val routeTypes: Set<RouteType> = emptySet(),
    val minLengthMeters: Double? = null,
    val maxLengthMeters: Double? = null,
    val maxElevationGainMeters: Double? = null,
    val tags: Set<String> = emptySet(),
    val near: LatLng? = null,
    val radiusMeters: Double? = null,
    val sort: TrailSort = TrailSort.RELEVANCE,
)

/** A trail matched by a search, with its distance from [TrailFilter.near] when one was given. */
data class TrailResult(val trail: Trail, val distanceMeters: Double?)
