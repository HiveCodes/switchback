package app.switchback.feature.discover

import app.switchback.core.data.TrailSearch
import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail
import app.switchback.core.model.TrailResult

/** Home-screen sections built from the bundled data, used whether or not location is known. */
internal object CuratedSections {
    const val SHORT_METERS = 5_000.0
    const val BIG_CLIMB_GAIN_METERS = 600.0
    private const val MAX_PER_SECTION = 12
    private const val MAX_REGIONS = 6

    fun build(trails: List<Trail>, near: LatLng?): List<TrailSection> {
        fun List<Trail>.asResults() = take(MAX_PER_SECTION).map { t ->
            TrailResult(t, near?.let { TrailSearch.distanceMeters(it, t.trailhead) })
        }
        val sections = mutableListOf<TrailSection>()
        trails.filter { it.lengthMeters < SHORT_METERS }.sortedBy { it.lengthMeters }
            .takeIf { it.isNotEmpty() }?.let { sections += TrailSection("short", "Short & sweet", it.asResults()) }
        trails.filter { it.elevationGainMeters >= BIG_CLIMB_GAIN_METERS }.sortedByDescending { it.elevationGainMeters }
            .takeIf { it.isNotEmpty() }?.let { sections += TrailSection("climbs", "Big climbs", it.asResults()) }
        trails.filter { t -> t.tags.any { it == "lake" || it == "waterfall" } }.sortedBy { it.name }
            .takeIf { it.isNotEmpty() }?.let { sections += TrailSection("water", "Lakes & waterfalls", it.asResults()) }
        trails.groupBy { it.region }.entries
            .sortedWith(compareByDescending<Map.Entry<String, List<Trail>>> { it.value.size }.thenBy { it.key })
            .take(MAX_REGIONS)
            .forEach { (region, list) ->
                sections += TrailSection("region:$region", "Around $region", list.sortedBy { it.name }.asResults())
            }
        return sections
    }
}
