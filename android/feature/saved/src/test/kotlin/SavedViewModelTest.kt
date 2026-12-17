import androidx.compose.ui.geometry.Offset
import app.switchback.core.data.testing.InMemoryHikeRepository
import app.switchback.core.data.testing.InMemoryPreferencesRepository
import app.switchback.core.data.testing.InMemorySavedTrailsRepository
import app.switchback.core.data.testing.InMemoryTrailRepository
import app.switchback.core.model.RecordedHike
import app.switchback.core.model.TrackPoint
import app.switchback.core.model.Units
import app.switchback.core.model.UserPreferences
import app.switchback.core.model.preview.PreviewTrails
import app.switchback.feature.saved.SavedViewModel
import app.switchback.feature.saved.groupByMonth
import app.switchback.feature.saved.lifetimeTotals
import app.switchback.feature.saved.normalizeTrack
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

fun millis(year: Int, month: Int, day: Int, hour: Int = 9) =
    ZonedDateTime.of(year, month, day, hour, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()

fun hike(
    id: String,
    startedAt: Long,
    name: String = "Hike $id",
    distance: Double = 5_000.0,
    moving: Long = 3_600_000,
    gain: Double = 200.0,
    pointCount: Int = 20,
) = RecordedHike(
    id = id,
    name = name,
    startedAtMillis = startedAt,
    endedAtMillis = startedAt + moving + 300_000,
    movingMillis = moving,
    distanceMeters = distance,
    elevationGainMeters = gain,
    points = (0 until pointCount).map {
        val t = 2 * Math.PI * it / pointCount
        val a = 1 + id.hashCode().mod(3)
        TrackPoint(
            lat = 47.0 + 0.003 * Math.sin(t * a + 0.5),
            lng = 8.0 + 0.004 * Math.sin(t * (a + 1)),
            elevationMeters = 400.0 + it,
            timeMillis = startedAt + it * 60_000L,
        )
    },
)

@OptIn(ExperimentalCoroutinesApi::class)
class SavedViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private val hikes = InMemoryHikeRepository(
        listOf(
            hike("a", millis(2026, 11, 2)),
            hike("b", millis(2026, 12, 14), distance = 7_000.0),
            hike("c", millis(2026, 12, 3), distance = 3_000.0),
        ),
    )

    private fun viewModel(saved: InMemorySavedTrailsRepository, prefs: InMemoryPreferencesRepository = InMemoryPreferencesRepository()) =
        SavedViewModel(InMemoryTrailRepository(), saved, hikes, prefs, ZoneOffset.UTC, Locale.US)

    @Test
    fun savedTrailsFollowTheSavedSet() = runTest(dispatcher) {
        val saved = InMemorySavedTrailsRepository(setOf(PreviewTrails.lakeWalk.id))
        val vm = viewModel(saved)
        backgroundScope.launch { vm.state.collect {} }
        assertEquals(listOf(PreviewTrails.lakeWalk.id), vm.state.value.savedTrails.map { it.id })

        vm.setSaved(PreviewTrails.ridgeLoop.id, true)
        assertEquals(2, vm.state.value.savedTrails.size)

        vm.setSaved(PreviewTrails.lakeWalk.id, false)
        assertEquals(listOf(PreviewTrails.ridgeLoop.id), vm.state.value.savedTrails.map { it.id })
    }

    @Test
    fun unsaveCanBeUndone() = runTest(dispatcher) {
        val saved = InMemorySavedTrailsRepository(setOf(PreviewTrails.lakeWalk.id))
        val vm = viewModel(saved)
        backgroundScope.launch { vm.state.collect {} }
        vm.setSaved(PreviewTrails.lakeWalk.id, false)
        assertTrue(vm.state.value.savedTrails.isEmpty())
        vm.setSaved(PreviewTrails.lakeWalk.id, true)
        assertEquals(1, vm.state.value.savedTrails.size)
    }

    @Test
    fun historyIsGroupedByMonthNewestFirst() = runTest(dispatcher) {
        val vm = viewModel(InMemorySavedTrailsRepository())
        backgroundScope.launch { vm.state.collect {} }
        val groups = vm.state.value.groups
        assertEquals(listOf("December 2026", "November 2026"), groups.map { it.title })
        assertEquals(listOf("b", "c"), groups[0].hikes.map { it.hike.id })
        assertEquals("Mon, Dec 14", groups[0].hikes[0].dateText)
    }

    @Test
    fun totalsAddUpAllHikes() = runTest(dispatcher) {
        val vm = viewModel(InMemorySavedTrailsRepository())
        backgroundScope.launch { vm.state.collect {} }
        val totals = vm.state.value.totals
        assertEquals(3, totals.hikeCount)
        assertEquals(15_000.0, totals.distanceMeters, 1e-6)
        assertEquals(3 * 3_600_000L, totals.movingMillis)
        assertEquals(600.0, totals.elevationGainMeters, 1e-6)
    }

    @Test
    fun unitsComeFromPreferences() = runTest(dispatcher) {
        val prefs = InMemoryPreferencesRepository(UserPreferences(units = Units.IMPERIAL))
        val vm = viewModel(InMemorySavedTrailsRepository(), prefs)
        backgroundScope.launch { vm.state.collect {} }
        assertEquals(Units.IMPERIAL, vm.state.value.units)
        assertFalse(vm.state.value.loading)
    }

    @Test
    fun emptyHistoryHasNoGroups() {
        assertTrue(groupByMonth(emptyList(), ZoneOffset.UTC).isEmpty())
        assertEquals(0, lifetimeTotals(emptyList()).hikeCount)
    }

    @Test
    fun monthsFollowTheZone() {
        // 23:30 UTC on 30 Nov is already December in Tokyo.
        val late = hike("z", millis(2026, 11, 30, 23) + 1_800_000)
        assertEquals("November 2026", groupByMonth(listOf(late), ZoneOffset.UTC, Locale.US)[0].title)
        assertEquals("December 2026", groupByMonth(listOf(late), ZoneOffset.ofHours(9), Locale.US)[0].title)
    }

    @Test
    fun thumbnailFitsTheUnitSquareAndKeepsAspect() {
        val wide = (0..10).map { TrackPoint(47.0, 8.0 + it * 0.001, null, it * 1000L) }
        val shape = normalizeTrack(wide)
        assertTrue(shape.all { it.x in 0f..1f && it.y in 0f..1f })
        // A flat, wide track is centred vertically instead of stretched.
        assertEquals(0.5f, shape.first().y, 1e-3f)
        assertEquals(Offset(0f, 0.5f).x, shape.first().x, 1e-3f)
        assertEquals(1f, shape.last().x, 1e-3f)
        assertTrue(normalizeTrack(wide.take(1)).isEmpty())
    }

    @Test
    fun thumbnailThinsLongTracks() {
        val long = hike("long", 0, pointCount = 5_000).points
        val shape = normalizeTrack(long, maxPoints = 100)
        assertTrue(shape.size in 100..102)
    }
}
