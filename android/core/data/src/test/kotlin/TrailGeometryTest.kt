package app.switchback.core.data

import app.switchback.core.model.LatLng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrailGeometryTest {
    private val crossing = TestTrails.trail("crossing", path = listOf(LatLng(0.0, 179.99), LatLng(0.0, -179.99)))

    @Test fun distanceMeasuresShortWayAcrossAntimeridian() {
        // The point sits on the segment, 0.01 degrees (~1.1 km) from either end.
        assertEquals(0.0, TrailGeometry.distanceToTrail(LatLng(0.0, 180.0), crossing), 1.0)
        assertEquals(111.0, TrailGeometry.distanceToTrail(LatLng(0.001, -180.0), crossing), 2.0)
    }

    @Test fun densifyStaysOnShortWayAcrossAntimeridian() {
        val points = TrailGeometry.densify(crossing.path, 500.0)
        assertTrue(points.size > 2)
        points.forEach { assertTrue(it.lng >= 179.99 || it.lng <= -179.99) }
    }

    @Test fun distantSegmentIsNotMistakenForNearbyOne() {
        val trail = TestTrails.trail("far", path = listOf(LatLng(0.0, 0.0), LatLng(0.0, 1.0)))
        assertTrue(TrailGeometry.distanceToTrail(LatLng(0.0, -179.5), trail) > 10_000_000.0)
    }
}
