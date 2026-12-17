package app.switchback.core.map

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.switchback.core.model.LatLng
import app.switchback.core.model.Trail
import kotlinx.coroutines.flow.first
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.geometry.LatLng as MapLatLng

/**
 * A map of trails, optionally with a live GPS [track] drawn on top.
 *
 * Renders OpenFreeMap vector tiles with MapLibre, falling back to a bundled offline style when
 * the device has no connection, so trails always show. In previews and screenshot tests
 * ([LocalInspectionMode]) it draws [TrailMapPreviewCanvas] instead, since MapLibre's native
 * library does not run there.
 *
 * @param selectedTrailId highlighted trail; the camera fits it when [fitToTrails] is true.
 * @param onTrailClick called with the id of a trail whose line or trailhead was tapped.
 * @param track live GPS track, drawn on top in the recording colour.
 * @param myLocation where to draw the location puck. The caller owns permissions and updates.
 * @param fitToTrails fit the camera to [trails] (or the selected trail, or [track] when there are
 *   no trails) instead of [myLocation];
 *   when false and [myLocation] is set, the camera follows it.
 * @param interactive false for small embedded maps (trail detail header): disables all gestures.
 * @param contentPadding the part of the map covered by overlays. The camera fits and centres in
 *   the space that is left, and the attribution sits above it.
 * @param focusLocationToken bump this to fly to [myLocation] (e.g. when a "my location" button is
 *   pressed). If there is no fix yet, the move happens when the first one arrives.
 * @param onMapClick called when the map is tapped away from any trail.
 */
@Composable
fun TrailMap(
    trails: List<Trail>,
    modifier: Modifier = Modifier,
    selectedTrailId: String? = null,
    onTrailClick: (String) -> Unit = {},
    track: List<LatLng> = emptyList(),
    myLocation: LatLng? = null,
    fitToTrails: Boolean = true,
    interactive: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(),
    focusLocationToken: Int = 0,
    onMapClick: () -> Unit = {},
) {
    val context = LocalContext.current
    if (LocalInspectionMode.current || !remember { isMapLibreAvailable(context) }) {
        TrailMapPreviewCanvas(trails, modifier, selectedTrailId, track, myLocation, contentPadding)
        return
    }
    MapLibreTrailMap(
        trails, modifier, selectedTrailId, onTrailClick, track, myLocation, fitToTrails, interactive,
        contentPadding, focusLocationToken, onMapClick,
    )
}

/** Initialises MapLibre; false where its native library cannot load (e.g. plain JVM tests). */
private fun isMapLibreAvailable(context: Context): Boolean =
    try {
        MapLibre.getInstance(context.applicationContext)
        true
    } catch (_: Throwable) {
        false
    }

