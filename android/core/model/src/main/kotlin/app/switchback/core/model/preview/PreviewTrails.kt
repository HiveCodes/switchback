package app.switchback.core.model.preview

import app.switchback.core.model.Difficulty
import app.switchback.core.model.ElevationSample
import app.switchback.core.model.LatLng
import app.switchback.core.model.RouteType
import app.switchback.core.model.Trail
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** Made-up trails for previews, screenshot tests and unit tests. Not real places. */
object PreviewTrails {
    private const val METERS_PER_DEGREE_LAT = 111_320.0

    /**
     * A hand-drawn route: [waypoints] are (east, north) offsets in metres from [start], scaled by
     * [scale], joined with ~40 m steps and a small sideways wander so lines read like real paths.
     */
    private fun route(start: LatLng, scale: Double, vararg waypoints: Pair<Int, Int>): List<LatLng> {
        val metersPerDegreeLng = METERS_PER_DEGREE_LAT * cos(Math.toRadians(start.lat))
        val points = mutableListOf(start)
        var along = 0.0
        waypoints.toList().zipWithNext { (e0, n0), (e1, n1) ->
            val de = (e1 - e0) * scale
            val dn = (n1 - n0) * scale
            val length = hypot(de, dn)
            val steps = max(1, (length / 40).roundToInt())
            for (i in 1..steps) {
                val f = i.toDouble() / steps
                val d = along + length * f
                // Fade the wander out at waypoints so corners and loop ends stay where they were drawn.
                val wander = if (i == steps) 0.0 else sin(PI * f) * (9 * sin(d / 70) + 5 * sin(d / 23))
                val e = (e0 * scale + de * f) - dn / length * wander
                val n = (n0 * scale + dn * f) + de / length * wander
                points += LatLng(start.lat + n / METERS_PER_DEGREE_LAT, start.lng + e / metersPerDegreeLng)
            }
            along += length
        }
        return points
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
        path = route(
            LatLng(37.80, -122.50), 1.35,
            0 to 0, -120 to 300, -80 to 650, -260 to 950, -200 to 1300, -40 to 1600, -120 to 1950,
            60 to 2250, 250 to 2500, 480 to 2600, 620 to 2450, 560 to 2150, 700 to 1850, 640 to 1500,
            780 to 1200, 600 to 900, 520 to 600, 330 to 350, 250 to 100, 0 to 0,
        ),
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
        path = route(
            LatLng(37.83, -122.45), 1.2,
            0 to 0, 90 to 120, 110 to 300, 60 to 470, 130 to 640, 90 to 820, -20 to 960, -140 to 990,
            -210 to 900, -170 to 760, -260 to 640, -380 to 600, -400 to 500, -250 to 430, -170 to 300,
            -150 to 150, -70 to 30, 0 to 0,
        ),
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
        // Up a valley, a tight stack of switchbacks below the notch, then the summit ridge.
        path = route(
            LatLng(37.76, -122.41), 0.71,
            0 to 0, 200 to 350, 260 to 800, 450 to 1250, 420 to 1700, 600 to 2100, 820 to 2350,
            420 to 2480, 900 to 2620, 430 to 2760, 910 to 2900, 440 to 3040, 900 to 3180, 480 to 3320,
            860 to 3460, 1000 to 3800, 1150 to 4050, 1350 to 4300, 1300 to 4650, 1450 to 4900,
            1600 to 5150, 1550 to 5500, 1750 to 5800, 1900 to 6150, 2100 to 6400, 2050 to 6700, 2200 to 6950,
        ),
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
