package app.switchback.core.map

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * The base map as a MapLibre style document, generated from a [MapPalette] so light and dark
 * (and any future theme) share one definition.
 *
 * Online it draws OpenFreeMap vector tiles (OpenMapTiles schema, no API key). Offline it is just
 * the background; the trail overlay and a graticule are added on top by [TrailMapOverlay], so the
 * app still shows every trail with no network.
 */
internal object MapStyle {
    const val BACKGROUND_LAYER = "background"
    const val SOURCE = "openmaptiles"
    const val TILES_URL = "https://tiles.openfreemap.org/planet"
    const val GLYPHS_URL = "https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf"
    private const val FONT = "Noto Sans Regular"
    private const val FONT_ITALIC = "Noto Sans Italic"

    /** Attribution text shown on the map. The tile credits only apply while tiles are in use. */
    fun attribution(online: Boolean): String =
        if (online) "© OpenFreeMap © OpenMapTiles © OpenStreetMap contributors" else "© OpenStreetMap contributors"

    fun json(palette: MapPalette, online: Boolean): String = buildJsonObject {
        put("version", 8)
        put("name", if (online) "switchback" else "switchback-offline")
        if (online) {
            put("glyphs", GLYPHS_URL)
            put("sources", buildJsonObject {
                put(SOURCE, buildJsonObject { put("type", "vector"); put("url", TILES_URL) })
            })
        }
        put("layers", JsonArray(buildList {
            add(layer(BACKGROUND_LAYER, "background", paint = mapOf("background-color" to palette.land.css())))
            if (online) addAll(vectorLayers(palette))
        }))
    }.toString()

    private fun vectorLayers(p: MapPalette): List<JsonObject> = listOf(
        fill("landcover_wood", "landcover", p.wood, filter = eq("class", "wood"), minzoom = 8),
        fill("park", "park", p.park),
        fill("landuse_residential", "landuse", p.building, filter = eq("class", "residential"), minzoom = 9),
        fill("water", "water", p.water),
        line("waterway", "waterway", p.water, width = interpolate(1.0, 9 to 0.5, 14 to 2.0, 18 to 6.0)),
        fill("building", "building", p.building, minzoom = 14),
        line(
            "road_minor", "transportation", p.road, minzoom = 10,
            filter = anyOf("class", "minor", "service", "track"),
            width = interpolate(1.5, 11 to 0.5, 14 to 1.5, 18 to 12.0),
        ),
        line(
            "road_major", "transportation", p.majorRoad, minzoom = 6,
            filter = anyOf("class", "motorway", "trunk", "primary", "secondary", "tertiary"),
            width = interpolate(1.5, 6 to 0.4, 12 to 1.6, 18 to 16.0),
        ),
        line(
            "road_path", "transportation", p.path, minzoom = 12,
            filter = anyOf("class", "path"),
            width = interpolate(1.3, 12 to 0.6, 16 to 1.6, 19 to 3.0),
            dash = listOf(2.0, 2.0),
        ),
        line(
            "boundary", "boundary", p.boundary, filter = eq("admin_level", 2L),
            width = interpolate(1.0, 0 to 0.6, 8 to 1.2), dash = listOf(3.0, 2.0),
        ),
        label("water_name", "water_name", p, minzoom = 0, size = interpolate(1.0, 4 to 10.0, 12 to 13.0), font = FONT_ITALIC),
        label(
            "peaks", "mountain_peak", p, minzoom = 11, size = 11.0,
            field = listOf("concat", listOf("coalesce", listOf("get", "name_en"), listOf("get", "name")), "\n", listOf("concat", listOf("to-string", listOf("get", "ele")), " m")),
        ),
        label(
            "road_names", "transportation_name", p, minzoom = 15, size = 11.0,
            filter = anyOf("class", "path", "minor", "service", "track"), placement = "line",
        ),
        label(
            "place_small", "place", p, minzoom = 9, size = interpolate(1.0, 9 to 11.0, 14 to 14.0),
            filter = anyOf("class", "village", "suburb", "hamlet", "neighbourhood"),
        ),
        label(
            "place_large", "place", p, minzoom = 4, size = interpolate(1.2, 4 to 11.0, 10 to 17.0),
            filter = anyOf("class", "town", "city"),
        ),
    )

