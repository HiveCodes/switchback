package app.switchback.core.map

import app.switchback.core.model.Difficulty
import app.switchback.core.model.LatLng
import app.switchback.core.model.preview.PreviewTrails
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapGeoJsonTest {
    private val palette = testPalette()

    private fun features(json: String): JsonArray = Json.parseToJsonElement(json).jsonObject.getValue("features").jsonArray
    private fun JsonObject.prop(name: String) = getValue("properties").jsonObject.getValue(name).jsonPrimitive.content

    @Test
    fun `trail lines carry id and difficulty colour, coordinates are lng then lat`() {
        val trail = PreviewTrails.lakeWalk
        val feature = features(MapGeoJson.trailLines(listOf(trail), palette)).single().jsonObject
        assertEquals(trail.id, feature.prop("id"))
        assertEquals(palette.easy.toCssColor(), feature.prop("color"))
        val first = feature.getValue("geometry").jsonObject.getValue("coordinates").jsonArray.first().jsonArray
        assertEquals(trail.path.first().lng, first[0].jsonPrimitive.double, 0.0)
        assertEquals(trail.path.first().lat, first[1].jsonPrimitive.double, 0.0)
    }

    @Test
    fun `trails without a drawable line are skipped`() {
        val stub = PreviewTrails.lakeWalk.copy(path = listOf(LatLng(1.0, 1.0)))
        assertTrue(features(MapGeoJson.trailLines(listOf(stub), palette)).isEmpty())
        assertEquals(1, features(MapGeoJson.trailheads(listOf(stub), palette)).size)
    }

    @Test
    fun `difficulty maps to its palette colour`() {
        assertEquals(palette.easy, palette.difficulty(Difficulty.EASY))
        assertEquals(palette.moderate, palette.difficulty(Difficulty.MODERATE))
        assertEquals(palette.hard, palette.difficulty(Difficulty.HARD))
    }

    @Test
    fun `colours become css strings and keep alpha`() {
        assertEquals("rgba(217,130,43,1)", 0xFFD9822B.toInt().toCssColor())
        assertEquals("rgba(0,0,0,0.502)", 0x80000000.toInt().toCssColor())
    }

    @Test
    fun `a loop gets only a start marker and a point to point trail gets both`() {
        val loop = PreviewTrails.ridgeLoop
        assertEquals(listOf("start"), features(MapGeoJson.endpoints(loop)).map { it.jsonObject.prop("kind") })

        val line = loop.copy(path = listOf(LatLng(37.0, -122.0), LatLng(37.1, -122.1), LatLng(37.2, -122.2)))
        assertEquals(listOf("start", "end"), features(MapGeoJson.endpoints(line)).map { it.jsonObject.prop("kind") })
        assertTrue(features(MapGeoJson.endpoints(null)).isEmpty())
    }

    @Test
    fun `track needs two points and location needs a fix`() {
        assertTrue(features(MapGeoJson.track(listOf(LatLng(1.0, 1.0)))).isEmpty())
        assertEquals(1, features(MapGeoJson.track(listOf(LatLng(1.0, 1.0), LatLng(2.0, 2.0)))).size)
        assertTrue(features(MapGeoJson.location(null)).isEmpty())
        assertEquals(1, features(MapGeoJson.location(LatLng(1.0, 2.0))).size)
    }

    @Test
    fun `graticule step gives about ten cells and the grid stays small`() {
        assertEquals(0.01, MapGeoJson.graticuleStep(0.1), 0.0)
        assertEquals(1.0, MapGeoJson.graticuleStep(10.0), 0.0)
        val grid = features(MapGeoJson.graticule(GeoBounds.of(PreviewTrails.all)))
        assertTrue(grid.size in 4..120)
        assertTrue(features(MapGeoJson.graticule(null)).isEmpty())
    }
}
