package app.switchback.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A WGS84 coordinate. */
@Serializable
data class LatLng(val lat: Double, val lng: Double)

@Serializable
enum class Difficulty {
    @SerialName("easy") EASY,
    @SerialName("moderate") MODERATE,
    @SerialName("hard") HARD,
}

@Serializable
enum class RouteType {
    @SerialName("loop") LOOP,
    @SerialName("out_and_back") OUT_AND_BACK,
    @SerialName("point_to_point") POINT_TO_POINT,
}

/** One point of an elevation profile: metres along the trail and metres above sea level. */
@Serializable
data class ElevationSample(val distanceMeters: Double, val elevationMeters: Double)

/**
 * A trail as shipped in the bundled dataset (`data/bundle/trails.json`).
 * This shape is the contract shared by the Android app, the iOS app and the dataset tools:
 * change it only together with `data/SCHEMA.md`.
 */
@Serializable
data class Trail(
    val id: String,
    val name: String,
    /** Human readable area, e.g. "Marin Headlands, California". */
    val region: String,
    val summary: String,
    val difficulty: Difficulty,
    val routeType: RouteType,
    val lengthMeters: Double,
    val elevationGainMeters: Double,
    val minElevationMeters: Double,
    val maxElevationMeters: Double,
    val estimatedMinutes: Int,
    val trailhead: LatLng,
    /** The walked line, trailhead first. */
    val path: List<LatLng>,
    val elevationProfile: List<ElevationSample>,
    /** Free-form features such as "views", "waterfall", "lake", "forest", "dog-friendly". */
    val tags: List<String> = emptyList(),
    /** Where the data came from, e.g. "OpenStreetMap relation 123456". */
    val source: String = "",
)

/** The bundled dataset file. */
@Serializable
data class TrailDataset(
    val version: Int,
    val attribution: String,
    val trails: List<Trail>,
)
