package app.switchback.feature.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.switchback.core.designsystem.component.ContourBackground
import app.switchback.core.designsystem.component.ElevationChart
import app.switchback.core.designsystem.component.PrimaryButton
import app.switchback.core.designsystem.component.StatItem
import app.switchback.core.designsystem.component.StatRow
import app.switchback.core.designsystem.component.SwitchbackLogo
import app.switchback.core.designsystem.component.TrailCard
import app.switchback.core.designsystem.theme.SwitchbackMotion
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.Units
import app.switchback.core.model.preview.PreviewTrails
import kotlin.math.abs

internal enum class OnboardingPage(val title: String, val body: String) {
    Discover(
        "Find your next trail",
        "Browse trails drawn from OpenStreetMap. Filter by difficulty, length and the kind of day you have in mind.",
    ),
    Profile(
        "Read the climb before you go",
        "Every trail comes with an elevation profile. Drag along it to see how steep each switchback gets.",
    ),
    Record(
        "Record your hike",
        "Start a recording and Switchback keeps time, distance and climb. Save it to look back on later.",
    ),
    Offline(
        "Ready when the signal isn't",
        "Every trail and elevation profile is built into the app, and recording only needs GPS. Maps load when you have a connection.",
    ),
    Location(
        "Trails near you",
        "Switchback uses your location to sort trails by distance and to record hikes. It stays on your device, and the app works without it.",
    ),
}

internal val OnboardingPages = OnboardingPage.entries

/** Stateless onboarding UI: a pager of contour-illustrated pages, a page indicator, and the actions. */
@Composable
internal fun OnboardingScreen(
    pagerState: PagerState,
    onSkip: () -> Unit,
    onNext: () -> Unit,
    onAllowLocation: () -> Unit,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val last = pagerState.currentPage == OnboardingPages.lastIndex
    ContourBackground(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        seed = "onboarding",
        animated = true,
        parallax = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
    ) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                SwitchbackLogo(Modifier.padding(start = 8.dp).size(32.dp))
                Box(Modifier.weight(1f))
                if (!last) TextButton(onClick = onSkip) { Text("Skip", style = MaterialTheme.typography.labelLarge) }
            }
            HorizontalPager(pagerState, Modifier.weight(1f)) { index ->
                val offset = { pagerState.currentPage - index + pagerState.currentPageOffsetFraction }
                Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .graphicsLayer {
                                // Illustrations slide slower than the page: parallax.
                                translationX = offset() * size.width * 0.35f
                                alpha = 1f - abs(offset()).coerceAtMost(1f)
                            },
                        contentAlignment = Alignment.Center,
                    ) { Illustration(OnboardingPages[index]) }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                            .graphicsLayer { alpha = 1f - abs(offset()).coerceAtMost(1f) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            OnboardingPages[index].title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            OnboardingPages[index].body,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 420.dp).height(108.dp),
                        )
                    }
                }
            }
            PageIndicator(OnboardingPages.size, pagerState.currentPage, Modifier.align(Alignment.CenterHorizontally).padding(vertical = 12.dp))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp).height(112.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Top),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (last) {
                    PrimaryButton("Allow location", onAllowLocation, Modifier.fillMaxWidth(), icon = Icons.Outlined.MyLocation)
                    TextButton(onClick = onNotNow) { Text("Not now", style = MaterialTheme.typography.labelLarge) }
                } else {
                    PrimaryButton("Next", onNext, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
internal fun PageIndicator(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val width by animateDpAsState(if (i == current) 24.dp else 8.dp, SwitchbackMotion.bouncy(), label = "dot")
            Box(
                Modifier
                    .size(width = width, height = 8.dp)
                    .clip(SwitchbackTheme.shapes.pill)
                    .background(if (i == current) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}

@Composable
private fun Illustration(page: OnboardingPage) {
    when (page) {
        OnboardingPage.Discover -> Box(Modifier.widthIn(max = 360.dp).padding(horizontal = 4.dp)) {
            TrailCard(
                PreviewTrails.summitPush, Units.METRIC, saved = false, onClick = {}, onToggleSaved = {},
                modifier = Modifier.offset(x = 16.dp, y = (-34).dp).rotate(5f).scale(0.94f),
            )
            TrailCard(
                PreviewTrails.ridgeLoop, Units.METRIC, saved = true, onClick = {}, onToggleSaved = {},
                modifier = Modifier.rotate(-3f), distanceMeters = 2_400.0,
            )
        }
        OnboardingPage.Profile -> FloatingPanel {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ElevationChart(PreviewTrails.ridgeLoop.elevationProfile, Units.METRIC, highlightFraction = 0.38f)
                StatRow(
                    listOf(
                        StatItem("Distance", "8.2 km", Icons.Outlined.Terrain),
                        StatItem("Gain", "410 m", Icons.Outlined.Terrain),
                    ),
                )
            }
        }
        OnboardingPage.Record -> FloatingPanel {
            val pulse = rememberInfiniteTransition(label = "rec")
            val glow by pulse.animateFloat(0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "glow")
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(10.dp).graphicsLayer { alpha = glow }.background(SwitchbackTheme.colors.recording, SwitchbackTheme.shapes.circle))
                    Text("Recording", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("1:24:07", style = SwitchbackTheme.stats.hero, color = MaterialTheme.colorScheme.onSurface)
                StatRow(
                    listOf(
                        StatItem("Distance", "5.3 km", Icons.Outlined.Terrain),
                        StatItem("Climbed", "286 m", Icons.Outlined.Terrain),
                        StatItem("Pace /km", "15:52", Icons.Outlined.Timer),
                    ),
                )
            }
        }
        OnboardingPage.Offline -> RoundHero(Icons.Outlined.CloudOff)
        OnboardingPage.Location -> RoundHero(Icons.Outlined.MyLocation)
    }
}

@Composable
private fun FloatingPanel(content: @Composable () -> Unit) {
    Surface(
        Modifier.widthIn(max = 380.dp).fillMaxWidth(),
        shape = SwitchbackTheme.shapes.card,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 6.dp,
    ) { Box(Modifier.padding(16.dp)) { content() } }
}

@Composable
private fun RoundHero(icon: ImageVector) {
    val appear = remember { Animatable(0.8f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, SwitchbackMotion.bouncy()) }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(240.dp).graphicsLayer { scaleX = appear.value; scaleY = appear.value }) {
        ContourBackground(Modifier.size(240.dp).clip(SwitchbackTheme.shapes.circle), seed = icon.name, clusters = 1, animated = true)
        Surface(Modifier.size(104.dp), shape = SwitchbackTheme.shapes.circle, color = MaterialTheme.colorScheme.primaryContainer) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    }
}
