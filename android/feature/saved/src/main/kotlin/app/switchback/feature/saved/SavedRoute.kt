package app.switchback.feature.saved

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.switchback.core.data.HikeRepository
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.SavedTrailsRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.designsystem.component.ComingSoon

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
) = ComingSoon("Saved", modifier)
