package app.switchback.feature.saved

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.switchback.core.data.HikeRepository
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.SavedTrailsRepository
import app.switchback.core.data.TrailRepository
import kotlinx.coroutines.launch

/** Saved tab: saved trails and the history of recorded hikes. */
@Composable
fun SavedRoute(
    trails: TrailRepository,
    saved: SavedTrailsRepository,
    hikes: HikeRepository,
    preferences: PreferencesRepository,
    onTrailClick: (trailId: String) -> Unit,
    onHikeClick: (hikeId: String) -> Unit,
    modifier: Modifier = Modifier,
    onExploreClick: (() -> Unit)? = null,
    onRecordClick: (() -> Unit)? = null,
) {
    val viewModel: SavedViewModel = viewModel { SavedViewModel(trails, saved, hikes, preferences) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tabName by rememberSaveable { mutableStateOf(SavedTab.Saved.name) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    SavedScreen(
        state = state,
        tab = SavedTab.valueOf(tabName),
        snackbarHostState = snackbar,
        modifier = modifier,
        callbacks = SavedCallbacks(
            onTabChange = { tabName = it.name },
            onTrailClick = onTrailClick,
            onHikeClick = onHikeClick,
            onExploreClick = onExploreClick,
            onRecordClick = onRecordClick,
            onUnsave = { trailId ->
                val name = state.savedTrails.firstOrNull { it.id == trailId }?.name ?: "Trail"
                viewModel.setSaved(trailId, false)
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(
                        message = "Removed $name",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.setSaved(trailId, true)
                }
            },
        ),
    )
}
