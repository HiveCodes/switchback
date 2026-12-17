import app.switchback.core.model.LatLng
import app.switchback.core.model.RouteType
import app.switchback.core.model.preview.PreviewTrails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sqrt

class PreviewTrailsTest {
    private fun meters(a: LatLng, b: LatLng): Double {
        val north = (b.lat - a.lat) * 111_320.0
        val east = (b.lng - a.lng) * 111_320.0 * cos(Math.toRadians(a.lat))
        return hypot(north, east)
    }

    private fun length(path: List<LatLng>) = path.zipWithNext { a, b -> meters(a, b) }.sum()

    @Test
    fun pathsStartAtTheTrailhead() {
        PreviewTrails.all.forEach { assertEquals(it.name, 0.0, meters(it.trailhead, it.path.first()), 1.0) }
    }

    @Test
    fun loopsCloseAndLengthsMatchTheListedDistance() {
        PreviewTrails.all.forEach { trail ->
            val drawn = length(trail.path)
            if (trail.routeType == RouteType.LOOP) {
                assertEquals(trail.name, 0.0, meters(trail.path.first(), trail.path.last()), 1.0)
                assertEquals(trail.name, trail.lengthMeters, drawn, trail.lengthMeters * 0.1)
            } else {
                // Out-and-back paths are drawn one way.
                assertEquals(trail.name, trail.lengthMeters / 2, drawn, trail.lengthMeters * 0.05)
            }
        }
    }

    /** A circle keeps every point the same distance from its centre; real trails do not. */
    @Test
    fun pathsAreNotCircles() {
        PreviewTrails.all.forEach { trail ->
            val centre = LatLng(trail.path.map { it.lat }.average(), trail.path.map { it.lng }.average())
            val radii = trail.path.map { meters(centre, it) }
            val mean = radii.average()
            val spread = sqrt(radii.map { (it - mean) * (it - mean) }.average()) / mean
            assertTrue("${trail.name} is too round (spread $spread)", spread > 0.25)
        }
    }
}
