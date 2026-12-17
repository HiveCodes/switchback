import app.switchback.core.model.LatLng
import app.switchback.core.model.Units
import app.switchback.feature.record.Fix
import app.switchback.feature.record.Geo
import app.switchback.feature.record.Pace
import app.switchback.feature.record.TrackProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackProcessingTest {
    private val metersPerDegreeLat = 111_195.0

    /** A fix [metersNorth] north of the origin, [seconds] after the start. */
    private fun fix(seconds: Int, metersNorth: Double, altitude: Double? = null, accuracy: Float? = 5f) = Fix(
        lat = 47.0 + metersNorth / metersPerDegreeLat,
        lng = 8.0,
        timeMillis = 1_000_000L + seconds * 1000L,
        altitudeMeters = altitude,
        accuracyMeters = accuracy,
    )

    @Test
    fun haversineMatchesKnownDistances() {
        assertEquals(0.0, Geo.haversine(10.0, 20.0, 10.0, 20.0), 1e-9)
        // One degree of latitude is about 111.19 km.
        assertEquals(111_195.0, Geo.haversine(0.0, 0.0, 1.0, 0.0), 50.0)
        // One degree of longitude shrinks with latitude.
        assertEquals(111_195.0 * Math.cos(Math.toRadians(60.0)), Geo.haversine(60.0, 5.0, 60.0, 6.0), 100.0)
        assertEquals(
            Geo.haversine(1.0, 2.0, 3.0, 4.0),
            Geo.distance(LatLng(3.0, 4.0), LatLng(1.0, 2.0)),
            1e-6,
        )
    }

    @Test
    fun dropsFixesWithPoorAccuracy() {
        val p = TrackProcessor()
        assertTrue(p.add(fix(0, 0.0)))
        assertFalse(p.add(fix(1, 50.0, accuracy = 31f)))
        assertTrue(p.add(fix(3, 60.0, accuracy = 30f)))
        assertEquals(2, p.points.size)
        assertTrue(p.points.none { (it.accuracyMeters ?: 0f) > 30f })
    }

    @Test
    fun dropsJitterBelowMinimumDistance() {
        val p = TrackProcessor()
        p.add(fix(0, 0.0))
        assertFalse(p.add(fix(1, 1.0)))
        assertFalse(p.add(fix(2, 2.5)))
        assertTrue(p.add(fix(3, 5.0)))
        assertEquals(2, p.points.size)
        assertEquals(5.0, p.stats().distanceMeters, 0.1)
    }

    @Test
    fun sumsDistanceAlongTheTrack() {
        val p = TrackProcessor()
        for (s in 0..100) p.add(fix(s, s * 1.4))
        assertEquals(140.0, p.stats().distanceMeters, 1.0)
    }

    @Test
    fun movingTimeSkipsStandingStill() {
        val p = TrackProcessor()
        for (s in 0..60) p.add(fix(s, s * 1.4)) // walk one minute
        val afterWalk = p.stats().movingMillis
        for (s in 61..360) p.add(fix(s, 60 * 1.4 + (s % 2) * 0.8)) // stand still, GPS wobbles
        assertEquals(afterWalk, p.stats().movingMillis)
        for (s in 361..420) p.add(fix(s, 84.0 + (s - 360) * 1.4)) // walk again
        val moving = p.stats().movingMillis
        assertTrue("moving time was $moving", moving in 115_000..125_000)
    }

    @Test
    fun gapDoesNotCountDistanceTravelledWhilePaused() {
        val p = TrackProcessor()
        for (s in 0..10) p.add(fix(s, s * 1.4))
        val before = p.stats().distanceMeters
        p.markGap()
        assertTrue(p.add(fix(600, 5_000.0)))
        assertEquals(before, p.stats().distanceMeters, 1e-6)
        assertTrue(p.add(fix(601, 5_001.4)))
        assertEquals(before + 1.4, p.stats().distanceMeters, 0.2)
    }

    @Test
    fun elevationGainIgnoresNoiseButCountsRealClimbs() {
        val noisy = TrackProcessor()
        for (s in 0..60) noisy.add(fix(s, s * 1.4, altitude = 500.0 + if (s % 2 == 0) 1.0 else -1.0))
        assertEquals(0.0, noisy.stats().elevationGainMeters, 0.001)

        val climb = TrackProcessor()
        for (s in 0..60) climb.add(fix(s, s * 1.4, altitude = 500.0 + s * 0.5)) // 30 m up
        assertEquals(30.0, climb.stats().elevationGainMeters, 3.0)

        val downhill = TrackProcessor()
        for (s in 0..60) downhill.add(fix(s, s * 1.4, altitude = 500.0 - s * 0.5))
        assertEquals(0.0, downhill.stats().elevationGainMeters, 0.001)
    }

    @Test
    fun elevationGainCountsBothClimbsOfARollingTrack() {
        val p = TrackProcessor()
        var s = 0
        fun leg(from: Double, to: Double) {
            for (i in 0..20) {
                p.add(fix(s, s * 1.4, altitude = from + (to - from) * i / 20))
                s++
            }
        }
        leg(100.0, 120.0)
        leg(120.0, 105.0)
        leg(105.0, 125.0)
        // 20 + 20 climbed, within one hysteresis step of slack per climb.
        assertEquals(40.0, p.stats().elevationGainMeters, 4.0)
    }

    @Test
    fun currentPaceFollowsRecentSpeed() {
        val p = TrackProcessor()
        for (s in 0..60) p.add(fix(s, s * 2.0)) // 2 m/s = 500 s/km
        val pace = p.stats().currentPaceSecPerKm
        assertNotNull(pace)
        assertEquals(500.0, pace!!, 10.0)
    }

    @Test
    fun currentPaceIsUnknownWhenStopped() {
        val p = TrackProcessor()
        for (s in 0..20) p.add(fix(s, s * 1.4))
        // A long standstill pushes every moving point out of the pace window.
        for (s in 21..120) p.add(fix(s, 28.0 + (s % 2) * 0.5))
        assertNull(p.stats().currentPaceSecPerKm)
    }

    @Test
    fun averagePaceUsesMovingTime() {
        assertEquals(600.0, Pace.average(1000.0, 600_000)!!, 1e-9)
        assertNull(Pace.average(0.0, 600_000))
        assertNull(Pace.average(500.0, 0))
    }

    @Test
    fun paceFormatsInUserUnits() {
        assertEquals("10:00 /km", Pace.format(600.0, Units.METRIC))
        assertEquals("16:06 /mi", Pace.format(600.0, Units.IMPERIAL))
        assertEquals("--:-- /km", Pace.format(null, Units.METRIC))
        assertEquals("--:-- /mi", Pace.format(null, Units.IMPERIAL))
    }
}
