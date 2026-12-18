package app.switchback.feature.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import app.switchback.core.model.LatLng
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** The device's position from the platform [LocationManager]; no Google Play services involved. */
class DeviceLocation(private val context: Context) {
    private val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    fun hasPermission(): Boolean = granted(Manifest.permission.ACCESS_COARSE_LOCATION) || granted(Manifest.permission.ACCESS_FINE_LOCATION)

    /** Whether location is switched on in system settings. */
    fun isEnabled(): Boolean = LocationManagerCompat.isLocationEnabled(manager)

    /**
     * The most recent fix the platform already has, without asking for a new one or for
     * permission. Null when permission was never granted or there is no fix yet.
     */
    @SuppressLint("MissingPermission") // checked here and in providers()
    fun lastKnown(): LatLng? {
        if (!hasPermission()) return null
        return providers().mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
            ?.toLatLng()
    }

    /**
     * The last known fix, if any, then every update while collected. Uses GPS when the fine
     * permission was granted and the network provider otherwise.
     */
    @SuppressLint("MissingPermission") // checked in providers()
    fun updates(): Flow<LatLng> = callbackFlow {
        val providers = providers()
        providers.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
            ?.let { trySend(it.toLatLng()) }

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) { trySend(location.toLatLng()) }
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
            @Deprecated("Never called on current Android versions")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        providers.forEach { manager.requestLocationUpdates(it, UPDATE_INTERVAL_MS, MIN_DISTANCE_M, listener, Looper.getMainLooper()) }
        awaitClose { manager.removeUpdates(listener) }
    }

    private fun providers(): List<String> = buildList {
        if (granted(Manifest.permission.ACCESS_FINE_LOCATION)) add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
    }.filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun Location.toLatLng() = LatLng(latitude, longitude)

    private companion object {
        const val UPDATE_INTERVAL_MS = 2_000L
        const val MIN_DISTANCE_M = 3f
    }
}
