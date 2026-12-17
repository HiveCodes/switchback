package app.switchback.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.switchback.core.designsystem.R

private fun variable(resId: Int, weight: FontWeight) = Font(
    resId = resId,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

private val weights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold)

/** Bricolage Grotesque (OFL): headings and big numbers. */
val DisplayFontFamily = FontFamily(weights.map { variable(R.font.bricolage_grotesque_variable, it) })

/** Manrope (OFL): everything else. */
val UiFontFamily = FontFamily(weights.map { variable(R.font.manrope_variable, it) })

/** Tabular figures, so digits do not jiggle while a timer or a scrubber changes. */
private const val Tabular = "tnum"

private fun display(size: Int, line: Int, weight: FontWeight, tracking: Float = -0.01f) = TextStyle(
    fontFamily = DisplayFontFamily, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.em,
)

private fun ui(size: Int, line: Int, weight: FontWeight, tracking: Float = 0f) = TextStyle(
    fontFamily = UiFontFamily, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.em,
)

internal val SwitchbackMaterialTypography = Typography(
    displayLarge = display(56, 60, FontWeight.Bold, -0.02f),
    displayMedium = display(44, 50, FontWeight.Bold, -0.02f),
    displaySmall = display(36, 42, FontWeight.SemiBold),
    headlineLarge = display(32, 38, FontWeight.SemiBold),
    headlineMedium = display(28, 34, FontWeight.SemiBold),
    headlineSmall = display(24, 30, FontWeight.SemiBold),
    titleLarge = display(22, 28, FontWeight.SemiBold),
    titleMedium = ui(16, 22, FontWeight.Bold, 0.005f),
    titleSmall = ui(14, 20, FontWeight.Bold, 0.005f),
    bodyLarge = ui(16, 24, FontWeight.Normal, 0.005f),
    bodyMedium = ui(14, 21, FontWeight.Normal, 0.005f),
    bodySmall = ui(12, 18, FontWeight.Medium, 0.01f),
    labelLarge = ui(14, 20, FontWeight.Bold, 0.01f),
    labelMedium = ui(12, 16, FontWeight.Bold, 0.02f),
    labelSmall = ui(11, 16, FontWeight.Bold, 0.03f),
)

/** Number styles for stats, timers and readouts. All use tabular figures. */
@Immutable
data class SwitchbackStatTypography(
    /** Recording timer, hero numbers. */
    val hero: TextStyle = display(56, 60, FontWeight.Bold, -0.02f).copy(fontFeatureSettings = Tabular),
    val large: TextStyle = display(32, 38, FontWeight.Bold).copy(fontFeatureSettings = Tabular),
    val medium: TextStyle = display(20, 26, FontWeight.SemiBold).copy(fontFeatureSettings = Tabular),
    /** Small inline figures, e.g. in a card's stat strip. */
    val small: TextStyle = ui(13, 18, FontWeight.Bold, 0.01f).copy(fontFeatureSettings = Tabular),
    val caption: TextStyle = ui(11, 14, FontWeight.Medium, 0.02f).copy(fontFeatureSettings = Tabular),
)
