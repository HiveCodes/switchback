package app.switchback.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import app.switchback.core.designsystem.theme.SwitchbackTheme
import kotlin.math.PI
import kotlin.math.sin

private class ArtPalette(val skyTop: Color, val skyBottom: Color, val ridges: List<Color>, val sun: Color)

private fun palette(top: Long, bottom: Long, r0: Long, r1: Long, r2: Long, r3: Long, sun: Long) =
    ArtPalette(Color(top), Color(bottom), listOf(Color(r0), Color(r1), Color(r2), Color(r3)), Color(sun))

private val ArtPalettes = listOf(
    palette(0xFFF4E6CC, 0xFFF9F1E0, 0xFFBDD0B6, 0xFF93B79B, 0xFF5E9071, 0xFF2F6048, 0xFFE8743B), // pine dawn
    palette(0xFFDCE9E6, 0xFFF1F3EA, 0xFFA9C6C6, 0xFF7FA9AE, 0xFF4F8590, 0xFF2D5B6B, 0xFFF0A35E), // lake
    palette(0xFFEBD8D0, 0xFFF6EBDD, 0xFFD0B3B0, 0xFFB08F98, 0xFF80657E, 0xFF4E3E5E, 0xFFE8743B), // dusk
    palette(0xFFF2E2C4, 0xFFF8F0DE, 0xFFDDC29A, 0xFFC3A06F, 0xFF9B7A4F, 0xFF6B5338, 0xFFD9582B), // sandstone
    palette(0xFFE3ECD0, 0xFFF5F2DE, 0xFFC3D49B, 0xFF9BBE7A, 0xFF6C9C58, 0xFF3F6E3F, 0xFFE8A23B), // meadow
    palette(0xFFDFE6EA, 0xFFF1F1EC, 0xFFB6C2CC, 0xFF8E9FAE, 0xFF62768A, 0xFF3C4D61, 0xFFE8743B), // alpine
)

private val NightInk = Color(0xFF0E1411)

private fun ArtPalette.forDark(): ArtPalette = ArtPalette(
    skyTop = lerp(skyTop, Color(0xFF0A0F0C), 0.9f),
    skyBottom = lerp(skyBottom, Color(0xFF1B2620), 0.82f),
    ridges = ridges.mapIndexed { i, c -> lerp(c, NightInk, 0.58f + 0.1f * i) },
    sun = lerp(sun, Color.White, 0.08f),
)

/**
 * Generated artwork that stands in for trail photos. The same [seed] always draws the same picture:
 * a sky with a summit sun and contour rings, four layers of ridgelines with contour lines
 * flowing down each slope, and a switchback path climbing the middle hill.
 */
@Composable
fun TrailArt(seed: String, modifier: Modifier = Modifier) {
    val dark = SwitchbackTheme.isDark
    val trailColor = SwitchbackTheme.colors.trailLine
    Box(
        modifier.drawWithCache {
            val rng = SeededRandom(SeededRandom.seedOf(seed))
            val base = ArtPalettes[rng.int(ArtPalettes.size)]
            val pal = if (dark) base.forDark() else base
            val w = size.width
            val h = size.height
            val line = (h / 160f).coerceIn(0.8f, 2.4f)

            // Sun / summit dot.
            val sunC = Offset(w * rng.range(0.5f, 0.82f), h * rng.range(0.2f, 0.34f))
            val sunR = h * rng.range(0.07f, 0.1f)

            // Ridge layers, far to near.
            val steps = 56
            class Layer(val path: Path, val edge: List<Offset>, val peakX: Float, val peakY: Float)
            val layers = (0 until 4).map { i ->
                val baseY = h * (0.46f + 0.15f * i)
                val amp = h * (0.2f - 0.025f * i)
                val f1 = rng.range(0.8f, 1.6f) + i * 0.25f
                val f2 = rng.range(1.8f, 3.2f)
                val f3 = rng.range(3.8f, 6.5f)
                val p1 = rng.range(0f, 6.28f)
                val p2 = rng.range(0f, 6.28f)
                val p3 = rng.range(0f, 6.28f)
                val edge = (0..steps).map { s ->
                    val t = s / steps.toFloat()
                    val n = 0.6f * sin(2 * PI.toFloat() * f1 * t + p1) +
                        0.3f * sin(2 * PI.toFloat() * f2 * t + p2) +
                        0.1f * sin(2 * PI.toFloat() * f3 * t + p3)
                    Offset(w * t, baseY - amp * n * 0.5f)
                }
                val path = Path().apply {
                    moveTo(0f, h)
                    edge.forEach { lineTo(it.x, it.y) }
                    lineTo(w, h)
                    close()
                }
                val peak = edge.minBy { it.y }
                Layer(path, edge, peak.x, peak.y)
            }

            val ringSeed = SeededRandom.seedOf(seed) + 17
            val skyBrush = Brush.verticalGradient(listOf(pal.skyTop, pal.skyBottom), 0f, h * 0.7f)
            val ringColor = lerp(pal.ridges[0], pal.sun, 0.35f).copy(alpha = if (dark) 0.22f else 0.38f)
            val sunHalo = pal.sun.copy(alpha = if (dark) 0.14f else 0.22f)

            onDrawBehind {
                drawRect(skyBrush)
                drawCircle(sunHalo, sunR * 2.6f, sunC)
                drawCircle(sunHalo, sunR * 1.7f, sunC)
                drawContourRings(ringSeed, ringColor, ringColor, sunC, rings = 7, spacing = h * 0.09f, strokeWidth = line, firstRadius = sunR * 1.5f, wobble = 0.12f)
                drawCircle(pal.sun, sunR, sunC)

                layers.forEachIndexed { i, layer ->
                    drawPath(layer.path, pal.ridges[i])
                    // Contour lines echoing the ridge edge down the slope, fading with depth.
                    val tint = if (dark) lerp(pal.ridges[i], Color.White, 0.22f) else lerp(pal.ridges[i], Color.White, 0.38f)
                    repeat(4) { k ->
                        val dy = (k + 1) * h * 0.028f
                        val c = Path().apply {
                            layer.edge.forEachIndexed { s, o ->
                                val y = o.y + dy * (1f + 0.35f * sin(s * 0.35f + k))
                                if (s == 0) moveTo(o.x, y) else lineTo(o.x, y)
                            }
                        }
                        drawPath(c, tint.copy(alpha = 0.5f - 0.1f * k), style = Stroke(line, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    // The switchback path on the second layer.
                    if (i == 1) {
                        val zig = Path()
                        val top = Offset(layer.peakX, layer.peakY + h * 0.04f)
                        val bottomY = layer.peakY + h * 0.3f
                        val n = 5
                        zig.moveTo(top.x, top.y)
                        for (z in 1..n) {
                            val t = z / n.toFloat()
                            val side = if (z % 2 == 1) -1f else 1f
                            zig.lineTo(top.x + side * w * 0.09f * t, top.y + (bottomY - top.y) * t)
                        }
                        drawPath(zig, trailColor, style = Stroke(line * 1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        },
    )
}

/** The Switchback logo mark, tinted by the theme: pine on light, lifted pine on dark, with an ember summit. */
@Composable
fun SwitchbackLogo(
    modifier: Modifier = Modifier,
    trail: Color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
    summit: Color = androidx.compose.material3.MaterialTheme.colorScheme.secondary,
    progress: Float = 1f,
) {
    Box(modifier.drawWithCache { onDrawBehind { drawLogo(trail, summit, progress) } })
}
