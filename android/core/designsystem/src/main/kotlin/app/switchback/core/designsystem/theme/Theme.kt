package app.switchback.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.switchback.core.model.Difficulty

/** Colours Material does not have a slot for. Read them with `SwitchbackTheme.colors`. */
@Immutable
data class SwitchbackColors(
    val easy: Color,
    val moderate: Color,
    val hard: Color,
    val trailLine: Color,
    val trailLineSelected: Color,
    val recording: Color,
    val elevationFill: Color,
    val elevationLine: Color,
)

@Immutable
data class SwitchbackSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2F5D3A),
    onPrimary = Color.White,
    secondary = Color(0xFFD9822B),
    background = Color(0xFFF7F4EC),
    surface = Color(0xFFFFFCF5),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9FD3A8),
    onPrimary = Color(0xFF0F2A16),
    secondary = Color(0xFFF2B36B),
    background = Color(0xFF111512),
    surface = Color(0xFF181D19),
)

private val LightExtras = SwitchbackColors(
    easy = Color(0xFF3C8D4F),
    moderate = Color(0xFF2D6FB0),
    hard = Color(0xFF2B2B2B),
    trailLine = Color(0xFFD9822B),
    trailLineSelected = Color(0xFFB3401F),
    recording = Color(0xFFD64545),
    elevationFill = Color(0x332F5D3A),
    elevationLine = Color(0xFF2F5D3A),
)

private val DarkExtras = LightExtras.copy(
    easy = Color(0xFF7CC98C),
    moderate = Color(0xFF7DB3EA),
    hard = Color(0xFFE6E6E6),
    elevationFill = Color(0x449FD3A8),
    elevationLine = Color(0xFF9FD3A8),
)

private val LocalSwitchbackColors = staticCompositionLocalOf { LightExtras }
private val LocalSwitchbackSpacing = staticCompositionLocalOf { SwitchbackSpacing() }

@Composable
fun SwitchbackTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalSwitchbackColors provides if (darkTheme) DarkExtras else LightExtras,
        LocalSwitchbackSpacing provides SwitchbackSpacing(),
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = SwitchbackTypography,
            content = content,
        )
    }
}

object SwitchbackTheme {
    val colors: SwitchbackColors
        @Composable get() = LocalSwitchbackColors.current
    val spacing: SwitchbackSpacing
        @Composable get() = LocalSwitchbackSpacing.current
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
