package app.switchback.feature.map

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import app.switchback.core.designsystem.component.SwitchbackSearchBar
import app.switchback.core.designsystem.theme.SwitchbackTheme
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.switchback.core.designsystem.theme.color
import app.switchback.core.designsystem.theme.label
import app.switchback.core.model.Difficulty

/** The floating search field, in the design system's look with a shadow so it lifts off the map. */
@Composable
internal fun SearchPill(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val focus = LocalFocusManager.current
    SwitchbackSearchBar(
        query = query,
        onQueryChange = onQueryChange,
        placeholder = "Search trails and places",
        onSearch = { focus.clearFocus() },
        modifier = modifier.shadow(6.dp, SwitchbackTheme.shapes.pill),
    )
}

/** Easy / Moderate / Hard toggles that limit the lines drawn on the map. */
@Composable
internal fun DifficultyChips(selected: Set<Difficulty>, onToggle: (Difficulty) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(Difficulty.entries, key = { it.name }) { difficulty ->
            val isSelected = difficulty in selected
            val container by animateColorAsState(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                label = "chip",
            )
            // Same look as SwitchbackFilterChip, but opaque when unselected so it reads over a map,
            // and with a difficulty-coloured dot that ties the chip to the lines it filters.
            FilterChip(
                selected = isSelected,
                onClick = { onToggle(difficulty) },
                shape = SwitchbackTheme.shapes.pill,
                label = { Text(difficulty.label, style = MaterialTheme.typography.labelLarge) },
                leadingIcon = { Box(Modifier.size(10.dp).clip(CircleShape).background(difficulty.color())) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = container,
                    selectedContainerColor = container,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    selectedBorderColor = Color.Transparent,
                ),
                elevation = FilterChipDefaults.filterChipElevation(elevation = 3.dp),
            )
        }
    }
}
