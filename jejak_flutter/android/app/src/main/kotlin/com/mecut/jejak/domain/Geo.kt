package com.mecut.jejak.domain

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object Geo {
    private const val EARTH_RADIUS_M = 6_371_000.0

    /** Great-circle distance in metres. */
    fun distance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).let { it * it } +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).let { it * it }
        return 2 * EARTH_RADIUS_M * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    fun distance(a: TrackPoint, b: TrackPoint) = distance(a.lat, a.lon, b.lat, b.lon)

    /**
     * Treadmill points have no real position. They are stored along the prime meridian (lon 0) with
     * the latitude encoding the distance covered so far, so [distance] between two of them is exactly
     * the distance walked, and splits, speed charts and best pace work unchanged.
     */
    fun latForDistance(meters: Double): Double = Math.toDegrees(meters / EARTH_RADIUS_M)
}

/**
 * Counts climbing while ignoring GPS altitude noise: a climb only counts
 * once the altitude has risen [threshold] metres above the last low point.
 */
class ElevationGainCounter(private val threshold: Double = 3.0) {
    var gain = 0.0
        private set
    private var reference: Double? = null

    fun add(altitude: Double?) {
        if (altitude == null) return
        val ref = reference
        when {
            ref == null -> reference = altitude
            altitude - ref >= threshold -> { gain += altitude - ref; reference = altitude }
            altitude < ref -> reference = altitude
        }
    }
}
