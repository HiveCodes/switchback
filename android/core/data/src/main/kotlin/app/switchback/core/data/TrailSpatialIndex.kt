package app.switchback.core.data

import app.switchback.core.data.s2.S2
import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail

/** A trail found by [TrailSpatialIndex.nearby], with its distance to the query point. */
data class NearbyTrail(val trailIndex: Int, val distanceMeters: Double)

/**
 * Answers "which trails come within R metres of this point?" without scanning every trail.
 *
 * **Idea.** The approach is borrowed from the `jamra/s2db` engine, which keeps objects in a sorted
 * store under the key `cell_id ‖ object_id`, so that everything in an S2 cell sits together and a
 * region query becomes a few range scans. This is a small in-memory take on that idea; no code was
 * copied from s2db.
 *
 * **Layout.** Every trail contributes its trailhead and its path, densified so that consecutive
 * points are at most [SAMPLE_SPACING_METERS] apart. Each point is mapped to its S2 cell at [level]
 * and stored as `(cell id, trail index)` in two parallel arrays sorted by cell id (ids are stored
 * as [S2.sortKey]s so plain signed comparison orders them correctly). Duplicates are dropped.
 *
 * **Query.** For a cap (centre, radius):
 * 1. [S2.coverCap] computes the cells that intersect the cap, as merged id ranges. The radius is
 *    widened by [SAMPLE_SPACING_METERS]: a trail passing through the cap has a sample within half
 *    that spacing of the crossing point, and that sample may fall in a cell just outside the cap.
 * 2. Each range is binary-searched in the sorted array and scanned, collecting trail indices.
 * 3. Candidates are de-duplicated and filtered exactly: the distance from the centre to the
 *    nearest point of the trail ([TrailGeometry.distanceToTrail]) must be within the radius.
 *
 * With the default [level] 13 a cell is roughly a kilometre wide, which suits the 1 to 100 km
 * radii a trail search uses. Building takes milliseconds for the bundled dataset.
 *
 * @param trails the trails to index; [NearbyTrail.trailIndex] is a position in this list.
 */
class TrailSpatialIndex(private val trails: List<Trail>, private val level: Int = DEFAULT_LEVEL) {
    private val keys: LongArray
    private val owners: IntArray

    init {
        require(level in 1..S2.MAX_LEVEL) { "level must be 1..${S2.MAX_LEVEL}" }
        val entries = ArrayList<Entry>()
        trails.forEachIndexed { index, trail ->
            val points = TrailGeometry.densify(listOf(trail.trailhead) + trail.path, SAMPLE_SPACING_METERS)
            points.mapTo(HashSet()) { S2.sortKey(S2.parent(S2.cellId(it), level)) }
                .forEach { entries += Entry(it, index) }
        }
        entries.sortWith(compareBy<Entry> { it.key }.thenBy { it.owner })
        keys = LongArray(entries.size) { entries[it].key }
        owners = IntArray(entries.size) { entries[it].owner }
    }

    /** Trails whose line passes within [radiusMeters] of [center], nearest first. */
    fun nearby(center: LatLng, radiusMeters: Double): List<NearbyTrail> {
        val candidates = HashSet<Int>()
        for (range in S2.coverCap(center, radiusMeters + SAMPLE_SPACING_METERS, level)) {
            var i = lowerBound(range.first)
            while (i < keys.size && keys[i] <= range.last) candidates += owners[i++]
        }
        return candidates.asSequence()
            .map { NearbyTrail(it, TrailGeometry.distanceToTrail(center, trails[it])) }
            .filter { it.distanceMeters <= radiusMeters }
            .sortedBy { it.distanceMeters }
            .toList()
    }

    /** Index of the first key that is >= [key]. */
    private fun lowerBound(key: Long): Int {
        var lo = 0
        var hi = keys.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (keys[mid] < key) lo = mid + 1 else hi = mid
        }
        return lo
    }

    private class Entry(val key: Long, val owner: Int)

    companion object {
        const val DEFAULT_LEVEL = 13
        const val SAMPLE_SPACING_METERS = 250.0
    }
}
