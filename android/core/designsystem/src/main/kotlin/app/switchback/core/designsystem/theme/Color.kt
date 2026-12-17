package app.switchback.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Brand palette. Names match docs/brand.md. */
internal object Palette {
    val Pine = Color(0xFF1F4D3A)
    val PineLifted = Color(0xFF8FCBA6)
    val Ember = Color(0xFFE8743B)
    val EmberLifted = Color(0xFFF2915F)
    val Sandstone = Color(0xFFF6F1E7)
    val Granite = Color(0xFF1B1F1D)
    val Night = Color(0xFF0E1411)
    val NightSurface = Color(0xFF161D19)
}

/** Colours Material does not have a slot for. Read them with `SwitchbackTheme.colors`. */
@Immutable
data class SwitchbackColors(
    val easy: Color,
    val moderate: Color,
    val hard: Color,
    /** Text and icons drawn on top of a difficulty colour. */
    val onDifficulty: Color,
    val trailLine: Color,
    val trailLineSelected: Color,
    val recording: Color,
    val elevationFill: Color,
    val elevationLine: Color,
    /** Faint topographic lines on plain backgrounds. */
    val contour: Color,
    /** Stronger contour lines, used for every fifth "index" line and on hero surfaces. */
    val contourStrong: Color,
)

internal val LightColorScheme: ColorScheme = lightColorScheme(
    primary = Palette.Pine,
    onPrimary = Palette.Sandstone,
    primaryContainer = Color(0xFFCFE6D8),
    onPrimaryContainer = Color(0xFF0A2B1D),
    inversePrimary = Palette.PineLifted,
    secondary = Palette.Ember,
    onSecondary = Palette.Granite,
    secondaryContainer = Color(0xFFFFDCC8),
    onSecondaryContainer = Color(0xFF3B1600),
    tertiary = Color(0xFF30677A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCBE8F2),
    onTertiaryContainer = Color(0xFF042630),
    background = Palette.Sandstone,
    onBackground = Palette.Granite,
    surface = Palette.Sandstone,
    onSurface = Palette.Granite,
    surfaceVariant = Color(0xFFE5DFCF),
    onSurfaceVariant = Color(0xFF474D46),
    surfaceTint = Palette.Pine,
    inverseSurface = Color(0xFF2F3430),
    inverseOnSurface = Color(0xFFF1ECE0),
    error = Color(0xFFA8321F),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD3),
    onErrorContainer = Color(0xFF410A02),
    outline = Color(0xFF787F75),
    outlineVariant = Color(0xFFD0CABA),
    scrim = Color.Black,
    surfaceBright = Color(0xFFFCF9F2),
    surfaceDim = Color(0xFFDBD6C8),
    surfaceContainerLowest = Color(0xFFFFFDF9),
    surfaceContainerLow = Color(0xFFFCF9F2),
    surfaceContainer = Color(0xFFF2EDE0),
    surfaceContainerHigh = Color(0xFFEBE5D7),
    surfaceContainerHighest = Color(0xFFE4DECF),
)

internal val DarkColorScheme: ColorScheme = darkColorScheme(
    primary = Palette.PineLifted,
    onPrimary = Color(0xFF0A2B1D),
    primaryContainer = Color(0xFF245440),
    onPrimaryContainer = Color(0xFFCBEBD7),
    inversePrimary = Palette.Pine,
    secondary = Palette.EmberLifted,
    onSecondary = Color(0xFF3B1600),
    secondaryContainer = Color(0xFF7A3213),
    onSecondaryContainer = Color(0xFFFFDCC8),
    tertiary = Color(0xFF8CC8D8),
    onTertiary = Color(0xFF05303B),
    tertiaryContainer = Color(0xFF1E4F5E),
    onTertiaryContainer = Color(0xFFCBE8F2),
    background = Palette.Night,
    onBackground = Color(0xFFE6EAE5),
    surface = Palette.Night,
    onSurface = Color(0xFFE6EAE5),
    surfaceVariant = Color(0xFF2B352F),
    onSurfaceVariant = Color(0xFFB4BDB5),
    surfaceTint = Palette.PineLifted,
    inverseSurface = Color(0xFFE6EAE5),
    inverseOnSurface = Palette.Granite,
    error = Color(0xFFFFB4A8),
    onError = Color(0xFF561107),
    errorContainer = Color(0xFF8A2A1B),
    onErrorContainer = Color(0xFFFFDAD3),
    outline = Color(0xFF83908A),
    outlineVariant = Color(0xFF3A453F),
    scrim = Color.Black,
    surfaceBright = Color(0xFF28322C),
    surfaceDim = Color(0xFF0A0F0C),
    surfaceContainerLowest = Color(0xFF0A0F0C),
    surfaceContainerLow = Color(0xFF121915),
    surfaceContainer = Palette.NightSurface,
    surfaceContainerHigh = Color(0xFF1D2520),
    surfaceContainerHighest = Color(0xFF252E29),
)

/**
 * Difficulty colours are chosen to stay apart for the common kinds of colour blindness:
 * they differ in lightness as well as hue (green is mid, blue brighter, violet darkest in light mode),
 * and [app.switchback.core.designsystem.component.DifficultyBadge] adds one, two or three pips
 * so colour is never the only cue.
 */
internal val LightExtras = SwitchbackColors(
    easy = Color(0xFF1F7A49),
    moderate = Color(0xFF2468B5),
    hard = Color(0xFF5A2E8F),
    onDifficulty = Color.White,
    trailLine = Palette.Ember,
    trailLineSelected = Color(0xFFB84A1B),
    recording = Palette.Ember,
    elevationFill = Color(0x331F4D3A),
    elevationLine = Palette.Pine,
    contour = Color(0x1F1F4D3A),
    contourStrong = Color(0x381F4D3A),
)

internal val DarkExtras = SwitchbackColors(
    easy = Color(0xFF6FD09A),
    moderate = Color(0xFF7DB5F2),
    hard = Color(0xFFB79CF0),
    onDifficulty = Palette.Night,
    trailLine = Palette.EmberLifted,
    trailLineSelected = Color(0xFFFFB48A),
    recording = Color(0xFFFF8A57),
    elevationFill = Color(0x468FCBA6),
    elevationLine = Palette.PineLifted,
    contour = Color(0x258FCBA6),
    contourStrong = Color(0x468FCBA6),
)
