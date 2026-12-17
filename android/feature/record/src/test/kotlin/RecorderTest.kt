import app.switchback.core.data.testing.InMemoryHikeRepository
import app.switchback.core.data.testing.InMemoryPreferencesRepository
import app.switchback.core.data.testing.InMemoryTrailRepository
import app.switchback.core.model.LatLng
import app.switchback.core.model.Units
import app.switchback.core.model.preview.PreviewTrails
import app.switchback.feature.record.Fix
import app.switchback.feature.record.Geo
import app.switchback.feature.record.RecordViewModel
import app.switchback.feature.record.RecorderCore
import app.switchback.feature.record.RecorderStatus
import app.switchback.feature.record.WalkSimulator
import app.switchback.feature.record.defaultHikeName
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

const val T0 = 1_700_000_000_000L

/** A recorder with a clock the test moves by hand. */
class TestClock(var now: Long = T0) : () -> Long {
    override fun invoke() = now
}

fun walkFix(second: Int, metersNorth: Double, altitude: Double = 100.0) = Fix(
    lat = 47.0 + metersNorth / 111_195.0,
    lng = 8.0,
    timeMillis = T0 + second * 1000L,
    altitudeMeters = altitude,
    accuracyMeters = 5f,
)

class RecorderCoreTest {
    private val clock = TestClock()
    private val recorder = RecorderCore(clock)

    @Test
    fun startsIdle() {
        assertEquals(RecorderStatus.Idle, recorder.state.value.status)
        assertNull(recorder.finish())
    }

    @Test
    fun elapsedTimeExcludesPausedTime() {
        recorder.start("t", Units.METRIC)
        clock.now = T0 + 60_000
        assertEquals(60_000, recorder.state.value.elapsedMillis(clock.now))
        recorder.pause()
        clock.now = T0 + 160_000
        assertEquals(60_000, recorder.state.value.elapsedMillis(clock.now))
        recorder.resume()
        clock.now = T0 + 190_000
        assertEquals(90_000, recorder.state.value.elapsedMillis(clock.now))
    }

    @Test
    fun ignoresFixesWhilePaused() {
        recorder.start(null, Units.METRIC)
        recorder.onFix(walkFix(0, 0.0))
        recorder.pause()
        recorder.onFix(walkFix(1, 50.0))
        assertEquals(1, recorder.state.value.track.size)
        recorder.resume()
        recorder.onFix(walkFix(2, 5_000.0))
        recorder.onFix(walkFix(3, 5_010.0))
        // The jump made while paused is not counted as distance.
        assertEquals(10.0, recorder.state.value.stats.distanceMeters, 0.5)
    }

    @Test
    fun finishReturnsTheTrackAndGoesIdle() {
        recorder.start("trail-1", Units.IMPERIAL)
        for (s in 0..30) recorder.onFix(walkFix(s, s * 1.4))
        clock.now = T0 + 31_000
        val done = recorder.finish()
        assertNotNull(done)
        assertEquals("trail-1", done!!.trailId)
        assertEquals(T0, done.startedAtMillis)
        assertEquals(T0 + 31_000, done.endedAtMillis)
        assertEquals(42.0, done.distanceMeters, 4.0)
        assertEquals(RecorderStatus.Idle, recorder.state.value.status)
        assertTrue(recorder.state.value.track.isEmpty())
    }

    @Test
    fun tooShortTrackYieldsNothing() {
        recorder.start(null, Units.METRIC)
        recorder.onFix(walkFix(0, 0.0))
        assertNull(recorder.finish())
        assertEquals(RecorderStatus.Idle, recorder.state.value.status)
    }

    @Test
    fun finishRequestIsClearedOnResume() {
        recorder.start(null, Units.METRIC)
        recorder.pause()
        recorder.requestFinish()
        assertTrue(recorder.state.value.finishRequested)
        recorder.resume()
        assertEquals(false, recorder.state.value.finishRequested)
    }

    @Test
    fun secondStartWhileActiveIsIgnored() {
        recorder.start("a", Units.METRIC)
        recorder.start("b", Units.METRIC)
        assertEquals("a", recorder.state.value.trailId)
    }
}

class WalkSimulatorTest {
    private val route = listOf(LatLng(47.0, 8.0), LatLng(47.001, 8.0), LatLng(47.001, 8.001))

    @Test
    fun walksAtWalkingSpeedAlongTheRoute() {
        val sim = WalkSimulator(route, startMillis = T0)
        val a = sim.fixAt(0)
        val b = sim.fixAt(10_000)
        assertEquals(14.0, Geo.haversine(a.lat, a.lng, b.lat, b.lng), 0.5)
        assertEquals(T0 + 10_000, b.timeMillis)
    }

    @Test
    fun turnsAroundAtTheEnd() {
        val sim = WalkSimulator(route, startMillis = T0)
        val length = Geo.length(route)
        val seconds = (length / 1.4).toLong()
        val end = sim.fixAt(seconds * 1000)
        val back = sim.fixAt((seconds + 20) * 1000)
        assertEquals(1.4 * 20, Geo.haversine(end.lat, end.lng, back.lat, back.lng), 2.0)
        assertTrue(Geo.haversine(back.lat, back.lng, route.last().lat, route.last().lng) > 20)
    }

    @Test
    fun loopIsClosedAndSmall() {
        val loop = WalkSimulator.loop(LatLng(47.0, 8.0))
        assertEquals(loop.first().lat, loop.last().lat, 1e-9)
        assertTrue(Geo.length(loop) in 800.0..2_500.0)
    }

