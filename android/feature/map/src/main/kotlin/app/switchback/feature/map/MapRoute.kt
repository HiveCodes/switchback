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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.TrailRepository

/** Map tab: one region's trails on a full-screen map, with a carousel of preview cards along the bottom. */
@Composable
fun MapRoute(
    trails: TrailRepository,
    preferences: PreferencesRepository,
    onTrailClick: (trailId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val deviceLocation = remember(context) { DeviceLocation(context) }
    // A fix the device already has picks the starting region; we never prompt just for that.
    val viewModel = viewModel { MapViewModel(trails, preferences, knownLocation = deviceLocation.lastKnown()) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    val requestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) viewModel.onLocateRequested() else viewModel.onLocationPermissionDenied()
    }

    // Listen to the device only while the user wants to see themselves and the app is in the foreground.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state.locationEnabled, lifecycle) {
        if (!state.locationEnabled) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (deviceLocation.isEnabled()) deviceLocation.updates().collect(viewModel::onLocation) else viewModel.onLocationOff()
        }
    }

    MapScreen(
        state = state,
        callbacks = MapCallbacks(
            onQueryChange = viewModel::onQueryChange,
            onToggleDifficulty = viewModel::onToggleDifficulty,
            onClearFilters = viewModel::onClearFilters,
            onSelectRegion = viewModel::onSelectRegion,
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
