package app.switchback.feature.saved

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Hiking
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.switchback.core.designsystem.component.EmptyState
import app.switchback.core.designsystem.component.SecondaryButton
import app.switchback.core.designsystem.component.TrailCard
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.Format
import app.switchback.core.model.TrackPoint
import app.switchback.core.model.Units
import kotlin.math.cos

enum class SavedTab(val title: String) { Saved("Saved"), History("History") }

data class SavedCallbacks(
    val onTabChange: (SavedTab) -> Unit = {},
    val onTrailClick: (String) -> Unit = {},
    val onUnsave: (String) -> Unit = {},
    val onHikeClick: (String) -> Unit = {},
    val onExploreClick: (() -> Unit)? = null,
    val onRecordClick: (() -> Unit)? = null,
)

/** Stateless Saved tab: saved trails and the history of recorded hikes. */
@Composable
fun SavedScreen(
    state: SavedUiState,
    tab: SavedTab,
    callbacks: SavedCallbacks,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
      Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Text(
                "Saved",
                Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            TabRow(selectedTabIndex = tab.ordinal, containerColor = MaterialTheme.colorScheme.background) {
                SavedTab.entries.forEach { entry ->
                    Tab(
                        selected = entry == tab,
                        onClick = { callbacks.onTabChange(entry) },
                        modifier = Modifier.testTag("tab_${entry.name}"),
                        text = {
                            val count = if (entry == SavedTab.Saved) state.savedTrails.size else state.totals.hikeCount
                            Text(if (count > 0) "${entry.title} · $count" else entry.title)
                        },
                    )
                }
            }
            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                tab == SavedTab.Saved -> SavedList(state, callbacks)
                else -> HistoryList(state, callbacks)
            }
        }
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
    }
}

@Composable
private fun SavedList(state: SavedUiState, callbacks: SavedCallbacks) {
    if (state.savedTrails.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Filled.Bookmarks,
                title = "No saved trails yet",
                message = "Browse Explore and tap the bookmark on any trail you want to come back to. It will wait for you here.",
                action = callbacks.onExploreClick?.let { onClick -> @Composable { SecondaryButton("Explore trails", onClick) } },
            )
        }
        return
    }
    LazyColumn(
        Modifier.fillMaxSize().testTag("saved_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(state.savedTrails, key = { it.id }) { trail ->
            TrailCard(
                trail = trail,
                units = state.units,
                saved = true,
                onClick = { callbacks.onTrailClick(trail.id) },
                onToggleSaved = { callbacks.onUnsave(trail.id) },
            )
        }
    }
}

@Composable
private fun HistoryList(state: SavedUiState, callbacks: SavedCallbacks) {
    if (state.groups.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Filled.Hiking,
                title = "No hikes recorded yet",
                message = "Head to the Record tab and tap Start. Your finished hikes, with their routes, will collect here.",
                action = callbacks.onRecordClick?.let { onClick -> @Composable { SecondaryButton("Record a hike", onClick) } },
            )
        }
        return
    }
    LazyColumn(
        Modifier.fillMaxSize().testTag("history_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "totals") { TotalsCard(state.totals, state.units) }
        state.groups.forEach { group ->
            item(key = "header-${group.title}") {
                Text(
                    group.title,
                    Modifier.padding(top = 12.dp, bottom = 2.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(group.hikes, key = { it.hike.id }) { row ->
                HikeRowCard(row, state.units, onClick = { callbacks.onHikeClick(row.hike.id) })
            }
        }
    }
}

@Composable
private fun TotalsCard(totals: LifetimeTotals, units: Units) {
    Card(
        Modifier.fillMaxWidth(),
        shape = SwitchbackTheme.shapes.card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Lifetime",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Total("Hikes", totals.hikeCount.toString())
                Total("Distance", Format.distance(totals.distanceMeters, units))
                Total("Time", Format.durationMillis(totals.movingMillis))
                Total("Climb", "+" + Format.elevation(totals.elevationGainMeters, units))
            }
        }
    }
}

@Composable
private fun Total(label: String, value: String) {
    Column {
        Text(
            value,
            style = SwitchbackTheme.stats.medium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
private fun HikeRowCard(row: HikeRow, units: Units, onClick: () -> Unit) {
    val hike = row.hike
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = SwitchbackTheme.shapes.tile,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TrackThumbnail(hike.points, Modifier.size(72.dp))
            Column(Modifier.padding(start = 14.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(hike.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(row.dateText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    listOf(
                        Format.distance(hike.distanceMeters, units),
                        Format.durationMillis(hike.movingMillis),
                        "+" + Format.elevation(hike.elevationGainMeters, units),
                    ).joinToString(" · "),
                    style = SwitchbackTheme.stats.small,
                )
            }
        }
    }
}

/** A small drawing of the recorded route: the track scaled to fit, start marked with a dot. */
@Composable
fun TrackThumbnail(points: List<TrackPoint>, modifier: Modifier = Modifier) {
    val lineColor = SwitchbackTheme.colors.trailLineSelected
    val startColor = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.surfaceVariant
    val normalized = remember(points) { normalizeTrack(points) }
    Canvas(modifier.clip(RoundedCornerShape(12.dp)).background(background)) {
        if (normalized.size < 2) return@Canvas
        val pad = 10.dp.toPx()
        val w = size.width - 2 * pad
        val h = size.height - 2 * pad
        fun at(p: Offset) = Offset(pad + p.x * w, pad + p.y * h)
        val path = Path().apply {
            normalized.forEachIndexed { i, p -> at(p).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
        }
        drawPath(path, lineColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(startColor, radius = 3.5.dp.toPx(), center = at(normalized.first()))
    }
}

/**
 * Maps a track into the unit square, keeping its aspect ratio and centring it. At most
 * [maxPoints] points are kept so long hikes stay cheap to draw. y grows downward (north is up).
 */
fun normalizeTrack(points: List<TrackPoint>, maxPoints: Int = 100): List<Offset> {
    if (points.size < 2) return emptyList()
    val step = (points.size.toDouble() / maxPoints).coerceAtLeast(1.0)
    val sampled = buildList {
        var i = 0.0
        while (i < points.size) {
            add(points[i.toInt()])
            i += step
        }
        if (last() !== points.last()) add(points.last())
    }
    val meanLat = Math.toRadians(sampled.map { it.lat }.average())
    val xs = sampled.map { it.lng * cos(meanLat) }
    val ys = sampled.map { -it.lat }
    val minX = xs.min()
    val minY = ys.min()
    val span = maxOf(xs.max() - minX, ys.max() - minY).coerceAtLeast(1e-9)
    val offsetX = (1.0 - (xs.max() - minX) / span) / 2
    val offsetY = (1.0 - (ys.max() - minY) / span) / 2
    return sampled.indices.map { i ->
        Offset(((xs[i] - minX) / span + offsetX).toFloat(), ((ys[i] - minY) / span + offsetY).toFloat())
    }
}
