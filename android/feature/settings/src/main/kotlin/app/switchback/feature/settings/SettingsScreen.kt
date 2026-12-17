package app.switchback.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.switchback.core.designsystem.component.SwitchbackLogo
import app.switchback.core.designsystem.component.SwitchbackTopAppBar
import app.switchback.core.designsystem.theme.SwitchbackTheme
import app.switchback.core.model.ThemeMode
import app.switchback.core.model.Units

internal const val RepoUrl = "https://github.com/HiveCodes/switchback"
internal const val MapAttribution = "Map tiles © OpenFreeMap, © OpenMapTiles, data © OpenStreetMap contributors."
internal const val LicenceText = "Switchback is open source under the MIT licence."

data class SettingsCallbacks(
    val onBack: () -> Unit = {},
    val onThemeMode: (ThemeMode) -> Unit = {},
    val onUnits: (Units) -> Unit = {},
    val onOpenLink: (String) -> Unit = {},
)

@Composable
fun SettingsScreen(state: SettingsUiState, callbacks: SettingsCallbacks, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SwitchbackTopAppBar("Settings", onBack = callbacks.onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Group("Appearance") {
                Labeled("Theme") {
                    Segmented(
                        options = listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark"),
                        selected = state.themeMode,
                        onSelect = callbacks.onThemeMode,
                    )
                }
            }
            Group("Units") {
                Labeled("Distance and elevation") {
                    Segmented(
                        options = listOf(Units.METRIC to "Metric", Units.IMPERIAL to "Imperial"),
                        selected = state.units,
                        onSelect = callbacks.onUnits,
                    )
                }
            }
            Group("About") {
                Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SwitchbackLogo(Modifier.size(36.dp))
                    Column {
                        Text("Switchback", style = MaterialTheme.typography.titleLarge)
                        if (state.versionName.isNotEmpty()) {
                            Text("Version ${state.versionName}", style = SwitchbackTheme.stats.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Info("Trail data", state.dataAttribution.ifEmpty { "Loading…" })
                Info("Maps", MapAttribution)
                Info("Licence", LicenceText)
                LinkRow("Source code on GitHub", RepoUrl) { callbacks.onOpenLink(RepoUrl) }
            }
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 4.dp))
        Surface(Modifier.fillMaxWidth(), shape = SwitchbackTheme.shapes.card, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { content() }
        }
    }
}

@Composable
private fun Labeled(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        content()
    }
}

@Composable
private fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                label = { Text(label, style = MaterialTheme.typography.labelLarge) },
            )
        }
    }
}

@Composable
private fun Info(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun LinkRow(title: String, url: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text(url.removePrefix("https://"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, tint = MaterialTheme.colorScheme.primary)
    }
}
