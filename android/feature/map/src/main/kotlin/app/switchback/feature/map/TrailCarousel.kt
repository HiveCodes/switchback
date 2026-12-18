package app.switchback.feature.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.switchback.core.designsystem.component.DifficultyBadge
import app.switchback.core.designsystem.component.TrailArt
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.Format
import app.switchback.core.model.Trail
import app.switchback.core.model.Units
import kotlin.math.absoluteValue

internal val CarouselHeight: Dp = 108.dp

internal const val CarouselTag = "trail-carousel"
internal fun cardTag(trailId: String) = "trail-card-$trailId"

/**
 * Swipeable preview cards, kept in step with the map: swiping selects the trail under the
 * centre card, and selecting a trail elsewhere (a tap on its line) scrolls the card into view.
 */
@Composable
internal fun TrailCarousel(
    trails: List<Trail>,
    distances: Map<String, Double>,
    selectedId: String?,
    units: Units,
    onSelect: (String?) -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pager = rememberPagerState { trails.size }
    val currentTrails by rememberUpdatedState(trails)
    val currentSelection by rememberUpdatedState(selectedId)

    // Map -> carousel. With no selection the carousel rests on its first card.
    LaunchedEffect(selectedId, trails.map { it.id }) {
        val index = trails.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
        if (pager.currentPage != index) {
            if (selectedId == null) pager.scrollToPage(index) else pager.animateScrollToPage(index)
        }
    }
    // Carousel -> map. Only a settled swipe selects, so scrolling past cards does not thrash the camera.
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { page ->
            val trail = currentTrails.getOrNull(page) ?: return@collect
            val untouched = currentSelection == null && page == 0
            if (trail.id != currentSelection && !untouched) onSelect(trail.id)
        }
    }

    HorizontalPager(
        state = pager,
        modifier = modifier.fillMaxSize().testTag(CarouselTag),
        contentPadding = PaddingValues(horizontal = 36.dp),
        pageSpacing = 10.dp,
        key = { trails[it].id },
    ) { page ->
        val trail = trails[page]
        MapTrailCard(
            trail = trail,
            units = units,
            distanceMeters = distances[trail.id],
            selected = trail.id == selectedId,
            onClick = { onOpen(trail.id) },
            modifier = Modifier.fillMaxSize().pageScale(pager, page),
        )
    }
}

/** Shrinks and fades the cards either side of the centre one. */
private fun Modifier.pageScale(pager: PagerState, page: Int) = graphicsLayer {
    val distance = pager.getOffsetDistanceInPages(page).absoluteValue.coerceIn(0f, 1f)
    val scale = 1f - 0.06f * distance
    scaleX = scale
    scaleY = scale
    alpha = 1f - 0.35f * distance
}

/** A compact trail summary: artwork, name, distance away and area, difficulty and headline stats. */
@Composable
internal fun MapTrailCard(
    trail: Trail,
    units: Units,
    selected: Boolean,
    onClick: () -> Unit,
    distanceMeters: Double? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.testTag(cardTag(trail.id)).semantics { this.selected = selected },
        shape = SwitchbackTheme.shapes.card,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = if (selected) 10.dp else 4.dp,
        border = if (selected) BorderStroke(2.dp, SwitchbackTheme.colors.trailLineSelected)
        else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TrailArt(trail.id, Modifier.size(84.dp).clip(SwitchbackTheme.shapes.tile))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(trail.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(distanceMeters?.let { Format.distance(it, units) + " away" }, trail.region).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    DifficultyBadge(trail.difficulty)
                    Text(
                        "${Format.distance(trail.lengthMeters, units)} · +${Format.elevation(trail.elevationGainMeters, units)}",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Shown in place of the carousel when the filters match nothing in this region. When another
 * region has matches ([elsewhere]) it offers to go there, otherwise to clear the filters.
 */
@Composable
internal fun NoMatches(
    hasFilter: Boolean,
    elsewhere: String?,
    onClear: () -> Unit,
    onShowRegion: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp),
        shape = SwitchbackTheme.shapes.card,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 4.dp,
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("No trails here", style = MaterialTheme.typography.titleMedium)
                Text(
                    elsewhere?.let { "Nothing here matches, but trails in ${regionShortName(it)} do." }
                        ?: "Nothing matches your search or filters.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            when {
                elsewhere != null -> TextButton(onClick = { onShowRegion(elsewhere) }) { Text("Show") }
                hasFilter -> TextButton(onClick = onClear) { Text("Clear") }
            }
        }
    }
}
