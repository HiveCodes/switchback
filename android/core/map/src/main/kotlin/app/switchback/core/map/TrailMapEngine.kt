package app.switchback.core.map

import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdate
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.geometry.LatLng as MapLatLng

/**
 * Owns the MapLibre objects behind one [TrailMap] and applies Compose state to them.
 *
 * Compose calls the setters on every recomposition; each one compares against what is already
 * applied and does nothing when it is unchanged, so they are cheap. Data that arrives before the
 * style has loaded is kept and applied as soon as it has.
 */
internal class TrailMapEngine(
    val mapView: MapView,
    private val density: Float,
    private val onLoadFailed: () -> Unit,
) {
    /** True once a style and its overlay are in place; camera moves wait for it. */
    var ready by mutableStateOf(false)
        private set

    var onTrailClick: (String) -> Unit = {}
    var onMapClick: () -> Unit = {}
    var onCameraIdle: (CameraPosition) -> Unit = {}

    /** Set after the first camera fit, so later ones animate. */
    var hasFitOnce = false

    /** Set when the vector tile source reported in, i.e. OpenFreeMap answered. */
    private var tilesReachable = false
    private val tilesWatchdog = Runnable { if (!offline && !tilesReachable) onLoadFailed() }

    private var map: MapLibreMap? = null
    private var overlay: TrailMapOverlay? = null

    private var styleJson: String? = null
    private var palette: MapPalette? = null
    private var offline = false

    private var trails: List<Trail> = emptyList()
    private var selectedId: String? = null
    private var track: List<LatLng> = emptyList()
    private var location: LatLng? = null
    private var interactive = true
    private var padding = IntArray(4)

    init {
        mapView.addOnDidFailLoadingMapListener { if (!ready) onLoadFailed() }
        mapView.addOnSourceChangedListener { id -> if (id == MapStyle.SOURCE) tilesReachable = true }
        mapView.getMapAsync { map ->
            this.map = map
            map.uiSettings.apply {
                isLogoEnabled = false
                isAttributionEnabled = false
                isCompassEnabled = false
                isRotateGesturesEnabled = true
                isTiltGesturesEnabled = false
            }
            map.setMinZoomPreference(3.0)
            map.addOnMapClickListener(::handleMapClick)
            map.addOnCameraIdleListener { onCameraIdle(map.cameraPosition) }
            applyInteractive()
            applyPadding()
            loadStyle()
        }
    }

    fun setStyle(json: String, palette: MapPalette, offline: Boolean) {
        // The palette is compared too: overlay-only colours (hard, selected, track) are not in the style JSON.
        if (json == styleJson && palette == this.palette) return
        styleJson = json
        this.palette = palette
        this.offline = offline
        loadStyle()
    }

    fun setTrails(trails: List<Trail>) {
        if (trails === this.trails) return
        this.trails = trails
        overlay?.apply { setTrails(trails); setSelected(selectedTrail(), trails) }
    }

    fun setSelected(id: String?) {
        if (id == selectedId) return
        selectedId = id
        overlay?.setSelected(selectedTrail(), trails)
    }

    fun setTrack(points: List<LatLng>) {
        if (points === track) return
        track = points
        overlay?.setTrack(points)
    }

    fun setLocation(point: LatLng?) {
        if (point == location) return
        location = point
        overlay?.setLocation(point)
    }

    fun setInteractive(value: Boolean) {
        if (value == interactive) return
        interactive = value
        applyInteractive()
    }

    /** Insets, in pixels, that overlays cover. The camera centres and fits inside what is left. */
    fun setPadding(left: Int, top: Int, right: Int, bottom: Int) {
        val next = intArrayOf(left, top, right, bottom)
        if (next.contentEquals(padding)) return
        padding = next
        applyPadding()
    }

    fun setPulse(fraction: Float) {
        overlay?.setPulse(fraction)
    }

    fun restore(camera: CameraPosition) {
        map?.moveCamera(CameraUpdateFactory.newCameraPosition(camera))
    }

    fun fit(bounds: GeoBounds, animate: Boolean) {
        val target = LatLngBounds.from(bounds.north, bounds.east, bounds.south, bounds.west)
        val inset = (FIT_INSET_DP * density).toInt()
        move(CameraUpdateFactory.newLatLngBounds(target, inset, inset, inset, inset), animate)
    }

    fun flyTo(point: LatLng, zoom: Double, animate: Boolean = true) {
        val current = map?.cameraPosition?.zoom ?: zoom
        move(CameraUpdateFactory.newLatLngZoom(MapLatLng(point.lat, point.lng), maxOf(zoom, current)), animate)
    }

    private fun move(update: CameraUpdate, animate: Boolean) {
        val map = map ?: return
        if (animate) map.animateCamera(update, CAMERA_MS) else map.moveCamera(update)
    }

    private fun loadStyle() {
        val map = map ?: return
        val json = styleJson ?: return
        val palette = palette ?: return
        ready = false
        overlay = null
        // The online style is built locally, so it loads even when OpenFreeMap is unreachable (a
        // network that is "connected" but has no route to it). If its tile source never reports
        // in, give up on it and let the caller switch to the offline style.
        mapView.removeCallbacks(tilesWatchdog)
        tilesReachable = false
        if (!offline) mapView.postDelayed(tilesWatchdog, TILES_TIMEOUT_MS)
        map.setStyle(Style.Builder().fromJson(json)) { style ->
            overlay = TrailMapOverlay(style, palette, density, offline).also {
                it.setTrails(trails)
                it.setSelected(selectedTrail(), trails)
                it.setTrack(track)
                it.setLocation(location)
            }
            ready = true
        }
    }

    private fun selectedTrail(): Trail? = selectedId?.let { id -> trails.firstOrNull { it.id == id } }

    private fun applyInteractive() {
        map?.uiSettings?.setAllGesturesEnabled(interactive)
    }

    private fun applyPadding() {
        map?.setPadding(padding[0], padding[1], padding[2], padding[3])
    }

    /** Queries a box around the tap so a thin line is easy to hit with a finger. */
    private fun handleMapClick(point: MapLatLng): Boolean {
        val map = map ?: return false
        val overlay = overlay ?: return false
        if (!interactive) return false
        val screen: PointF = map.projection.toScreenLocation(point)
        val half = TAP_TOLERANCE_DP * density
        val box = RectF(screen.x - half, screen.y - half, screen.x + half, screen.y + half)
        val id = map.queryRenderedFeatures(box, *overlay.tappableLayers)
            .firstNotNullOfOrNull { it.getStringProperty(MapGeoJson.PROP_ID) }
        return if (id != null) { onTrailClick(id); true } else { onMapClick(); false }
    }

    private companion object {
        const val CAMERA_MS = 700
        const val TILES_TIMEOUT_MS = 10_000L
        const val FIT_INSET_DP = 48f
        const val TAP_TOLERANCE_DP = 22f
    }
}
