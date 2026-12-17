package app.switchback.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.designsystem.component.ComingSoon

/** Theme, units, data attribution and open-source licences. */
@Composable
fun SettingsRoute(
    preferences: PreferencesRepository,
    trails: TrailRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) = ComingSoon("Settings", modifier)
