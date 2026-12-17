package app.switchback.feature.trail

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.SavedTrailsRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.model.Format
import app.switchback.core.model.Trail
import app.switchback.core.model.Units
import java.util.Locale

/** One trail: map, stats, elevation profile, photos placeholder, save and start hike. */
@Composable
fun TrailDetailRoute(
    trailId: String,
    trails: TrailRepository,
    saved: SavedTrailsRepository,
    preferences: PreferencesRepository,
    onBack: () -> Unit,
    onStartHike: (trailId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val viewModel = viewModel(key = trailId) { TrailDetailViewModel(trailId, trails, saved, preferences) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions = remember(viewModel, context, onBack, onStartHike) {
        TrailDetailActions(
            onBack = onBack,
            onToggleSaved = viewModel::onToggleSaved,
            onStartHike = { onStartHike(trailId) },
            onShare = { (viewModel.state.value as? TrailDetailUiState.Content)?.let { context.shareTrail(it.trail, it.units) } },
            onOpenInMaps = { (viewModel.state.value as? TrailDetailUiState.Content)?.let { context.openInMaps(it.trail) } },
        )
    }
    TrailDetailScreen(state, actions, modifier)
}

private fun Context.shareTrail(trail: Trail, units: Units) {
    val text = buildString {
        append(trail.name).append(" (").append(trail.region).append(")\n")
        append(Format.distance(trail.lengthMeters, units)).append(", ")
        append(Format.elevation(trail.elevationGainMeters, units)).append(" of climbing, about ")
        append(Format.duration(trail.estimatedMinutes)).append("\n")
        append("Found on Switchback.")
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, trail.name)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    startSafely(Intent.createChooser(send, "Share trail"), "Nothing to share with")
}

private fun Context.openInMaps(trail: Trail) {
    val lat = "%.6f".format(Locale.US, trail.trailhead.lat)
    val lng = "%.6f".format(Locale.US, trail.trailhead.lng)
    val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(trail.name + " trailhead")})")
    startSafely(Intent(Intent.ACTION_VIEW, uri), "No maps app found")
}

private fun Context.startSafely(intent: Intent, failure: String) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, failure, Toast.LENGTH_SHORT).show()
    }
}
