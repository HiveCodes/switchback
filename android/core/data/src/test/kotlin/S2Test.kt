package app.switchback.core.data

import app.switchback.core.data.s2.S2
import app.switchback.core.model.LatLng
import com.google.common.geometry.S2CellId
import com.google.common.geometry.S2LatLng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Checks our small S2 implementation against the reference `s2-geometry` library. */
class S2Test {
    private val random = Random(42)

    private fun reference(p: LatLng) = S2CellId.fromLatLng(S2LatLng.fromDegrees(p.lat, p.lng))

    private fun randomPoint() = LatLng(
        Math.toDegrees(Math.asin(random.nextDouble(-1.0, 1.0))), // uniform on the sphere
        random.nextDouble(-180.0, 180.0),
    )

    @Test fun leafCellIdsMatchReference() {
        val corners = listOf(LatLng(0.0, 0.0), LatLng(90.0, 0.0), LatLng(-90.0, 10.0), LatLng(0.0, 180.0), LatLng(0.0, -180.0), LatLng(37.8, -122.5))
        for (p in corners + List(20_000) { randomPoint() }) {
            assertEquals("cell id of $p", reference(p).id(), S2.cellId(p))
        }
    }

    @Test fun parentsAndRangesMatchReference() {
        repeat(2_000) {
            val p = randomPoint()
            val level = random.nextInt(0, 31)
            val id = S2.cellId(p)
            val ref = reference(p).parent(level)
            assertEquals(ref.id(), S2.parent(id, level))
            assertEquals(level, S2.level(ref.id()))
            assertEquals(ref.rangeMin().id(), S2.rangeMin(ref.id()))
            assertEquals(ref.rangeMax().id(), S2.rangeMax(ref.id()))
        }
    }

    @Test fun sortKeyOrdersLikeUnsignedIds() {
        val ids = List(1_000) { S2.cellId(randomPoint()) }
        assertEquals(ids.sortedWith(java.lang.Long::compareUnsigned), ids.sortedBy { S2.sortKey(it) })
    }

    @Test fun coveringContainsEveryPointInTheCap() {
        repeat(300) {
            val center = randomPoint()
            val radius = random.nextDouble(50.0, 60_000.0)
            val level = random.nextInt(8, 16)
            val ranges = S2.coverCap(center, radius, level)
            repeat(40) {
                // A point at a random bearing, somewhere inside the cap.
                val d = radius * random.nextDouble() / S2.EARTH_RADIUS_M
                val bearing = random.nextDouble(0.0, 2 * Math.PI)
                val lat1 = Math.toRadians(center.lat)
                val lat2 = Math.asin(Math.sin(lat1) * Math.cos(d) + Math.cos(lat1) * Math.sin(d) * Math.cos(bearing))
                val lng2 = Math.toRadians(center.lng) + Math.atan2(
                    Math.sin(bearing) * Math.sin(d) * Math.cos(lat1), Math.cos(d) - Math.sin(lat1) * Math.sin(lat2),
                )
                val key = S2.sortKey(S2.parent(S2.cellId(LatLng(Math.toDegrees(lat2), Math.toDegrees(lng2))), level))
                assertTrue("point within $radius m of $center missing from covering", ranges.any { key in it })
            }
        }
    }

    @Test fun coveringIsSortedMergedAndCompact() {
        val ranges = S2.coverCap(LatLng(46.6, 7.9), 25_000.0, 13)
        assertTrue(ranges.zipWithNext().all { (a, b) -> a.last + 1 < b.first })
        assertTrue("covering of a 25 km cap should stay small, was ${ranges.size}", ranges.size < 1_000)
    }
}
