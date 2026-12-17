package app.switchback.core.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.expressions.Expression.eq
import org.maplibre.android.style.expressions.Expression.exponential
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.interpolate
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.neq
import org.maplibre.android.style.expressions.Expression.rgba
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.expressions.Expression.toColor
import org.maplibre.android.style.expressions.Expression.zoom
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconColor
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.iconRotationAlignment
import org.maplibre.android.style.layers.PropertyFactory.iconSize
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.symbolPlacement
import org.maplibre.android.style.layers.PropertyFactory.symbolSpacing
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail

/**
 * Everything Switchback draws on top of a base map style: trail lines with casings, trailheads,
 * start/end markers and direction arrows for the selected trail, the live GPS track and the
 * location puck. One instance is bound to one loaded [Style]; a new style needs a new overlay.
 */
internal class TrailMapOverlay(
    private val style: Style,
    private val palette: MapPalette,
    /** MapLibre sizes are in physical pixels, so every dp value below is scaled by this. */
    private val density: Float,
    offline: Boolean,
) {
    private val lines = source(LINES)
    private val trailheads = source(TRAILHEADS)
    private val ends = source(ENDS)
    private val track = source(TRACK)
    private val location = source(LOCATION)
    private val graticule = source(GRATICULE)

    init {
        style.addImage(ARROW_IMAGE, arrowBitmap(), true)
        val trailLayers = listOf(
            lineLayer("casing", LINES, palette.casing, widths(1.5, 3.0, 5.0, extra = 1.5f)),
            lineLayer("line", LINES, null, widths(1.5, 3.0, 5.0)),
            lineLayer("selected-casing", LINES, palette.casing, widths(2.5, 4.5, 7.0, extra = 2f)),
            lineLayer("selected-line", LINES, palette.selected, widths(2.5, 4.5, 7.0)),
            arrowLayer(),
            CircleLayer("trailheads", TRAILHEADS).withProperties(
                circleColor(toColor(get(MapGeoJson.PROP_COLOR))),
                circleRadius(interpolate(exponential(1.3f), zoom(), stop(6, 3f * density), stop(14, 6f * density))),
                circleStrokeColor(palette.casing),
                circleStrokeWidth(1.5f * density),
            ),
            CircleLayer("ends", ENDS).withProperties(
                circleRadius(7f * density),
                circleColor(Expression.match(get(MapGeoJson.PROP_KIND), rgba(0, 0, 0, 0f),
                    Expression.stop(MapGeoJson.KIND_START, Expression.color(palette.casing)),
                    Expression.stop(MapGeoJson.KIND_END, Expression.color(palette.selected)))),
                circleStrokeColor(Expression.match(get(MapGeoJson.PROP_KIND), rgba(0, 0, 0, 0f),
                    Expression.stop(MapGeoJson.KIND_START, Expression.color(palette.selected)),
                    Expression.stop(MapGeoJson.KIND_END, Expression.color(palette.casing)))),
                circleStrokeWidth(3f * density),
            ),
            lineLayer("track-casing", TRACK, palette.casing, widths(4.0, 6.0, 10.0, extra = 3f)),
            lineLayer("track", TRACK, palette.track, widths(4.0, 6.0, 10.0)),
            CircleLayer("puck-halo", LOCATION).withProperties(circleColor(palette.puck), circleOpacity(0.22f), circleRadius(18f * density)),
            CircleLayer("puck-ring", LOCATION).withProperties(circleColor(palette.casing), circleRadius(9.5f * density)),
            CircleLayer("puck", LOCATION).withProperties(circleColor(palette.puck), circleRadius(6.5f * density)),
        )
        // Graticule sits right above the background so it only shows where there are no tiles.
        if (offline) style.addLayerAbove(graticuleLayer(), MapStyle.BACKGROUND_LAYER)
        trailLayers.forEach(style::addLayer)
        setSelected(null, emptyList())
    }

    fun setTrails(trails: List<Trail>) {
        lines.setGeoJson(MapGeoJson.trailLines(trails, palette))
        trailheads.setGeoJson(MapGeoJson.trailheads(trails, palette))
        graticule.setGeoJson(MapGeoJson.graticule(GeoBounds.of(trails)))
    }

    /** Highlights [selected] and dims the rest. `null` shows every trail at full strength. */
    fun setSelected(selected: Trail?, trails: List<Trail>) {
        val id = selected?.id
        val others = if (id == null) literal(true) else neq(get(MapGeoJson.PROP_ID), literal(id))
        val only = if (id == null) literal(false) else eq(get(MapGeoJson.PROP_ID), literal(id))
        val dim = if (id == null) 1f else DIMMED_OPACITY
        for (layer in listOf("casing", "line")) {
            (style.getLayer(layer) as LineLayer).apply { setFilter(others); setProperties(lineOpacity(dim)) }
        }
        for (layer in listOf("selected-casing", "selected-line")) (style.getLayer(layer) as LineLayer).setFilter(only)
        (style.getLayer("selected-arrows") as SymbolLayer).setFilter(only)
        (style.getLayer("trailheads") as CircleLayer).setProperties(circleOpacity(dim))
        ends.setGeoJson(MapGeoJson.endpoints(selected))
    }

    fun setTrack(points: List<LatLng>) = track.setGeoJson(MapGeoJson.track(points))

    fun setLocation(point: LatLng?) {
        location.setGeoJson(MapGeoJson.location(point))
    }

    /** Drives the location puck's pulse; [fraction] runs 0..1 and repeats. */
    fun setPulse(fraction: Float) {
        (style.getLayer("puck-halo") as? CircleLayer)?.setProperties(
            circleRadius((14f + 10f * fraction) * density),
            circleOpacity(0.30f * (1f - fraction)),
        )
    }

    /** Layer ids a tap should hit, topmost first. */
    val tappableLayers = arrayOf("trailheads", "selected-line", "line", "casing")

    private fun source(id: String): GeoJsonSource = GeoJsonSource(id, MapGeoJson.location(null)).also { style.addSource(it) }

    private fun widths(low: Double, mid: Double, high: Double, extra: Float = 0f) = interpolate(
        exponential(1.4f), zoom(),
        stop(6, ((low * 0.5).toFloat() + extra * 0.5f) * density),
        stop(12, (mid.toFloat() + extra) * density),
        stop(17, (high.toFloat() + extra * 1.5f) * density),
    )

    private fun lineLayer(id: String, source: String, color: Int?, width: Expression) = LineLayer(id, source).withProperties(
        if (color == null) lineColor(toColor(get(MapGeoJson.PROP_COLOR))) else lineColor(color),
        lineWidth(width),
        lineCap(Property.LINE_CAP_ROUND),
        lineJoin(Property.LINE_JOIN_ROUND),
    )

    private fun arrowLayer() = SymbolLayer("selected-arrows", LINES).withProperties(
        symbolPlacement(Property.SYMBOL_PLACEMENT_LINE),
        symbolSpacing(56f),
        iconImage(ARROW_IMAGE),
        iconColor(palette.casing),
        iconSize(0.8f),
        iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
        iconAllowOverlap(true),
        iconIgnorePlacement(true),
    )

    private fun graticuleLayer() = LineLayer("graticule", GRATICULE).withProperties(
        lineColor(palette.graticule),
        lineWidth(density),
    )

    /** A white chevron pointing right (the direction a line is drawn), as an SDF image. */
    private fun arrowBitmap(): Bitmap {
        val size = ARROW_PX
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val s = size.toFloat()
        val path = Path().apply {
            moveTo(s * 0.30f, s * 0.20f)
            lineTo(s * 0.72f, s * 0.50f)
            lineTo(s * 0.30f, s * 0.80f)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = s * 0.16f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = android.graphics.Color.WHITE
        }
        Canvas(bitmap).drawPath(path, paint)
        return bitmap
    }

    private companion object {
        const val LINES = "switchback-lines"
        const val TRAILHEADS = "switchback-trailheads"
        const val ENDS = "switchback-ends"
        const val TRACK = "switchback-track"
        const val LOCATION = "switchback-location"
        const val GRATICULE = "switchback-graticule"
        const val ARROW_IMAGE = "switchback-arrow"
        const val ARROW_PX = 40
        const val DIMMED_OPACITY = 0.4f
    }
}
