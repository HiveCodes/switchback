package app.switchback.feature.discover

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.SavedTrailsRepository
import app.switchback.core.data.TrailRepository

/** Explore tab: nearby trails, search and filters. */
@Composable
fun DiscoverRoute(
    trails: TrailRepository,
    saved: SavedTrailsRepository,
    preferences: PreferencesRepository,
    onTrailClick: (trailId: String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val viewModel = viewModel { DiscoverViewModel(trails, saved, preferences, SystemLocationSource(context)) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.onLocationPermission(context.hasLocationPermission()) }
    // The user may change the permission in system settings and come back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onLocationPermission(context.hasLocationPermission())
    }

    val currentOnTrailClick by rememberUpdatedState(onTrailClick)
    val currentOnOpenSettings by rememberUpdatedState(onOpenSettings)
    val actions = remember(viewModel, permissionLauncher) {
        DiscoverActions(
            onQueryChange = viewModel::onQueryChange,
            onFilterChange = viewModel::onFilterChange,
            onClearFilters = viewModel::onClearFilters,
            onClearAll = viewModel::onClearAll,
            onTrailClick = { currentOnTrailClick(it) },
            onToggleSaved = viewModel::onToggleSaved,
            onOpenSettings = { currentOnOpenSettings() },
            onEnableLocation = {
                if (context.hasLocationPermission()) {
                    viewModel.onLocationPermission(true)
                } else {
                    permissionLauncher.launch(
                        arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),
                    )
                }
            },
        )
    }
    DiscoverScreen(state, actions, modifier)
}

private fun Context.hasLocationPermission(): Boolean =
    checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
