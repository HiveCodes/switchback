package app.switchback.core.data

import app.switchback.core.model.LatLng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TrailSpatialIndexTest {
    private fun bruteForce(trails: List<app.switchback.core.model.Trail>, center: LatLng, radius: Double) =
        trails.indices
            .map { NearbyTrail(it, TrailGeometry.distanceToTrail(center, trails[it])) }
            .filter { it.distanceMeters <= radius }
            .sortedBy { it.distanceMeters }

    @Test fun matchesBruteForceOnRandomData() {
        val random = Random(7)
        // Clustered so that queries actually hit something, including near the poles and antimeridian.
        val seeds = List(12) { TestTrails.randomWalk(random, "seed$it").trailhead }
        val trails = List(400) { i ->
            val s = seeds[i % seeds.size]
            val base = TestTrails.randomWalk(random, "t$i")
            val dLat = s.lat - base.trailhead.lat
            val dLng = s.lng - base.trailhead.lng
            base.copy(path = base.path.map { LatLng((it.lat + dLat).coerceIn(-89.9, 89.9), it.lng + dLng) }.map {
                LatLng(it.lat, ((it.lng + 540) % 360) - 180)
            }).let { it.copy(trailhead = it.path.first()) }
        }
        val index = TrailSpatialIndex(trails)
        var nonEmpty = 0
        repeat(500) {
            val s = seeds[random.nextInt(seeds.size)]
            val center = LatLng((s.lat + random.nextDouble(-0.3, 0.3)).coerceIn(-89.9, 89.9), s.lng + random.nextDouble(-0.3, 0.3))
            val radius = random.nextDouble(100.0, 40_000.0)
            val expected = bruteForce(trails, center, radius)
            val actual = index.nearby(center, radius)
            assertEquals("center=$center radius=$radius", expected.map { it.trailIndex }.toSet(), actual.map { it.trailIndex }.toSet())
            assertEquals(actual.map { it.distanceMeters }.sorted(), actual.map { it.distanceMeters })
            if (expected.isNotEmpty()) nonEmpty++
        }
        assertTrue("test data too sparse to mean anything ($nonEmpty hits)", nonEmpty > 100)
    }

    @Test fun findsTrailThatOnlyPassesThroughTheCircle() {
        // A 20 km straight trail; the query circle sits in the middle, far from both ends.
        val line = (0..200).map { LatLng(0.0, it * 0.001) }
        val trail = TestTrails.trail("straight", path = line)
        val index = TrailSpatialIndex(listOf(trail))
        assertEquals(1, index.nearby(LatLng(0.005, 0.1), 700.0).size)
        assertEquals(0, index.nearby(LatLng(0.02, 0.1), 700.0).size)
    }

    @Test fun emptyIndexAndZeroRadius() {
        assertTrue(TrailSpatialIndex(emptyList()).nearby(LatLng(1.0, 1.0), 1000.0).isEmpty())
        val t = TestTrails.trail("a", path = listOf(LatLng(10.0, 10.0), LatLng(10.0, 10.01)))
        assertEquals(1, TrailSpatialIndex(listOf(t)).nearby(LatLng(10.0, 10.0), 0.0).size)
    }

    @Test fun searchUsesIndexAndAgreesWithScan() {
        val random = Random(3)
        val trails = List(100) { TestTrails.randomWalk(random, "s$it") }
        val index = TrailSpatialIndex(trails)
        val near = trails[5].path[3]
        val filter = app.switchback.core.model.TrailFilter(near = near, radiusMeters = 30_000.0)
        assertEquals(TrailSearch.run(trails, filter), TrailSearch.run(trails, filter, index))
    }
}
