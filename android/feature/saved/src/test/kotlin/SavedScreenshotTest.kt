import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.preview.PreviewTrails
import app.switchback.feature.saved.SavedCallbacks
import app.switchback.feature.saved.SavedScreen
import app.switchback.feature.saved.SavedTab
import app.switchback.feature.saved.SavedUiState
import app.switchback.feature.saved.groupByMonth
import app.switchback.feature.saved.lifetimeTotals
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SavedScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val history = listOf(
        hike("1", millis(2026, 12, 14, 8), "Kestrel Ridge Loop", 8_460.0, 7_380_000, 412.0, pointCount = 40),
        hike("2", millis(2026, 12, 9, 17), "Evening hike", 3_120.0, 2_400_000, 96.0, pointCount = 25),
        hike("3", millis(2026, 12, 2, 7), "Mirror Lake Shore", 5_800.0, 4_200_000, 38.0, pointCount = 60),
        hike("4", millis(2026, 11, 22, 13), "Afternoon hike", 11_300.0, 9_900_000, 640.0, pointCount = 35),
    )

    private val full = SavedUiState(
        loading = false,
        savedTrails = listOf(PreviewTrails.ridgeLoop, PreviewTrails.lakeWalk),
        groups = groupByMonth(history, ZoneOffset.UTC, Locale.US),
        totals = lifetimeTotals(history),
    )

    private val empty = SavedUiState(loading = false)

    @Test fun savedList() = capture("saved_list", full, SavedTab.Saved)

    @Test fun historyList() = capture("history_list", full, SavedTab.History)

    @Test fun savedEmpty() = capture("saved_empty", empty, SavedTab.Saved)

    @Test fun historyEmpty() = capture("history_empty", empty, SavedTab.History)

    /** Renders in light, then flips the theme and renders again in dark. */
    private fun capture(name: String, state: SavedUiState, tab: SavedTab) {
        var dark by mutableStateOf(false)
        rule.setContent {
            SwitchbackTheme(darkTheme = dark) { Screen(state, tab) }
        }
        rule.onRoot().captureRoboImage("src/test/screenshots/${name}_light.png")
        dark = true
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/test/screenshots/${name}_dark.png")
    }

    @Composable
    private fun Screen(state: SavedUiState, tab: SavedTab) = SavedScreen(state, tab, SavedCallbacks(onExploreClick = {}, onRecordClick = {}))
}
