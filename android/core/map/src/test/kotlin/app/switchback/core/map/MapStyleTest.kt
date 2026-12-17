package app.switchback.core.map

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapStyleTest {
    private val palette = testPalette()

    private fun parse(online: Boolean) = Json.parseToJsonElement(MapStyle.json(palette, online)).jsonObject
    private fun layerIds(style: kotlinx.serialization.json.JsonObject) =
        style.getValue("layers").jsonArray.map { it.jsonObject.getValue("id").jsonPrimitive.content }

    @Test
    fun `online style reads OpenFreeMap tiles and glyphs`() {
        val style = parse(online = true)
        assertEquals(8, style.getValue("version").jsonPrimitive.content.toInt())
        assertEquals(MapStyle.TILES_URL, style.getValue("sources").jsonObject.getValue(MapStyle.SOURCE).jsonObject.getValue("url").jsonPrimitive.content)
        assertTrue(style.getValue("glyphs").jsonPrimitive.content.startsWith("https://tiles.openfreemap.org/"))
        assertEquals(MapStyle.BACKGROUND_LAYER, layerIds(style).first())
        assertTrue("water" in layerIds(style))
    }

    @Test
    fun `offline style needs no network resources`() {
        val style = parse(online = false)
        assertFalse("sources" in style)
        assertFalse("glyphs" in style)
        assertEquals(listOf(MapStyle.BACKGROUND_LAYER), layerIds(style))
    }

    @Test
    fun `layer ids are unique and colours come from the palette`() {
        val ids = layerIds(parse(online = true))
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(palette.water.toCssColor() in MapStyle.json(palette, online = true))
    }

    @Test
    fun `attribution names every data source while online`() {
        val online = MapStyle.attribution(true)
        assertTrue("OpenFreeMap" in online && "OpenMapTiles" in online && "OpenStreetMap contributors" in online)
        assertEquals("© OpenStreetMap contributors", MapStyle.attribution(false))
    }
}
