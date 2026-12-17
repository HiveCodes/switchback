package app.switchback.feature.map

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.outlined.LocationSearching
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.switchback.core.map.TrailMap
import app.switchback.core.model.Difficulty

/** What the Map screen can ask of its caller. */
data class MapCallbacks(
    val onQueryChange: (String) -> Unit = {},
    val onToggleDifficulty: (Difficulty) -> Unit = {},
    val onClearFilters: () -> Unit = {},
    /** Show another region's trails. */
    val onSelectRegion: (String) -> Unit = {},
    /** Select a trail (null clears the selection). Selecting flies the map to it. */
    val onSelectTrail: (String?) -> Unit = {},
    /** Open a trail's detail screen. */
    val onOpenTrail: (String) -> Unit = {},
    val onLocate: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
)

/**
 * The Map tab's content: a full-bleed map of one region under floating search, region and filter controls, a "my
 * location" button, and a carousel of trail cards. Stateless so it can be previewed and tested.
 */
@Composable
fun MapScreen(
    state: MapUiState,
    callbacks: MapCallbacks,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val snackbar = remember { SnackbarHostState() }
    // The map frames its trails in the space the floating controls leave free.
    var topControls by remember { mutableStateOf(0.dp) }
    var bottomControls by remember { mutableStateOf(0.dp) }
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TrailMap(
            trails = state.trails,
            modifier = Modifier.fillMaxSize(),
            selectedTrailId = state.selectedTrailId,
            onTrailClick = callbacks.onSelectTrail,
            onMapClick = { callbacks.onSelectTrail(null) },
            myLocation = state.myLocation,
            focusLocationToken = state.locateRequests,
            contentPadding = PaddingValues(top = topControls, bottom = bottomControls),
        )

        // Keeps the status bar legible over the map without a hard edge.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background.copy(alpha = 0.7f), Color.Transparent))),
        )

        Column(
            Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 8.dp)
                .onSizeChanged { topControls = with(density) { it.height.toDp() } + statusBar + 12.dp },
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SearchPill(state.query, callbacks.onQueryChange, Modifier.padding(horizontal = 16.dp))
            DifficultyChips(state.difficulties, callbacks.onToggleDifficulty) {
                RegionChip(state.regions, state.region, callbacks.onSelectRegion)
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .onSizeChanged { bottomControls = with(density) { it.height.toDp() } + 12.dp },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LocateButton(
                active = state.locationEnabled && state.myLocation != null,
                onClick = callbacks.onLocate,
                modifier = Modifier.align(Alignment.End).padding(end = 16.dp),
            )
            CarouselArea(state, callbacks)
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = bottomControls + 8.dp))
    }

    val message = state.message?.let { messageText(it) }
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            callbacks.onMessageShown()
        }
    }
}

private fun messageText(message: MapMessage) = when (message) {
    MapMessage.LocationPermissionDenied -> "Allow location access to see where you are on the map."
    MapMessage.LocationOff -> "Turn on location in your device settings to see where you are."
}

@Composable
private fun LocateButton(active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.primary,
    ) {
        Icon(
            if (active) Icons.Filled.MyLocation else Icons.Outlined.LocationSearching,
            contentDescription = "Show my location",
        )
    }
}

/** The carousel, or a notice when nothing matches, swapped with a slide and fade. */
@Composable
private fun CarouselArea(state: MapUiState, callbacks: MapCallbacks) {
    Box(Modifier.fillMaxWidth().height(CarouselHeight)) {
        AnimatedVisibility(
            visible = state.trails.isNotEmpty(),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            TrailCarousel(state.trails, state.distances, state.selectedTrailId, state.units, callbacks.onSelectTrail, callbacks.onOpenTrail)
        }
        AnimatedVisibility(
            visible = state.trails.isEmpty() && !state.isLoading,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut(),
        ) {
            NoMatches(state.hasActiveFilter, state.matchesElsewhere, callbacks.onClearFilters, callbacks.onSelectRegion)
        }
    }
}
