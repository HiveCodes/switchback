package app.switchback.core.designsystem.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay

/** Spring-based motion tokens. Prefer these over ad hoc tweens so the app moves as one. */
object SwitchbackMotion {
    /** Small, quick movements: press feedback, toggles. */
    fun <T> snappy(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium)

    /** Default for things that move across the screen. */
    fun <T> standard(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)

    /** Slow and soft: hero elements and enter animations. */
    fun <T> gentle(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessLow)

    /** A little overshoot, for delight: the save toggle, selection. */
    fun <T> bouncy(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)

    const val PressedScale = 0.97f

    /** Delay between neighbours in a staggered enter animation. */
    const val StaggerMillis = 45L
}

/** Scales down a little while the pointer is held on this element. Pass the same source to `clickable`. */
@Composable
fun Modifier.pressScale(source: MutableInteractionSource, pressedScale: Float = SwitchbackMotion.PressedScale): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) pressedScale else 1f, SwitchbackMotion.snappy(), label = "pressScale")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Fades and slides the element up on first composition. [index] staggers neighbours in a list. */
fun Modifier.enterAnimation(index: Int = 0, offsetPx: Float = 48f): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index.coerceAtMost(10) * SwitchbackMotion.StaggerMillis)
        progress.animateTo(1f, SwitchbackMotion.gentle())
    }
    graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * offsetPx
    }
}
