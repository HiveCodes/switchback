package app.switchback.core.data

import app.switchback.core.model.LatLng
import app.switchback.core.model.RouteType
import app.switchback.core.model.TrailFilter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.system.measureNanoTime

/** Loads the real `trails.json` through the Android asset manager, as the app does. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BundledDatasetTest {
    private val repo = BundledTrailRepository(RuntimeEnvironment.getApplication())
    private val trails = runBlocking { repo.trails() }

    @Test fun datasetHasRealContent() {
        assertTrue("expected the real dataset, found ${trails.size} trails", trails.size in 50..70)
        assertTrue(runBlocking { repo.attribution() }.contains("OpenStreetMap"))
    }

    @Test fun idsAreUniqueAndUrlSafe() {
        assertEquals(trails.size, trails.map { it.id }.toSet().size)
        assertTrue(trails.all { it.id.matches(Regex("[a-z0-9-]+")) })
    }

    @Test fun everyTrailIsWellFormed() {
        for (t in trails) {
            val label = t.id
            assertTrue("$label: path", t.path.size >= 2)
            assertEquals("$label: trailhead is the path start", t.path.first(), t.trailhead)
            assertTrue("$label: summary", t.summary.isNotBlank() && t.name.isNotBlank() && t.region.isNotBlank())
            assertTrue("$label: gain >= 0", t.elevationGainMeters >= 0)
            assertTrue("$label: min <= max", t.minElevationMeters <= t.maxElevationMeters)
            assertTrue("$label: length", t.lengthMeters in 1_500.0..60_000.0)
            assertTrue("$label: minutes", t.estimatedMinutes > 0)
            assertTrue("$label: source", t.source.startsWith("OpenStreetMap"))
            val profile = t.elevationProfile
            assertTrue("$label: ${profile.size} profile samples", profile.size in 50..130)
            assertTrue("$label: profile distance not monotonic", profile.zipWithNext().all { (a, b) -> b.distanceMeters >= a.distanceMeters })
            assertEquals("$label: profile starts at 0", 0.0, profile.first().distanceMeters, 0.01)
            assertEquals("$label: profile spans the length", t.lengthMeters, profile.last().distanceMeters, t.lengthMeters * 0.01)
            assertTrue("$label: profile within min/max", profile.all { it.elevationMeters in t.minElevationMeters - 0.1..t.maxElevationMeters + 0.1 })
            assertEquals("$label: path length matches", t.lengthMeters, pathLength(t.path), t.lengthMeters * 0.01)
            if (t.routeType == RouteType.LOOP) {
                assertTrue("$label: loop closes", TrailSearch.distanceMeters(t.path.first(), t.path.last()) < 0.06 * t.lengthMeters + 150)
            }
        }
    }

    @Test fun nearbyFindsATrailFromItsOwnTrailhead() {
        for (t in trails) {
            val hits = runBlocking { repo.search(TrailFilter(near = t.trailhead, radiusMeters = 500.0)) }
            assertTrue("${t.id} not found near its own trailhead", hits.any { it.trail.id == t.id })
        }
    }

    @Test fun nearbyMatchesBruteForceOnRealData() {
        val centers = trails.map { it.path[it.path.size / 2] } + LatLng(0.0, 0.0)
        for (c in centers) {
            for (radius in listOf(2_000.0, 25_000.0, 150_000.0)) {
                val expected = trails.filter { TrailGeometry.distanceToTrail(c, it) <= radius }.map { it.id }.toSet()
                val actual = runBlocking { repo.search(TrailFilter(near = c, radiusMeters = radius)) }.map { it.trail.id }.toSet()
                assertEquals("center $c radius $radius", expected, actual)
            }
        }
    }

    @Test fun boundsQueryReturnsTrailsInView() {
        val t = trails.first()
        val inView = runBlocking { repo.trailsInBounds(LatLng(t.trailhead.lat - 0.001, t.trailhead.lng - 0.001), LatLng(t.trailhead.lat + 0.001, t.trailhead.lng + 0.001)) }
        assertTrue(inView.any { it.id == t.id })
        assertTrue(runBlocking { repo.trailsInBounds(LatLng(-1.0, -1.0), LatLng(1.0, 1.0)) }.isEmpty())
    }

    @Test fun nearbyQueryIsFast() {
        val centers = trails.map { it.trailhead }
        runBlocking { repo.search(TrailFilter(near = centers[0], radiusMeters = 20_000.0)) } // load + warm up
        val queries = 200
        val nanos = measureNanoTime {
            repeat(queries) { runBlocking { repo.search(TrailFilter(near = centers[it % centers.size], radiusMeters = 20_000.0)) } }
        }
        val perQueryMs = nanos / 1e6 / queries
        println("nearby query over ${trails.size} trails: %.3f ms".format(perQueryMs))
        assertTrue("nearby query took $perQueryMs ms", perQueryMs < 20)
    }

    private fun pathLength(path: List<LatLng>) = path.zipWithNext().sumOf { (a, b) -> TrailSearch.distanceMeters(a, b) }
}
