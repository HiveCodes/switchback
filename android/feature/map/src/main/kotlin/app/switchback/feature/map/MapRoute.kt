package app.switchback.feature.map

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.TrailRepository

/** Map tab: every trail on a full-screen map, with a carousel of preview cards along the bottom. */
@Composable
fun MapRoute(
    trails: TrailRepository,
    preferences: PreferencesRepository,
    onTrailClick: (trailId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel = viewModel { MapViewModel(trails, preferences) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val deviceLocation = remember(context) { DeviceLocation(context) }

    val requestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) viewModel.onLocateRequested() else viewModel.onLocationPermissionDenied()
    }

    // Listen to the device only while the user wants to see themselves and the screen is shown.
    LaunchedEffect(state.locationEnabled) {
        if (!state.locationEnabled) return@LaunchedEffect
        if (deviceLocation.isEnabled()) deviceLocation.updates().collect(viewModel::onLocation) else viewModel.onLocationOff()
    }

    MapScreen(
        state = state,
        callbacks = MapCallbacks(
            onQueryChange = viewModel::onQueryChange,
            onToggleDifficulty = viewModel::onToggleDifficulty,
            onClearFilters = viewModel::onClearFilters,
            onSelectTrail = viewModel::onSelectTrail,
            onOpenTrail = onTrailClick,
            onLocate = {
                if (deviceLocation.hasPermission()) {
                    viewModel.onLocateRequested()
                } else {
                    requestPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }
            },
            onMessageShown = viewModel::onMessageShown,
        ),
        modifier = modifier,
    )
}
