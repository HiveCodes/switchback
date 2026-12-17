import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.LatLng
import app.switchback.core.model.Units
import app.switchback.core.model.preview.PreviewTrails
import app.switchback.feature.record.HikeSummaryScreen
import app.switchback.feature.record.LiveStats
import app.switchback.feature.record.LocationPermission
import app.switchback.feature.record.RecordCallbacks
import app.switchback.feature.record.RecordScreen
import app.switchback.feature.record.RecordUiState
import app.switchback.feature.record.RecorderStatus
import app.switchback.feature.record.SummaryCallbacks
import app.switchback.feature.record.SummaryUiState
import app.switchback.feature.record.elevationSamples
import app.switchback.feature.record.formatHikeDate
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class RecordScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val trail = PreviewTrails.ridgeLoop
    private val walked = trail.path.take(14)

    private val recording = RecordUiState(
        phase = RecorderStatus.Recording,
        trail = trail,
        units = Units.METRIC,
        stats = LiveStats(
            elapsedMillis = 47 * 60_000L + 12_000,
            distanceMeters = 3_420.0,
            elevationGainMeters = 186.0,
            currentPaceSecPerKm = 641.0,
            averagePaceSecPerKm = 655.0,
        ),
        track = walked,
        myLocation = walked.last(),
        simulateAvailable = true,
    )

    @Test fun idleFreeHike() = captureTheme("record_idle") {
        RecordScreen(RecordUiState(simulateAvailable = true), LocationPermission.Granted, RecordCallbacks())
    }

    @Test fun idleFollowingTrail() = captureTheme("record_idle_trail") {
        RecordScreen(RecordUiState(trail = trail), LocationPermission.Granted, RecordCallbacks())
    }

    @Test fun permissionRationale() = captureTheme("record_permission") {
        RecordScreen(RecordUiState(), LocationPermission.NotAsked, RecordCallbacks())
    }

    @Test fun permissionDenied() = captureTheme("record_denied") {
        RecordScreen(RecordUiState(), LocationPermission.Denied, RecordCallbacks())
    }

    @Test fun recording() = captureTheme("record_recording") {
        RecordScreen(recording, LocationPermission.Granted, RecordCallbacks())
    }

    @Test fun paused() = captureTheme("record_paused") {
        RecordScreen(recording.copy(phase = RecorderStatus.Paused, stats = recording.stats.copy(currentPaceSecPerKm = null)), LocationPermission.Granted, RecordCallbacks())
    }

    @Test fun summary() = captureTheme("summary", tall = true) {
        HikeSummaryScreen(summaryState(), SummaryCallbacks())
    }

    @Test fun summaryFreeHike() = captureTheme("summary_free", tall = true) {
        HikeSummaryScreen(summaryState().copy(trail = null, hike = sampleHike(name = "Evening hike")), SummaryCallbacks())
    }

    private fun summaryState(): SummaryUiState.Content {
        val hike = sampleHike(trailId = trail.id, name = trail.name)
        val loop = trail.path
        val points = loop.mapIndexed { i, p ->
            val t = i.toDouble() / loop.lastIndex
            val altitude = 120.0 + 90 * Math.sin(t * Math.PI) + 6 * Math.sin(t * 40)
            app.switchback.core.model.TrackPoint(p.lat, p.lng, altitude, T0 + i * 60_000L * 24 / loop.lastIndex, 5f)
        }
        return SummaryUiState.Content(
            hike = hike.copy(points = points, distanceMeters = 8_460.0, elevationGainMeters = 412.0, movingMillis = 2 * 3_600_000L + 1_230_000L),
            trail = trail,
            units = Units.METRIC,
            dateText = formatHikeDate(T0, ZoneOffset.UTC),
            totalMillis = 2 * 3_600_000L + 2_400_000L,
            averagePaceSecPerKm = 982.0,
            track = loop.map { LatLng(it.lat, it.lng) },
            elevation = elevationSamples(points),
        )
    }

    /** Renders the content in light, then flips the theme and renders it again in dark. */
    private fun captureTheme(name: String, tall: Boolean = false, content: @Composable () -> Unit) {
        // The summary scrolls; capture it on a tall screen so every section shows.
        if (tall) RuntimeEnvironment.setQualifiers("w411dp-h1500dp-xxhdpi")
        var dark by mutableStateOf(false)
        rule.setContent { SwitchbackTheme(darkTheme = dark) { content() } }
        rule.onRoot().captureRoboImage("src/test/screenshots/${name}_light.png")
        dark = true
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/test/screenshots/${name}_dark.png")
    }
}
