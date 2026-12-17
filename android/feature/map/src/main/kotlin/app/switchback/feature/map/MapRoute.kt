package app.switchback.feature.map

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.designsystem.component.ComingSoon

/** Map tab: every trail on a full-screen map, with a preview card for the tapped trail. */
@Composable
fun MapRoute(
    trails: TrailRepository,
    preferences: PreferencesRepository,
    onTrailClick: (trailId: String) -> Unit,
    modifier: Modifier = Modifier,
) = ComingSoon("Map", modifier)
