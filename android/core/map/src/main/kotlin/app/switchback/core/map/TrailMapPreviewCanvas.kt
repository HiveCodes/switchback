package app.switchback.core.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.designsystem.theme.color
import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail
import kotlin.math.cos
import kotlin.math.floor

/**
 * A stand-in for [TrailMap] that draws the same overlay on a plain canvas. Used in Compose
 * previews and Robolectric screenshot tests, where MapLibre's native library cannot run, and as
 * the fallback if it fails to load. It has no tiles and no gestures.
 */
@Composable
fun TrailMapPreviewCanvas(
    trails: List<Trail>,
    modifier: Modifier = Modifier,
    selectedTrailId: String? = null,
    track: List<LatLng> = emptyList(),
    myLocation: LatLng? = null,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val land = MaterialTheme.colorScheme.background
    val grid = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
    val selectedColor = SwitchbackTheme.colors.trailLineSelected
    val trackColor = SwitchbackTheme.colors.recording
    val puck = MaterialTheme.colorScheme.primary
    val difficultyColors = trails.associate { it.id to it.difficulty.color() }
    val direction = LocalLayoutDirection.current

    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(land)
            val bounds = (cameraTarget(trails, selectedTrailId) ?: GeoBounds.of(track + listOfNotNull(myLocation)))
                ?.withMinSpan(GeoBounds.MIN_SPAN_DEGREES) ?: return@Canvas
            // Frame the data inside whatever the overlays leave free, as the real map does.
            val left = contentPadding.calculateLeftPadding(direction).toPx()
            val top = contentPadding.calculateTopPadding().toPx()
            val right = contentPadding.calculateRightPadding(direction).toPx()
            val bottom = contentPadding.calculateBottomPadding().toPx()
            run {
                val projection = Projection(bounds, Offset(left, top), size.width - left - right, size.height - top - bottom, 28.dp.toPx())
                drawGraticule(projection, bounds, grid)

                val dim = if (selectedTrailId == null) 1f else 0.4f
                fun line(points: List<LatLng>, color: Color, width: Float, alpha: Float = 1f) {
                    val path = projection.path(points)
                    drawPath(path, land.copy(alpha = alpha), style = lineStyle(width + 3.dp.toPx()))
                    drawPath(path, color.copy(alpha = alpha), style = lineStyle(width))
                }
                val (selected, others) = trails.partition { it.id == selectedTrailId }
                others.forEach { line(it.path, difficultyColors.getValue(it.id), 3.dp.toPx(), dim) }
                selected.forEach { line(it.path, selectedColor, 6.dp.toPx()) }
                trails.forEach {
                    val at = projection.offset(it.trailhead)
                    val alpha = if (it.id == selectedTrailId) 1f else dim
                    drawCircle(land.copy(alpha = alpha), 6.dp.toPx(), at)
                    drawCircle(difficultyColors.getValue(it.id).copy(alpha = alpha), 4.dp.toPx(), at)
                }
                if (track.size > 1) line(track, trackColor, 5.dp.toPx())
                myLocation?.let {
                    val at = projection.offset(it)
                    drawCircle(puck.copy(alpha = 0.2f), 18.dp.toPx(), at)
                    drawCircle(land, 9.5.dp.toPx(), at)
                    drawCircle(puck, 6.5.dp.toPx(), at)
                }
            }
        }
        MapAttribution(online = false, Modifier.align(Alignment.BottomStart).padding(contentPadding).padding(8.dp))
    }
}

private fun lineStyle(width: Float) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.drawGraticule(projection: Projection, bounds: GeoBounds, color: Color) {
    val step = MapGeoJson.graticuleStep(maxOf(bounds.latSpan, bounds.lngSpan) / 0.6)
    var lat = floor(bounds.south / step) * step - step
    while (lat <= bounds.north + step) {
        val y = projection.offset(LatLng(lat, bounds.west)).y
        drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        lat += step
    }
    var lng = floor(bounds.west / step) * step - step
    while (lng <= bounds.east + step) {
        val x = projection.offset(LatLng(bounds.south, lng)).x
        drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
        lng += step
    }
}

/** Equirectangular fit of [bounds] into a viewport, scaling longitude by cos(latitude). */
private class Projection(private val bounds: GeoBounds, origin: Offset, width: Float, height: Float, pad: Float) {
    private val lngScale = cos(Math.toRadians(bounds.center.lat))
    private val spanX = (bounds.lngSpan * lngScale).coerceAtLeast(1e-9)
    private val spanY = bounds.latSpan.coerceAtLeast(1e-9)
    private val scale = minOf((width - 2 * pad) / spanX, (height - 2 * pad) / spanY).toFloat()
    private val originX = origin.x + (width - (spanX * scale).toFloat()) / 2
    private val originY = origin.y + (height - (spanY * scale).toFloat()) / 2

    fun offset(p: LatLng) = Offset(
        originX + ((p.lng - bounds.west) * lngScale * scale).toFloat(),
        originY + ((bounds.north - p.lat) * scale).toFloat(),
    )

    fun path(points: List<LatLng>) = Path().apply {
        points.forEachIndexed { i, p -> offset(p).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
    }
}
