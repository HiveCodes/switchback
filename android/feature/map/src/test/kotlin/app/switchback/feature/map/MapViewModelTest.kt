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

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = MapViewModel(InMemoryTrailRepository(), preferences)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val state get() = viewModel.state.value

    @Test
    fun `loads every trail with nothing selected`() {
        assertFalse(state.isLoading)
        assertEquals(PreviewTrails.all.map { it.id }.toSet(), state.trails.map { it.id }.toSet())
        assertNull(state.selectedTrailId)
        assertFalse(state.hasActiveFilter)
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
        assertEquals(PreviewTrails.all.size, state.trails.size)
    }

    @Test
    fun `search narrows by name and clearing restores everything`() {
        viewModel.onQueryChange("mirror lake")
        assertEquals(listOf(PreviewTrails.lakeWalk.id), state.trails.map { it.id })
        viewModel.onClearFilters()
        assertEquals("", state.query)
        assertEquals(PreviewTrails.all.size, state.trails.size)
    }

    @Test
    fun `a query that matches nothing leaves an empty list`() {
        viewModel.onQueryChange("zzzz")
        assertTrue(state.trails.isEmpty())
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
