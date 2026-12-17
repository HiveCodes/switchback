package app.switchback.core.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail

/**
 * A map of trails, optionally with a live GPS [track] drawn on top.
 *
 * Skeleton implementation: draws the lines on a plain canvas. The map worker replaces the body with
 * MapLibre, keeping this signature, and keeps the canvas version for previews and screenshot tests.
 *
 * @param selectedTrailId highlighted trail; the camera fits it when [fitToTrails] is true.
 * @param fitToTrails fit the camera to [trails] (or the selected trail) instead of [myLocation].
 * @param interactive false for small embedded maps (trail detail header).
 */
@Composable
fun TrailMap(
    trails: List<Trail>,
    modifier: Modifier = Modifier,
    selectedTrailId: String? = null,
    onTrailClick: (String) -> Unit = {},
    track: List<LatLng> = emptyList(),
    myLocation: LatLng? = null,
    fitToTrails: Boolean = true,
    interactive: Boolean = true,
) {
    val lineColor = SwitchbackTheme.colors.trailLine
    val selectedColor = SwitchbackTheme.colors.trailLineSelected
    val trackColor = SwitchbackTheme.colors.recording
    Canvas(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        val all = trails.flatMap { it.path } + track
        if (all.isEmpty()) return@Canvas
        val minLat = all.minOf { it.lat }; val maxLat = all.maxOf { it.lat }
        val minLng = all.minOf { it.lng }; val maxLng = all.maxOf { it.lng }
        val spanLat = (maxLat - minLat).coerceAtLeast(1e-6); val spanLng = (maxLng - minLng).coerceAtLeast(1e-6)
        val pad = 16.dp.toPx()
        fun p(l: LatLng) = Offset(
            (pad + (l.lng - minLng) / spanLng * (size.width - 2 * pad)).toFloat(),
            (pad + (maxLat - l.lat) / spanLat * (size.height - 2 * pad)).toFloat(),
        )
        fun line(points: List<LatLng>) = Path().apply { points.forEachIndexed { i, l -> p(l).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
        trails.forEach { t ->
            drawPath(line(t.path), if (t.id == selectedTrailId) selectedColor else lineColor, style = Stroke(4.dp.toPx()))
        }
        if (track.size > 1) drawPath(line(track), trackColor, style = Stroke(5.dp.toPx()))
    }
}
