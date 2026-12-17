package app.switchback.core.map

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.Difficulty
import kotlin.math.roundToInt

/**
 * Every colour the map uses, as ARGB ints, derived from the app theme so the base map and the trail
 * overlay follow light/dark mode and any future change to the design system.
 */
internal data class MapPalette(
    val land: Int,
    val water: Int,
    val park: Int,
    val wood: Int,
    val building: Int,
    val road: Int,
    val majorRoad: Int,
    val path: Int,
    val boundary: Int,
    val label: Int,
    val labelHalo: Int,
    val graticule: Int,
    val easy: Int,
    val moderate: Int,
    val hard: Int,
    val selected: Int,
    /** Outline under every trail line and the ring around markers. */
    val casing: Int,
    val track: Int,
    val puck: Int,
) {
    fun difficulty(difficulty: Difficulty): Int = when (difficulty) {
        Difficulty.EASY -> easy
        Difficulty.MODERATE -> moderate
        Difficulty.HARD -> hard
    }

    companion object {
        /** Mixes the neutral and accent colours into the muted tones a base map needs. */
        fun derive(
            background: Color,
            onBackground: Color,
            primary: Color,
            easy: Color,
            moderate: Color,
            hard: Color,
            selected: Color,
            track: Color,
        ): MapPalette {
            fun ink(amount: Float) = lerp(background, onBackground, amount).toArgb()
            return MapPalette(
                land = background.toArgb(),
                water = lerp(background, moderate, 0.30f).toArgb(),
                park = lerp(background, easy, 0.14f).toArgb(),
                wood = lerp(background, easy, 0.24f).toArgb(),
                building = ink(0.06f),
                road = ink(0.10f),
                majorRoad = ink(0.20f),
                path = ink(0.38f),
                boundary = ink(0.35f),
                label = ink(0.65f),
                labelHalo = background.copy(alpha = 0.85f).toArgb(),
                graticule = ink(0.10f),
                easy = easy.toArgb(),
                moderate = moderate.toArgb(),
                hard = hard.toArgb(),
                selected = selected.toArgb(),
                casing = background.toArgb(),
                track = track.toArgb(),
                puck = primary.toArgb(),
            )
        }
    }
}

@Composable
internal fun rememberMapPalette(): MapPalette {
    val scheme = MaterialTheme.colorScheme
    val colors = SwitchbackTheme.colors
    return remember(scheme, colors) {
        MapPalette.derive(
            background = scheme.background,
            onBackground = scheme.onBackground,
            primary = scheme.primary,
            easy = colors.easy,
            moderate = colors.moderate,
            hard = colors.hard,
            selected = colors.trailLineSelected,
            track = colors.recording,
        )
    }
}

/** A colour as a CSS string MapLibre understands, e.g. `rgba(217,130,43,1)`. Keeps the alpha channel. */
internal fun Int.toCssColor(): String {
    val a = ((this ushr 24) and 0xFF) / 255f
    val r = (this shr 16) and 0xFF
    val g = (this shr 8) and 0xFF
    val b = this and 0xFF
    val alpha = ((a * 1000).roundToInt() / 1000f).toString().removeSuffix(".0")
    return "rgba($r,$g,$b,$alpha)"
}
