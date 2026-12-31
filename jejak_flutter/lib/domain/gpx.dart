import 'models.dart';

/// Writes GPX 1.1, importable into Strava, Garmin Connect, Komoot and others.
abstract final class GpxWriter {
  static String write({required String name, required String type, required List<TrackPoint> points}) {
    final out = StringBuffer()
      ..writeln('<?xml version="1.0" encoding="UTF-8"?>')
      ..writeln('<gpx version="1.1" creator="Jejak" xmlns="http://www.topografix.com/GPX/1/1">')
      ..writeln('  <trk><name>${_escape(name)}</name><type>${_escape(type)}</type>');
    final segments = <int, List<TrackPoint>>{};
    for (final p in points) {
      segments.putIfAbsent(p.segment, () => []).add(p);
    }
    for (final seg in segments.values) {
      out.writeln('    <trkseg>');
      for (final p in seg) {
        out.write('      <trkpt lat="${p.lat.toStringAsFixed(7)}" lon="${p.lon.toStringAsFixed(7)}">');
        if (p.altitude != null) out.write('<ele>${p.altitude!.toStringAsFixed(1)}</ele>');
        out.writeln('<time>${_iso(p.time)}</time></trkpt>');
      }
      out.writeln('    </trkseg>');
    }
    out
      ..writeln('  </trk>')
      ..writeln('</gpx>');
    return out.toString();
  }

  /// "2026-12-08T05:34:00Z" (UTC, whole seconds).
  static String _iso(int ms) {
    final s = DateTime.fromMillisecondsSinceEpoch(ms, isUtc: true).toIso8601String();
    return '${s.substring(0, 19)}Z';
  }

  static String _escape(String s) => s.replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;');
}
