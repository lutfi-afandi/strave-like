package com.mecut.track.tracking

import com.mecut.track.domain.ActivityType
import com.mecut.track.domain.Geo
import com.mecut.track.domain.TrackPoint

/**
 * Drops GPS fixes that would corrupt distance: inaccurate fixes, out-of-order
 * timestamps and teleport-like jumps faster than the sport allows.
 */
class LocationFilter(
    private val type: ActivityType,
    private val maxAccuracyM: Float = 25f,
) {
    enum class Result { ACCEPT, POOR_ACCURACY, STALE, JUMP }

    fun check(previous: TrackPoint?, candidate: TrackPoint): Result {
        if (candidate.accuracy > maxAccuracyM) return Result.POOR_ACCURACY
        if (previous == null) return Result.ACCEPT
        val dt = (candidate.time - previous.time) / 1000.0
        if (dt <= 0) return Result.STALE
        val d = Geo.distance(previous, candidate)
        // Allow the accuracy radius as slack so small jitter is never called a jump.
        if ((d - candidate.accuracy) / dt > type.maxSpeedMps) return Result.JUMP
        return Result.ACCEPT
    }
}
