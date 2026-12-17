package app.switchback.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import app.switchback.core.designsystem.theme.SwitchbackTheme
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Small deterministic random source, so the same seed always draws the same picture on every device. */
internal class SeededRandom(seed: Long) {
    private var state = seed xor 0x2545F4914F6CDD1DL

    fun nextFloat(): Float {
        state = state * 6364136223846793005L + 1442695040888963407L
        return ((state ushr 40).toInt() and 0xFFFFFF) / 16777216f
    }

    fun range(from: Float, to: Float) = from + (to - from) * nextFloat()
    fun int(until: Int) = (nextFloat() * until).toInt().coerceAtMost(until - 1)

    companion object {
        /** FNV-1a, stable across JVM versions unlike hashCode contracts of other types. */
        fun seedOf(text: String): Long {
            var h = -3750763034362895579L
            for (c in text) { h = (h xor c.code.toLong()) * 1099511628211L }
            return h
        }
    }
}

/**
 * Draws [rings] closed, wobbly contour lines around [center], like the rings around a summit on a topo map.
 * [phase] (radians) slowly morphs the shape; a full 2π turn returns to the start, so it loops seamlessly.
 */
internal fun DrawScope.drawContourRings(
    seed: Long,
    color: Color,
    strongColor: Color,
    center: Offset,
    rings: Int,
    spacing: Float,
    strokeWidth: Float,
    phase: Float = 0f,
    wobble: Float = 0.16f,
    firstRadius: Float = spacing,
) {
    val rng = SeededRandom(seed)
    val a1 = rng.range(0.5f, 1f) * wobble
    val a2 = rng.range(0.3f, 0.8f) * wobble
    val a3 = rng.range(0.2f, 0.5f) * wobble
    val p1 = rng.range(0f, (2 * PI).toFloat())
    val p2 = rng.range(0f, (2 * PI).toFloat())
    val p3 = rng.range(0f, (2 * PI).toFloat())
    val steps = 96
    for (k in 0 until rings) {
        val r = firstRadius + spacing * k
        val skew = k * 0.07f
        val path = Path()
        for (i in 0..steps) {
            val a = (2 * PI * i / steps).toFloat()
            val bump = a1 * sin(2 * a + p1 + phase + skew) +
                a2 * sin(3 * a + p2 - phase + skew) +
                a3 * sin(5 * a + p3 + 2 * phase)
            val rr = r * (1f + bump)
            val x = center.x + rr * cos(a)
            val y = center.y + rr * sin(a) * 0.82f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        val index = k % 5 == 4
        drawPath(path, if (index) strongColor else color, style = Stroke(width = if (index) strokeWidth * 1.5f else strokeWidth, join = StrokeJoin.Round))
    }
}

/**
 * Topographic contour lines behind [content]. The signature surface of Switchback: use it on
 * onboarding, empty states and hero areas. [parallax] (read while drawing, so it is cheap to
 * animate) moves the contour clusters by different amounts to give depth; [animated] makes them drift slowly.
 */
@Composable
fun ContourBackground(
    modifier: Modifier = Modifier,
    seed: String = "switchback",
    color: Color = SwitchbackTheme.colors.contour,
    strongColor: Color = SwitchbackTheme.colors.contourStrong,
    animated: Boolean = true,
    clusters: Int = 3,
    parallax: () -> Float = { 0f },
    content: @Composable BoxScope.() -> Unit = {},
) {
    val transition = rememberInfiniteTransition(label = "contours")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(48_000, easing = LinearEasing), RepeatMode.Restart),
        label = "drift",
    )
    val seedValue = SeededRandom.seedOf(seed)
    Box(
        modifier.drawBehind {
            val rng = SeededRandom(seedValue)
            val phase = if (animated) drift else 0f
            val p = parallax()
            val stroke = 1.dp.toPx().coerceAtLeast(1f)
            val unit = max(size.width, size.height)
            // Three clusters at different depths; deeper ones move less.
            repeat(clusters) { i ->
                val depth = 0.4f + 0.3f * i
                val cx = size.width * (if (clusters == 1) 0.5f.also { rng.nextFloat() } else rng.range(0.1f, 0.9f)) + p * size.width * 0.18f * depth
                val cy = size.height * (if (clusters == 1) 0.5f.also { rng.nextFloat() } else rng.range(0.1f, 0.9f))
                drawContourRings(
                    seed = seedValue + i * 7919L,
                    color = color,
                    strongColor = strongColor,
                    center = Offset(cx, cy),
                    rings = if (clusters == 1) 7 else 9,
                    spacing = unit * rng.range(0.045f, 0.07f),
                    strokeWidth = stroke,
                    phase = phase * (if (i % 2 == 0) 1f else -1f),
                    firstRadius = unit * 0.03f,
                )
            }
        },
        content = content,
    )
}

/** The Switchback mark: a zig-zag trail climbing to a summit dot. Coordinates are in a 100x100 box. */
internal object Logo {
    val points = listOf(22f to 84f, 78f to 70f, 24f to 56f, 76f to 42f, 34f to 28f, 56f to 14f)
    val summit = 56f to 14f
    const val SUMMIT_RADIUS = 7f
    const val STROKE = 8f
}

/** Draws the logo mark inside this scope's size. */
internal fun DrawScope.drawLogo(trail: Color, summit: Color, progress: Float = 1f) {
    val s = size.minDimension / 100f
    val dx = (size.width - 100f * s) / 2f
    val dy = (size.height - 100f * s) / 2f
    fun p(pt: Pair<Float, Float>) = Offset(dx + pt.first * s, dy + pt.second * s)
    val path = Path().apply {
        Logo.points.forEachIndexed { i, pt -> if (i == 0) moveTo(p(pt).x, p(pt).y) else lineTo(p(pt).x, p(pt).y) }
    }
    val measure = androidx.compose.ui.graphics.PathMeasure().apply { setPath(path, false) }
    val partial = Path()
    measure.getSegment(0f, measure.length * progress.coerceIn(0f, 1f), partial, true)
    drawPath(partial, trail, style = Stroke(Logo.STROKE * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(summit, Logo.SUMMIT_RADIUS * s * progress.coerceIn(0f, 1f), p(Logo.summit))
}
