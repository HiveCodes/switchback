package app.switchback.core.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

internal val SwitchbackMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

/** Named shapes on top of Material's scale. Read them with `SwitchbackTheme.shapes`. */
@Immutable
data class SwitchbackShapes(
    val card: Shape = RoundedCornerShape(26.dp),
    val tile: Shape = RoundedCornerShape(18.dp),
    val hero: Shape = RoundedCornerShape(36.dp),
    val pill: Shape = RoundedCornerShape(percent = 50),
    val circle: Shape = CircleShape,
)
