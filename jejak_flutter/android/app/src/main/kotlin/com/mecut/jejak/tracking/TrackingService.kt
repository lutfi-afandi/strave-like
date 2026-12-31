package com.mecut.jejak.tracking

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.mecut.jejak.JejakApp
import com.mecut.jejak.MainActivity
import com.mecut.jejak.R
import com.mecut.jejak.domain.ActivityType
import com.mecut.jejak.domain.Format
import com.mecut.jejak.domain.TrackPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps GPS recording alive with the screen off, even when the Flutter UI
 * is gone. It owns the location subscription and a one-second ticker. Same as the Kotlin app.
 */
class TrackingService : LifecycleService() {

    private val manager by lazy { (application as JejakApp).tracking }
    private val fused by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private var ticker: Job? = null
    private var subscribed = false

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            var shouldFlush = false
            for (loc in result.locations) {
                val point = TrackPoint(
                    time = loc.time,
                    lat = loc.latitude,
                    lon = loc.longitude,
                    altitude = if (loc.hasAltitude()) loc.altitude else null,
                    speed = if (loc.hasSpeed()) loc.speed else null,
                    accuracy = if (loc.hasAccuracy()) loc.accuracy else 0f,
                    segment = 0,
                )
                shouldFlush = manager.onLocation(point) || shouldFlush
            }
            if (shouldFlush) lifecycleScope.launch { manager.flush() }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> start(
                ActivityType.from(intent.getStringExtra(EXTRA_TYPE) ?: ""),
                intent.getBooleanExtra(EXTRA_AUTO_PAUSE, true),
                intent.getDoubleExtra(EXTRA_WEIGHT, 65.0),
            )
            ACTION_PAUSE -> lifecycleScope.launch { manager.pauseSession(); updateNotification() }
            ACTION_RESUME -> { manager.resumeSession(); updateNotification() }
            ACTION_STOP -> stop()
            else -> if (!manager.state.value.isActive) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun start(type: ActivityType, autoPause: Boolean, weightKg: Double) {
        createChannel()
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification(),
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0,
        )
        if (!hasLocationPermission()) { stopSelf(); return }
        lifecycleScope.launch {
            manager.begin(type, autoPause, weightKg)
            subscribe()
            ticker?.cancel()
            ticker = launch {
                while (isActive) {
                    delay(1000)
                    manager.tick()
                    updateNotification()
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun subscribe() {
        if (subscribed) return
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(500L)
            .setWaitForAccurateLocation(false)
            .build()
        fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
        subscribed = true
    }

    private fun stop() {
        lifecycleScope.launch {
            ticker?.cancel()
            fused.removeLocationUpdates(callback)
            subscribed = false
            manager.finish()
            ServiceCompat.stopForeground(this@TrackingService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        if (subscribed) fused.removeLocationUpdates(callback)
        super.onDestroy()
    }

    private fun hasLocationPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Perekaman aktivitas", NotificationManager.IMPORTANCE_LOW)
        )
    }

    private fun updateNotification() {
        if (!manager.state.value.isActive) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): android.app.Notification {
        val s = manager.state.value
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val paused = s.status == TrackingStatus.PAUSED
        val toggle = PendingIntent.getService(
            this, 1,
            Intent(this, TrackingService::class.java).setAction(if (paused) ACTION_RESUME else ACTION_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val title = when (s.status) {
            TrackingStatus.PAUSED -> "Dijeda · ${s.type.label}"
            TrackingStatus.AUTO_PAUSED -> "Jeda otomatis · ${s.type.label}"
            else -> "Merekam ${s.type.label}"
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_jejak)
            .setContentTitle(title)
            .setContentText("${Format.distanceKm(s.distanceM)} km · ${Format.duration(s.movingTimeMs)}")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setColor(0xFF059669.toInt())
            .addAction(0, if (paused) "Lanjut" else "Jeda", toggle)
            .build()
    }

    companion object {
        const val ACTION_START = "start"
        const val ACTION_PAUSE = "pause"
        const val ACTION_RESUME = "resume"
        const val ACTION_STOP = "stop"
        const val EXTRA_TYPE = "type"
        const val EXTRA_AUTO_PAUSE = "auto_pause"
        const val EXTRA_WEIGHT = "weight_kg"
        private const val CHANNEL_ID = "tracking"
        private const val NOTIFICATION_ID = 7
    }
}
