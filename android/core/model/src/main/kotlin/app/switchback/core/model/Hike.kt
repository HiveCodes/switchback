package app.switchback.core.model

import kotlinx.serialization.Serializable

/** One GPS fix of a recorded hike. */
@Serializable
data class TrackPoint(
    val lat: Double,
    val lng: Double,
    val elevationMeters: Double? = null,
    val timeMillis: Long,
    val accuracyMeters: Float? = null,
)

/** A finished hike the user recorded. */
@Serializable
data class RecordedHike(
    val id: String,
    val name: String,
    /** The trail the user followed, if they started from a trail. */
    val trailId: String? = null,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val movingMillis: Long,
    val distanceMeters: Double,
    val elevationGainMeters: Double,
    val points: List<TrackPoint>,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class Units { METRIC, IMPERIAL }

data class UserPreferences(
    val onboardingComplete: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val units: Units = Units.METRIC,
)
