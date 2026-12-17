package app.switchback.feature.settings

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.TrailRepository

/** Theme, units, data attribution and open-source licences. */
@Composable
fun SettingsRoute(
    preferences: PreferencesRepository,
    trails: TrailRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = viewModel { SettingsViewModel(preferences, trails) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    SettingsScreen(
        state = state.copy(versionName = remember { context.versionName() }),
        callbacks = SettingsCallbacks(
            onBack = onBack,
            onThemeMode = viewModel::setThemeMode,
            onUnits = viewModel::setUnits,
            onOpenLink = { runCatching { uriHandler.openUri(it) } },
        ),
        modifier = modifier,
    )
}

private fun Context.versionName(): String =
    try {
        packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
    } catch (_: PackageManager.NameNotFoundException) {
        ""
    }
