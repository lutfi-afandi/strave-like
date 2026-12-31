import 'dart:math' as math;

import 'geo.dart';
import 'models.dart';

/// Same algorithm as the Kotlin `StatsCalculator`, so figures match between the two apps.
abstract final class StatsCalculator {
  static const _seriesWindowMs = 6000;
  static const _bestWindowMs = 10000;

  /// Full statistics for a finished activity, computed from its stored points.
  static ActivityStats compute(List<TrackPoint> points, ActivityType type, double weightKg, int elapsedTimeMs) {
    var distance = 0.0;
    var moving = 0;
    var maxSpeed = 0.0;
    final elevation = ElevationGainCounter();
    final splits = <Split>[];
    final speedSeries = <SeriesPoint>[];
    final elevationSeries = <SeriesPoint>[];

    var splitStartDistance = 0.0;
    var splitStartTime = 0;
    double? splitStartAlt = points.isEmpty ? null : points.first.altitude;
    double? lastAlt = splitStartAlt;
    // Cumulative moving distance/time per point, for windowed speeds.
    final cumD = List<double>.filled(points.length, 0);
    final cumT = List<int>.filled(points.length, 0);

    final firstAlt = points.isEmpty ? null : points.first.altitude;
    if (firstAlt != null) elevationSeries.add(SeriesPoint(0, firstAlt));
    elevation.add(firstAlt);

    double delta(double? alt) {
      final start = splitStartAlt;
      return alt != null && start != null ? alt - start : 0.0;
    }

    for (var i = 1; i < points.length; i++) {
      final prev = points[i - 1];
      final cur = points[i];
      if (cur.altitude != null) lastAlt = cur.altitude;
      if (cur.segment != prev.segment) {
        // Pause gap: no distance, no time.
        cumD[i] = distance;
        cumT[i] = moving;
        continue;
      }

      final d = Geo.between(prev, cur);
      final dt = math.max(0, cur.time - prev.time);
      distance += d;
      moving += dt;
      cumD[i] = distance;
      cumT[i] = moving;
      speedSeries.add(SeriesPoint(distance, _windowSpeed(cumD, cumT, i, _seriesWindowMs)));
      maxSpeed = math.max(maxSpeed, _windowSpeed(cumD, cumT, i, _bestWindowMs, strict: true));
      final alt = cur.altitude;
      if (alt != null) {
        elevation.add(alt);
        elevationSeries.add(SeriesPoint(distance, alt));
      }

      // Close every full kilometre; interpolate the time at the exact boundary.
      while (distance - splitStartDistance >= 1000.0) {
        final boundary = splitStartDistance + 1000.0;
        final fraction = d > 0 ? (boundary - (distance - d)) / d : 1.0;
        final boundaryTime = moving - dt + (dt * fraction).truncate();
        splits.add(
          Split(
            index: splits.length + 1,
            distanceM: 1000.0,
            durationMs: boundaryTime - splitStartTime,
            elevationDeltaM: delta(lastAlt),
          ),
        );
        splitStartDistance = boundary;
        splitStartTime = boundaryTime;
        splitStartAlt = lastAlt;
      }
    }
    final rest = distance - splitStartDistance;
    if (rest >= 50.0) {
      splits.add(
        Split(
          index: splits.length + 1,
          distanceM: rest,
          durationMs: moving - splitStartTime,
          elevationDeltaM: delta(lastAlt),
        ),
      );
    }

    final avg = moving > 0 ? distance / (moving / 1000.0) : 0.0;
    return ActivityStats(
      distanceM: distance,
      movingTimeMs: moving,
      elapsedTimeMs: math.max(elapsedTimeMs, moving),
      avgSpeedMps: avg,
      // Too short for a full window: best equals average.
      maxSpeedMps: maxSpeed > 0 ? maxSpeed : avg,
      elevationGainM: elevation.gain,
      calories: calories(type, weightKg, distance, avg),
      splits: splits,
      speedSeries: downsample(speedSeries, 240),
      elevationSeries: downsample(elevationSeries, 240),
    );
  }

  /// Speed over the last [windowMs] of moving time ending at point [end]. GPS timestamps
  /// jitter by hundreds of ms, so per-fix speeds are noisy; a time window evens that out.
  /// With [strict], returns 0 until a full window is available.
  static double _windowSpeed(List<double> cumD, List<int> cumT, int end, int windowMs, {bool strict = false}) {
    var start = end;
    while (start > 0 && cumT[end] - cumT[start] < windowMs) {
      start--;
    }
    final dt = cumT[end] - cumT[start];
    if (dt <= 0 || (strict && dt < windowMs)) return 0.0;
    return (cumD[end] - cumD[start]) / (dt / 1000.0);
  }

  static int calories(ActivityType type, double weightKg, double distanceM, double avgSpeedMps) {
    // On a treadmill people walk or run: above ~7 km/h count it as running.
    final perKgKm = type == ActivityType.TREADMILL && avgSpeedMps >= _runSpeedMps
        ? ActivityType.RUN.kcalPerKgKm
        : type.kcalPerKgKm;
    return (perKgKm * weightKg * distanceM / 1000.0).truncate();
  }

  static const _runSpeedMps = 2.0;

  static List<SeriesPoint> downsample(List<SeriesPoint> series, int maxPoints) {
    if (series.length <= maxPoints) return series;
    final step = series.length / maxPoints;
    return [for (var i = 0; i < maxPoints; i++) series[(i * step).truncate()], series.last];
  }
}
