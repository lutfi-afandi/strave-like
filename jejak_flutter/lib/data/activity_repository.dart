import 'dart:async';
import 'dart:math' as math;

import 'package:sqflite/sqflite.dart';

import '../domain/geo.dart';
import '../domain/models.dart';
import '../domain/stats_calculator.dart';

/// One row of `activities`. Summary columns are filled when a recording is finished.
class ActivityRecord {
  const ActivityRecord({
    required this.id,
    required this.type,
    required this.title,
    required this.startTime,
    required this.endTime,
    required this.distanceM,
    required this.movingTimeMs,
    required this.elapsedTimeMs,
    required this.avgSpeedMps,
    required this.maxSpeedMps,
    required this.elevationGainM,
    required this.calories,
    required this.preview,
  });

  factory ActivityRecord.fromRow(Map<String, Object?> r) => ActivityRecord(
    id: r['id'] as int,
    type: ActivityType.from(r['type'] as String),
    title: r['title'] as String,
    startTime: r['startTime'] as int,
    endTime: r['endTime'] as int,
    distanceM: (r['distanceM'] as num).toDouble(),
    movingTimeMs: r['movingTimeMs'] as int,
    elapsedTimeMs: r['elapsedTimeMs'] as int,
    avgSpeedMps: (r['avgSpeedMps'] as num).toDouble(),
    maxSpeedMps: (r['maxSpeedMps'] as num).toDouble(),
    elevationGainM: (r['elevationGainM'] as num).toDouble(),
    calories: r['calories'] as int,
    preview: r['preview'] as String,
  );

  final int id;
  final ActivityType type;
  final String title;
  final int startTime, endTime;
  final double distanceM;
  final int movingTimeMs, elapsedTimeMs;
  final double avgSpeedMps, maxSpeedMps, elevationGainM;
  final int calories;

  /// Small encoded preview of the route for list thumbnails ("lat,lon;lat,lon").
  final String preview;
}

/// A stored activity together with its points and computed statistics.
class ActivityDetail {
  const ActivityDetail({required this.activity, required this.points, required this.stats});
  final ActivityRecord activity;
  final List<TrackPoint> points;
  final ActivityStats stats;

  ActivityType get type => activity.type;
}

/// Reads and edits stored activities. New recordings are written by the native recorder (stage 3),
/// which calls [refresh] when one is finished.
class ActivityRepository {
  ActivityRepository(this._db, {required double Function() weightKg}) : _weightKg = weightKg;

  final Database _db;
  final double Function() _weightKg;
  final _changes = StreamController<void>.broadcast();

  /// Finished activities, newest first; emits again after every change.
  Stream<List<ActivityRecord>> watchHistory() {
    late final StreamController<List<ActivityRecord>> out;
    StreamSubscription<void>? changes;
    Future<void> emit() async {
      final list = await history();
      if (!out.isClosed) out.add(list);
    }

    out = StreamController(
      onListen: () {
        emit();
        changes = _changes.stream.listen((_) => emit());
      },
      onCancel: () async {
        await changes?.cancel();
        await out.close();
      },
    );
    return out.stream;
  }

  Future<List<ActivityRecord>> history() async => (await _db.query(
    'activities',
    where: 'endTime > 0',
    orderBy: 'startTime DESC',
  )).map(ActivityRecord.fromRow).toList();

  Future<ActivityRecord?> get(int id) async {
    final rows = await _db.query('activities', where: 'id = ?', whereArgs: [id]);
    return rows.isEmpty ? null : ActivityRecord.fromRow(rows.first);
  }

  Future<List<TrackPoint>> points(int activityId) async =>
      (await _db.query('track_points', where: 'activityId = ?', whereArgs: [activityId], orderBy: 'time'))
          .map(
            (r) => TrackPoint(
              time: r['time'] as int,
              lat: (r['lat'] as num).toDouble(),
              lon: (r['lon'] as num).toDouble(),
              altitude: (r['altitude'] as num?)?.toDouble(),
              speed: (r['speed'] as num?)?.toDouble(),
              accuracy: (r['accuracy'] as num).toDouble(),
              segment: r['segment'] as int,
            ),
          )
          .toList();

