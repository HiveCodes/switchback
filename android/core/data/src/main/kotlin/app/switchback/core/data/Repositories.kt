package app.switchback.core.data

import app.switchback.core.model.LatLng
import app.switchback.core.model.RecordedHike
import app.switchback.core.model.ThemeMode
import app.switchback.core.model.Trail
import app.switchback.core.model.TrailFilter
import app.switchback.core.model.TrailResult
import app.switchback.core.model.Units
import app.switchback.core.model.UserPreferences
import kotlinx.coroutines.flow.Flow

/** Read-only access to trails. The default implementation reads the bundled dataset. */
interface TrailRepository {
    /** Attribution text that must be shown wherever trail data is shown. */
    suspend fun attribution(): String
    suspend fun trails(): List<Trail>
    suspend fun trail(id: String): Trail?
    suspend fun search(filter: TrailFilter): List<TrailResult>

    /**
     * Trails whose bounding box overlaps the box from [sw] (south-west corner) to [ne]
     * (north-east corner), for showing the trails in a map viewport. Boxes crossing the
     * antimeridian are not supported.
     */
    suspend fun trailsInBounds(sw: LatLng, ne: LatLng): List<Trail> =
        trails().filter { it.boundingBox().overlaps(sw, ne) }
}

interface SavedTrailsRepository {
    val savedTrailIds: Flow<Set<String>>
    suspend fun setSaved(trailId: String, saved: Boolean)
}

/** Finished hikes, newest first. */
interface HikeRepository {
    val hikes: Flow<List<RecordedHike>>
    fun hike(id: String): Flow<RecordedHike?>
    suspend fun save(hike: RecordedHike)
    suspend fun delete(id: String)
}

interface PreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun setOnboardingComplete(complete: Boolean)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setUnits(units: Units)
}
