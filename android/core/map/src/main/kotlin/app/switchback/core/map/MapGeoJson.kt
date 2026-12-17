package app.switchback.core.map

import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.math.ceil
import kotlin.math.floor

/** Builds the GeoJSON strings behind the map's sources. Pure functions, covered by unit tests. */
internal object MapGeoJson {
    const val PROP_ID = "id"
    const val PROP_COLOR = "color"
    const val PROP_KIND = "kind"
    const val KIND_START = "start"
    const val KIND_END = "end"

    private val empty = featureCollection(emptyList()).toString()

    /** One LineString per trail with its [PROP_ID] and difficulty [PROP_COLOR] (as a CSS colour). */
    fun trailLines(trails: List<Trail>, palette: MapPalette): String = featureCollection(
        trails.filter { it.path.size >= 2 }.map { trail ->
            feature(lineString(trail.path), PROP_ID to trail.id, PROP_COLOR to palette.difficulty(trail.difficulty).toCssColor())
        },
    ).toString()

    /** One Point per trail at its trailhead, carrying the same properties as [trailLines]. */
    fun trailheads(trails: List<Trail>, palette: MapPalette): String = featureCollection(
        trails.map { trail ->
            feature(point(trail.trailhead), PROP_ID to trail.id, PROP_COLOR to palette.difficulty(trail.difficulty).toCssColor())
        },
    ).toString()

    /** Start and end markers of [trail]. A loop (end on the start) only gets the start marker. */
    fun endpoints(trail: Trail?): String {
        val path = trail?.path
        if (path.isNullOrEmpty()) return empty
        val start = feature(point(path.first()), PROP_ID to trail.id, PROP_KIND to KIND_START)
        val isLoop = path.size < 2 || distanceSquared(path.first(), path.last()) < LOOP_EPSILON_SQ
        return featureCollection(
            if (isLoop) listOf(start) else listOf(start, feature(point(path.last()), PROP_ID to trail.id, PROP_KIND to KIND_END)),
        ).toString()
    }

    fun track(points: List<LatLng>): String =
        if (points.size < 2) empty else featureCollection(listOf(feature(lineString(points)))).toString()

    fun location(location: LatLng?): String =
        if (location == null) empty else featureCollection(listOf(feature(point(location)))).toString()

    /** Faint lat/lng grid covering [bounds], drawn on the offline background in place of map tiles. */
    fun graticule(bounds: GeoBounds?): String {
        if (bounds == null) return empty
        val padded = bounds.withMinSpan(GeoBounds.MIN_SPAN_DEGREES * 10)
        val step = graticuleStep(max(padded.latSpan, padded.lngSpan))
        val south = floor((padded.south - padded.latSpan) / step) * step
        val north = ceil((padded.north + padded.latSpan) / step) * step
        val west = floor((padded.west - padded.lngSpan) / step) * step
        val east = ceil((padded.east + padded.lngSpan) / step) * step
        val lines = buildList {
            var lat = south
            while (lat <= north + 1e-9) { add(feature(lineString(listOf(LatLng(lat, west), LatLng(lat, east))))); lat += step }
            var lng = west
            while (lng <= east + 1e-9) { add(feature(lineString(listOf(LatLng(south, lng), LatLng(north, lng))))); lng += step }
        }
        return featureCollection(lines).toString()
    }

    /** A "nice" grid spacing in degrees that gives roughly ten cells across [span]. */
    fun graticuleStep(span: Double): Double =
        GRATICULE_STEPS.firstOrNull { span / it <= 10 } ?: GRATICULE_STEPS.last()

    private val GRATICULE_STEPS = doubleArrayOf(0.001, 0.002, 0.005, 0.01, 0.02, 0.05, 0.1, 0.2, 0.5, 1.0, 2.0, 5.0, 10.0)
    private const val LOOP_EPSILON_SQ = 1e-10

    private fun max(a: Double, b: Double) = if (a > b) a else b
    private fun distanceSquared(a: LatLng, b: LatLng) = (a.lat - b.lat).let { it * it } + (a.lng - b.lng).let { it * it }

    private fun coordinate(p: LatLng): JsonArray = buildJsonArray { add(JsonPrimitive(p.lng)); add(JsonPrimitive(p.lat)) }
    private fun point(p: LatLng): JsonObject = geometry("Point", coordinate(p))
    private fun lineString(points: List<LatLng>): JsonObject =
        geometry("LineString", buildJsonArray { points.forEach { add(coordinate(it)) } })

    private fun geometry(type: String, coordinates: JsonElement) =
        buildJsonObject { put("type", type); put("coordinates", coordinates) }

    private fun feature(geometry: JsonObject, vararg properties: Pair<String, String>) = buildJsonObject {
        put("type", "Feature")
        put("geometry", geometry)
        put("properties", buildJsonObject { properties.forEach { (k, v) -> put(k, v) } })
    }

    private fun featureCollection(features: List<JsonObject>): JsonElement = buildJsonObject {
        put("type", "FeatureCollection")
        put("features", JsonArray(features))
    }
}
