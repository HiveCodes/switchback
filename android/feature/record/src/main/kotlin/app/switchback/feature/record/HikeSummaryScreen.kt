package app.switchback.feature.record

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.switchback.core.designsystem.component.EmptyState
import app.switchback.core.designsystem.component.PrimaryButton
import app.switchback.core.designsystem.component.SecondaryButton
import app.switchback.core.designsystem.component.StatGrid
import app.switchback.core.designsystem.component.StatItem
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.designsystem.component.SectionHeader
import app.switchback.core.map.TrailMap
import app.switchback.core.model.Format
import app.switchback.core.designsystem.component.ElevationChart

data class SummaryCallbacks(
    val onBack: () -> Unit = {},
    val onRename: (String) -> Unit = {},
    val onDelete: () -> Unit = {},
    val onShare: () -> Unit = {},
)

/** Stateless summary of a finished hike. */
@Composable
fun HikeSummaryScreen(
    state: SummaryUiState,
    callbacks: SummaryCallbacks,
    modifier: Modifier = Modifier,
) {
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
      Box(Modifier.fillMaxSize()) {
        when (state) {
            SummaryUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            SummaryUiState.NotFound -> {
                EmptyState(
                    icon = Icons.Filled.Route,
                    title = "Hike not found",
                    message = "This hike is no longer in your history.",
                    modifier = Modifier.align(Alignment.Center),
                    action = { TextButton(onClick = callbacks.onBack) { Text("Go back") } },
                )
            }
            is SummaryUiState.Content -> SummaryContent(state, callbacks)
        }
    }
    }
}

@Composable
private fun SummaryContent(state: SummaryUiState.Content, callbacks: SummaryCallbacks) {
    val hike = state.hike
    var renaming by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(300.dp)) {
            TrailMap(
                trails = listOfNotNull(state.trail),
                selectedTrailId = state.trail?.id,
                modifier = Modifier.fillMaxSize(),
                track = state.track,
                fitToTrails = true,
                interactive = false,
            )
            Surface(
                modifier = Modifier.statusBarsPadding().padding(12.dp).align(Alignment.TopStart),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shadowElevation = 2.dp,
            ) {
                IconButton(onClick = callbacks.onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        }

        // Celebration banner overlapping the map.
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp),
            shape = SwitchbackTheme.shapes.card,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.padding(start = 16.dp)) {
                    Text("Hike complete", style = MaterialTheme.typography.labelLarge)
                    Text(hike.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(state.dateText, style = MaterialTheme.typography.bodyMedium)
                    state.trail?.let {
                        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Route, contentDescription = null, Modifier.size(16.dp))
                            Text("Followed ${it.name}", Modifier.padding(start = 6.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        Column(Modifier.padding(horizontal = 16.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column {
                Text("Distance", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    Format.distance(hike.distanceMeters, state.units),
                    modifier = Modifier.testTag("summary_distance"),
                    style = SwitchbackTheme.stats.hero,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            StatGrid(
                listOf(
                    StatItem("Moving time", Format.durationMillis(hike.movingMillis), Icons.Filled.Timer),
                    StatItem("Total time", Format.durationMillis(state.totalMillis), Icons.Filled.HourglassBottom),
                    StatItem("Climb", "+" + Format.elevation(hike.elevationGainMeters, state.units), Icons.Filled.Landscape),
                    StatItem("Average pace", Pace.format(state.averagePaceSecPerKm, state.units), Icons.Filled.Speed),
                ),
            )
        }

        if (state.elevation.size >= 2) {
            SectionHeader("Elevation")
            ElevationChart(
                samples = state.elevation,
                units = state.units,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrimaryButton("Share summary", callbacks.onShare, Modifier.fillMaxWidth().height(52.dp), icon = Icons.Filled.Share)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Rename", { renaming = true }, Modifier.weight(1f), icon = Icons.Filled.Edit)
                SecondaryButton("Delete", { confirmDelete = true }, Modifier.weight(1f), icon = Icons.Filled.Delete)
            }
        }
    }

    if (renaming) {
        var draft by rememberSaveable { mutableStateOf(hike.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Rename hike") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    label = { Text("Name") },
                )
            },
            confirmButton = {
                TextButton(
                    enabled = draft.isNotBlank(),
                    onClick = {
                        renaming = false
                        callbacks.onRename(draft)
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this hike?") },
            text = { Text("\"${hike.name}\" and its track will be removed from your history. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    callbacks.onDelete()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

