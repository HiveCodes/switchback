import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.switchback.core.data.testing.InMemoryHikeRepository
import app.switchback.core.data.testing.InMemoryPreferencesRepository
import app.switchback.core.data.testing.InMemoryTrailRepository
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.feature.record.LocationPermission
import app.switchback.feature.record.RecordCallbacks
import app.switchback.feature.record.RecordScreen
import app.switchback.feature.record.RecordTags
import app.switchback.feature.record.RecordViewModel
import app.switchback.feature.record.RecorderCore
import app.switchback.feature.record.RecorderStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Start, pause, resume and finish through the real screen, with a recorder driven by the test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class RecordUiTest {
    @get:Rule val rule = createComposeRule()

    private val clock = TestClock()
    private val recorder = RecorderCore(clock)
    private val hikes = InMemoryHikeRepository()
    private var savedId: String? = null
    private var serviceStarted = false

    @Test
    fun startPauseResumeFinishSavesTheHike() {
        val vm = RecordViewModel(
            trailId = null,
            trails = InMemoryTrailRepository(),
            hikes = hikes,
            preferences = InMemoryPreferencesRepository(),
            recorder = recorder,
            startService = { serviceStarted = true },
            clock = clock,
            newId = { "new-hike" },
            ticker = MutableStateFlow(T0),
        )
        rule.setContent {
            SwitchbackTheme(darkTheme = false) {
                val state by vm.state.collectAsStateWithLifecycle()
                RecordScreen(
                    state, LocationPermission.Granted,
                    RecordCallbacks(
                        onStart = { vm.start() },
                        onPause = vm::pause,
                        onResume = vm::resume,
                        onFinish = { vm.finish { savedId = it } },
                        onDismissFinishRequest = vm::dismissFinishRequest,
                    ),
                )
            }
        }

        rule.onNodeWithTag(RecordTags.START).assertIsDisplayed().performClick()
        rule.waitUntil(5_000) { recorder.state.value.status == RecorderStatus.Recording }
        assertTrue(serviceStarted)
        rule.onNodeWithTag(RecordTags.PAUSE).assertIsDisplayed()
        rule.onNodeWithText("Recording").assertIsDisplayed()

        // Some walking arrives from the service.
        for (s in 0..60) recorder.onFix(walkFix(s, s * 1.4))
        clock.now = T0 + 61_000

        rule.onNodeWithTag(RecordTags.PAUSE).performClick()
        rule.waitUntil(5_000) { recorder.state.value.status == RecorderStatus.Paused }
        rule.onNodeWithText("Paused").assertIsDisplayed()
        rule.onNodeWithTag(RecordTags.RESUME).assertIsDisplayed().performClick()
        rule.waitUntil(5_000) { recorder.state.value.status == RecorderStatus.Recording }

        rule.onNodeWithTag(RecordTags.FINISH).performClick()
        rule.onNodeWithText("Finish this hike?").assertIsDisplayed()
        // Keeping going leaves the recording untouched.
        rule.onNodeWithText("Keep going").performClick()
        assertEquals(RecorderStatus.Recording, recorder.state.value.status)

        rule.onNodeWithTag(RecordTags.FINISH).performClick()
        rule.onNodeWithTag(RecordTags.FINISH_CONFIRM).performClick()
        rule.waitUntil(5_000) { savedId != null }

        assertEquals("new-hike", savedId)
        val hike = runBlocking { hikes.hike("new-hike").first() }!!
        assertEquals(84.0, hike.distanceMeters, 4.0)
        assertTrue(hike.name.endsWith(" hike"))
        assertEquals(RecorderStatus.Idle, recorder.state.value.status)
    }
}
