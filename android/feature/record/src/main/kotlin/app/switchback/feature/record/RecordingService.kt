package app.switchback.feature.record

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import app.switchback.core.model.Format
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps the hike recording while the app is in the background.
 *
 * It owns nothing but the location subscription and the notification: the track itself lives in
 * [HikeRecorder], which the screens read. The service stops itself when the recorder goes idle.
 */
class RecordingService : LifecycleService() {
    private val recorder: Recorder = HikeRecorder
    private lateinit var locationManager: LocationManager
    private var feedJob: Job? = null
    private var subscribed = false

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            recorder.onFix(location.toFix())
        }

        override fun onProviderEnabled(provider: String) = resubscribe()
        override fun onProviderDisabled(provider: String) = resubscribe()

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
    }

    override fun onCreate() {
        super.onCreate()
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_PAUSE -> recorder.pause()
            ACTION_RESUME -> recorder.resume()
            ACTION_STOP -> {
                // Saving needs the app's repositories, and Android blocks starting the app from a
                // notification action, so Stop pauses and asks the screen to confirm the finish.
                // The notification then invites the user to open the app.
                recorder.pause()
                recorder.requestFinish()
            }
        }
        if (!recorder.state.value.isActive) {
            // A service started with startForegroundService must still enter the foreground.
            if (intent?.action == null) enterForeground()
            stopSelf()
            return START_NOT_STICKY
        }
        enterForeground()
        if (feedJob == null) feedJob = lifecycleScope.launch { run() }
        return START_NOT_STICKY
    }

    private fun enterForeground() {
        val notification = buildNotification(recorder.state.value, System.currentTimeMillis())
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    private suspend fun run() {
        // Tick once a second: refresh the notification and, for a simulated walk, produce a fix.
        var simulator: WalkSimulator? = null
        var walkMillis = 0L
        val statusWatcher = lifecycleScope.launch {
            recorder.state.distinctUntilChangedBy { it.status to it.simulated }.collect { s ->
                when {
                    !s.isActive -> {
                        unsubscribe()
                        stopSelf()
                    }
                    s.status == RecorderStatus.Recording && !s.simulated -> subscribe()
                    else -> unsubscribe()
                }
            }
        }
        try {
            while (true) {
                val state = recorder.state.value
                if (!state.isActive) break
                val now = System.currentTimeMillis()
                if (state.simulated && state.status == RecorderStatus.Recording) {
                    val route = recorder.simulationRoute()
                    if (simulator == null && route.size >= 2) simulator = WalkSimulator(route, now)
                    simulator?.let {
                        walkMillis += TICK_MILLIS
                        recorder.onFix(it.fixAt(walkMillis).copy(timeMillis = now))
                    }
                }
                notify(buildNotification(recorder.state.value, now))
                delay(TICK_MILLIS)
            }
        } finally {
            statusWatcher.cancel()
        }
    }

    private fun resubscribe() {
        if (subscribed) {
            unsubscribe()
            subscribe()
        }
    }

    @SuppressLint("MissingPermission")
    private fun subscribe() {
        if (subscribed) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        val provider = when {
            runCatching { locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) -> LocationManager.GPS_PROVIDER
            runCatching { locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) -> LocationManager.NETWORK_PROVIDER
            else -> return
        }
        try {
            locationManager.requestLocationUpdates(provider, UPDATE_INTERVAL_MILLIS, 0f, listener, Looper.getMainLooper())
            subscribed = true
        } catch (_: SecurityException) {
            // Permission revoked while recording; the track simply stops growing.
        } catch (_: IllegalArgumentException) {
            // Provider vanished between the check and the request.
        }
    }

    private fun unsubscribe() {
        if (!subscribed) return
        locationManager.removeUpdates(listener)
        subscribed = false
    }

    override fun onDestroy() {
        unsubscribe()
        feedJob = null
        super.onDestroy()
    }

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.record_channel_name), NotificationManager.IMPORTANCE_LOW)
        channel.description = getString(R.string.record_channel_description)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission")
    private fun notify(notification: Notification) {
        // Without POST_NOTIFICATIONS the foreground service still runs; the notification is hidden.
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(state: RecorderState, nowMillis: Long): Notification {
        val paused = state.status == RecorderStatus.Paused
        val text = if (state.finishRequested) {
            getString(R.string.record_notification_finish)
        } else {
            Format.durationMillis(state.elapsedMillis(nowMillis)) + " · " +
                Format.distance(state.stats.distanceMeters, state.units)
        }
        val toggle = if (paused) {
            NotificationCompat.Action(0, getString(R.string.record_action_resume), servicePendingIntent(ACTION_RESUME))
        } else {
            NotificationCompat.Action(0, getString(R.string.record_action_pause), servicePendingIntent(ACTION_PAUSE))
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_recording)
            .setContentTitle(getString(if (paused) R.string.record_notification_paused else R.string.record_notification_recording))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(
                PendingIntent.getActivity(this, 0, launchIntent(this), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
            )
            .addAction(toggle)
            .addAction(0, getString(R.string.record_action_stop), servicePendingIntent(ACTION_STOP))
            .build()
    }

    private fun servicePendingIntent(action: String): PendingIntent {
        val intent = Intent(this, RecordingService::class.java).setAction(action)
        return PendingIntent.getService(this, action.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    companion object {
        private const val CHANNEL_ID = "hike_recording"
        private const val NOTIFICATION_ID = 4011
        private const val TICK_MILLIS = 1_000L
        private const val UPDATE_INTERVAL_MILLIS = 1_000L
        private const val ACTION_PAUSE = "app.switchback.feature.record.PAUSE"
        private const val ACTION_RESUME = "app.switchback.feature.record.RESUME"
        private const val ACTION_STOP = "app.switchback.feature.record.STOP"

        /** Starts the foreground service. Call while the app is visible (Android 14 requires it). */
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, RecordingService::class.java))
        }

        private fun launchIntent(context: Context): Intent =
            requireNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName)) {
                "No launcher activity for ${context.packageName}"
            }
    }
}

private fun Location.toFix() = Fix(
    lat = latitude,
    lng = longitude,
    timeMillis = System.currentTimeMillis(),
    altitudeMeters = if (hasAltitude()) altitude else null,
    accuracyMeters = if (hasAccuracy()) accuracy else null,
    speedMetersPerSecond = if (hasSpeed()) speed else null,
)
