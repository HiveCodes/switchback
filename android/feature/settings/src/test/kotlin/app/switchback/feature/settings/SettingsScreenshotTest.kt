package app.switchback.feature.settings

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.ThemeMode
import app.switchback.core.model.Units
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xxhdpi")
class SettingsScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val state = SettingsUiState(
        themeMode = ThemeMode.SYSTEM,
        units = Units.METRIC,
        dataAttribution = "Trail data © OpenStreetMap contributors (ODbL), elevation from open elevation data.",
        versionName = "0.1.0",
    )

    @Test fun settingsLight() = capture(false, state, "settings_light")
    @Test fun settingsDark() = capture(true, state.copy(themeMode = ThemeMode.DARK, units = Units.IMPERIAL), "settings_dark")

    private fun capture(dark: Boolean, state: SettingsUiState, name: String) {
        rule.setContent { SwitchbackTheme(darkTheme = dark) { SettingsScreen(state, SettingsCallbacks()) } }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }
}
