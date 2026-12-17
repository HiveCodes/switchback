package app.switchback.core.data

import app.switchback.core.model.Difficulty
import app.switchback.core.model.LatLng
import app.switchback.core.model.RouteType
import app.switchback.core.model.Trail
import kotlin.random.Random

/** Builders for trails in tests. */
object TestTrails {
    fun trail(
        id: String,
        name: String = id,
        region: String = "Test Region",
        tags: List<String> = emptyList(),
        path: List<LatLng> = listOf(LatLng(0.0, 0.0), LatLng(0.0, 0.01)),
    ) = Trail(
        id = id, name = name, region = region, summary = "", difficulty = Difficulty.EASY,
        routeType = RouteType.POINT_TO_POINT, lengthMeters = 1000.0, elevationGainMeters = 0.0,
        minElevationMeters = 0.0, maxElevationMeters = 0.0, estimatedMinutes = 10,
        trailhead = path.first(), path = path, elevationProfile = emptyList(), tags = tags,
    )

    /** A random walk of 3 to 60 steps of up to ~2 km, starting somewhere on the globe. */
    fun randomWalk(random: Random, id: String): Trail {
        var lat = random.nextDouble(-89.0, 89.0)
        var lng = random.nextDouble(-180.0, 180.0)
        val path = (0 until random.nextInt(3, 60)).map {
            lat = (lat + random.nextDouble(-0.02, 0.02)).coerceIn(-89.9, 89.9)
            lng = wrap(lng + random.nextDouble(-0.02, 0.02))
            LatLng(lat, lng)
        }
        return trail(id, path = path)
    }

    private fun wrap(lng: Double) = ((lng + 540) % 360) - 180
}
