package app.switchback.feature.record

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.switchback.core.data.HikeRepository
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.designsystem.component.ComingSoon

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
) = ComingSoon("Record", modifier)

/** Summary of one finished hike: map of the track, stats, elevation. */
@Composable
fun HikeSummaryRoute(
    hikeId: String,
    hikes: HikeRepository,
    trails: TrailRepository,
    preferences: PreferencesRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) = ComingSoon("Hike summary", modifier)
