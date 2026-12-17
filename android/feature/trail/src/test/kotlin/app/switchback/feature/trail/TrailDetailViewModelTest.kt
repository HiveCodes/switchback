package app.switchback.feature.trail

import app.switchback.core.data.testing.InMemoryPreferencesRepository
import app.switchback.core.data.testing.InMemorySavedTrailsRepository
import app.switchback.core.data.testing.InMemoryTrailRepository
import app.switchback.core.model.Units
import app.switchback.core.model.preview.PreviewTrails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TrailDetailViewModelTest {
    private val saved = InMemorySavedTrailsRepository()
    private val prefs = InMemoryPreferencesRepository()

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(id: String): TrailDetailViewModel {
        val vm = TrailDetailViewModel(id, InMemoryTrailRepository(), saved, prefs)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    @Test fun startsLoadingThenShowsTheTrail() = runTest {
        val vm = viewModel(PreviewTrails.ridgeLoop.id)
        assertEquals(TrailDetailUiState.Loading, vm.state.value)
        advanceUntilIdle()
        val s = vm.state.value as TrailDetailUiState.Content
        assertEquals(PreviewTrails.ridgeLoop, s.trail)
        assertEquals("Preview data", s.attribution)
        assertFalse(s.saved)
    }

    @Test fun unknownIdIsNotFound() = runTest {
        val vm = viewModel("nope")
        advanceUntilIdle()
        assertEquals(TrailDetailUiState.NotFound, vm.state.value)
    }

    @Test fun togglingSavedRoundTrips() = runTest {
        val vm = viewModel(PreviewTrails.lakeWalk.id)
        advanceUntilIdle()
        vm.onToggleSaved()
        advanceUntilIdle()
        assertTrue((vm.state.value as TrailDetailUiState.Content).saved)
        assertEquals(setOf(PreviewTrails.lakeWalk.id), saved.savedTrailIds.value)
        vm.onToggleSaved()
        advanceUntilIdle()
        assertFalse((vm.state.value as TrailDetailUiState.Content).saved)
    }

    @Test fun unitsFollowPreferences() = runTest {
        val vm = viewModel(PreviewTrails.lakeWalk.id)
        advanceUntilIdle()
        prefs.setUnits(Units.IMPERIAL)
        advanceUntilIdle()
        assertEquals(Units.IMPERIAL, (vm.state.value as TrailDetailUiState.Content).units)
    }

    @Test fun formatsCoordinates() {
        assertEquals("37.8000° N, 122.5000° W", coordinates(PreviewTrails.ridgeLoop.trailhead))
    }
}
