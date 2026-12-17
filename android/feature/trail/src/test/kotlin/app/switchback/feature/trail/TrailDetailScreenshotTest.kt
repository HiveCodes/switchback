package app.switchback.feature.trail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.Units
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
class TrailDetailScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun content(saved: Boolean = false) = TrailDetailUiState.Content(
        trail = PreviewTrails.ridgeLoop,
        units = Units.METRIC,
        saved = saved,
        attribution = "Trail data © OpenStreetMap contributors, ODbL.",
    )

    private fun shoot(name: String, dark: Boolean, state: TrailDetailUiState, scrollTo: Int? = null) {
        compose.setContent {
            SwitchbackTheme(darkTheme = dark) {
                Box(Modifier.background(MaterialTheme.colorScheme.background)) {
                    TrailDetailScreen(state, TrailDetailActions())
                }
            }
        }
        if (scrollTo != null) compose.onNodeWithTag("trail-detail-list").performScrollToIndex(scrollTo)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Test fun topLight() = shoot("trail-top-light", false, content())

    @Test fun topDark() = shoot("trail-top-dark", true, content(saved = true))

    @Test fun scrolledLight() = shoot("trail-scrolled-light", false, content(), scrollTo = 4)

    @Test fun scrolledDark() = shoot("trail-scrolled-dark", true, content(), scrollTo = 4)

    @Test fun bottomLight() = shoot("trail-bottom-light", false, content(), scrollTo = 8)

    @Test fun notFoundLight() = shoot("trail-not-found-light", false, TrailDetailUiState.NotFound)

    @Test fun loadingDark() = shoot("trail-loading-dark", true, TrailDetailUiState.Loading)
}
