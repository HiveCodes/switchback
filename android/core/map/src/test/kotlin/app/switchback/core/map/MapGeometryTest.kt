package app.switchback.core.map

import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail
import app.switchback.core.model.preview.PreviewTrails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapGeometryTest {
    @Test
    fun `bounds of points cover every point`() {
        val b = GeoBounds.of(listOf(LatLng(10.0, 20.0), LatLng(12.0, 18.0), LatLng(11.0, 25.0)))!!
        assertEquals(GeoBounds(south = 10.0, west = 18.0, north = 12.0, east = 25.0), b)
        assertEquals(LatLng(11.0, 21.5), b.center)
    }

    @Test
    fun `bounds of nothing is null`() {
        assertNull(GeoBounds.of(emptyList<LatLng>()))
        assertNull(GeoBounds.of(emptyList<Trail>()))
    }

    @Test
    fun `union spans both rectangles`() {
        val u = GeoBounds(0.0, 0.0, 1.0, 1.0).union(GeoBounds(-1.0, 0.5, 0.5, 3.0))
        assertEquals(GeoBounds(-1.0, 0.0, 1.0, 3.0), u)
    }

    @Test
    fun `a single point is widened so the camera does not zoom to infinity`() {
        val b = GeoBounds.of(listOf(LatLng(40.0, -105.0)))!!.withMinSpan(0.01)
        assertEquals(0.01, b.latSpan, 1e-12)
        assertEquals(0.01, b.lngSpan, 1e-12)
        assertEquals(LatLng(40.0, -105.0), b.center)
    }

    @Test
    fun `camera target prefers the selected trail and falls back to all trails`() {
        val trails = PreviewTrails.all
        val selected = trails.first()
        assertEquals(GeoBounds.of(selected)!!.withMinSpan(GeoBounds.MIN_SPAN_DEGREES), cameraTarget(trails, selected.id))
        assertEquals(GeoBounds.of(trails)!!.withMinSpan(GeoBounds.MIN_SPAN_DEGREES), cameraTarget(trails, null))
        assertEquals(cameraTarget(trails, null), cameraTarget(trails, "missing"))
        assertNull(cameraTarget(emptyList(), null))
    }

    @Test
    fun `with no trails the camera frames the recorded track`() {
        val track = listOf(LatLng(40.0, -105.0), LatLng(40.02, -105.03), LatLng(40.01, -105.01))
        assertEquals(
            GeoBounds(40.0, -105.03, 40.02, -105.0).withMinSpan(GeoBounds.MIN_SPAN_DEGREES),
            cameraTarget(emptyList(), null, track),
        )
        assertNull(cameraTarget(emptyList(), null, emptyList()))
    }

    @Test
    fun `trails win over the track when both exist`() {
        val track = listOf(LatLng(0.0, 0.0), LatLng(1.0, 1.0))
        assertEquals(cameraTarget(PreviewTrails.all, null), cameraTarget(PreviewTrails.all, null, track))
    }
}
