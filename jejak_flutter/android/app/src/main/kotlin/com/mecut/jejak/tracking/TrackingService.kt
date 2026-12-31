package com.mecut.jejak.tracking

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Looper
import android.os.PowerManager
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
 *
 * Treadmill recordings use no GPS: they listen to the step counter instead and hold a partial wake
 * lock, because without location updates nothing else wakes the CPU for the one-second samples.
 */
class TrackingService : LifecycleService() {

    private val manager by lazy { (application as JejakApp).tracking }
    private val fused by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private var ticker: Job? = null
    private var subscribed = false
    private var stepsRegistered = false
    private var wakeLock: PowerManager.WakeLock? = null
    private val sensors by lazy { getSystemService(SensorManager::class.java) }

    private val stepListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (manager.onSteps(event.values[0].toLong())) lifecycleScope.launch { manager.flush() }
        }
        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
    }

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
                intent.getDoubleExtra(EXTRA_STRIDE, 0.75),
            )
            ACTION_PAUSE -> lifecycleScope.launch { manager.pauseSession(); updateNotification() }
            ACTION_RESUME -> { manager.resumeSession(); updateNotification() }
            ACTION_STOP -> stop()
            else -> if (!manager.state.value.isActive) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun start(type: ActivityType, autoPause: Boolean, weightKg: Double, strideM: Double) {
        createChannel()
        val indoor = !type.hasRoute
        val fgsType = when {
            indoor && Build.VERSION.SDK_INT >= 34 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
            indoor -> 0 // before Android 14 a type is optional
            Build.VERSION.SDK_INT >= 29 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            else -> 0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), fgsType)
        if (!indoor && !hasLocationPermission()) { stopSelf(); return }
        val stepSensor = indoor && (hasStepCounter() || manager.fakeStepSensor)
        lifecycleScope.launch {
            manager.begin(type, autoPause, weightKg, strideM, stepSensor)
            if (indoor) {
                acquireWakeLock()
                registerSteps()
            } else {
                subscribe()
            }
            ticker?.cancel()
            ticker = launch {
                while (isActive) {
                    delay(1000)
                    if (manager.tick()) manager.flush()
                    updateNotification()
                }
            }
        }
    }

    private fun hasStepCounter(): Boolean {
        if (sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) == null) return false
        return Build.VERSION.SDK_INT < 29 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
    }

    private fun registerSteps() {
        if (manager.fakeStepSensor) { manager.onSteps(manager.fakeStepTotal); return } // debug builds only
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return
        if (!hasStepCounter()) return
        // No batching delay: the live distance should move while walking.
        stepsRegistered = sensors.registerListener(stepListener, sensor, SensorManager.SENSOR_DELAY_NORMAL, 0)
    }

    private fun unregisterSteps() {
        if (stepsRegistered) sensors.unregisterListener(stepListener)
        stepsRegistered = false
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "jejak:treadmill")
            .apply { acquire(WAKE_LOCK_MAX_MS) }
    }

    private fun releaseWakeLock() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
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
            unregisterSteps()
            manager.finish()
            releaseWakeLock()
            ServiceCompat.stopForeground(this@TrackingService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        if (subscribed) fused.removeLocationUpdates(callback)
        unregisterSteps()
        releaseWakeLock()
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
        const val EXTRA_STRIDE = "stride_m"
        /** Safety net: the lock is released on finish; this only bounds a forgotten recording. */
        private const val WAKE_LOCK_MAX_MS = 6 * 60 * 60 * 1000L
        private const val CHANNEL_ID = "tracking"
        private const val NOTIFICATION_ID = 7
    }
}
