package app.switchback.feature.discover

import app.switchback.core.model.Difficulty
import app.switchback.core.model.LatLng
import app.switchback.core.model.RouteType
import app.switchback.core.model.Units
import app.switchback.core.model.preview.PreviewTrails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DiscoverViewModelTest {
    private val nearSummit = LatLng(37.77, -122.41)

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        location: LocationSource = LocationSource { emptyFlow() },
        trails: app.switchback.core.data.TrailRepository = Fixtures.repo(),
        saved: app.switchback.core.data.testing.InMemorySavedTrailsRepository = Fixtures.saved(),
        prefs: app.switchback.core.data.testing.InMemoryPreferencesRepository = Fixtures.prefs(),
    ): DiscoverViewModel {
        val vm = DiscoverViewModel(trails, saved, prefs, location)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        advanceUntilIdle()
        return vm
    }

    @Test fun homeShowsCuratedSectionsWhenLocationIsOff() = runTest {
        val vm = viewModel()
        val s = vm.state.value
        assertFalse(s.loading)
        assertFalse(s.isFiltering)
        assertEquals(LocationStatus.PERMISSION_NEEDED, s.locationStatus)
        assertTrue(s.nearby.isEmpty())
        val titles = s.sections.map { it.title }
        assertTrue("Short & sweet" in titles)
        assertTrue("Big climbs" in titles)
        assertTrue("Lakes & waterfalls" in titles)
        assertTrue(titles.any { it.startsWith("Around ") })
        // Short and sweet only holds trails under 5 km, shortest first.
        val short = s.sections.first { it.key == "short" }.trails.map { it.trail.id }
        assertEquals(listOf("fx-ferns", PreviewTrails.lakeWalk.id, "fx-cedar-falls"), short)
        assertTrue(s.sections.flatMap { it.trails }.all { it.distanceMeters == null })
    }

    @Test fun exposesTagsAndSliderBoundsFromTheData() = runTest {
        val s = viewModel().state.value
        assertEquals(listOf("coast", "dog-friendly", "forest", "kid-friendly", "lake", "summit", "views", "waterfall", "wildflowers"), s.availableTags)
        assertEquals(15_000.0, s.bounds.maxLengthMeters, 0.0)
        assertEquals(1_300.0, s.bounds.maxGainMeters, 0.0)
    }

    @Test fun filtersByDifficultyAndCountsActiveFilters() = runTest {
        val vm = viewModel()
        vm.onFilterChange(FilterState(difficulties = setOf(Difficulty.EASY)))
        advanceUntilIdle()
        val s = vm.state.value
        assertEquals(1, s.activeFilterCount)
        assertTrue(s.isFiltering)
        assertEquals(setOf(PreviewTrails.lakeWalk.id, "fx-cedar-falls", "fx-ferns"), s.results.map { it.trail.id }.toSet())

        vm.onFilterChange(s.filter.copy(routeTypes = setOf(RouteType.LOOP), tags = setOf("waterfall"), sort = SortOption.SHORTEST))
        advanceUntilIdle()
        assertEquals(listOf("fx-cedar-falls"), vm.state.value.results.map { it.trail.id })
        assertEquals(4, vm.state.value.activeFilterCount)
    }

    @Test fun slidersAtTheirEndsMeanNoLimit() = runTest {
        val vm = viewModel()
        val bounds = vm.state.value.bounds
        vm.onFilterChange(FilterState(minLengthMeters = 0.0, maxLengthMeters = bounds.maxLengthMeters, maxGainMeters = bounds.maxGainMeters))
        advanceUntilIdle()
        assertEquals(0, vm.state.value.activeFilterCount)
        assertNull(vm.state.value.filter.maxGainMeters)

        vm.onFilterChange(FilterState(maxLengthMeters = 5_000.0, maxGainMeters = 100.0))
        advanceUntilIdle()
        // Length and gain each count once.
        assertEquals(2, vm.state.value.activeFilterCount)
        assertEquals(setOf("fx-ferns", PreviewTrails.lakeWalk.id), vm.state.value.results.map { it.trail.id }.toSet())
    }

    @Test fun clearAllResetsQueryAndFilters() = runTest {
        val vm = viewModel()
        vm.onQueryChange("granite")
        vm.onFilterChange(FilterState(difficulties = setOf(Difficulty.HARD)))
        advanceUntilIdle()
        assertEquals(1, vm.state.value.results.size)
        vm.onClearAll()
        advanceUntilIdle()
        assertEquals("", vm.state.value.query)
        assertEquals(0, vm.state.value.activeFilterCount)
        assertFalse(vm.state.value.isFiltering)
        assertEquals(Fixtures.all.size, vm.state.value.results.size)
    }

    @Test fun searchWaitsForATypingPause() = runTest {
        val repo = CountingTrailRepository(Fixtures.repo())
        val vm = viewModel(trails = repo)
        val before = repo.searches

        vm.onQueryChange("g")
        advanceTimeBy(100)
        vm.onQueryChange("gr")
        advanceTimeBy(100)
        vm.onQueryChange("gran")
        runCurrent()
        // Still waiting: the box shows what was typed, results are the old ones.
        assertEquals("gran", vm.state.value.query)
        assertTrue(vm.state.value.searching)
        assertEquals(before, repo.searches)

        advanceTimeBy(DiscoverViewModel.SEARCH_DEBOUNCE_MILLIS + 1)
        runCurrent()
        assertEquals(before + 1, repo.searches)
        assertEquals("gran", repo.queries.last())
        assertFalse(vm.state.value.searching)
        assertEquals(listOf(PreviewTrails.summitPush.id), vm.state.value.results.map { it.trail.id })
    }

    @Test fun clearingTheQueryDoesNotWait() = runTest {
        val vm = viewModel()
        vm.onQueryChange("lake")
        advanceUntilIdle()
        assertEquals(1, vm.state.value.results.size)
        vm.onQueryChange("")
        runCurrent()
        assertEquals(Fixtures.all.size, vm.state.value.results.size)
        assertFalse(vm.state.value.searching)
    }

    @Test fun togglingSavedUpdatesTheStateAndTheRepository() = runTest {
        val saved = Fixtures.saved()
        val vm = viewModel(saved = saved)
        vm.onToggleSaved(PreviewTrails.ridgeLoop.id)
        advanceUntilIdle()
        assertEquals(setOf(PreviewTrails.ridgeLoop.id), saved.savedTrailIds.value)
        assertEquals(setOf(PreviewTrails.ridgeLoop.id), vm.state.value.savedIds)
        vm.onToggleSaved(PreviewTrails.ridgeLoop.id)
        advanceUntilIdle()
        assertTrue(vm.state.value.savedIds.isEmpty())
    }

    @Test fun unitsFollowPreferences() = runTest {
        val prefs = Fixtures.prefs()
        val vm = viewModel(prefs = prefs)
        assertEquals(Units.METRIC, vm.state.value.units)
        prefs.setUnits(Units.IMPERIAL)
        advanceUntilIdle()
        assertEquals(Units.IMPERIAL, vm.state.value.units)
    }

    @Test fun grantedLocationShowsNearbySortedByDistance() = runTest {
        val vm = viewModel(location = { flowOf(nearSummit) })
        vm.onLocationPermission(true)
        advanceUntilIdle()
        val s = vm.state.value
        assertEquals(LocationStatus.AVAILABLE, s.locationStatus)
        assertTrue(s.nearby.isNotEmpty())
        // Granite Notch is about a kilometre away; Basalt Crown is the furthest.
        assertEquals(PreviewTrails.summitPush.id, s.nearby.first().trail.id)
        val distances = s.nearby.map { assertNotNull(it.distanceMeters); it.distanceMeters!! }
        assertEquals(distances.sorted(), distances)
        assertTrue(s.nearby.all { it.distanceMeters!! <= DiscoverViewModel.NEARBY_RADIUS_METERS })
        // Curated sections stay, and carry distances now.
        assertTrue(s.sections.isNotEmpty())
        assertTrue(s.sections.flatMap { it.trails }.all { it.distanceMeters != null })
    }

    @Test fun locationFarFromEveryTrailLeavesNearbyEmpty() = runTest {
        val vm = viewModel(location = { flowOf(LatLng(48.85, 2.35)) })
        vm.onLocationPermission(true)
        advanceUntilIdle()
        assertEquals(LocationStatus.AVAILABLE, vm.state.value.locationStatus)
        assertTrue(vm.state.value.nearby.isEmpty())
        assertTrue(vm.state.value.sections.isNotEmpty())
    }

    @Test fun lastKnownThenFreshFixBothUpdateNearby() = runTest {
        val far = LatLng(37.70, -122.30)
        val vm = viewModel(location = { flowOf(far, nearSummit) })
        vm.onLocationPermission(true)
        advanceUntilIdle()
        assertEquals(PreviewTrails.summitPush.id, vm.state.value.nearby.first().trail.id)
    }

    @Test fun noFixMeansUnavailableAndRetryIsPossible() = runTest {
        var attempts = 0
        val vm = viewModel(location = { attempts++; if (attempts == 1) emptyFlow() else flowOf(nearSummit) })
        vm.onLocationPermission(true)
        advanceUntilIdle()
        assertEquals(LocationStatus.UNAVAILABLE, vm.state.value.locationStatus)
        vm.onLocationPermission(true)
        advanceUntilIdle()
        assertEquals(LocationStatus.AVAILABLE, vm.state.value.locationStatus)
    }

    @Test fun revokingPermissionReturnsToCuratedHome() = runTest {
        val vm = viewModel(location = { flowOf(nearSummit) })
        vm.onLocationPermission(true)
        advanceUntilIdle()
        vm.onFilterChange(FilterState(sort = SortOption.NEAREST))
        advanceUntilIdle()
        assertTrue(vm.state.value.results.all { it.distanceMeters != null })

        vm.onLocationPermission(false)
        advanceUntilIdle()
        val s = vm.state.value
        assertEquals(LocationStatus.PERMISSION_NEEDED, s.locationStatus)
        assertTrue(s.nearby.isEmpty())
        assertEquals(SortOption.RELEVANCE, s.filter.sort)
        assertTrue(s.sections.flatMap { it.trails }.all { it.distanceMeters == null })
    }

    @Test fun nearestSortUsesDistanceWhenLocationIsKnown() = runTest {
        val vm = viewModel(location = { flowOf(nearSummit) })
        vm.onLocationPermission(true)
        vm.onFilterChange(FilterState(sort = SortOption.NEAREST))
        advanceUntilIdle()
        val d = vm.state.value.results.map { it.distanceMeters!! }
        assertEquals(d.sorted(), d)
    }

    @Test fun curatedSectionsHideWhenEmpty() {
        val sections = CuratedSections.build(listOf(PreviewTrails.ridgeLoop), near = null)
        assertEquals(listOf("region:Preview Hills"), sections.map { it.key })
    }
}
