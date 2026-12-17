package app.switchback.feature.discover

import androidx.compose.runtime.Immutable
import app.switchback.core.model.Difficulty
import app.switchback.core.model.RouteType
import app.switchback.core.model.TrailResult
import app.switchback.core.model.TrailSort
import app.switchback.core.model.Units

enum class SortOption(val label: String, internal val sort: TrailSort) {
    RELEVANCE("Relevance", TrailSort.RELEVANCE),
    NEAREST("Nearest", TrailSort.DISTANCE),
    SHORTEST("Shortest", TrailSort.LENGTH),
    LEAST_CLIMBING("Least climbing", TrailSort.ELEVATION_GAIN),
    NAME("Name", TrailSort.NAME),
}

/** What the user picked in the filter sheet. `null` bounds mean "any". */
@Immutable
data class FilterState(
    val difficulties: Set<Difficulty> = emptySet(),
    val routeTypes: Set<RouteType> = emptySet(),
    val minLengthMeters: Double? = null,
    val maxLengthMeters: Double? = null,
    val maxGainMeters: Double? = null,
    val tags: Set<String> = emptySet(),
    val sort: SortOption = SortOption.RELEVANCE,
) {
    /** Number of filter groups that are set, shown as a badge on the filter button. */
    val activeCount: Int
        get() = listOf(
            difficulties.isNotEmpty(),
            routeTypes.isNotEmpty(),
            minLengthMeters != null || maxLengthMeters != null,
            maxGainMeters != null,
            tags.isNotEmpty(),
            sort != SortOption.RELEVANCE,
        ).count { it }
}

/** Slider limits taken from the dataset. */
@Immutable
data class FilterBounds(
    val maxLengthMeters: Double = 20_000.0,
    val maxGainMeters: Double = 1_000.0,
)

enum class LocationStatus { PERMISSION_NEEDED, LOCATING, AVAILABLE, UNAVAILABLE }

@Immutable
data class TrailSection(val key: String, val title: String, val trails: List<TrailResult>)

@Immutable
data class DiscoverUiState(
    val loading: Boolean = true,
    val query: String = "",
    /** True while a typed query is waiting for its (debounced) results. */
    val searching: Boolean = false,
    val filter: FilterState = FilterState(),
    val bounds: FilterBounds = FilterBounds(),
    val availableTags: List<String> = emptyList(),
    val units: Units = Units.METRIC,
    val savedIds: Set<String> = emptySet(),
    val totalTrails: Int = 0,
    /** Results of the current query and filters, in the chosen order. */
    val results: List<TrailResult> = emptyList(),
    val locationStatus: LocationStatus = LocationStatus.PERMISSION_NEEDED,
    val nearby: List<TrailResult> = emptyList(),
    val sections: List<TrailSection> = emptyList(),
) {
    val activeFilterCount: Int get() = filter.activeCount

    /** When true the screen shows a vertical result list instead of the home carousels. */
    val isFiltering: Boolean get() = query.isNotBlank() || activeFilterCount > 0
    val nearestAvailable: Boolean get() = locationStatus == LocationStatus.AVAILABLE
}

/** Everything the stateless screen can ask for. */
class DiscoverActions(
    val onQueryChange: (String) -> Unit = {},
    val onFilterChange: (FilterState) -> Unit = {},
    val onClearFilters: () -> Unit = {},
    val onClearAll: () -> Unit = {},
    val onTrailClick: (String) -> Unit = {},
    val onToggleSaved: (String) -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onEnableLocation: () -> Unit = {},
)
