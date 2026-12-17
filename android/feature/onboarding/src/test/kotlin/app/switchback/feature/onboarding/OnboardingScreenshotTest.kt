package app.switchback.feature.onboarding

import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.switchback.core.designsystem.theme.SwitchbackTheme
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
class OnboardingScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Test fun discoverLight() = page(0, dark = false)
    @Test fun profileLight() = page(1, dark = false)
    @Test fun recordDark() = page(2, dark = true)
    @Test fun offlineLight() = page(3, dark = false)
    @Test fun locationLight() = page(4, dark = false)
    @Test fun locationDark() = page(4, dark = true)

    private fun page(index: Int, dark: Boolean) {
        rule.setContent {
            SwitchbackTheme(darkTheme = dark) {
                OnboardingScreen(rememberPagerState(initialPage = index) { OnboardingPages.size }, {}, {}, {}, {})
            }
        }
        rule.waitForIdle()
        val name = OnboardingPages[index].name.lowercase() + if (dark) "_dark" else "_light"
        rule.onRoot().captureRoboImage("src/test/screenshots/onboarding_$name.png")
    }
}
