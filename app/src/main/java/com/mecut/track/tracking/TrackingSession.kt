package com.mecut.track.tracking

import com.mecut.track.domain.ActivityType
import com.mecut.track.domain.ElevationGainCounter
import com.mecut.track.domain.Geo
import com.mecut.track.domain.TrackPoint

enum class TrackingStatus { IDLE, RECORDING, PAUSED, AUTO_PAUSED }

/** Immutable view of a live recording, published to the UI. */
data class LiveStats(
    val status: TrackingStatus = TrackingStatus.IDLE,
    val type: ActivityType = ActivityType.RUN,
    val activityId: Long = 0,
    val startTime: Long = 0,
    val points: List<TrackPoint> = emptyList(),
    val distanceM: Double = 0.0,
    val movingTimeMs: Long = 0,
    val currentSpeedMps: Double = 0.0,
    val elevationGainM: Double = 0.0,
    val gpsAccuracyM: Float? = null,
) {
    val avgSpeedMps: Double get() = if (movingTimeMs > 0) distanceM / (movingTimeMs / 1000.0) else 0.0
    val isActive: Boolean get() = status != TrackingStatus.IDLE
}

/**
 * Pure recording logic, independent of Android so it can be unit-tested.
 * Time values are monotonic milliseconds supplied by the caller.
 */
class TrackingSession(
    val type: ActivityType,
    val activityId: Long,
    val startTime: Long,
    private val autoPause: Boolean,
    private val autoPauseDelayMs: Long = 6_000,
) {
    var status = TrackingStatus.RECORDING
        private set
    private val filter = LocationFilter(type)
    private val points = mutableListOf<TrackPoint>()
    private var segment = 0
    private var distance = 0.0
    private var movingMs = 0L
    private var lastTick: Long? = null
    private var lastFastAt: Long? = null
    private var currentSpeed = 0.0
    private var lastAccuracy: Float? = null
    private val elevation = ElevationGainCounter()
    private var lastAccepted: TrackPoint? = null
    private val recent = ArrayDeque<TrackPoint>()

    /** Adds a fix; returns the point to persist, or null when filtered out. */
    fun onLocation(raw: TrackPoint, now: Long): TrackPoint? {
        lastAccuracy = raw.accuracy
        if (status == TrackingStatus.PAUSED) return null
        val prev = lastAccepted
        if (filter.check(prev, raw) != LocationFilter.Result.ACCEPT) return null

        currentSpeed = speedOf(raw)

        if (autoPause) {
            if (currentSpeed >= type.autoPauseSpeedMps) {
                lastFastAt = now
                if (status == TrackingStatus.AUTO_PAUSED) {
                    status = TrackingStatus.RECORDING
                    segment++
                    lastTick = now
                }
            } else if (status == TrackingStatus.RECORDING) {
                val since = lastFastAt ?: now.also { lastFastAt = it }
                if (now - since >= autoPauseDelayMs) {
                    tick(now)
                    status = TrackingStatus.AUTO_PAUSED
                }
            }
        }

        val point = raw.copy(segment = segment)
        lastAccepted = point
        if (status == TrackingStatus.AUTO_PAUSED) return null
        val last = points.lastOrNull()
        if (last != null && last.segment == point.segment) distance += Geo.distance(last, point)
        elevation.add(point.altitude)
        points += point
        return point
    }

    /**
     * Doppler speed from the chip is trusted only when clearly moving: some devices and the
     * emulator report ~0 while the position changes. Otherwise use straight-line displacement
     * over ~4 s, which cancels most GPS jitter (jitter wanders, it does not travel).
     */
    private fun speedOf(p: TrackPoint): Double {
        recent.addLast(p)
        while (recent.size > 2 && p.time - recent.first().time > SPEED_HISTORY_MS) recent.removeFirst()
        val reported = p.speed?.toDouble() ?: 0.0
        if (reported >= TRUSTED_REPORTED_SPEED) return reported
        val ref = recent.lastOrNull { p.time - it.time >= SPEED_WINDOW_MS } ?: recent.first()
        val dt = (p.time - ref.time) / 1000.0
        return if (dt > 0) Geo.distance(ref, p) / dt else 0.0
    }

    /** Advances moving time; call about once per second. */
    fun tick(now: Long) {
        val last = lastTick
        if (status == TrackingStatus.RECORDING && last != null) movingMs += now - last
        lastTick = now
    }

    fun pause(now: Long) {
        if (status == TrackingStatus.RECORDING || status == TrackingStatus.AUTO_PAUSED) {
            tick(now)
            status = TrackingStatus.PAUSED
        }
    }

    fun resume(now: Long) {
        if (status == TrackingStatus.PAUSED) {
            status = TrackingStatus.RECORDING
            segment++
            lastTick = now
            lastFastAt = now
            lastAccepted = null
            recent.clear()
        }
    }

    private companion object {
        const val TRUSTED_REPORTED_SPEED = 0.3
        const val SPEED_WINDOW_MS = 4_000L
        const val SPEED_HISTORY_MS = 15_000L
    }

    fun snapshot(): LiveStats = LiveStats(
        status = status,
        type = type,
        activityId = activityId,
        startTime = startTime,
        points = points.toList(),
        distanceM = distance,
        movingTimeMs = movingMs,
        currentSpeedMps = if (status == TrackingStatus.RECORDING) currentSpeed else 0.0,
        elevationGainM = elevation.gain,
        gpsAccuracyM = lastAccuracy,
    )
}
