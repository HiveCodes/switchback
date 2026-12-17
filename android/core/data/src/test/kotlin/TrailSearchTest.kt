import app.switchback.core.data.TrailSearch
import app.switchback.core.model.Difficulty
import app.switchback.core.model.LatLng
import app.switchback.core.model.TrailFilter
import app.switchback.core.model.preview.PreviewTrails
import org.junit.Assert.assertEquals
import org.junit.Test

class TrailSearchTest {
    @Test fun filtersByDifficulty() {
        val r = TrailSearch.run(PreviewTrails.all, TrailFilter(difficulties = setOf(Difficulty.EASY)))
        assertEquals(listOf(PreviewTrails.lakeWalk.id), r.map { it.trail.id })
    }

    @Test fun nearSortsByDistance() {
        val r = TrailSearch.run(PreviewTrails.all, TrailFilter(near = PreviewTrails.summitPush.trailhead))
        assertEquals(PreviewTrails.summitPush.id, r.first().trail.id)
        assertEquals(0.0, r.first().distanceMeters!!, 0.01)
    }

    @Test fun haversine() = assertEquals(111_195.0, TrailSearch.distanceMeters(LatLng(0.0, 0.0), LatLng(1.0, 0.0)), 50.0)
}
