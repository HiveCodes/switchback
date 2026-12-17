package app.switchback.core.data.testing

import app.switchback.core.data.HikeRepository
import app.switchback.core.data.PreferencesRepository
import app.switchback.core.data.SavedTrailsRepository
import app.switchback.core.data.TrailRepository
import app.switchback.core.data.TrailSearch
import app.switchback.core.data.TrailSpatialIndex
import app.switchback.core.data.boundingBox
import app.switchback.core.model.LatLng
import app.switchback.core.model.RecordedHike
import app.switchback.core.model.ThemeMode
import app.switchback.core.model.Trail
import app.switchback.core.model.TrailFilter
import app.switchback.core.model.Units
import app.switchback.core.model.UserPreferences
import app.switchback.core.model.preview.PreviewTrails
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** In-memory repositories for previews and tests. */
class InMemoryTrailRepository(private val all: List<Trail> = PreviewTrails.all) : TrailRepository {
    override suspend fun attribution() = "Preview data"
    override suspend fun trails() = all
    override suspend fun trail(id: String) = all.firstOrNull { it.id == id }
    private val index by lazy { TrailSpatialIndex(all) }
    override suspend fun search(filter: TrailFilter) = TrailSearch.run(all, filter, index)
    override suspend fun trailsInBounds(sw: LatLng, ne: LatLng) = all.filter { it.boundingBox().overlaps(sw, ne) }
}

class InMemorySavedTrailsRepository(initial: Set<String> = emptySet()) : SavedTrailsRepository {
    override val savedTrailIds = MutableStateFlow(initial)
    override suspend fun setSaved(trailId: String, saved: Boolean) =
        savedTrailIds.update { if (saved) it + trailId else it - trailId }
}

class InMemoryHikeRepository(initial: List<RecordedHike> = emptyList()) : HikeRepository {
    private val state = MutableStateFlow(initial)
    override val hikes = state.map { list -> list.sortedByDescending { it.startedAtMillis } }
    override fun hike(id: String) = state.map { list -> list.firstOrNull { it.id == id } }
    override suspend fun save(hike: RecordedHike) = state.update { list -> list.filterNot { it.id == hike.id } + hike }
    override suspend fun delete(id: String) = state.update { list -> list.filterNot { it.id == id } }
}

class InMemoryPreferencesRepository(initial: UserPreferences = UserPreferences()) : PreferencesRepository {
    override val preferences = MutableStateFlow(initial)
    override suspend fun setOnboardingComplete(complete: Boolean) = preferences.update { it.copy(onboardingComplete = complete) }
    override suspend fun setThemeMode(mode: ThemeMode) = preferences.update { it.copy(themeMode = mode) }
    override suspend fun setUnits(units: Units) = preferences.update { it.copy(units = units) }
}
