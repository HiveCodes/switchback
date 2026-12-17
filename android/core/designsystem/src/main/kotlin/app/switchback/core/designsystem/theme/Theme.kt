package app.switchback.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.switchback.core.model.Difficulty

@Immutable
data class SwitchbackSpacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val xxl: Dp = 48.dp,
)

private val LocalSwitchbackColors = staticCompositionLocalOf { LightExtras }
private val LocalSwitchbackSpacing = staticCompositionLocalOf { SwitchbackSpacing() }
private val LocalSwitchbackShapes = staticCompositionLocalOf { SwitchbackShapes() }
private val LocalSwitchbackStats = staticCompositionLocalOf { SwitchbackStatTypography() }
private val LocalIsDark = staticCompositionLocalOf { false }

@Composable
fun SwitchbackTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalSwitchbackColors provides if (darkTheme) DarkExtras else LightExtras,
        LocalSwitchbackSpacing provides SwitchbackSpacing(),
        LocalSwitchbackShapes provides SwitchbackShapes(),
        LocalSwitchbackStats provides SwitchbackStatTypography(),
        LocalIsDark provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = SwitchbackMaterialTypography,
            shapes = SwitchbackMaterialShapes,
            content = content,
        )
    }
}

object SwitchbackTheme {
    val colors: SwitchbackColors
        @Composable get() = LocalSwitchbackColors.current
    val spacing: SwitchbackSpacing
        @Composable get() = LocalSwitchbackSpacing.current
    val shapes: SwitchbackShapes
        @Composable get() = LocalSwitchbackShapes.current
    /** Number styles (tabular figures) for stats and timers. */
    val stats: SwitchbackStatTypography
        @Composable get() = LocalSwitchbackStats.current
    val isDark: Boolean
        @Composable get() = LocalIsDark.current
}

/** The colour that stands for a difficulty everywhere: badges, map lines, filters. */
@Composable
fun Difficulty.color(): Color = when (this) {
    Difficulty.EASY -> SwitchbackTheme.colors.easy
    Difficulty.MODERATE -> SwitchbackTheme.colors.moderate
    Difficulty.HARD -> SwitchbackTheme.colors.hard
}

val Difficulty.label: String
    get() = when (this) {
        Difficulty.EASY -> "Easy"
        Difficulty.MODERATE -> "Moderate"
        Difficulty.HARD -> "Hard"
    }
