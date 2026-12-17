package app.switchback.feature.discover

import app.switchback.core.data.TrailRepository
import app.switchback.core.data.testing.InMemoryPreferencesRepository
import app.switchback.core.data.testing.InMemorySavedTrailsRepository
import app.switchback.core.data.testing.InMemoryTrailRepository
import app.switchback.core.model.Difficulty
import app.switchback.core.model.LatLng
import app.switchback.core.model.RouteType
import app.switchback.core.model.TrailFilter
import app.switchback.core.model.preview.PreviewTrails

/** A bigger made-up dataset than [PreviewTrails.all], so every home section has something in it. */
object Fixtures {
    val cedarFalls = PreviewTrails.lakeWalk.copy(
        id = "fx-cedar-falls",
        name = "Cedar Falls Walk",
        summary = "A gentle path to a tall waterfall.",
        lengthMeters = 4_200.0,
        elevationGainMeters = 120.0,
        estimatedMinutes = 80,
        trailhead = LatLng(37.84, -122.46),
        tags = listOf("waterfall", "forest", "kid-friendly"),
    )
    val ferns = PreviewTrails.ridgeLoop.copy(
        id = "fx-ferns",
        name = "Fern Gully Path",
        region = "Preview Valley",
        difficulty = Difficulty.EASY,
        lengthMeters = 2_400.0,
        elevationGainMeters = 60.0,
        estimatedMinutes = 45,
        trailhead = LatLng(37.82, -122.44),
        tags = listOf("forest", "dog-friendly"),
    )
    val basalt = PreviewTrails.summitPush.copy(
        id = "fx-basalt",
        name = "Basalt Crown",
        routeType = RouteType.POINT_TO_POINT,
        lengthMeters = 11_000.0,
        elevationGainMeters = 900.0,
        trailhead = LatLng(37.70, -122.30),
        // The path must start at the trailhead; it used to keep summitPush's path, which runs through its summit.
        path = listOf(LatLng(37.70, -122.30), LatLng(37.71, -122.31)),
        tags = listOf("views", "summit", "coast"),
    )
    val all = PreviewTrails.all + listOf(cedarFalls, ferns, basalt)

    fun repo(trails: List<app.switchback.core.model.Trail> = all) = InMemoryTrailRepository(trails)
    fun saved(vararg ids: String) = InMemorySavedTrailsRepository(ids.toSet())
    fun prefs() = InMemoryPreferencesRepository()
}

/** Counts how often search is called, to check debouncing. */
class CountingTrailRepository(private val delegate: TrailRepository) : TrailRepository by delegate {
    var searches = 0
        private set
    val queries = mutableListOf<String>()

    override suspend fun search(filter: TrailFilter) = delegate.search(filter).also {
        searches++
        queries += filter.query
    }
}
