package app.switchback.feature.map

import app.switchback.core.data.testing.InMemoryPreferencesRepository
import app.switchback.core.data.testing.InMemoryTrailRepository
import app.switchback.core.model.Difficulty
import app.switchback.core.model.LatLng
import app.switchback.core.model.Units
import app.switchback.core.model.preview.PreviewTrails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MapViewModelTest {
    private val preferences = InMemoryPreferencesRepository()
    private lateinit var viewModel: MapViewModel

    private val repository = InMemoryTrailRepository(MapFixtures.all)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = MapViewModel(repository, preferences)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val state get() = viewModel.state.value

    private val ids get() = state.trails.map { it.id }

    @Test
    fun `without a location it shows the first region's trails by name with nothing selected`() {
        assertFalse(state.isLoading)
        assertEquals(listOf(MapFixtures.HILLS, MapFixtures.PEAKS), state.regions)
        assertEquals(MapFixtures.HILLS, state.region)
        assertEquals(MapFixtures.hills.sortedBy { it.name }.map { it.id }, ids)
        assertTrue(state.distances.isEmpty())
        assertNull(state.selectedTrailId)
        assertFalse(state.hasActiveFilter)
    }

    @Test
    fun `starts in the region nearest a location the route already knows`() {
        viewModel = MapViewModel(repository, preferences, knownLocation = MapFixtures.inAlps)
        assertEquals(MapFixtures.PEAKS, state.region)
        assertEquals(listOf(MapFixtures.peaksTarn.id, MapFixtures.peaksRidge.id), ids)
        // The known location is only a hint: it is not drawn and does not switch updates on.
        assertNull(state.myLocation)
        assertFalse(state.locationEnabled)
    }

    @Test
    fun `a location arriving later moves to the nearest region until the user picks one`() {
        viewModel.onLocation(MapFixtures.inAlps)
        assertEquals(MapFixtures.PEAKS, state.region)

        viewModel.onSelectRegion(MapFixtures.HILLS)
        viewModel.onLocation(MapFixtures.inAlps.copy(lat = MapFixtures.inAlps.lat + 0.001))
        assertEquals(MapFixtures.HILLS, state.region)
        assertEquals(MapFixtures.hills.map { it.id }.toSet(), ids.toSet())
    }

    @Test
    fun `switching region shows only its trails and clears the selection`() {
        viewModel.onSelectTrail(PreviewTrails.ridgeLoop.id)
        viewModel.onSelectRegion(MapFixtures.PEAKS)
        assertEquals(MapFixtures.PEAKS, state.region)
        assertEquals(MapFixtures.peaks.sortedBy { it.name }.map { it.id }, ids)
        assertNull(state.selectedTrailId)

        viewModel.onSelectRegion(MapFixtures.HILLS)
        assertEquals(MapFixtures.hills.sortedBy { it.name }.map { it.id }, ids)
    }

    @Test
    fun `with a location the carousel is sorted nearest first and carries distances`() {
        viewModel.onLocation(MapFixtures.atLake)
        assertEquals(MapFixtures.HILLS, state.region)
        assertEquals(PreviewTrails.lakeWalk.id, ids.first())
        assertEquals(ids.toSet(), state.distances.keys)
        val distances = ids.map { state.distances.getValue(it) }
        assertEquals(distances.sorted(), distances)
        assertTrue(distances.first() < 500.0)

        viewModel.onLocation(MapFixtures.atSummit)
        assertEquals(PreviewTrails.summitPush.id, ids.first())
    }

    @Test
    fun `a region far from the user is listed by name without distances`() {
        viewModel.onLocation(MapFixtures.atLake)
        viewModel.onSelectRegion(MapFixtures.PEAKS)
        assertEquals(MapFixtures.peaks.sortedBy { it.name }.map { it.id }, ids)
        assertTrue(state.distances.isEmpty())
    }

    @Test
    fun `a search that only matches another region offers that region`() {
        viewModel.onQueryChange("edelweiss")
        assertTrue(state.trails.isEmpty())
        assertEquals(MapFixtures.PEAKS, state.matchesElsewhere)

        viewModel.onSelectRegion(MapFixtures.PEAKS)
        assertEquals(listOf(MapFixtures.peaksRidge.id), ids)
        assertNull(state.matchesElsewhere)
        assertEquals("edelweiss", state.query)
    }

    @Test
    fun `follows the units preference`() {
        assertEquals(Units.METRIC, state.units)
        preferences.preferences.value = preferences.preferences.value.copy(units = Units.IMPERIAL)
        assertEquals(Units.IMPERIAL, state.units)
    }

    @Test
    fun `difficulty chips filter the trails and toggle off again`() {
        viewModel.onToggleDifficulty(Difficulty.EASY)
        assertTrue(state.trails.isNotEmpty())
        assertTrue(state.trails.all { it.difficulty == Difficulty.EASY })
        assertTrue(state.hasActiveFilter)

        viewModel.onToggleDifficulty(Difficulty.EASY)
        assertEquals(MapFixtures.hills.size, state.trails.size)
    }

    @Test
    fun `search narrows by name and clearing restores everything`() {
        viewModel.onQueryChange("mirror lake")
        assertEquals(listOf(PreviewTrails.lakeWalk.id), state.trails.map { it.id })
        viewModel.onClearFilters()
        assertEquals("", state.query)
        assertEquals(MapFixtures.hills.size, state.trails.size)
    }

    @Test
    fun `a query that matches nothing leaves an empty list`() {
        viewModel.onQueryChange("zzzz")
        assertTrue(state.trails.isEmpty())
        assertNull(state.matchesElsewhere)
        assertFalse(state.isLoading)
    }

    @Test
    fun `selection survives a filter that keeps the trail and is dropped by one that removes it`() {
        viewModel.onSelectTrail(PreviewTrails.lakeWalk.id)
        viewModel.onToggleDifficulty(Difficulty.EASY)
        assertEquals(PreviewTrails.lakeWalk.id, state.selectedTrailId)

        viewModel.onToggleDifficulty(Difficulty.EASY)
        viewModel.onToggleDifficulty(Difficulty.HARD)
        assertNull(state.selectedTrailId)
    }

    @Test
    fun `selecting null clears the selection`() {
        viewModel.onSelectTrail(PreviewTrails.ridgeLoop.id)
        viewModel.onSelectTrail(null)
        assertNull(state.selectedTrailId)
    }

    @Test
    fun `locating enables updates, bumps the request counter and keeps the latest fix`() {
        viewModel.onLocateRequested()
        assertTrue(state.locationEnabled)
        assertEquals(1, state.locateRequests)
        viewModel.onLocation(LatLng(37.8, -122.4))
        viewModel.onLocation(LatLng(37.9, -122.5))
        assertEquals(LatLng(37.9, -122.5), state.myLocation)
        viewModel.onLocateRequested()
        assertEquals(2, state.locateRequests)
    }

    @Test
    fun `denied permission and switched off location produce a message until shown`() {
        viewModel.onLocationPermissionDenied()
        assertEquals(MapMessage.LocationPermissionDenied, state.message)
        viewModel.onMessageShown()
        assertNull(state.message)

        viewModel.onLocateRequested()
        viewModel.onLocationOff()
        assertEquals(MapMessage.LocationOff, state.message)
        assertFalse(state.locationEnabled)
    }
}
