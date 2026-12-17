package app.switchback.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.switchback.core.designsystem.component.ContourBackground
import app.switchback.core.designsystem.component.DifficultyBadge
import app.switchback.core.designsystem.component.ElevationChart
import app.switchback.core.designsystem.component.EmptyState
import app.switchback.core.designsystem.component.PrimaryButton
import app.switchback.core.designsystem.component.SaveButton
import app.switchback.core.designsystem.component.SecondaryButton
import app.switchback.core.designsystem.component.SectionHeader
import app.switchback.core.designsystem.component.StatItem
import app.switchback.core.designsystem.component.StatRow
import app.switchback.core.designsystem.component.SwitchbackFilterChip
import app.switchback.core.designsystem.component.SwitchbackLogo
import app.switchback.core.designsystem.component.SwitchbackSearchBar
import app.switchback.core.designsystem.component.SwitchbackTopAppBar
import app.switchback.core.designsystem.component.TrailArt
import app.switchback.core.designsystem.component.TrailCard
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.Difficulty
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
@Config(sdk = [35], qualifiers = "w400dp-h1900dp-xxhdpi")
class GalleryScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Test fun galleryLight() = capture(dark = false, name = "gallery_light")
    @Test fun galleryDark() = capture(dark = true, name = "gallery_dark")
    @Test fun artLight() = captureArt(dark = false, name = "art_light")
    @Test fun artDark() = captureArt(dark = true, name = "art_dark")

    private fun capture(dark: Boolean, name: String) {
        rule.setContent { SwitchbackTheme(darkTheme = dark) { Gallery() } }
        rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun captureArt(dark: Boolean, name: String) {
        rule.setContent {
            SwitchbackTheme(darkTheme = dark) {
                Column(Modifier.background(MaterialTheme.colorScheme.background).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf("a", "b", "c", "d", "e", "f", "g", "h").chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pair.forEach { TrailArt("seed-$it", Modifier.weight(1f).height(150.dp).clip(SwitchbackTheme.shapes.tile)) }
                        }
                    }
                }
            }
        }
        rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }
}

@Composable
private fun Gallery() {
    val trail = PreviewTrails.ridgeLoop
    Column(
        Modifier.background(MaterialTheme.colorScheme.background).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SwitchbackTopAppBar("Component gallery", onBack = {})
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SwitchbackSearchBar(query = "", onQueryChange = {})
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SwitchbackFilterChip(selected = true, onClick = {}, label = "Easy")
                SwitchbackFilterChip(selected = false, onClick = {}, label = "Loops")
                SwitchbackFilterChip(selected = false, onClick = {}, label = "Views", leadingIcon = Icons.Outlined.Terrain)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Difficulty.entries.forEach { DifficultyBadge(it) }
                SaveButton(saved = false, onToggle = {})
                SaveButton(saved = true, onToggle = {})
            }
            TrailCard(trail, Units.METRIC, saved = true, onClick = {}, onToggleSaved = {}, distanceMeters = 4_300.0)
            TrailCard(PreviewTrails.summitPush, Units.IMPERIAL, saved = false, onClick = {}, onToggleSaved = {})
            StatRow(
                listOf(
                    StatItem("Distance", "8.2 km", Icons.Outlined.Terrain),
                    StatItem("Gain", "410 m", Icons.Outlined.Terrain),
                    StatItem("Time", "2 h 45 min", Icons.Outlined.Timer),
                ),
            )
            ElevationChart(trail.elevationProfile, Units.METRIC, highlightFraction = 0.42f)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryButton("Start hike", onClick = {}, Modifier.weight(1f))
                SecondaryButton("Save", onClick = {}, Modifier.weight(1f), icon = Icons.Outlined.BookmarkBorder)
            }
        }
        SectionHeader("Nothing saved yet")
        EmptyState(Icons.Outlined.BookmarkBorder, "No saved trails", "Tap the bookmark on a trail to keep it here.", Modifier.fillMaxWidth())
        Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(110.dp).clip(SwitchbackTheme.shapes.card)) {
            ContourBackground(Modifier.weight(1f).height(110.dp).background(MaterialTheme.colorScheme.surfaceContainer), animated = false) {
                SwitchbackLogo(Modifier.size(72.dp).padding(16.dp).let { it })
            }
        }
    }
}
