import 'dart:math' as math;

import 'models.dart';

abstract final class Geo {
  static const _earthRadiusM = 6371000.0;

  static double _rad(double deg) => deg * math.pi / 180;

  /// Great-circle distance in metres.
  static double distance(double lat1, double lon1, double lat2, double lon2) {
    final dLat = _rad(lat2 - lat1);
    final dLon = _rad(lon2 - lon1);
    final sLat = math.sin(dLat / 2), sLon = math.sin(dLon / 2);
    final a = sLat * sLat + math.cos(_rad(lat1)) * math.cos(_rad(lat2)) * sLon * sLon;
    return 2 * _earthRadiusM * math.asin(math.sqrt(a.clamp(0.0, 1.0)));
  }

  static double between(TrackPoint a, TrackPoint b) => distance(a.lat, a.lon, b.lat, b.lon);

  /// Treadmill points are stored along the prime meridian with the latitude encoding the distance
  /// covered so far, so [between] two of them is exactly the distance walked (same as Geo.kt).
  static double latForDistance(double meters) => meters / _earthRadiusM * 180 / math.pi;
}

/// Counts climbing while ignoring GPS altitude noise: a climb only counts
/// once the altitude has risen [threshold] metres above the last low point.
class ElevationGainCounter {
  ElevationGainCounter([this.threshold = 3.0]);
  final double threshold;
  double _gain = 0;
  double? _reference;

  double get gain => _gain;

  void add(double? altitude) {
    if (altitude == null) return;
    final ref = _reference;
    if (ref == null) {
      _reference = altitude;
    } else if (altitude - ref >= threshold) {
      _gain += altitude - ref;
      _reference = altitude;
    } else if (altitude < ref) {
      _reference = altitude;
    }
  }
}
