package com.mecut.jejak.tracking

import com.mecut.jejak.domain.ActivityType
import com.mecut.jejak.domain.ElevationGainCounter
import com.mecut.jejak.domain.Geo
import com.mecut.jejak.domain.TrackPoint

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
    /** Treadmill only: steps counted while recording, and whether the phone has a step counter. */
    val steps: Int = 0,
    val stepSensor: Boolean = false,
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
    /** Treadmill: metres per step, calibrated from the treadmill's own display (see Dart side). */
    private val strideM: Double = 0.0,
    /** Treadmill: false when the phone has no step counter or the permission was refused. */
    private val stepSensor: Boolean = false,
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

    // Treadmill state. The step counter reports a running total since boot.
    private var stepBase: Long? = null
    private var steps = 0
    private var lastStepAt: Long? = null
    private val stepWindow = ArrayDeque<Pair<Long, Double>>() // (now, distance) for the live speed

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

    /**
     * Treadmill: a new step-counter total. Steps taken while paused are skipped. Steps after an
     * auto-pause resume the recording; the returned point (at the distance before these steps, in the
     * new segment) must be persisted so the steps that woke it up are not lost across the segment gap.
     */
    fun onSteps(total: Long, now: Long, wallTime: Long): TrackPoint? {
        val base = stepBase
        stepBase = total
        if (base == null || status == TrackingStatus.PAUSED) return null
        val delta = (total - base).toInt()
        if (delta <= 0) return null
        lastStepAt = now
        var boundary: TrackPoint? = null
        if (status == TrackingStatus.AUTO_PAUSED) {
            status = TrackingStatus.RECORDING
            segment++
            lastTick = now
            boundary = treadmillPoint(wallTime).also { points += it }
        }
        steps += delta
        distance += delta * strideM
        return boundary
    }

    /** Treadmill: the point to store for this second, or null when not recording. */
    fun sample(wallTime: Long): TrackPoint? {
        if (type != ActivityType.TREADMILL || status != TrackingStatus.RECORDING) return null
        return treadmillPoint(wallTime).also { points += it }
    }

    private fun treadmillPoint(wallTime: Long) =
        TrackPoint(wallTime, Geo.latForDistance(distance), 0.0, null, null, 0f, segment)

    /** Advances moving time; call about once per second. */
    fun tick(now: Long) {
        val last = lastTick
        if (status == TrackingStatus.RECORDING && last != null) movingMs += now - last
        lastTick = now
        if (type == ActivityType.TREADMILL) treadmillTick(now)
    }

    private fun treadmillTick(now: Long) {
        // Live speed: distance over the last ~10 s. The step counter reports in bursts, so shorter is jumpy.
        stepWindow.addLast(now to distance)
        while (stepWindow.size > 2 && now - stepWindow.first().first > SPEED_WINDOW_TREADMILL_MS) stepWindow.removeFirst()
        val (t0, d0) = stepWindow.first()
        currentSpeed = if (now > t0) (distance - d0) / ((now - t0) / 1000.0) else 0.0
        // Auto-pause when the steps stop. Without a step counter there is nothing to go by.
        if (autoPause && stepSensor && status == TrackingStatus.RECORDING) {
            val since = lastStepAt ?: now.also { lastStepAt = it }
            if (now - since >= TREADMILL_AUTO_PAUSE_MS) status = TrackingStatus.AUTO_PAUSED
        }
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
            stepWindow.clear()
            lastStepAt = now
        }
    }

    private companion object {
        const val TRUSTED_REPORTED_SPEED = 0.3
        const val SPEED_WINDOW_MS = 4_000L
        const val SPEED_HISTORY_MS = 15_000L
        const val SPEED_WINDOW_TREADMILL_MS = 10_000L
        /** Step counters batch for a few seconds, so wait longer than the GPS auto-pause. */
        const val TREADMILL_AUTO_PAUSE_MS = 12_000L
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
        gpsAccuracyM = if (type == ActivityType.TREADMILL) null else lastAccuracy,
        steps = steps,
        stepSensor = stepSensor,
    )
}
