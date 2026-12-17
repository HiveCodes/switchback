package app.switchback.feature.record

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.switchback.core.data.HikeRepository
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.model.LatLng

/**
 * Record tab: GPS recording with live stats. [trailId] is the trail to follow, if the hike was
 * started from a trail. Calls [onHikeSaved] with the new hike's id when the user finishes.
 */
@Composable
fun RecordRoute(
    trailId: String?,
    trails: TrailRepository,
    hikes: HikeRepository,
    preferences: PreferencesRepository,
    onHikeSaved: (hikeId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val viewModel: RecordViewModel = viewModel {
        RecordViewModel(
            trailId = trailId,
            trails = trails,
            hikes = hikes,
            preferences = preferences,
            recorder = HikeRecorder,
            startService = { RecordingService.start(appContext) },
            simulateAvailable = BuildConfig.DEBUG,
            simulationCenter = { lastKnownLocation(appContext) },
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    var granted by remember { mutableStateOf(hasFineLocation(context)) }
    var asked by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        granted = hasFineLocation(context)
        onPauseOrDispose {}
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        asked = true
        granted = hasFineLocation(context)
    }
    val requestPermission = {
        val permissions = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        launcher.launch(permissions.toTypedArray())
    }

    val permission = when {
        granted -> LocationPermission.Granted
        asked -> LocationPermission.Denied
        else -> LocationPermission.NotAsked
    }

    RecordScreen(
        state = state,
        permission = permission,
        modifier = modifier,
        callbacks = RecordCallbacks(
            onStart = { viewModel.start(simulate = false) },
            onSimulate = { viewModel.start(simulate = true) },
            onPause = viewModel::pause,
            onResume = viewModel::resume,
            onFinish = { viewModel.finish(onHikeSaved) },
            onDismissFinishRequest = viewModel::dismissFinishRequest,
            onDiscard = viewModel::discard,
            onRequestPermission = requestPermission,
            onOpenSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
            onDismissNotice = viewModel::dismissNotice,
        ),
    )
}

/** Summary of one finished hike: map of the track, stats, elevation. */
@Composable
fun HikeSummaryRoute(
    hikeId: String,
    hikes: HikeRepository,
    trails: TrailRepository,
    preferences: PreferencesRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val viewModel: HikeSummaryViewModel = viewModel(key = "summary-$hikeId") {
        HikeSummaryViewModel(hikeId, hikes, trails, preferences)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    HikeSummaryScreen(
        state = state,
        modifier = modifier,
        callbacks = SummaryCallbacks(
            onBack = onBack,
            onRename = viewModel::rename,
            onDelete = { viewModel.delete(onBack) },
            onShare = {
                (state as? SummaryUiState.Content)?.let { content ->
                    val send = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, content.hike.name)
                        .putExtra(Intent.EXTRA_TEXT, shareText(content.hike, content.trail?.name, content.units))
                    context.startActivity(Intent.createChooser(send, null))
                }
            },
        ),
    )
}

private fun hasFineLocation(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission")
private fun lastKnownLocation(context: Context): LatLng? {
    if (!hasFineLocation(context)) return null
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    return runCatching {
        manager.getProviders(true).mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }
    }.getOrNull()?.let { LatLng(it.latitude, it.longitude) }
}
