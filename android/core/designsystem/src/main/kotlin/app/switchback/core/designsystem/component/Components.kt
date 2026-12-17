package app.switchback.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.designsystem.theme.color
import app.switchback.core.designsystem.theme.label
import app.switchback.core.model.Difficulty
import app.switchback.core.model.ElevationSample
import app.switchback.core.model.Format
import app.switchback.core.model.Trail
import app.switchback.core.model.Units

// Skeleton implementations. The signatures are the contract features build against;
// the design-system worker replaces the bodies with the polished versions.

@Composable
fun DifficultyBadge(difficulty: Difficulty, modifier: Modifier = Modifier) {
    Text(
        text = difficulty.label,
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(difficulty.color())
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Column(modifier.padding(8.dp)) {
        if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

/** Generated artwork that stands in for trail photos. The same [seed] always draws the same picture. */
@Composable
fun TrailArt(seed: String, modifier: Modifier = Modifier) {
    val hue = (seed.hashCode() and 0xff) / 255f
    Box(modifier.background(Color.hsv(100f + 60f * hue, 0.35f, 0.55f)))
}

@Composable
fun SaveButton(saved: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onToggle, modifier = modifier) {
        Icon(
            if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            contentDescription = if (saved) "Remove from saved" else "Save trail",
        )
    }
}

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
    Card(modifier.fillMaxWidth().clickable(onClick = onClick)) {
        TrailArt(trail.id, Modifier.fillMaxWidth().height(140.dp))
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(trail.name, style = MaterialTheme.typography.titleMedium)
                Text(trail.region, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    DifficultyBadge(trail.difficulty)
                    Text(
                        listOfNotNull(
                            Format.distance(trail.lengthMeters, units),
                            "+" + Format.elevation(trail.elevationGainMeters, units),
                            Format.duration(trail.estimatedMinutes),
                            distanceMeters?.let { Format.distance(it, units) + " away" },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            SaveButton(saved, onToggleSaved)
        }
    }
}

/** Elevation over distance. [highlightFraction] (0..1) marks a position, e.g. the hiker's progress. */
@Composable
fun ElevationChart(
    samples: List<ElevationSample>,
    units: Units,
    modifier: Modifier = Modifier,
    highlightFraction: Float? = null,
) {
    val line = SwitchbackTheme.colors.elevationLine
    val fill = SwitchbackTheme.colors.elevationFill
    Canvas(modifier.fillMaxWidth().height(160.dp)) {
        if (samples.size < 2) return@Canvas
        val maxD = samples.last().distanceMeters.coerceAtLeast(1.0)
        val minE = samples.minOf { it.elevationMeters }
        val maxE = samples.maxOf { it.elevationMeters }.coerceAtLeast(minE + 1)
        fun pt(s: ElevationSample) = Offset(
            (s.distanceMeters / maxD * size.width).toFloat(),
            (size.height - (s.elevationMeters - minE) / (maxE - minE) * size.height).toFloat(),
        )
        val path = Path().apply { samples.forEachIndexed { i, s -> pt(s).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
        val area = Path().apply { addPath(path); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
        drawPath(area, fill)
        drawPath(path, line, style = Stroke(width = 3.dp.toPx()))
        highlightFraction?.let { f -> drawLine(line, Offset(size.width * f, 0f), Offset(size.width * f, size.height)) }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(48.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(message, style = MaterialTheme.typography.bodyMedium)
        action?.invoke()
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}
