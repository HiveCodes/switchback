package app.switchback.feature.map

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.centerY
import androidx.compose.ui.test.swipe
import app.switchback.core.data.testing.InMemoryPreferencesRepository
import app.switchback.core.data.testing.InMemoryTrailRepository
import app.switchback.core.model.preview.PreviewTrails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Drives the real [MapViewModel] through the Map screen: swiping and tapping the carousel. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class MapSelectionTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var viewModel: MapViewModel
    private val opened = mutableListOf<String>()

    // The first region's cards are listed by name: Granite Notch Summit, Kestrel Ridge Loop, Mirror Lake Shore.
    private val first = PreviewTrails.summitPush.id
    private val second = PreviewTrails.ridgeLoop.id

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = MapViewModel(InMemoryTrailRepository(MapFixtures.all), InMemoryPreferencesRepository())
        compose.setContent {
            Themed(dark = false) {
                val state by viewModel.state.collectAsState()
                MapScreen(
                    state,
                    MapCallbacks(
                        onSelectTrail = viewModel::onSelectTrail,
                        onSelectRegion = viewModel::onSelectRegion,
                        onOpenTrail = { opened += it },
                    ),
                )
            }
        }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `nothing is selected until the carousel is swiped`() {
        compose.onNodeWithTag(cardTag(first)).assertIsNotSelected()
        assertEquals(null, viewModel.state.value.selectedTrailId)
    }

    @Test
    fun `swiping the carousel selects the next trail and highlights its card`() {
        compose.onNodeWithTag(CarouselTag).performTouchInput {
            // A deliberate drag of about half a page, so the pager settles on the next card.
            swipe(start = Offset(width * 0.75f, centerY), end = Offset(width * 0.3f, centerY), durationMillis = 400)
        }
        compose.waitForIdle()

        assertEquals(second, viewModel.state.value.selectedTrailId)
        compose.onNodeWithTag(cardTag(second)).assertIsSelected()
        compose.onNodeWithTag(cardTag(first)).assertIsNotSelected()
    }

    @Test
    fun `selecting a trail from the map scrolls its card into view`() {
        viewModel.onSelectTrail(PreviewTrails.lakeWalk.id)
        compose.waitForIdle()
        compose.onNodeWithTag(cardTag(PreviewTrails.lakeWalk.id)).assertIsSelected()
    }

    @Test
    fun `picking a region from the menu swaps the cards for that region's trails`() {
        compose.onNodeWithTag(RegionChipTag).performClick()
        compose.onNodeWithTag(regionItemTag(MapFixtures.PEAKS)).performClick()
        compose.waitForIdle()

        assertEquals(MapFixtures.PEAKS, viewModel.state.value.region)
        compose.onNodeWithTag(cardTag(MapFixtures.peaksRidge.id)).assertExists()
        compose.onNodeWithTag(cardTag(first)).assertDoesNotExist()
    }

    @Test
    fun `tapping a card opens the trail`() {
        compose.onNodeWithTag(cardTag(first)).performClick()
        assertEquals(listOf(first), opened)
    }
}