@Composable
private fun MapLibreTrailMap(
    trails: List<Trail>,
    modifier: Modifier,
    selectedTrailId: String?,
    onTrailClick: (String) -> Unit,
    track: List<LatLng>,
    myLocation: LatLng?,
    fitToTrails: Boolean,
    interactive: Boolean,
    contentPadding: PaddingValues,
    focusLocationToken: Int,
    onMapClick: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val palette = rememberMapPalette()
    val isOnline by rememberIsOnline()
    var styleFailed by remember { mutableStateOf(false) }
    // A failed load is retried when the connection changes.
    LaunchedEffect(isOnline) { styleFailed = false }
    val online = isOnline && !styleFailed

    // The camera survives configuration changes, tab switches and process death.
    var savedCamera by rememberSaveable(stateSaver = CameraSaver) { mutableStateOf<CameraPosition?>(null) }

    val engine = remember {
        val options = MapLibreMapOptions.createFromAttributes(context)
            .textureMode(true) // a TextureView composes correctly with Compose overlays and transitions
            .apply { (savedCamera ?: initialCamera(trails))?.let(::camera) }
        TrailMapEngine(MapView(context, options), density.density, onLoadFailed = { styleFailed = true })
    }
    MapViewLifecycle(engine.mapView)

    engine.onTrailClick = onTrailClick
    engine.onMapClick = onMapClick
    engine.onCameraIdle = { savedCamera = it }
    engine.setStyle(remember(palette, online) { MapStyle.json(palette, online) }, palette, offline = !online)
    engine.setTrails(trails)
    engine.setSelected(selectedTrailId)
    engine.setTrack(track)
    engine.setLocation(myLocation)
    engine.setInteractive(interactive)
    with(density) {
        engine.setPadding(
            contentPadding.calculateStartPadding(layoutDirection).roundToPx(),
            contentPadding.calculateTopPadding().roundToPx(),
            contentPadding.calculateEndPadding(layoutDirection).roundToPx(),
            contentPadding.calculateBottomPadding().roundToPx(),
        )
    }

    var size by remember { mutableStateOf(IntSize.Zero) }
    val canMoveCamera = engine.ready && size != IntSize.Zero

    // Frame the selected trail, or all trails. The very first frame is not animated, and is
    // skipped altogether when a saved camera was restored.
    var restoredCamera by remember { mutableStateOf(savedCamera != null) }
    LaunchedEffect(canMoveCamera, fitToTrails, trails, selectedTrailId, trails.isEmpty() && track.isNotEmpty()) {
        if (!canMoveCamera || !fitToTrails) return@LaunchedEffect
        if (restoredCamera) {
            restoredCamera = false
            savedCamera?.let(engine::restore)
            return@LaunchedEffect
        }
        cameraTarget(trails, selectedTrailId, track)?.let { engine.fit(it, animate = engine.hasFitOnce) }
        engine.hasFitOnce = true
    }

    // Follow the location when not fitting trails, and fly to it on request.
    LaunchedEffect(canMoveCamera, fitToTrails, myLocation) {
        if (canMoveCamera && !fitToTrails && myLocation != null) engine.flyTo(myLocation, FOLLOW_ZOOM)
    }
    var pendingFocus by remember { mutableStateOf(false) }
    LaunchedEffect(focusLocationToken) { if (focusLocationToken != 0) pendingFocus = true }
    LaunchedEffect(canMoveCamera, pendingFocus, myLocation) {
        if (canMoveCamera && pendingFocus && myLocation != null) {
            pendingFocus = false
            engine.flyTo(myLocation, FOCUS_ZOOM)
        }
    }

    // Pulse the puck while there is one on screen.
    LaunchedEffect(engine.ready, myLocation != null) {
        if (!engine.ready || myLocation == null) return@LaunchedEffect
        animate(0f, 1f, animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart)) { value, _ ->
            engine.setPulse(value)
        }
    }

    Box(modifier.onSizeChanged { size = it }) {
        AndroidView(factory = { engine.mapView }, modifier = Modifier.fillMaxSize())
        MapAttribution(
            online = online,
            modifier = Modifier.align(Alignment.BottomStart).padding(contentPadding).padding(8.dp),
        )
    }
}

private const val FOLLOW_ZOOM = 15.0
private const val FOCUS_ZOOM = 14.0

/** Where the camera starts before the first fit: the middle of the data, so there is no jump from 0,0. */
private fun initialCamera(trails: List<Trail>): CameraPosition? =
    GeoBounds.of(trails)?.center?.let { CameraPosition.Builder().target(MapLatLng(it.lat, it.lng)).zoom(9.0).build() }

private val CameraSaver = listSaver<CameraPosition?, Double>(
    save = { p -> p?.let { listOf(it.target!!.latitude, it.target!!.longitude, it.zoom, it.bearing, it.tilt) } ?: emptyList() },
    restore = { l ->
        if (l.size == 5) CameraPosition.Builder().target(MapLatLng(l[0], l[1])).zoom(l[2]).bearing(l[3]).tilt(l[4]).build() else null
    },
)
