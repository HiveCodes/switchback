package app.switchback.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.switchback.core.designsystem.theme.SwitchbackMotion
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.designsystem.theme.color
import app.switchback.core.designsystem.theme.label
import app.switchback.core.designsystem.theme.pressScale
import app.switchback.core.model.Difficulty
import app.switchback.core.model.ElevationSample
import app.switchback.core.model.Format
import app.switchback.core.model.Trail
import app.switchback.core.model.Units
import kotlin.math.abs
import kotlin.math.roundToInt

/** A pill showing a difficulty: colour, one to three pips, and the word, so colour is never the only cue. */
@Composable
fun DifficultyBadge(difficulty: Difficulty, modifier: Modifier = Modifier) {
    val pips = when (difficulty) {
        Difficulty.EASY -> 1
        Difficulty.MODERATE -> 2
        Difficulty.HARD -> 3
    }
    val on = SwitchbackTheme.colors.onDifficulty
    Row(
        modifier
            .clip(SwitchbackTheme.shapes.pill)
            .background(difficulty.color())
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            repeat(3) { i ->
                Box(Modifier.size(5.dp).background(if (i < pips) on else on.copy(alpha = 0.35f), SwitchbackTheme.shapes.circle))
            }
        }
        Text(difficulty.label, color = on, style = MaterialTheme.typography.labelMedium)
    }
}

