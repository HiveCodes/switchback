package app.switchback.core.data

import app.switchback.core.model.LatLng
import app.switchback.core.model.TrailFilter
import app.switchback.core.model.TrailSort
import org.junit.Assert.assertEquals
import org.junit.Test

class TrailSearchRelevanceTest {
    private val trails = listOf(
        TestTrails.trail("tag", name = "Quiet Hollow", region = "Elsewhere", tags = listOf("lake")),
        TestTrails.trail("region", name = "Quiet Path", region = "Lake District, England"),
        TestTrails.trail("contains", name = "Shoreline Walk", region = "Elsewhere"),
        TestTrails.trail("word", name = "Round the Lake", region = "Elsewhere"),
        TestTrails.trail("prefix", name = "Lakeside Loop", region = "Elsewhere"),
        TestTrails.trail("accent", name = "Café Müller Trail", region = "Zürich, Switzerland"),
    )

    private fun ids(query: String, sort: TrailSort = TrailSort.RELEVANCE) =
        TrailSearch.run(trails, TrailFilter(query = query, sort = sort)).map { it.trail.id }

    @Test fun ranksNamePrefixThenNameWordThenRegionThenTag() {
        assertEquals(listOf("prefix", "word", "region", "tag"), ids("lake"))
    }

    @Test fun matchingInsideAWordRanksBetweenWordAndRegion() {
        assertEquals(listOf("contains"), ids("reline"))
    }

    @Test fun ignoresCaseAndAccents() {
        assertEquals(listOf("accent"), ids("CAFE muller"))
        assertEquals(listOf("accent"), ids("zurich"))
        assertEquals(listOf("accent"), ids("müller"))
    }

    @Test fun everyWordMustMatch() {
        assertEquals(listOf("region", "tag"), ids("quiet lake"))
        assertEquals(emptyList<String>(), ids("lake nonsense"))
    }

    @Test fun wholeQueryPrefixBeatsScatteredWords() {
        val list = listOf(
            TestTrails.trail("scattered", name = "Loop around the Lake"),
            TestTrails.trail("ordered", name = "Lake Loop"),
        )
        assertEquals(listOf("ordered", "scattered"), TrailSearch.run(list, TrailFilter(query = "lake loop")).map { it.trail.id })
    }

    @Test fun blankQueryKeepsEverythingByName() {
        assertEquals(trails.map { it.name }.sorted(), TrailSearch.run(trails, TrailFilter(query = "  ")).map { it.trail.name })
    }

    @Test fun otherSortsIgnoreRelevance() {
        assertEquals(listOf("word", "prefix", "region", "tag").sortedBy { id -> trails.first { it.id == id }.name }, ids("lake", TrailSort.NAME))
    }

    @Test fun relevanceTiesBreakByDistanceWhenNearIsSet() {
        val far = TestTrails.trail("far", name = "Ridge A", path = listOf(LatLng(1.0, 0.0), LatLng(1.0, 0.01)))
        val close = TestTrails.trail("close", name = "Ridge B", path = listOf(LatLng(0.1, 0.0), LatLng(0.1, 0.01)))
        val r = TrailSearch.run(listOf(far, close), TrailFilter(query = "ridge", near = LatLng(0.0, 0.0)))
        assertEquals(listOf("close", "far"), r.map { it.trail.id })
    }
}
