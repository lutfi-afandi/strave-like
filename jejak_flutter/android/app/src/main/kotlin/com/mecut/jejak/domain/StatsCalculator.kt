package com.mecut.jejak.domain

import kotlin.math.max

object StatsCalculator {

    /** Full statistics for a finished activity, computed from its stored points. */
    fun compute(
        points: List<TrackPoint>,
        type: ActivityType,
        weightKg: Double,
        elapsedTimeMs: Long,
    ): ActivityStats {
        var distance = 0.0
        var moving = 0L
        var maxSpeed = 0.0
        val elevation = ElevationGainCounter()
        val splits = mutableListOf<Split>()
        val speedSeries = mutableListOf<SeriesPoint>()
        val elevationSeries = mutableListOf<SeriesPoint>()

        var splitStartDistance = 0.0
        var splitStartTime = 0L
        var splitStartAlt: Double? = points.firstOrNull()?.altitude
        var lastAlt: Double? = splitStartAlt
        // Cumulative moving distance/time per point, for windowed speeds.
        val cumD = DoubleArray(points.size)
        val cumT = LongArray(points.size)

        points.firstOrNull()?.altitude?.let { elevationSeries += SeriesPoint(0.0, it) }
        elevation.add(points.firstOrNull()?.altitude)

        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val cur = points[i]
            cur.altitude?.let { lastAlt = it }
            if (cur.segment != prev.segment) { // pause gap: no distance, no time
                cumD[i] = distance; cumT[i] = moving
                continue
            }

            val d = Geo.distance(prev, cur)
            val dt = (cur.time - prev.time).coerceAtLeast(0)
            distance += d
            moving += dt
            cumD[i] = distance; cumT[i] = moving
            speedSeries += SeriesPoint(distance, windowSpeed(cumD, cumT, i, SERIES_WINDOW_MS))
            maxSpeed = max(maxSpeed, windowSpeed(cumD, cumT, i, BEST_WINDOW_MS, strict = true))
            cur.altitude?.let {
                elevation.add(it)
                elevationSeries += SeriesPoint(distance, it)
            }

            // Close every full kilometre; interpolate the time at the exact boundary.
            while (distance - splitStartDistance >= 1000.0) {
                val boundary = splitStartDistance + 1000.0
                val fraction = if (d > 0) (boundary - (distance - d)) / d else 1.0
                val boundaryTime = moving - dt + (dt * fraction).toLong()
                val alt = lastAlt
                splits += Split(
                    index = splits.size + 1,
                    distanceM = 1000.0,
                    durationMs = boundaryTime - splitStartTime,
                    elevationDeltaM = if (alt != null && splitStartAlt != null) alt - splitStartAlt!! else 0.0,
                )
                splitStartDistance = boundary
                splitStartTime = boundaryTime
                splitStartAlt = alt
            }
        }
        val rest = distance - splitStartDistance
        if (rest >= 50.0) {
            val alt = lastAlt
            splits += Split(
                index = splits.size + 1,
                distanceM = rest,
                durationMs = moving - splitStartTime,
                elevationDeltaM = if (alt != null && splitStartAlt != null) alt - splitStartAlt!! else 0.0,
            )
        }

        return ActivityStats(
            distanceM = distance,
            movingTimeMs = moving,
            elapsedTimeMs = max(elapsedTimeMs, moving),
            avgSpeedMps = if (moving > 0) distance / (moving / 1000.0) else 0.0,
            // Too short for a full window: best equals average.
            maxSpeedMps = if (maxSpeed > 0) maxSpeed else if (moving > 0) distance / (moving / 1000.0) else 0.0,
            elevationGainM = elevation.gain,
            calories = calories(type, weightKg, distance, if (moving > 0) distance / (moving / 1000.0) else 0.0),
            splits = splits,
            speedSeries = downsample(speedSeries, 240),
            elevationSeries = downsample(elevationSeries, 240),
        )
    }

    private const val SERIES_WINDOW_MS = 6_000L
    private const val BEST_WINDOW_MS = 10_000L

    /**
     * Speed over the last [windowMs] of moving time ending at point [end]. GPS timestamps
     * jitter by hundreds of ms, so per-fix speeds are noisy; a time window evens that out.
     * With [strict], returns 0 until a full window is available.
     */
    private fun windowSpeed(cumD: DoubleArray, cumT: LongArray, end: Int, windowMs: Long, strict: Boolean = false): Double {
        var start = end
        while (start > 0 && cumT[end] - cumT[start] < windowMs) start--
        val dt = cumT[end] - cumT[start]
        if (dt <= 0 || (strict && dt < windowMs)) return 0.0
        return (cumD[end] - cumD[start]) / (dt / 1000.0)
    }

    fun calories(type: ActivityType, weightKg: Double, distanceM: Double, avgSpeedMps: Double): Int {
        // On a treadmill people walk or run: above ~7 km/h count it as running.
        val perKgKm = if (type == ActivityType.TREADMILL && avgSpeedMps >= RUN_SPEED_MPS) ActivityType.RUN.kcalPerKgKm
        else type.kcalPerKgKm
        return (perKgKm * weightKg * distanceM / 1000.0).toInt()
    }

    private const val RUN_SPEED_MPS = 2.0

    fun downsample(series: List<SeriesPoint>, maxPoints: Int): List<SeriesPoint> {
        if (series.size <= maxPoints) return series
        val step = series.size.toDouble() / maxPoints
        return List(maxPoints) { series[(it * step).toInt()] } + series.last()
    }
}
