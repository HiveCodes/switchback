package app.switchback.feature.map

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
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

/** Easy / Moderate / Hard toggles that limit the lines drawn on the map, after an optional [leading] control. */
@Composable
internal fun DifficultyChips(
    selected: Set<Difficulty>,
    onToggle: (Difficulty) -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) item(key = "leading") { leading() }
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

internal const val RegionChipTag = "region-chip"
internal fun regionItemTag(region: String) = "region-item-$region"

/** "Marin and the Bay Area, California" -> "Marin and the Bay Area". */
internal fun regionShortName(region: String): String = region.substringBefore(',').trim()

/**
 * The region the map shows, as a chip that opens a menu of every region. The dataset spans
 * several continents, so the map frames one region at a time.
 */
@Composable
internal fun RegionChip(
    regions: List<String>,
    current: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        AssistChip(
            onClick = { expanded = true },
            enabled = regions.isNotEmpty(),
            shape = SwitchbackTheme.shapes.pill,
            label = {
                Text(
                    current?.let(::regionShortName) ?: "Regions",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 168.dp),
                )
            },
            leadingIcon = { Icon(Icons.Filled.Terrain, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null, modifier = Modifier.size(20.dp)) },
            colors = AssistChipDefaults.assistChipColors(
                containerColor = MaterialTheme.colorScheme.surface,
                labelColor = MaterialTheme.colorScheme.onSurface,
                trailingIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = MaterialTheme.colorScheme.outlineVariant),
            elevation = AssistChipDefaults.assistChipElevation(elevation = 3.dp),
            modifier = Modifier
                .testTag(RegionChipTag)
                .semantics { contentDescription = "Region: ${current ?: "none"}. Change region" },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = SwitchbackTheme.shapes.card,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            regions.forEach { region ->
                val isCurrent = region == current
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                regionShortName(region),
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                            region.substringAfter(',', "").trim().takeIf { it.isNotEmpty() }?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    },
                    leadingIcon = {
                        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                            if (isCurrent) Icon(Icons.Filled.Check, contentDescription = "Current region", tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    onClick = {
                        expanded = false
                        if (!isCurrent) onSelect(region)
                    },
                    modifier = Modifier.testTag(regionItemTag(region)),
                )
            }
        }
    }
}
