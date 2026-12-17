import app.switchback.core.data.testing.InMemoryHikeRepository
import app.switchback.core.data.testing.InMemoryPreferencesRepository
import app.switchback.core.data.testing.InMemoryTrailRepository
import app.switchback.core.model.RecordedHike
import app.switchback.core.model.TrackPoint
import app.switchback.core.model.Units
import app.switchback.core.model.preview.PreviewTrails
import app.switchback.feature.record.HikeSummaryViewModel
import app.switchback.feature.record.SummaryUiState
import app.switchback.feature.record.elevationSamples
import app.switchback.feature.record.shareText
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

fun sampleHike(
    id: String = "h1",
    name: String = "Morning hike",
    trailId: String? = null,
    startedAt: Long = T0,
    points: Int = 30,
) = RecordedHike(
    id = id,
    name = name,
    trailId = trailId,
    startedAtMillis = startedAt,
    endedAtMillis = startedAt + 3_600_000,
    movingMillis = 3_000_000,
    distanceMeters = 5_200.0,
    elevationGainMeters = 240.0,
    points = (0 until points).map {
        TrackPoint(47.0 + it * 0.0002, 8.0 + it * 0.0001, 400.0 + it * 3.0, startedAt + it * 1000L, 5f)
    },
)

@OptIn(ExperimentalCoroutinesApi::class)
class HikeSummaryViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val hikes = InMemoryHikeRepository(listOf(sampleHike(trailId = PreviewTrails.ridgeLoop.id)))
    private val prefs = InMemoryPreferencesRepository()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(id: String = "h1") =
        HikeSummaryViewModel(id, hikes, InMemoryTrailRepository(), prefs, ZoneOffset.UTC)

    @Test
    fun loadsTheHikeItsTrailAndDerivedStats() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }
        val state = vm.state.value as SummaryUiState.Content
        assertEquals("Morning hike", state.hike.name)
        assertEquals(PreviewTrails.ridgeLoop.name, state.trail?.name)
        assertEquals(3_600_000, state.totalMillis)
        assertEquals(30, state.track.size)
        assertTrue(state.elevation.size >= 2)
        assertEquals(576.9, state.averagePaceSecPerKm!!, 0.5)
    }

    @Test
    fun unknownHikeIsNotFound() = runTest(dispatcher) {
        val vm = viewModel("missing")
        backgroundScope.launch { vm.state.collect {} }
        assertEquals(SummaryUiState.NotFound, vm.state.value)
    }

    @Test
    fun renameUpdatesTheStoredHike() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }
        vm.rename("  Sunrise ridge  ")
        assertEquals("Sunrise ridge", hikes.hike("h1").first()!!.name)
        assertEquals("Sunrise ridge", (vm.state.value as SummaryUiState.Content).hike.name)
    }

    @Test
    fun blankRenameIsIgnored() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }
        vm.rename("   ")
        assertEquals("Morning hike", hikes.hike("h1").first()!!.name)
    }

    @Test
    fun deleteRemovesTheHikeAndLeaves() = runTest(dispatcher) {
        val vm = viewModel()
        backgroundScope.launch { vm.state.collect {} }
        var left = false
        vm.delete { left = true }
        assertTrue(left)
        assertNull(hikes.hike("h1").first())
    }

    @Test
    fun elevationSamplesAreCumulativeAndThinned() {
        val long = sampleHike(points = 1_000).points
        val samples = elevationSamples(long, maxSamples = 100)
        assertEquals(100, samples.size)
        assertEquals(0.0, samples.first().distanceMeters, 1e-9)
        assertTrue(samples.zipWithNext().all { (a, b) -> b.distanceMeters >= a.distanceMeters })
        assertTrue(elevationSamples(emptyList()).isEmpty())
        assertTrue(elevationSamples(long.map { it.copy(elevationMeters = null) }).isEmpty())
    }

    @Test
    fun shareTextSummarisesTheHike() {
        val text = shareText(sampleHike(), "Kestrel Ridge Loop", Units.METRIC)
        assertTrue(text, text.contains("Morning hike"))
        assertTrue(text, text.contains("Kestrel Ridge Loop"))
        assertTrue(text, text.contains("5.2 km"))
        assertTrue(text, text.contains("50:00"))
        assertTrue(shareText(sampleHike(), null, Units.IMPERIAL).contains("3.2 mi"))
    }
}
