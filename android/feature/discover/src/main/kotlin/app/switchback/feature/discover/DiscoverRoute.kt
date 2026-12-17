package app.switchback.feature.discover

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.SavedTrailsRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.designsystem.component.ComingSoon

/** Explore tab: nearby trails, search and filters. */
@Composable
fun DiscoverRoute(
    trails: TrailRepository,
    saved: SavedTrailsRepository,
    preferences: PreferencesRepository,
    onTrailClick: (trailId: String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) = ComingSoon("Explore", modifier)
