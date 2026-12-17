package app.switchback.feature.discover

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.Difficulty
import app.switchback.core.model.TrailResult
import app.switchback.core.model.preview.PreviewTrails
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class DiscoverScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val tags = Fixtures.all.flatMap { it.tags }.distinct().sorted()

    private val home = DiscoverUiState(
        loading = false,
        totalTrails = Fixtures.all.size,
        availableTags = tags,
        savedIds = setOf(PreviewTrails.ridgeLoop.id),
        sections = CuratedSections.build(Fixtures.all, null),
    )

    private val homeNearby = home.copy(
        locationStatus = LocationStatus.AVAILABLE,
        nearby = Fixtures.all.mapIndexed { i, t -> TrailResult(t, 1_200.0 + i * 3_400.0) },
    )

    private val searching = home.copy(
        query = "lake",
        results = listOf(TrailResult(PreviewTrails.lakeWalk, null), TrailResult(Fixtures.cedarFalls, null)),
        savedIds = setOf(Fixtures.cedarFalls.id),
    )

    private val empty = home.copy(
        query = "volcano",
        filter = FilterState(difficulties = setOf(Difficulty.HARD)),
        results = emptyList(),
    )

    private fun shoot(name: String, dark: Boolean, content: @Composable () -> Unit) {
        compose.setContent {
            SwitchbackTheme(darkTheme = dark) {
                Box(Modifier.background(MaterialTheme.colorScheme.background)) { content() }
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Test fun homeLight() = shoot("explore-home-light", false) { DiscoverScreen(home, DiscoverActions()) }

    @Test fun homeDark() = shoot("explore-home-dark", true) { DiscoverScreen(home, DiscoverActions()) }

    @Test fun homeNearbyLight() = shoot("explore-home-nearby-light", false) { DiscoverScreen(homeNearby, DiscoverActions()) }

    @Test fun searchingLight() = shoot("explore-searching-light", false) { DiscoverScreen(searching, DiscoverActions()) }

    @Test fun searchingDark() = shoot("explore-searching-dark", true) { DiscoverScreen(searching, DiscoverActions()) }

    @Test fun emptyLight() = shoot("explore-empty-light", false) { DiscoverScreen(empty, DiscoverActions()) }

    @Test fun emptyDark() = shoot("explore-empty-dark", true) { DiscoverScreen(empty, DiscoverActions()) }

    private fun sheet(dark: Boolean, name: String) = shoot(name, dark) {
        androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        FilterSheetContent(
            filter = FilterState(
                difficulties = setOf(Difficulty.EASY, Difficulty.MODERATE),
                maxLengthMeters = 9_000.0,
                tags = setOf("views"),
            ),
            bounds = FilterBounds(15_000.0, 1_300.0),
            tags = tags,
            units = home.units,
            nearestAvailable = false,
            resultCount = 3,
            onChange = {},
            onClear = {},
            onDone = {},
            modifier = Modifier.fillMaxWidth(),
        )
        }
    }

    @Test fun filterSheetLight() = sheet(false, "explore-filters-light")

    @Test fun filterSheetDark() = sheet(true, "explore-filters-dark")
}
