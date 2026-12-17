package app.switchback.feature.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.Difficulty
import app.switchback.core.model.LatLng
import app.switchback.core.model.Units
import app.switchback.core.model.preview.PreviewTrails
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class MapScreenScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val loaded = MapUiState(
        isLoading = false,
        regions = listOf(MapFixtures.HILLS, MapFixtures.PEAKS),
        region = MapFixtures.HILLS,
        trails = MapFixtures.hills.sortedBy { it.name },
    )

    private fun snapshot(name: String, dark: Boolean, state: MapUiState) {
        compose.setContent { Themed(dark) { MapScreen(state, MapCallbacks()) } }
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Test fun overview_light() = snapshot("map_overview_light", dark = false, loaded)
    @Test fun overview_dark() = snapshot("map_overview_dark", dark = true, loaded)

    @Test fun selected_light() = snapshot("map_selected_light", false, loaded.copy(selectedTrailId = PreviewTrails.ridgeLoop.id))
    @Test fun selected_dark() = snapshot("map_selected_dark", true, loaded.copy(selectedTrailId = PreviewTrails.ridgeLoop.id))

    @Test fun located_filtered_imperial() = snapshot(
        "map_located_filtered",
        dark = false,
        loaded.copy(
            trails = loaded.trails.filter { it.difficulty == Difficulty.EASY },
            distances = mapOf(PreviewTrails.lakeWalk.id to 120.0),
            difficulties = setOf(Difficulty.EASY),
            units = Units.IMPERIAL,
            locationEnabled = true,
            myLocation = LatLng(37.835, -122.455),
            selectedTrailId = PreviewTrails.lakeWalk.id,
        ),
    )

    @Test fun no_matches_dark() = snapshot(
        "map_no_matches_dark",
        dark = true,
        loaded.copy(trails = emptyList(), query = "zzz"),
    )

    @Test fun matches_elsewhere_light() = snapshot(
        "map_matches_elsewhere_light",
        dark = false,
        loaded.copy(trails = emptyList(), query = "edelweiss", matchesElsewhere = MapFixtures.PEAKS),
    )

    @Test fun region_menu_light() = regionMenu("map_region_menu_light", dark = false)
    @Test fun region_menu_dark() = regionMenu("map_region_menu_dark", dark = true)

    /** The open region menu is a popup, so this captures the whole screen rather than the root node. */
    @OptIn(ExperimentalRoborazziApi::class)
    private fun regionMenu(name: String, dark: Boolean) {
        compose.setContent { Themed(dark) { MapScreen(loaded, MapCallbacks()) } }
        compose.onNodeWithTag(RegionChipTag).performClick()
        compose.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/$name.png")
    }
}

/** Screenshot and UI tests draw the canvas map; MapLibre's native library does not run under Robolectric. */
@Composable
internal fun Themed(dark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalInspectionMode provides true) {
        SwitchbackTheme(darkTheme = dark, content = content)
    }
}