/** A number with a caption, e.g. "12.4 km" / "Distance". Numbers use tabular figures. */
@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Column(
        modifier
            .clip(SwitchbackTheme.shapes.tile)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
        Text(value, style = SwitchbackTheme.stats.medium, color = MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** One entry of a [StatRow] or [StatGrid]. */
data class StatItem(val label: String, val value: String, val icon: ImageVector? = null)

/** Stat tiles side by side, sharing the width equally. */
@Composable
fun StatRow(stats: List<StatItem>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        stats.forEach { StatTile(it.label, it.value, Modifier.weight(1f), it.icon) }
    }
}

/** Stat tiles in rows of [columns]; the last row is padded so tiles keep one width. */
@Composable
fun StatGrid(stats: List<StatItem>, modifier: Modifier = Modifier, columns: Int = 2) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        stats.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { StatTile(it.label, it.value, Modifier.weight(1f), it.icon) }
                repeat(columns - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** A bookmark that pops when toggled. */
@Composable
fun SaveButton(saved: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val scale = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(saved) {
        if (first) { first = false; return@LaunchedEffect }
        scale.snapTo(if (saved) 0.6f else 0.85f)
        scale.animateTo(1f, SwitchbackMotion.bouncy())
    }
    val tint by animateColorAsState(
        if (saved) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "saveTint",
    )
    IconButton(onClick = onToggle, modifier = modifier) {
        Icon(
            if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            contentDescription = if (saved) "Remove from saved" else "Save trail",
            tint = tint,
            modifier = Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value },
        )
    }
}

@Composable
private fun InlineStat(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
        Text(text, style = SwitchbackTheme.stats.small, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

/** A trail in a list: hero art, name and region, difficulty, the numbers that matter, and a save toggle. */
@Composable
fun TrailCard(
    trail: Trail,
    units: Units,
    saved: Boolean,
    onClick: () -> Unit,
    onToggleSaved: () -> Unit,
    modifier: Modifier = Modifier,
    distanceMeters: Double? = null,
) {
    val source = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(source)
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        shape = SwitchbackTheme.shapes.card,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Column {
            Box {
                TrailArt(trail.id, Modifier.fillMaxWidth().height(148.dp))
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                    shape = SwitchbackTheme.shapes.circle,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                ) { SaveButton(saved, onToggleSaved, Modifier.size(40.dp)) }
                DifficultyBadge(trail.difficulty, Modifier.align(Alignment.BottomStart).padding(12.dp))
            }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    trail.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.Place, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                    Text(
                        listOfNotNull(trail.region, distanceMeters?.let { Format.distance(it, units) + " away" }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    InlineStat(Icons.Outlined.Straighten, Format.distance(trail.lengthMeters, units))
                    InlineStat(Icons.AutoMirrored.Outlined.TrendingUp, "+" + Format.elevation(trail.elevationGainMeters, units))
                    InlineStat(Icons.Outlined.Schedule, Format.duration(trail.estimatedMinutes))
                }
            }
        }
    }
}

private fun interpolate(samples: List<ElevationSample>, fraction: Float): ElevationSample {
    val total = samples.last().distanceMeters
    val d = total * fraction.coerceIn(0f, 1f)
    val i = samples.indexOfFirst { it.distanceMeters >= d }
    if (i <= 0) return samples.first()
    val a = samples[i - 1]
    val b = samples[i]
    val span = (b.distanceMeters - a.distanceMeters).coerceAtLeast(1e-6)
    val t = ((d - a.distanceMeters) / span).coerceIn(0.0, 1.0)
    return ElevationSample(d, a.elevationMeters + (b.elevationMeters - a.elevationMeters) * t)
}

/**
 * Elevation over distance: a smooth curve with a gradient fill, min and max labels and a distance axis
 * in the user's units. Touch and drag to scrub: a readout follows the finger and [onScrub] reports the
 * position as a fraction (0..1) of the trail length, or null when the finger lifts, so a map can show a marker.
 * [highlightFraction] marks a position from outside, e.g. the hiker's progress.
 */
@Composable
fun ElevationChart(
    samples: List<ElevationSample>,
    units: Units,
    modifier: Modifier = Modifier,
    highlightFraction: Float? = null,
    onScrub: ((Float?) -> Unit)? = null,
) {
    val line = SwitchbackTheme.colors.elevationLine
    val fillColor = SwitchbackTheme.colors.elevationFill
    val grid = MaterialTheme.colorScheme.outlineVariant
    val marker = MaterialTheme.colorScheme.secondary
    val bg = MaterialTheme.colorScheme.surface
    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(samples) { reveal.snapTo(0f); reveal.animateTo(1f, SwitchbackMotion.gentle()) }
    val currentOnScrub by rememberUpdatedState(onScrub)

    Column(modifier.fillMaxWidth()) {
        if (samples.size < 2) return@Column
        val maxD = samples.last().distanceMeters.coerceAtLeast(1.0)
        val minE = samples.minOf { it.elevationMeters }
        val maxE = samples.maxOf { it.elevationMeters }.coerceAtLeast(minE + 1)
        val active = scrubFraction ?: highlightFraction
        val topPad = 26.dp
        val bottomPad = 24.dp

        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(176.dp)
                .semantics { contentDescription = "Elevation profile, ${Format.elevation(minE, units)} to ${Format.elevation(maxE, units)} over ${Format.distance(maxD, units)}" },
        ) {
            val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
            Box(
                Modifier
                    .matchParentSize()
                    .pointerInput(samples) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            fun update(x: Float) {
                                val f = (x / size.width).coerceIn(0f, 1f)
                                scrubFraction = f
                                currentOnScrub?.invoke(f)
                            }
                            update(down.position.x)
                            while (true) {
                                val event = awaitPointerEvent()
                                val c = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!c.pressed || c.isConsumed) break
                                update(c.position.x)
                                val d = c.position - down.position
                                if (abs(d.x) > abs(d.y)) c.consume()
                            }
                            scrubFraction = null
                            currentOnScrub?.invoke(null)
                        }
                    }
                    .drawBehind {
                        val top = topPad.toPx()
                        val bottom = size.height - bottomPad.toPx()
                        val plotH = bottom - top
                        fun pt(s: ElevationSample) = Offset(
                            (s.distanceMeters / maxD * size.width).toFloat(),
                            (bottom - (s.elevationMeters - minE) / (maxE - minE) * plotH).toFloat(),
                        )
                        val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))
                        drawLine(grid, Offset(0f, top), Offset(size.width, top), 1.dp.toPx(), pathEffect = dash)
                        drawLine(grid, Offset(0f, bottom), Offset(size.width, bottom), 1.dp.toPx(), pathEffect = dash)

                        val pts = samples.map(::pt)
                        val curve = Path().apply {
                            moveTo(pts[0].x, pts[0].y)
                            for (i in 1 until pts.size) {
                                val a = pts[i - 1]
                                val b = pts[i]
                                val mid = (a.x + b.x) / 2f
                                cubicTo(mid, a.y, mid, b.y, b.x, b.y)
                            }
                        }
                        val area = Path().apply {
                            addPath(curve)
                            lineTo(size.width, bottom)
                            lineTo(0f, bottom)
                            close()
                        }
                        val revealX = size.width * reveal.value
                        clipRect(right = revealX) {
                            drawPath(area, Brush.verticalGradient(listOf(fillColor, fillColor.copy(alpha = 0f)), top, bottom))
                            drawPath(curve, line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                        active?.let { f ->
                            val s = interpolate(samples, f)
                            val p = pt(s)
                            drawLine(marker.copy(alpha = 0.7f), Offset(p.x, top - 6.dp.toPx()), Offset(p.x, bottom), 1.5.dp.toPx())
                            drawCircle(bg, 7.dp.toPx(), p)
                            drawCircle(marker, 5.dp.toPx(), p)
                        }
                    },
            )
            Text(
                "↑ " + Format.elevation(maxE, units),
                style = SwitchbackTheme.stats.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.TopStart).padding(top = 6.dp),
            )
            Text(
                "↓ " + Format.elevation(minE, units),
                style = SwitchbackTheme.stats.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 4.dp),
            )
            if (scrubFraction != null && active != null) {
                val s = interpolate(samples, active)
                val bubbleWidth = 132.dp
                val x = (widthPx * active - with(LocalDensity.current) { bubbleWidth.toPx() } / 2f)
                    .coerceIn(0f, widthPx - with(LocalDensity.current) { bubbleWidth.toPx() })
                Surface(
                    modifier = Modifier.offset { IntOffset(x.roundToInt(), 0) }.width(bubbleWidth),
                    shape = SwitchbackTheme.shapes.pill,
                    color = MaterialTheme.colorScheme.inverseSurface,
                ) {
                    Text(
                        Format.distance(s.distanceMeters, units) + " · " + Format.elevation(s.elevationMeters, units),
                        style = SwitchbackTheme.stats.small,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(0.0, 0.5, 1.0).forEach { f ->
                Text(
                    Format.distance(maxD * f, units),
                    style = SwitchbackTheme.stats.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** A friendly empty screen: contour rings around an icon, a title, a sentence, and an optional action. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ContourBackground(Modifier.size(168.dp).clip(SwitchbackTheme.shapes.circle), seed = title, animated = false, clusters = 1) {
            Surface(
                modifier = Modifier.align(Alignment.Center).size(72.dp),
                shape = SwitchbackTheme.shapes.circle,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(34.dp))
                }
            }
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) {
            Box(Modifier.padding(top = 8.dp)) { action() }
        }
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}
