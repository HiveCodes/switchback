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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.map.TrailMap
import app.switchback.core.model.Format
import app.switchback.core.model.Units

enum class LocationPermission {
    Granted,

    /** Not asked yet: explain why the app wants location first. */
    NotAsked,

    /** The user said no: point them to the system settings. */
    Denied,
}

data class RecordCallbacks(
    val onStart: () -> Unit = {},
    val onSimulate: () -> Unit = {},
    val onPause: () -> Unit = {},
    val onResume: () -> Unit = {},
    val onFinish: () -> Unit = {},
    val onDismissFinishRequest: () -> Unit = {},
    val onDiscard: () -> Unit = {},
    val onRequestPermission: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onDismissNotice: () -> Unit = {},
)

object RecordTags {
    const val START = "record_start"
    const val SIMULATE = "record_simulate"
    const val PAUSE = "record_pause"
    const val RESUME = "record_resume"
    const val FINISH = "record_finish"
    const val FINISH_CONFIRM = "record_finish_confirm"
    const val ELAPSED = "record_elapsed"
}

/** Stateless record screen: idle, recording and paused. */
@Composable
fun RecordScreen(
    state: RecordUiState,
    permission: LocationPermission,
    callbacks: RecordCallbacks,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (state.phase == RecorderStatus.Idle) {
            IdleContent(state, permission, callbacks)
        } else {
            ActiveContent(state, callbacks)
        }
        state.notice?.let { notice ->
            AlertDialog(
                onDismissRequest = callbacks.onDismissNotice,
                confirmButton = { TextButton(onClick = callbacks.onDismissNotice) { Text("OK") } },
                text = { Text(notice) },
            )
        }
    }
}

@Composable
private fun IdleContent(state: RecordUiState, permission: LocationPermission, callbacks: RecordCallbacks) {
    val trail = state.trail
    Column(Modifier.fillMaxSize()) {
        if (trail != null) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                TrailMap(
                    trails = listOf(trail),
                    selectedTrailId = trail.id,
                    modifier = Modifier.fillMaxSize(),
                    fitToTrails = true,
                    interactive = false,
                )
                Surface(
                    modifier = Modifier.statusBarsPadding().padding(16.dp).align(Alignment.TopStart),
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shadowElevation = 2.dp,
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Route, contentDescription = null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            "Following ${trail.name}",
                            Modifier.padding(start = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        } else {
            Column(
                Modifier.weight(1f).fillMaxWidth().statusBarsPadding().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Filled.Terrain, contentDescription = null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                Text("Ready when you are", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Start a free hike and Switchback records your route, distance, climb and pace. Pick a trail from Explore to follow it on the map.",
                    Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (trail != null) {
                Text(
                    listOf(
                        Format.distance(trail.lengthMeters, state.units),
                        "+" + Format.elevation(trail.elevationGainMeters, state.units),
                        Format.duration(trail.estimatedMinutes),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            when (permission) {
                LocationPermission.Granted -> {
                    StartButton(onClick = callbacks.onStart)
                    if (state.simulateAvailable) {
                        OutlinedButton(onClick = callbacks.onSimulate, modifier = Modifier.testTag(RecordTags.SIMULATE)) {
                            Text("Simulate walk (debug)")
                        }
                    }
                }
                LocationPermission.NotAsked -> PermissionCard(
                    icon = Icons.Filled.MyLocation,
                    title = "Allow location to record",
                    message = "Switchback uses your phone's GPS to draw your route and measure distance, climb and pace. " +
                        "It only records while a hike is running, and your tracks stay on this device.",
                    primaryLabel = "Allow location",
                    onPrimary = callbacks.onRequestPermission,
                )
                LocationPermission.Denied -> PermissionCard(
                    icon = Icons.Filled.LocationOff,
                    title = "Location is turned off",
                    message = "Recording needs precise location. Open the app settings, choose Permissions, then Location, and allow precise location.",
                    primaryLabel = "Open app settings",
                    onPrimary = callbacks.onOpenSettings,
                    secondaryLabel = "Try again",
                    onSecondary = callbacks.onRequestPermission,
                )
            }
        }
    }
}

@Composable
private fun StartButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.size(132.dp).testTag(RecordTags.START),
        shape = CircleShape,
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, Modifier.size(40.dp))
            Text("Start", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun PermissionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {},
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleMedium)
            }
            Text(message, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onPrimary) { Text(primaryLabel) }
                if (secondaryLabel != null) TextButton(onClick = onSecondary) { Text(secondaryLabel) }
            }
        }
    }
}

