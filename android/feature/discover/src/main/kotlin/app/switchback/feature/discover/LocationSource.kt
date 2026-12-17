package app.switchback.feature.discover

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import app.switchback.core.model.LatLng
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Where the user is. Emits the last known position first (if any), then one fresh fix. */
fun interface LocationSource {
    fun locations(): Flow<LatLng>
}

/** Plain Android `LocationManager`; no Play Services. Needs coarse or fine location permission. */
class SystemLocationSource(context: Context) : LocationSource {
    private val manager = context.applicationContext.getSystemService(LocationManager::class.java)

    override fun locations(): Flow<LatLng> = flow {
        val lm = manager ?: return@flow
        lastKnown(lm)?.let { emit(it.toLatLng()) }
        withTimeoutOrNull(FIX_TIMEOUT_MILLIS) { singleUpdate(lm) }?.let { emit(it.toLatLng()) }
    }

    @SuppressLint("MissingPermission")
    private fun lastKnown(lm: LocationManager): Location? = try {
        lm.getProviders(true).mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
    } catch (_: SecurityException) {
        null
    }

    private fun pickProvider(lm: LocationManager): String? {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }
        return candidates.firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    private suspend fun singleUpdate(lm: LocationManager): Location? {
        val provider = pickProvider(lm) ?: return null
        return try {
            suspendCancellableCoroutine { cont ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    lm.getCurrentLocation(provider, signal, Runnable::run) { cont.resume(it) }
                } else {
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            lm.removeUpdates(this)
                            if (cont.isActive) cont.resume(location)
                        }

                        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                        override fun onProviderEnabled(provider: String) = Unit
                        override fun onProviderDisabled(provider: String) = Unit
                    }
                    cont.invokeOnCancellation { lm.removeUpdates(listener) }
                    lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                }
            }
        } catch (_: SecurityException) {
            null
        }
    }

    private fun Location.toLatLng() = LatLng(latitude, longitude)

    private companion object {
        const val FIX_TIMEOUT_MILLIS = 20_000L
    }
}
