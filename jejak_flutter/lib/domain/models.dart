/// Kind of sport. Thresholds drive GPS filtering, auto-pause and calorie estimates.
/// Stored by [name] ("RUN", "WALK", "RIDE", "TREADMILL"); the first three are the Kotlin app's.
enum ActivityType {
  // ignore: constant_identifier_names
  RUN('Lari', 12.0, 0.9, 1.036, true),
  // ignore: constant_identifier_names
  WALK('Jalan', 4.5, 0.5, 0.53, true),
  // ignore: constant_identifier_names
  RIDE('Sepeda', 30.0, 1.5, 0.28, false),

  /// Indoor, no GPS: distance comes from the step counter, or is entered after finishing.
  // ignore: constant_identifier_names
  TREADMILL('Treadmill', 7.0, 0.0, 0.53, true);

  const ActivityType(this.label, this.maxSpeedMps, this.autoPauseSpeedMps, this.kcalPerKgKm, this.usesPace);

  final String label;

  /// Fastest plausible speed in m/s; faster jumps are treated as GPS glitches.
  final double maxSpeedMps;

  /// Below this speed (m/s) for a few seconds the recording auto-pauses.
  final double autoPauseSpeedMps;

  /// kcal per kg per km, a simple and widely used approximation.
  final double kcalPerKgKm;

  /// Show pace (min/km) instead of speed (km/h).
  final bool usesPace;

  /// Recorded from GPS. Treadmill points only encode distance (see [Geo.latForDistance]): no map, no GPX.
  bool get hasRoute => this != TREADMILL;

  static ActivityType from(String name) => values.firstWhere((t) => t.name == name, orElse: () => RUN);
}

/// One recorded GPS fix. [segment] increases after every pause so lines are not bridged.
class TrackPoint {
  const TrackPoint({
    required this.time,
    required this.lat,
    required this.lon,
    this.altitude,
    this.speed,
    required this.accuracy,
    required this.segment,
  });

  /// Epoch milliseconds.
  final int time;
  final double lat, lon;
  final double? altitude, speed;
  final double accuracy;
  final int segment;

  TrackPoint copyWith({int? time, double? lat, double? lon, int? segment}) => TrackPoint(
    time: time ?? this.time,
    lat: lat ?? this.lat,
    lon: lon ?? this.lon,
    altitude: altitude,
    speed: speed,
    accuracy: accuracy,
    segment: segment ?? this.segment,
  );
}

class Split {
  const Split({required this.index, required this.distanceM, required this.durationMs, required this.elevationDeltaM});
  final int index;
  final double distanceM;
  final int durationMs;
  final double elevationDeltaM;

  double get paceSecPerKm => distanceM > 0 ? durationMs / 1000.0 / (distanceM / 1000.0) : 0.0;
}

/// A value sampled along the route, x = distance in metres.
class SeriesPoint {
  const SeriesPoint(this.distanceM, this.value);
  final double distanceM, value;
}

class ActivityStats {
  const ActivityStats({
    required this.distanceM,
    required this.movingTimeMs,
    required this.elapsedTimeMs,
    required this.avgSpeedMps,
    required this.maxSpeedMps,
    required this.elevationGainM,
    required this.calories,
    required this.splits,
    required this.speedSeries,
    required this.elevationSeries,
  });

  final double distanceM;
  final int movingTimeMs, elapsedTimeMs;
  final double avgSpeedMps, maxSpeedMps, elevationGainM;
  final int calories;
  final List<Split> splits;
  final List<SeriesPoint> speedSeries, elevationSeries;
}
