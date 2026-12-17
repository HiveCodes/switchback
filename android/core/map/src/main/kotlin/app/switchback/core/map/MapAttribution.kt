package app.switchback.core.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val COPYRIGHT_URL = "https://www.openstreetmap.org/copyright"

/** A compact pill with the map credits. Tapping it opens the full licence text. */
@Composable
internal fun MapAttribution(online: Boolean, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = MapStyle.attribution(online),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Normal),
            modifier = Modifier
                .clickable(role = Role.Button, onClickLabel = "Open map data licence") { uriHandler.openUri(COPYRIGHT_URL) }
                .padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}