    // --- tiny style-spec DSL -------------------------------------------------------------------

    private fun Int.css() = toCssColor()

    private fun layer(
        id: String,
        type: String,
        source: String? = null,
        sourceLayer: String? = null,
        filter: JsonElement? = null,
        minzoom: Int? = null,
        layout: Map<String, JsonElement> = emptyMap(),
        paint: Map<String, Any> = emptyMap(),
    ) = buildJsonObject {
        put("id", id)
        put("type", type)
        source?.let { put("source", it) }
        sourceLayer?.let { put("source-layer", it) }
        filter?.let { put("filter", it) }
        minzoom?.let { put("minzoom", it) }
        if (layout.isNotEmpty()) put("layout", JsonObject(layout))
        if (paint.isNotEmpty()) put("paint", JsonObject(paint.mapValues { toJson(it.value) }))
    }

    private fun fill(id: String, sourceLayer: String, color: Int, filter: JsonElement? = null, minzoom: Int? = null) =
        layer(id, "fill", SOURCE, sourceLayer, filter, minzoom, paint = mapOf("fill-color" to color.css(), "fill-antialias" to true))

    private fun line(
        id: String,
        sourceLayer: String,
        color: Int,
        width: JsonElement,
        filter: JsonElement? = null,
        minzoom: Int? = null,
        dash: List<Double>? = null,
    ) = layer(
        id, "line", SOURCE, sourceLayer, filter, minzoom,
        layout = mapOf("line-cap" to JsonPrimitive("round"), "line-join" to JsonPrimitive("round")),
        paint = buildMap {
            put("line-color", color.css()); put("line-width", width)
            dash?.let { put("line-dasharray", it) }
        },
    )

    private fun label(
        id: String,
        sourceLayer: String,
        p: MapPalette,
        minzoom: Int,
        size: Any,
        filter: JsonElement? = null,
        font: String = FONT,
        field: Any = listOf("coalesce", listOf("get", "name_en"), listOf("get", "name")),
        placement: String = "point",
    ) = layer(
        id, "symbol", SOURCE, sourceLayer, filter, minzoom,
        layout = mapOf(
            "text-field" to toJson(field),
            "text-font" to toJson(listOf(font)),
            "text-size" to toJson(size),
            "text-max-width" to JsonPrimitive(7),
            "symbol-placement" to JsonPrimitive(placement),
        ),
        paint = mapOf("text-color" to p.label.css(), "text-halo-color" to p.labelHalo.css(), "text-halo-width" to 1.4),
    )

    private fun eq(property: String, value: Any): JsonElement = toJson(listOf("==", listOf("get", property), value))

    private fun anyOf(property: String, vararg values: String): JsonElement =
        toJson(listOf("in", listOf("get", property), listOf("literal", values.toList())))

    private fun interpolate(base: Double, vararg stops: Pair<Int, Double>): JsonElement = toJson(
        buildList<Any> {
            add("interpolate"); add(if (base == 1.0) listOf("linear") else listOf("exponential", base)); add(listOf("zoom"))
            stops.forEach { (zoom, value) -> add(zoom); add(value) }
        },
    )

    /** Converts nested lists, numbers, strings and booleans to JSON. Keeps the DSL above terse. */
    private fun toJson(value: Any?): JsonElement = when (value) {
        null -> JsonPrimitive(null as String?)
        is JsonElement -> value
        is Boolean -> JsonPrimitive(value)
        is Number -> JsonPrimitive(value)
        is String -> JsonPrimitive(value)
        is List<*> -> buildJsonArray { value.forEach { add(toJson(it)) } }
        else -> error("Unsupported style value: $value")
    }
}