@Composable
private fun ActiveContent(state: RecordUiState, callbacks: RecordCallbacks) {
    val paused = state.phase == RecorderStatus.Paused
    var confirmFinish by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            TrailMap(
                trails = listOfNotNull(state.trail),
                selectedTrailId = state.trail?.id,
                modifier = Modifier.fillMaxSize(),
                track = state.track,
                myLocation = state.myLocation,
                fitToTrails = state.myLocation == null,
            )
            Column(Modifier.statusBarsPadding().padding(16.dp).align(Alignment.TopStart), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusChip(paused)
                state.trail?.let { trail ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        shadowElevation = 2.dp,
                    ) {
                        Text("Following ${trail.name}", Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 12.dp,
        ) {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Elapsed", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    Format.durationMillis(state.stats.elapsedMillis),
                    modifier = Modifier.testTag(RecordTags.ELAPSED),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (paused) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    LiveStat("Distance", Format.distance(state.stats.distanceMeters, state.units))
                    LiveStat("Climb", "+" + Format.elevation(state.stats.elevationGainMeters, state.units))
                    LiveStat("Pace", Pace.format(state.stats.currentPaceSecPerKm, state.units))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (paused) {
                        Button(
                            onClick = callbacks.onResume,
                            modifier = Modifier.weight(1f).height(56.dp).testTag(RecordTags.RESUME),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Text("Resume", Modifier.padding(start = 8.dp))
                        }
                    } else {
                        FilledTonalButton(
                            onClick = callbacks.onPause,
                            modifier = Modifier.weight(1f).height(56.dp).testTag(RecordTags.PAUSE),
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = null)
                            Text("Pause", Modifier.padding(start = 8.dp))
                        }
                    }
                    Button(
                        onClick = { confirmFinish = true },
                        modifier = Modifier.weight(1f).height(56.dp).testTag(RecordTags.FINISH),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SwitchbackTheme.colors.recording,
                            contentColor = MaterialTheme.colorScheme.surface,
                        ),
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Text("Finish", Modifier.padding(start = 8.dp))
                    }
                }
                TextButton(onClick = { confirmDiscard = true }) {
                    Text("Discard hike", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (confirmFinish || state.finishRequested) {
        AlertDialog(
            onDismissRequest = {
                confirmFinish = false
                callbacks.onDismissFinishRequest()
            },
            title = { Text("Finish this hike?") },
            text = { Text("It will be saved to your history with ${Format.distance(state.stats.distanceMeters, state.units)} in ${Format.durationMillis(state.stats.elapsedMillis)}.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmFinish = false
                        callbacks.onFinish()
                    },
                    modifier = Modifier.testTag(RecordTags.FINISH_CONFIRM),
                ) { Text("Finish and save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmFinish = false
                    callbacks.onDismissFinishRequest()
                }) { Text("Keep going") }
            },
        )
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard this hike?") },
            text = { Text("The recorded track will be deleted and can't be brought back.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    callbacks.onDiscard()
                }) { Text("Discard", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun StatusChip(paused: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shadowElevation = 2.dp,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(10.dp).background(
                    if (paused) MaterialTheme.colorScheme.outline else SwitchbackTheme.colors.recording,
                    CircleShape,
                ),
            )
            Text(if (paused) "Paused" else "Recording", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun LiveStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold),
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
