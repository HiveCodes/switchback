package app.switchback.feature.trail

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.SavedTrailsRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.designsystem.component.ComingSoon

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
) = ComingSoon("Trail $trailId", modifier)
