package app.switchback.feature.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.switchback.core.designsystem.component.PrimaryButton
import app.switchback.core.designsystem.component.SwitchbackFilterChip
import app.switchback.core.designsystem.theme.SwitchbackTheme
import androidx.compose.ui.draw.alpha
import app.switchback.core.designsystem.theme.color
import app.switchback.core.designsystem.theme.label
import app.switchback.core.model.Difficulty
import app.switchback.core.model.Format
import app.switchback.core.model.RouteType
import app.switchback.core.model.Units

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FilterSheet(
    filter: FilterState,
    bounds: FilterBounds,
    tags: List<String>,
    units: Units,
    nearestAvailable: Boolean,
    resultCount: Int,
    onChange: (FilterState) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        FilterSheetContent(filter, bounds, tags, units, nearestAvailable, resultCount, onChange, onClear, onDismiss)
    }
}

/** The body of the filter sheet, separate from the sheet window so it can be screenshot-tested. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FilterSheetContent(
    filter: FilterState,
    bounds: FilterBounds,
    tags: List<String>,
    units: Units,
    nearestAvailable: Boolean,
    resultCount: Int,
    onChange: (FilterState) -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Filters", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = onClear, enabled = filter.activeCount > 0) { Text("Clear all") }
        }
        Column(
            Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Group("Sort by") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SortOption.entries.forEach { option ->
                        val enabled = option != SortOption.NEAREST || nearestAvailable
                        SwitchbackFilterChip(
                            selected = filter.sort == option,
                            onClick = { if (enabled) onChange(filter.copy(sort = option)) },
                            label = option.label,
                            modifier = Modifier.alpha(if (enabled) 1f else 0.4f),
                        )
                    }
                }
                if (!nearestAvailable) {
                    Hint("Turn on location to sort by distance.")
                }
            }

            Group("Difficulty") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Difficulty.entries.forEach { difficulty ->
                        val selected = difficulty in filter.difficulties
                        val color = difficulty.color()
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onChange(
                                    filter.copy(
                                        difficulties = if (selected) filter.difficulties - difficulty else filter.difficulties + difficulty,
                                    ),
                                )
                            },
                            shape = SwitchbackTheme.shapes.pill,
                            label = { Text(difficulty.label, style = MaterialTheme.typography.labelLarge) },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            } else {
                                null
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = color,
                                selectedLabelColor = MaterialTheme.colorScheme.surface,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.surface,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = color.copy(alpha = 0.7f),
                                selectedBorderColor = color,
                            ),
                        )
                    }
                }
            }

            Group("Length", value = lengthLabel(filter, bounds, units)) {
                val low = (filter.minLengthMeters ?: 0.0).toFloat()
                val high = (filter.maxLengthMeters ?: bounds.maxLengthMeters).toFloat()
                RangeSlider(
                    value = low..high,
                    onValueChange = { range ->
                        onChange(
                            filter.copy(
                                minLengthMeters = range.start.toDouble(),
                                maxLengthMeters = range.endInclusive.toDouble(),
                            ),
                        )
                    },
                    valueRange = 0f..bounds.maxLengthMeters.toFloat(),
                    colors = sliderColors(),
                    modifier = Modifier.testTag("length-slider"),
                )
            }

            Group("Max elevation gain", value = filter.maxGainMeters?.let { "Up to " + Format.elevation(it, units) } ?: "Any") {
                Slider(
                    value = (filter.maxGainMeters ?: bounds.maxGainMeters).toFloat(),
                    onValueChange = { onChange(filter.copy(maxGainMeters = it.toDouble())) },
                    valueRange = 0f..bounds.maxGainMeters.toFloat(),
                    colors = sliderColors(),
                    modifier = Modifier.testTag("gain-slider"),
                )
            }

            Group("Route type") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RouteType.entries.forEach { type ->
                        val selected = type in filter.routeTypes
                        SwitchbackFilterChip(
                            selected = selected,
                            onClick = {
                                onChange(filter.copy(routeTypes = if (selected) filter.routeTypes - type else filter.routeTypes + type))
                            },
                            label = type.label,
                        )
                    }
                }
            }

            if (tags.isNotEmpty()) {
                Group("Features") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        tags.forEach { tag ->
                            val selected = tag in filter.tags
                            SwitchbackFilterChip(
                                selected = selected,
                                onClick = { onChange(filter.copy(tags = if (selected) filter.tags - tag else filter.tags + tag)) },
                                label = tagLabel(tag),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        PrimaryButton(
            text = when (resultCount) {
                0 -> "No trails match"
                1 -> "Show 1 trail"
                else -> "Show $resultCount trails"
            },
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp).testTag("show-results"),
        )
    }
}

@Composable
private fun Group(title: String, value: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (value != null) {
                Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
        content()
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
}

private fun lengthLabel(filter: FilterState, bounds: FilterBounds, units: Units): String {
    val min = filter.minLengthMeters
    val max = filter.maxLengthMeters
    return when {
        min == null && max == null -> "Any"
        min == null -> "Up to " + Format.distance(max!!, units)
        max == null -> Format.distance(min, units) + " or more"
        else -> Format.distance(min, units) + " to " + Format.distance(max, units)
    }
}

internal val RouteType.label: String
    get() = when (this) {
        RouteType.LOOP -> "Loop"
        RouteType.OUT_AND_BACK -> "Out and back"
        RouteType.POINT_TO_POINT -> "Point to point"
    }

internal fun tagLabel(tag: String): String = tag.replace('-', ' ').replaceFirstChar { it.uppercase() }

@Composable
private fun sliderColors() = SliderDefaults.colors(
    thumbColor = MaterialTheme.colorScheme.primary,
    activeTrackColor = MaterialTheme.colorScheme.primary,
    inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
    inactiveTickColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
)
