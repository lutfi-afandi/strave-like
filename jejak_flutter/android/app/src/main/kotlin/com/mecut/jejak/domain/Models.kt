package com.mecut.jejak.domain

/** Kind of sport. Thresholds drive GPS filtering, auto-pause and calorie estimates. */
enum class ActivityType(
    val label: String,
    /** Fastest plausible speed in m/s; faster jumps are treated as GPS glitches. */
    val maxSpeedMps: Double,
    /** Below this speed (m/s) for a few seconds the recording auto-pauses. */
    val autoPauseSpeedMps: Double,
    /** kcal per kg per km, a simple and widely used approximation. */
    val kcalPerKgKm: Double,
    /** Show pace (min/km) instead of speed (km/h). */
    val usesPace: Boolean,
) {
    RUN("Lari", 12.0, 0.9, 1.036, true),
    WALK("Jalan", 4.5, 0.5, 0.53, true),
    RIDE("Sepeda", 30.0, 1.5, 0.28, false),

    /** Indoor: no GPS. Distance comes from the step counter (see [TrackingSession.onSteps]). */
    TREADMILL("Treadmill", 7.0, 0.0, 0.53, true);

    /** Recorded from GPS positions; false for treadmill, whose points only encode distance. */
    val hasRoute: Boolean get() = this != TREADMILL

    companion object {
        fun from(name: String): ActivityType = entries.firstOrNull { it.name == name } ?: RUN
    }
}

/** One recorded GPS fix. [segment] increases after every pause so lines are not bridged. */
data class TrackPoint(
    val time: Long,
    val lat: Double,
    val lon: Double,
    val altitude: Double?,
    val speed: Float?,
    val accuracy: Float,
    val segment: Int,
)

data class Split(
    val index: Int,
    val distanceM: Double,
    val durationMs: Long,
    val elevationDeltaM: Double,
) {
    val paceSecPerKm: Double get() = if (distanceM > 0) durationMs / 1000.0 / (distanceM / 1000.0) else 0.0
}

/** A value sampled along the route, x = distance in metres. */
data class SeriesPoint(val distanceM: Double, val value: Double)

data class ActivityStats(
    val distanceM: Double,
    val movingTimeMs: Long,
    val elapsedTimeMs: Long,
    val avgSpeedMps: Double,
    val maxSpeedMps: Double,
    val elevationGainM: Double,
    val calories: Int,
    val splits: List<Split>,
    val speedSeries: List<SeriesPoint>,
    val elevationSeries: List<SeriesPoint>,
)
