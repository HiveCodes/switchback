package app.switchback.core.model

import java.util.Locale
import kotlin.math.roundToInt

/** Formatting shared by every screen, so units are shown the same way everywhere. */
object Format {
    private const val METERS_PER_MILE = 1609.344
    private const val FEET_PER_METER = 3.28084

    fun distance(meters: Double, units: Units): String = when (units) {
        Units.METRIC -> if (meters < 1000) "${meters.roundToInt()} m" else "%.1f km".format(Locale.US, meters / 1000)
        Units.IMPERIAL -> "%.1f mi".format(Locale.US, meters / METERS_PER_MILE)
    }

    fun elevation(meters: Double, units: Units): String = when (units) {
        Units.METRIC -> "${meters.roundToInt()} m"
        Units.IMPERIAL -> "${(meters * FEET_PER_METER).roundToInt()} ft"
    }

    fun duration(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "$m min"
            m == 0 -> "$h h"
            else -> "$h h $m min"
        }
    }

    fun durationMillis(millis: Long): String {
        val totalSeconds = millis / 1000
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) "%d:%02d:%02d".format(Locale.US, h, m, s) else "%d:%02d".format(Locale.US, m, s)
    }
}
