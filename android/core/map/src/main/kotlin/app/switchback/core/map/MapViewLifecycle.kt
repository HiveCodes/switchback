package app.switchback.core.map

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.maplibre.android.maps.MapView

/**
 * Forwards the host lifecycle to [mapView], as MapLibre requires, and tears it down when the
 * composable leaves the composition (a tab switch, say) even though the activity lives on.
 */
@Composable
internal fun MapViewLifecycle(mapView: MapView) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    DisposableEffect(mapView, lifecycle) {
        // Where the MapView is in its own lifecycle; the host's may be ahead of or behind it.
        var state = Lifecycle.State.INITIALIZED
        fun advanceTo(target: Lifecycle.State) {
            while (state != target) {
                when {
                    state == Lifecycle.State.INITIALIZED -> { mapView.onCreate(null); state = Lifecycle.State.CREATED }
                    state == Lifecycle.State.CREATED && target >= Lifecycle.State.STARTED -> { mapView.onStart(); state = Lifecycle.State.STARTED }
                    state == Lifecycle.State.STARTED && target == Lifecycle.State.RESUMED -> { mapView.onResume(); state = Lifecycle.State.RESUMED }
                    state == Lifecycle.State.RESUMED -> { mapView.onPause(); state = Lifecycle.State.STARTED }
                    state == Lifecycle.State.STARTED -> { mapView.onStop(); state = Lifecycle.State.CREATED }
                    state == Lifecycle.State.CREATED -> { mapView.onDestroy(); state = Lifecycle.State.DESTROYED }
                    else -> return
                }
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> advanceTo(Lifecycle.State.CREATED)
                Lifecycle.Event.ON_START -> advanceTo(Lifecycle.State.STARTED)
                Lifecycle.Event.ON_RESUME -> advanceTo(Lifecycle.State.RESUMED)
                Lifecycle.Event.ON_PAUSE -> advanceTo(Lifecycle.State.STARTED)
                Lifecycle.Event.ON_STOP -> advanceTo(Lifecycle.State.CREATED)
                Lifecycle.Event.ON_DESTROY -> advanceTo(Lifecycle.State.DESTROYED)
                else -> Unit
            }
        }
        val callbacks = object : ComponentCallbacks2 {
            override fun onConfigurationChanged(newConfig: Configuration) = Unit
            override fun onLowMemory() = mapView.onLowMemory()
            override fun onTrimMemory(level: Int) {
                if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) mapView.onLowMemory()
            }
        }
        val app: Context = context.applicationContext
        lifecycle.addObserver(observer)
        app.registerComponentCallbacks(callbacks)
        onDispose {
            lifecycle.removeObserver(observer)
            app.unregisterComponentCallbacks(callbacks)
            advanceTo(Lifecycle.State.DESTROYED)
        }
    }
}
