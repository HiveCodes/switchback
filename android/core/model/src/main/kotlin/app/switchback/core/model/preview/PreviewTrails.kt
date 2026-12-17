package app.switchback.core.model.preview

import app.switchback.core.model.Difficulty
import app.switchback.core.model.ElevationSample
import app.switchback.core.model.LatLng
import app.switchback.core.model.RouteType
import app.switchback.core.model.Trail
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Made-up trails for previews, screenshot tests and unit tests. Not real places. */
object PreviewTrails {
    private fun loop(center: LatLng, radiusDeg: Double, n: Int = 24) =
        (0..n).map { i ->
            val a = 2 * PI * i / n
            LatLng(center.lat + radiusDeg * sin(a), center.lng + radiusDeg * 1.3 * cos(a))
        }

    private fun profile(lengthMeters: Double, base: Double, gain: Double, n: Int = 40) =
        (0..n).map { i ->
            val t = i.toDouble() / n
            ElevationSample(lengthMeters * t, base + gain * sin(PI * t) + 12 * sin(9 * t))
        }

    val ridgeLoop = Trail(
        id = "preview-ridge-loop",
        name = "Kestrel Ridge Loop",
        region = "Preview Hills",
        summary = "A rolling loop along an open ridge with wide views and a shady return through oak woodland.",
        difficulty = Difficulty.MODERATE,
        routeType = RouteType.LOOP,
        lengthMeters = 8_200.0,
        elevationGainMeters = 410.0,
        minElevationMeters = 120.0,
        maxElevationMeters = 530.0,
        estimatedMinutes = 165,
        trailhead = LatLng(37.80, -122.50),
        path = loop(LatLng(37.80, -122.50), 0.01),
        elevationProfile = profile(8_200.0, 120.0, 410.0),
        tags = listOf("views", "forest", "wildflowers"),
        source = "Preview data",
    )

    val lakeWalk = Trail(
        id = "preview-lake-walk",
        name = "Mirror Lake Shore",
        region = "Preview Valley",
        summary = "A flat stroll around a still lake. Good for families and early mornings.",
        difficulty = Difficulty.EASY,
        routeType = RouteType.LOOP,
        lengthMeters = 3_100.0,
        elevationGainMeters = 35.0,
        minElevationMeters = 610.0,
        maxElevationMeters = 645.0,
        estimatedMinutes = 50,
        trailhead = LatLng(37.83, -122.45),
        path = loop(LatLng(37.83, -122.45), 0.004),
        elevationProfile = profile(3_100.0, 610.0, 35.0),
        tags = listOf("lake", "kid-friendly"),
        source = "Preview data",
    )

    val summitPush = Trail(
        id = "preview-summit-push",
        name = "Granite Notch Summit",
        region = "Preview Range",
        summary = "A steep out-and-back to a rocky summit. Switchbacks the whole way up, and worth every one.",
        difficulty = Difficulty.HARD,
        routeType = RouteType.OUT_AND_BACK,
        lengthMeters = 14_600.0,
        elevationGainMeters = 1_240.0,
        minElevationMeters = 300.0,
        maxElevationMeters = 1_540.0,
        estimatedMinutes = 390,
        trailhead = LatLng(37.76, -122.41),
        path = (0..30).map { i -> LatLng(37.76 + i * 0.0015, -122.41 + 0.002 * sin(i / 2.0)) },
        elevationProfile = (0..40).map { i ->
            val t = i / 40.0
            val up = if (t < 0.5) t * 2 else (1 - t) * 2
            ElevationSample(14_600.0 * t, 300 + 1_240 * up)
        },
        tags = listOf("views", "summit"),
        source = "Preview data",
    )

    val all = listOf(ridgeLoop, lakeWalk, summitPush)
}
