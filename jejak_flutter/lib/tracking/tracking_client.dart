import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

import '../domain/models.dart';

// Names match the Kotlin enum so they cross the channel as-is.
// ignore_for_file: constant_identifier_names
enum TrackingStatus { IDLE, RECORDING, PAUSED, AUTO_PAUSED }

/// Immutable view of the live recording, as published by the native recorder.
@immutable
class LiveStats {
  const LiveStats({
    this.status = TrackingStatus.IDLE,
    this.type = ActivityType.RUN,
    this.activityId = 0,
    this.startTime = 0,
    this.points = const [],
    this.distanceM = 0,
    this.movingTimeMs = 0,
    this.currentSpeedMps = 0,
    this.elevationGainM = 0,
    this.gpsAccuracyM,
    this.steps = 0,
    this.stepSensor = false,
  });

  final TrackingStatus status;
  final ActivityType type;
  final int activityId, startTime;

  /// Accepted points so far (accuracy and speed are not sent; the map and stats do not need them).
  final List<TrackPoint> points;
  final double distanceM;
  final int movingTimeMs;
  final double currentSpeedMps, elevationGainM;
  final double? gpsAccuracyM;

  /// Treadmill only: steps counted so far, and whether the phone has a usable step counter
  /// (false: distance is entered after finishing).
  final int steps;
  final bool stepSensor;

  double get avgSpeedMps => movingTimeMs > 0 ? distanceM / (movingTimeMs / 1000.0) : 0.0;
  bool get isActive => status != TrackingStatus.IDLE;
}

/// Talks to the native recorder (`TrackingBridge.kt`). Listen to it for [LiveStats];
/// [finished] tells which activity was saved (null: too short to keep).
class TrackingClient extends ValueNotifier<LiveStats> {
  TrackingClient({this.onDatabaseChanged}) : super(const LiveStats());

  static const _methods = MethodChannel('jejak/tracking');
  static const _events = EventChannel('jejak/tracking/events');

  /// Called when the native side wrote to the database (a recording finished or was salvaged).
  final VoidCallback? onDatabaseChanged;

  final _finished = StreamController<int?>.broadcast();
  Stream<int?> get finished => _finished.stream;

  StreamSubscription<dynamic>? _sub;
  final _points = <TrackPoint>[];

  void connect() => _sub ??= _events.receiveBroadcastStream().listen(_onEvent);

  Future<void> start(ActivityType type, {required bool autoPause, required double weightKg, required double strideM}) =>
      _methods.invokeMethod('start', {
        'type': type.name,
        'autoPause': autoPause,
        'weightKg': weightKg,
        'strideM': strideM,
      });
  Future<void> pause() => _methods.invokeMethod('pause');
  Future<void> resume() => _methods.invokeMethod('resume');
  Future<void> stop() => _methods.invokeMethod('stop');

  void _onEvent(dynamic raw) {
    final e = (raw as Map).cast<String, Object?>();
    switch (e['kind']) {
      case 'state':
        if (e['reset'] == true) _points.clear();
        for (final p in (e['points'] as List).cast<List<Object?>>()) {
          _points.add(
            TrackPoint(
              time: p[0] as int,
              lat: p[1] as double,
              lon: p[2] as double,
              altitude: p[3] as double?,
              accuracy: 0,
              segment: p[4] as int,
            ),
          );
        }
        value = LiveStats(
          status: TrackingStatus.values.byName(e['status'] as String),
          type: ActivityType.from(e['type'] as String),
          activityId: e['activityId'] as int,
          startTime: e['startTime'] as int,
          points: List.unmodifiable(_points),
          distanceM: e['distanceM'] as double,
          movingTimeMs: e['movingTimeMs'] as int,
          currentSpeedMps: e['currentSpeedMps'] as double,
          elevationGainM: e['elevationGainM'] as double,
          gpsAccuracyM: e['gpsAccuracyM'] as double?,
          steps: e['steps'] as int? ?? 0,
          stepSensor: e['stepSensor'] as bool? ?? false,
        );
      case 'finished':
        onDatabaseChanged?.call();
        _finished.add(e['activityId'] as int?);
      case 'changed':
        onDatabaseChanged?.call();
    }
  }

  @override
  void dispose() {
    _sub?.cancel();
    _finished.close();
    super.dispose();
  }
}