    @Test
    fun loopStartsAtTheCentreAndIsNotACircle() {
        val centre = LatLng(47.0, 8.0)
        val loop = WalkSimulator.loop(centre)
        assertEquals(0.0, Geo.haversine(centre.lat, centre.lng, loop.first().lat, loop.first().lng), 0.5)
        val mid = LatLng(loop.map { it.lat }.average(), loop.map { it.lng }.average())
        val radii = loop.map { Geo.haversine(mid.lat, mid.lng, it.lat, it.lng) }
        val mean = radii.average()
        val spread = kotlin.math.sqrt(radii.map { (it - mean) * (it - mean) }.average()) / mean
        assertTrue("simulated walk is too round (spread $spread)", spread > 0.25)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class RecordViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val clock = TestClock()
    private val recorder = RecorderCore(clock)
    private val trails = InMemoryTrailRepository()
    private val hikes = InMemoryHikeRepository()
    private val prefs = InMemoryPreferencesRepository()
    private var serviceStarts = 0
    private val tick = MutableStateFlow(T0)

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(trailId: String? = null) = RecordViewModel(
        trailId = trailId,
        trails = trails,
        hikes = hikes,
        preferences = prefs,
        recorder = recorder,
        startService = { serviceStarts++ },
        simulateAvailable = true,
        clock = clock,
        zone = ZoneOffset.UTC,
        newId = { "hike-1" },
        ticker = tick,
    )

    @Test
    fun startBeginsRecordingAndStartsTheService() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }
        vm.start()
        advanceUntilIdle()
        assertEquals(RecorderStatus.Recording, vm.state.value.phase)
        assertEquals(1, serviceStarts)
        assertEquals(false, recorder.state.value.simulated)
    }

    @Test
    fun simulatedStartFollowsTheTrailPath() = runTest(dispatcher) {
        val vm = viewModel(PreviewTrails.ridgeLoop.id)
        backgroundScope.launch { vm.state.collect {} }
        vm.start(simulate = true)
        advanceUntilIdle()
        assertTrue(recorder.state.value.simulated)
        assertEquals(PreviewTrails.ridgeLoop.path, recorder.simulationRoute())
        assertEquals(PreviewTrails.ridgeLoop.name, vm.state.value.trail?.name)
    }

    @Test
    fun liveStatsFollowTheRecorder() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }
        vm.start()
        advanceUntilIdle()
        for (s in 0..60) {
            clock.now = T0 + s * 1000L
            recorder.onFix(walkFix(s, s * 1.4, altitude = 100.0 + s * 0.5))
        }
        tick.value = T0 + 60_000
        advanceUntilIdle()
        val stats = vm.state.value.stats
        assertEquals(84.0, stats.distanceMeters, 4.0)
        assertEquals(60_000, stats.elapsedMillis)
        assertTrue(stats.elevationGainMeters > 20)
        assertNotNull(stats.currentPaceSecPerKm)
        assertNotNull(stats.averagePaceSecPerKm)
        assertTrue(vm.state.value.track.size in 15..25)
    }

    @Test
    fun finishSavesTheHikeNamedAfterTheTrail() = runTest(dispatcher) {
        val vm = viewModel(PreviewTrails.lakeWalk.id)
        backgroundScope.launch { vm.state.collect {} }
        vm.start()
        advanceUntilIdle()
        for (s in 0..60) recorder.onFix(walkFix(s, s * 1.4))
        clock.now = T0 + 61_000
        var savedId: String? = null
        vm.finish { savedId = it }
        advanceUntilIdle()
        assertEquals("hike-1", savedId)
        val hike = hikes.hike("hike-1").first()
        assertNotNull(hike)
        assertEquals(PreviewTrails.lakeWalk.name, hike!!.name)
        assertEquals(PreviewTrails.lakeWalk.id, hike.trailId)
        assertEquals(84.0, hike.distanceMeters, 4.0)
        assertTrue(hike.points.size in 15..25)
        assertEquals(RecorderStatus.Idle, recorder.state.value.status)
    }

    @Test
    fun finishingAnEmptyTrackSavesNothingAndExplains() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }
        vm.start()
        advanceUntilIdle()
        var savedId: String? = null
        vm.finish { savedId = it }
        advanceUntilIdle()
        assertNull(savedId)
        assertTrue(hikes.hikes.first().isEmpty())
        assertNotNull(vm.state.value.notice)
        vm.dismissNotice()
        advanceUntilIdle()
        assertNull(vm.state.value.notice)
    }

    @Test
    fun discardDropsTheRecording() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }
        vm.start()
        advanceUntilIdle()
        vm.discard()
        advanceUntilIdle()
        assertEquals(RecorderStatus.Idle, vm.state.value.phase)
        assertTrue(hikes.hikes.first().isEmpty())
    }

    @Test
    fun unitsComeFromPreferences() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }
        prefs.setUnits(Units.IMPERIAL)
        advanceUntilIdle()
        assertEquals(Units.IMPERIAL, vm.state.value.units)
    }

    @Test
    fun defaultNamesFollowTheTimeOfDay() {
        fun at(hour: Int) = 1_700_000_000_000L - (1_700_000_000_000L % 86_400_000L) + hour * 3_600_000L
        assertEquals("Morning hike", defaultHikeName(at(8), ZoneOffset.UTC, null))
        assertEquals("Afternoon hike", defaultHikeName(at(14), ZoneOffset.UTC, null))
        assertEquals("Evening hike", defaultHikeName(at(18), ZoneOffset.UTC, null))
        assertEquals("Night hike", defaultHikeName(at(23), ZoneOffset.UTC, null))
        assertEquals("Ridge", defaultHikeName(at(8), ZoneOffset.UTC, "Ridge"))
    }
}
