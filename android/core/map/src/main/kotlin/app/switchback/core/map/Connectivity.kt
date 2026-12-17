package app.switchback.core.map

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Whether the device currently has a working internet connection. Updates as it changes. */
@Composable
internal fun rememberIsOnline(): State<Boolean> {
    val context = LocalContext.current.applicationContext
    val manager = remember(context) { context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }
    val online = remember(manager) { mutableStateOf(manager?.hasInternet() ?: true) }
    DisposableEffect(manager) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                online.value = capabilities.hasInternet()
            }
            override fun onLost(network: Network) {
                online.value = manager?.hasInternet() ?: false
            }
        }
        val registered = runCatching { manager?.registerDefaultNetworkCallback(callback) }.isSuccess
        onDispose { if (registered) manager?.unregisterNetworkCallback(callback) }
    }
    return online
}

private fun ConnectivityManager.hasInternet(): Boolean =
    runCatching { getNetworkCapabilities(activeNetwork)?.hasInternet() ?: false }.getOrDefault(true)

private fun NetworkCapabilities.hasInternet() =
    hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