  /// Stats are recomputed from the points (with today's weight), as the Kotlin app does.
  Future<ActivityDetail?> detail(int id) async {
    final activity = await get(id);
    if (activity == null) return null;
    final pts = await points(id);
    final stats = StatsCalculator.compute(pts, activity.type, _weightKg(), activity.elapsedTimeMs);
    return ActivityDetail(activity: activity, points: pts, stats: stats);
  }

  Future<void> rename(int id, String title) async {
    await _db.update('activities', {'title': title}, where: 'id = ?', whereArgs: [id]);
    refresh();
  }

  Future<void> delete(int id) async {
    await _db.delete('activities', where: 'id = ?', whereArgs: [id]);
    refresh();
  }

  /// Treadmill: replaces the estimated distance with what the treadmill showed. A step-counted
  /// recording is scaled; one without a step counter gets an even pace over its moving time.
  /// Statistics are stored again. Returns the distance before the change (0 without a step counter).
  Future<double> setTreadmillDistance(int id, double meters) async {
    final activity = await get(id);
    if (activity == null || activity.type.hasRoute) return 0;
    final rows = await _db.query(
      'track_points',
      columns: ['id', 'time', 'lat', 'segment'],
      where: 'activityId = ?',
      whereArgs: [id],
      orderBy: 'time',
    );
    if (rows.length < 2) return 0;
    // The latitude encodes the distance covered so far, so the last point holds the total.
    final before = Geo.between(
      const TrackPoint(time: 0, lat: 0, lon: 0, accuracy: 0, segment: 0),
      TrackPoint(time: 0, lat: (rows.last['lat'] as num).toDouble(), lon: 0, accuracy: 0, segment: 0),
    );

    final List<double> lats;
    if (before >= 1) {
      final k = meters / before;
      lats = [for (final r in rows) (r['lat'] as num).toDouble() * k];
    } else {
      // Spread the distance over moving time; pause gaps (segment changes) add none.
      final cumT = List<int>.filled(rows.length, 0);
      for (var i = 1; i < rows.length; i++) {
        final same = rows[i]['segment'] == rows[i - 1]['segment'];
        cumT[i] = cumT[i - 1] + (same ? (rows[i]['time'] as int) - (rows[i - 1]['time'] as int) : 0);
      }
      final total = cumT.last;
      lats = [for (final t in cumT) Geo.latForDistance(total > 0 ? meters * t / total : 0)];
    }

    final batch = _db.batch();
    for (final (i, r) in rows.indexed) {
      batch.update('track_points', {'lat': lats[i]}, where: 'id = ?', whereArgs: [r['id']]);
    }
    await batch.commit(noResult: true);

    final stats = StatsCalculator.compute(await points(id), activity.type, _weightKg(), activity.elapsedTimeMs);
    await _db.update(
      'activities',
      {
        'distanceM': stats.distanceM,
        'movingTimeMs': stats.movingTimeMs,
        'avgSpeedMps': stats.avgSpeedMps,
        'maxSpeedMps': stats.maxSpeedMps,
        'calories': stats.calories,
      },
      where: 'id = ?',
      whereArgs: [id],
    );
    refresh();
    return before;
  }

  /// Tells listeners the table changed (also called after the native recorder finishes one).
  void refresh() => _changes.add(null);

  void dispose() => _changes.close();

  static String encodePreview(List<TrackPoint> points, {int max = 80}) {
    if (points.isEmpty) return '';
    final step = math.max(1, points.length ~/ max);
    return [
      for (var i = 0; i < points.length; i++)
        if (i % step == 0 || i == points.length - 1)
          '${points[i].lat.toStringAsFixed(5)},${points[i].lon.toStringAsFixed(5)}',
    ].join(';');
  }

  static List<(double, double)> decodePreview(String preview) => [
    for (final part in preview.split(';'))
      if (part.split(',') case [final a, final b])
        if ((double.tryParse(a), double.tryParse(b)) case (final double lat, final double lon)) (lat, lon),
  ];
}
