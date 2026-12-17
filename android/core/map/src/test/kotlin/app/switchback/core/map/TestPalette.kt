package app.switchback.core.map

import androidx.compose.ui.graphics.Color

/** A palette with the real derivation but fixed inputs. */
internal fun testPalette() = MapPalette.derive(
    background = Color(0xFFF7F4EC),
    onBackground = Color(0xFF1B1C18),
    primary = Color(0xFF2F5D3A),
    easy = Color(0xFF3C8D4F),
    moderate = Color(0xFF2D6FB0),
    hard = Color(0xFF2B2B2B),
    selected = Color(0xFFB3401F),
    track = Color(0xFFD64545),
)
