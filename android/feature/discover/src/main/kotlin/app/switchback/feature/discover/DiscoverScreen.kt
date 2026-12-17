package app.switchback.feature.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.switchback.core.designsystem.component.EmptyState
import app.switchback.core.designsystem.component.ContourBackground
import app.switchback.core.designsystem.component.SectionHeader
import app.switchback.core.designsystem.component.SecondaryButton
import app.switchback.core.designsystem.component.PrimaryButton
import app.switchback.core.designsystem.component.SwitchbackSearchBar
import app.switchback.core.designsystem.component.TrailCard
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.Format
import app.switchback.core.model.TrailResult

/** The Explore tab. Stateless: all data comes in through [state], all events leave through [actions]. */
@Composable
fun DiscoverScreen(
    state: DiscoverUiState,
    actions: DiscoverActions,
    modifier: Modifier = Modifier,
) {
    var showFilters by rememberSaveable { mutableStateOf(false) }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = SwitchbackTheme.spacing.lg),
    ) {
        item(key = "header") {
            Header(
                query = state.query,
                activeFilters = state.activeFilterCount,
                onQueryChange = actions.onQueryChange,
                onOpenFilters = { showFilters = true },
                onOpenSettings = actions.onOpenSettings,
            )
        }
        when {
            state.loading -> item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            state.isFiltering -> resultItems(state, actions)
            else -> homeItems(state, actions)
        }
    }
    }

    if (showFilters) {
        FilterSheet(
            filter = state.filter,
            bounds = state.bounds,
            tags = state.availableTags,
            units = state.units,
            nearestAvailable = state.nearestAvailable,
            resultCount = state.results.size,
            onChange = actions.onFilterChange,
            onClear = actions.onClearFilters,
            onDismiss = { showFilters = false },
        )
    }
}

@Composable
private fun Header(
    query: String,
    activeFilters: Int,
    onQueryChange: (String) -> Unit,
    onOpenFilters: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().clipToBounds()) {
    ContourBackground(Modifier.matchParentSize(), seed = "explore-header", animated = false)
    Box(
        Modifier.matchParentSize().background(
            androidx.compose.ui.graphics.Brush.verticalGradient(
                0.65f to androidx.compose.ui.graphics.Color.Transparent,
                1f to MaterialTheme.colorScheme.background,
            ),
        ),
    )
    Column(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(top = 8.dp)) {
                Text(
                    "Switchback",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    "Where to next?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onBackground)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SwitchbackSearchBar(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = "Search trails or places",
                modifier = Modifier.weight(1f).testTag("search"),
            )
            FilterButton(activeFilters, onOpenFilters)
        }
    }
    }
}

@Composable
private fun FilterButton(activeFilters: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .size(52.dp)
            .semantics {
                contentDescription = "Filters"
                if (activeFilters > 0) stateDescription = "$activeFilters active"
            }
            .testTag("filter-button"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            BadgedBox(
                badge = {
                    if (activeFilters > 0) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                        ) { Text("$activeFilters") }
                    }
                },
            ) {
                Icon(Icons.Filled.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.resultItems(
    state: DiscoverUiState,
    actions: DiscoverActions,
) {
    item(key = "result-bar") {
        Column {
            if (state.searching) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val n = state.results.size
                Text(
                    if (n == 1) "1 trail" else "$n trails",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).testTag("result-count"),
                )
                TextButton(onClick = actions.onClearAll) { Text("Clear all") }
            }
        }
    }
    if (state.results.isEmpty() && !state.searching) {
        item(key = "no-results") {
            EmptyState(
                icon = Icons.Outlined.SearchOff,
                title = "No trails match",
                message = "Try a shorter search or loosen a filter.",
                modifier = Modifier.fillMaxWidth(),
                action = { PrimaryButton("Clear all", actions.onClearAll) },
            )
        }
    } else {
        items(state.results, key = { it.trail.id }) { result ->
            TrailCard(
                trail = result.trail,
                units = state.units,
                saved = result.trail.id in state.savedIds,
                onClick = { actions.onTrailClick(result.trail.id) },
                onToggleSaved = { actions.onToggleSaved(result.trail.id) },
                distanceMeters = result.distanceMeters,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.homeItems(
    state: DiscoverUiState,
    actions: DiscoverActions,
) {
    item(key = "location") { LocationBlock(state, actions) }
    if (state.nearby.isNotEmpty()) {
        item(key = "near-you") {
            Carousel("Near you", state.nearby, state, actions)
        }
    }
    items(state.sections, key = { it.key }) { section ->
        Carousel(section.title, section.trails, state, actions)
    }
    if (state.totalTrails == 0) {
        item(key = "empty") {
            EmptyState(
                icon = Icons.Outlined.Landscape,
                title = "No trails yet",
                message = "There is nothing to show right now. Check back after the next update.",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Carousel(title: String, trails: List<TrailResult>, state: DiscoverUiState, actions: DiscoverActions) {
    Column {
        SectionHeader(title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(trails, key = { it.trail.id }) { result ->
                TrailCard(
                    trail = result.trail,
                    units = state.units,
                    saved = result.trail.id in state.savedIds,
                    onClick = { actions.onTrailClick(result.trail.id) },
                    onToggleSaved = { actions.onToggleSaved(result.trail.id) },
                    distanceMeters = result.distanceMeters,
                    modifier = Modifier.width(280.dp),
                )
            }
        }
    }
}

@Composable
private fun LocationBlock(state: DiscoverUiState, actions: DiscoverActions) {
    when (state.locationStatus) {
        LocationStatus.PERMISSION_NEEDED -> InfoCard(
            title = "See what is near you",
            message = "Allow location to find trails close by and how far away each one is. " +
                "Your position stays on your phone.",
            actionLabel = "Enable location",
            onAction = actions.onEnableLocation,
            modifier = Modifier.testTag("location-card"),
        )
        LocationStatus.LOCATING -> Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Text("Finding trails near you...", style = MaterialTheme.typography.bodyMedium)
        }
        LocationStatus.UNAVAILABLE -> InfoCard(
            title = "Could not find you",
            message = "Make sure location is switched on, then try again. Meanwhile, here are some picks.",
            actionLabel = "Try again",
            onAction = actions.onEnableLocation,
        )
        LocationStatus.AVAILABLE -> if (state.nearby.isEmpty() && state.totalTrails > 0) {
            val radius = Format.distance(DiscoverViewModel.NEARBY_RADIUS_METERS, state.units)
            Text(
                "No trails within $radius of you yet. Here are some places worth the trip.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            )
        }
    }
}

@Composable
private fun InfoCard(
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier
            .fillMaxWidth()
            .padding(16.dp)
            .background(primary.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(44.dp).background(primary.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.MyLocation, contentDescription = null, tint = primary)
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
            )
            Spacer(Modifier.height(2.dp))
            SecondaryButton(actionLabel, onAction)
        }
    }
}
