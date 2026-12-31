import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:permission_handler/permission_handler.dart';
import 'package:wakelock_plus/wakelock_plus.dart';

import '../../app/services.dart';
import '../../data/activity_repository.dart';
import '../../data/settings_repository.dart';
import '../../domain/format.dart';
import '../../domain/models.dart';
import '../../domain/week.dart';
import '../../theme/jejak_colors.dart';
import '../../theme/palette.dart';
import '../../theme/typography.dart';
import '../../tracking/tracking_client.dart';
import '../../widgets/controls.dart';
import '../../widgets/route_map.dart';
import '../../widgets/activity_row.dart';
import '../../widgets/stat_pill.dart';
import '../../widgets/topo.dart';
import '../home/home_dashboard.dart';

class RecordScreen extends StatefulWidget {
  const RecordScreen({super.key, required this.onFinished, required this.onOpenActivity, required this.onOpenHistory});

  final ValueChanged<int> onFinished, onOpenActivity;
  final VoidCallback onOpenHistory;

  @override
  State<RecordScreen> createState() => _RecordScreenState();
}

class _RecordScreenState extends State<RecordScreen> {
  var _type = ActivityType.RUN;
  StreamSubscription<int?>? _finished;
  late final AppServices _s = context.services;

  @override
  void initState() {
    super.initState();
    _finished = _s.tracking.finished.listen((id) {
      if (id != null) {
        widget.onFinished(id);
      } else {
        _snack('Aktivitas terlalu pendek, tidak disimpan');
      }
    });
    _s.tracking.addListener(_syncWakelock);
    _s.settings.addListener(_syncWakelock);
    _syncWakelock();
  }

  @override
  void dispose() {
    _finished?.cancel();
    _s.tracking.removeListener(_syncWakelock);
    _s.settings.removeListener(_syncWakelock);
    WakelockPlus.disable();
    super.dispose();
  }

  bool _awake = false;
  void _syncWakelock() {
    final want = _s.tracking.value.isActive && _s.settings.current.keepScreenOn;
    if (want == _awake) return;
    _awake = want;
    WakelockPlus.toggle(enable: want);
  }

  void _snack(String msg) => ScaffoldMessenger.of(context)
    ..hideCurrentSnackBar()
    ..showSnackBar(SnackBar(content: Text(msg)));

  Future<void> _start() async {
    if (!_type.hasRoute) return _startTreadmill();
    if (await Permission.location.isGranted) {
      await _s.startRecording(_type);
      return;
    }
    final result = await [Permission.location, Permission.notification].request();
    if (result[Permission.location]?.isGranted ?? false) {
      await _s.startRecording(_type);
    } else if (mounted) {
      _snack('Izin lokasi presisi dibutuhkan untuk merekam rute');
    }
  }

  /// Treadmill needs no location; steps need the physical-activity permission. Without it (or without
  /// a step counter) it still records time, and the distance is entered after finishing.
  Future<void> _startTreadmill() async {
    final result = await [Permission.activityRecognition, Permission.notification].request();
    if (!mounted) return;
    if (!(result[Permission.activityRecognition]?.isGranted ?? false)) {
      _snack('Tanpa izin aktivitas fisik, langkah tidak dihitung. Jarak diisi setelah selesai.');
    }
    await _s.startRecording(_type);
  }

  @override
  Widget build(BuildContext context) => ValueListenableBuilder<LiveStats>(
    valueListenable: _s.tracking,
    builder: (context, live, _) => AnimatedSwitcher(
      duration: const Duration(milliseconds: 300),
      child: live.isActive
          ? _ActiveRecording(
              key: const ValueKey('active'),
              live: live,
              onPause: _s.tracking.pause,
              onResume: _s.tracking.resume,
              onStop: _s.tracking.stop,
              onStopHint: () => _snack('Tahan tombol selesai sampai lingkaran penuh'),
            )
          : ValueListenableBuilder<List<ActivityRecord>>(
              key: const ValueKey('home'),
              valueListenable: _s.history,
              builder: (context, history, _) => ValueListenableBuilder<Settings>(
                valueListenable: _s.settings,
                builder: (context, settings, _) {
                  final now = DateTime.now().millisecondsSinceEpoch;
                  final week = WeekCalc.summarize([
                    for (final a in history) ActivityBrief(a.startTime, a.distanceM, a.movingTimeMs, a.calories),
                  ], now);
                  return HomeDashboard(
                    greeting: WeekCalc.greeting(now),
                    name: settings.name,
                    week: week,
                    latest: history.isEmpty ? null : history.first,
                    type: _type,
                    onType: (t) => setState(() => _type = t),
                    onStart: _start,
                    onOpenActivity: widget.onOpenActivity,
                    onOpenHistory: widget.onOpenHistory,
                  );
                },
              ),
            ),
    ),
  );
}

class _ActiveRecording extends StatefulWidget {
  const _ActiveRecording({
    super.key,
    required this.live,
    required this.onPause,
    required this.onResume,
    required this.onStop,
    required this.onStopHint,
  });

  final LiveStats live;
  final VoidCallback onPause, onResume, onStop, onStopHint;

  @override
  State<_ActiveRecording> createState() => _ActiveRecordingState();
}

class _ActiveRecordingState extends State<_ActiveRecording> {
  final _sheetKey = GlobalKey();
  double _sheetHeight = 0;

  void _measure() {
    final h = _sheetKey.currentContext?.size?.height ?? 0;
    if (h != _sheetHeight) setState(() => _sheetHeight = h);
  }

  @override
  Widget build(BuildContext context) {
    WidgetsBinding.instance.addPostFrameCallback((_) => _measure());
    final live = widget.live;
    final jc = context.jc;
    final (speed, unit) = Format.speedValue(live.type, live.avgSpeedMps);
    final indoor = !live.type.hasRoute;
    return Stack(
      children: [
        Positioned.fill(
          child: indoor
              ? _TreadmillStage(live: live, bottomInset: _sheetHeight)
              : RouteMap(points: live.points, follow: true, bottomInset: _sheetHeight),
        ),
        Positioned(
          top: MediaQuery.paddingOf(context).top + 12,
          left: 0,
          right: 0,
          child: Center(child: _StatusChip(live)),
        ),
        Positioned(
          left: 0,
          right: 0,
          bottom: 0,
          child: Material(
            key: _sheetKey,
            color: context.cs.surface,
            elevation: 16,
            borderRadius: const BorderRadius.vertical(top: Radius.circular(32)),
            child: Padding(
              padding: EdgeInsets.fromLTRB(20, 12, 20, 20 + MediaQuery.paddingOf(context).bottom),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Container(
                    width: 40,
                    height: 4,
                    decoration: BoxDecoration(color: jc.cardLine, borderRadius: BorderRadius.circular(2)),
                  ),
                  const SizedBox(height: 12),
                  Text('Jarak', style: context.tt.labelLarge?.copyWith(color: jc.muted)),
                  Row(
                    mainAxisSize: MainAxisSize.min,
                    crossAxisAlignment: CrossAxisAlignment.end,
                    children: [
                      Text(Format.distanceKm(live.distanceM), style: statStyle(76, weight: FontWeight.bold)),
                      Padding(
                        padding: const EdgeInsets.only(bottom: 14),
                        child: Text(' km', style: context.tt.titleMedium?.copyWith(color: jc.muted)),
                      ),
                    ],
                  ),
                  const SizedBox(height: 8),
                  StatPill(
                    valueSize: 20,
                    items: [
                      StatItem('Waktu', Format.duration(live.movingTimeMs)),
                      StatItem(live.type.usesPace ? 'Pace' : 'Kecepatan', speed, unit),
                      if (indoor)
                        StatItem('Langkah', live.stepSensor ? Format.count(live.steps) : '–')
                      else
                        StatItem('Elevasi', '${live.elevationGainM.truncate()}', 'm'),
                    ],
                  ),
                  const SizedBox(height: 20),
                  Row(
                    mainAxisSize: MainAxisSize.min,
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: live.status == TrackingStatus.PAUSED
                        ? [
                            _Control(
                              'Lanjut',
                              RoundAction(
                                icon: Icons.play_arrow_rounded,
                                tooltip: 'Lanjutkan',
                                color: context.cs.primary,
                                contentColor: context.cs.onPrimary,
                                size: 80,
                                onPressed: widget.onResume,
                              ),
                            ),
                            const SizedBox(width: 28),
                            _Control(
                              'Tahan untuk selesai',
                              _HoldToFinish(onFinish: widget.onStop, onTap: widget.onStopHint),
                            ),
                          ]
                        : [
                            _Control(
                              'Jeda',
                              RoundAction(
                                icon: Icons.pause_rounded,
                                tooltip: 'Jeda',
                                color: jc.ink,
                                contentColor: jc.onInk,
                                size: 80,
                                onPressed: widget.onPause,
                              ),
                            ),
                          ],
                  ),
                ],
              ),
            ),
          ),
        ),
      ],
    );
  }
}

/// Treadmill stand-in for the map: the contour backdrop with the step count in the middle.
/// The icon gives a small bounce whenever new steps arrive.
class _TreadmillStage extends StatelessWidget {
  const _TreadmillStage({required this.live, required this.bottomInset});
  final LiveStats live;
  final double bottomInset;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    return ColoredBox(
      color: jc.mint,
      child: TopoBox(
        color: jc.topo.withValues(alpha: 0.16),
        seed: 5,
        child: Padding(
          padding: EdgeInsets.only(top: MediaQuery.paddingOf(context).top + 64, bottom: bottomInset),
          child: Center(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                TweenAnimationBuilder<double>(
                  key: ValueKey(live.steps),
                  tween: Tween(begin: live.steps > 0 ? 1.08 : 1.0, end: 1.0),
                  duration: const Duration(milliseconds: 420),
                  curve: Curves.easeOutBack,
                  builder: (context, scale, child) => Transform.scale(scale: scale, child: child),
                  child: Container(
                    width: 120,
                    height: 120,
                    decoration: BoxDecoration(color: jc.card, shape: BoxShape.circle),
                    child: Icon(live.type.icon, size: 52, color: context.cs.primary),
                  ),
                ),
                const SizedBox(height: 20),
                if (live.stepSensor) ...[
                  Text(
                    Format.count(live.steps),
                    style: statStyle(44, weight: FontWeight.bold).copyWith(color: jc.onMint),
                  ),
                  Text('langkah', style: context.tt.labelLarge?.copyWith(color: jc.onMint.withValues(alpha: 0.7))),
                ] else
                  Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 48),
                    child: Text(
                      'Langkah tidak terhitung di HP ini.\nJarak diisi dari layar treadmill setelah selesai.',
                      textAlign: TextAlign.center,
                      style: context.tt.bodyMedium?.copyWith(color: jc.onMint.withValues(alpha: 0.8)),
                    ),
                  ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

class _Control extends StatelessWidget {
  const _Control(this.caption, this.child);
  final String caption;
  final Widget child;

  @override
  Widget build(BuildContext context) => Column(
    children: [
      child,
      const SizedBox(height: 6),
      Text(caption, style: context.tt.labelMedium?.copyWith(color: context.jc.muted)),
    ],
  );
}

class _StatusChip extends StatelessWidget {
  const _StatusChip(this.live);
  final LiveStats live;

  @override
  Widget build(BuildContext context) {
    final acc = live.gpsAccuracyM;
    final (text, dot) = switch (live.status) {
      TrackingStatus.PAUSED => ('Dijeda', Palette.amber),
      TrackingStatus.AUTO_PAUSED => ('Jeda otomatis', Palette.amber),
      _ when live.points.isEmpty && live.type.hasRoute => ('Mencari sinyal GPS…', Palette.amber),
      _ when acc != null && acc > 15 => ('GPS lemah · ${live.type.label}', Palette.coral),
      _ => ('Merekam · ${live.type.label}', Palette.emerald400),
    };
    return Material(
      color: Palette.ink,
      elevation: 4,
      shape: const StadiumBorder(),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Container(
              width: 8,
              height: 8,
              decoration: BoxDecoration(color: dot, shape: BoxShape.circle),
            ),
            const SizedBox(width: 8),
            Text(text, style: context.tt.labelLarge?.copyWith(color: Colors.white)),
          ],
        ),
      ),
    );
  }
}

/// Finishing requires holding until the ring fills (~1 s) so it never happens by accident.
/// Screen readers get a plain tap action instead.
class _HoldToFinish extends StatefulWidget {
  const _HoldToFinish({required this.onFinish, required this.onTap});
  final VoidCallback onFinish, onTap;

  @override
  State<_HoldToFinish> createState() => _HoldToFinishState();
}

class _HoldToFinishState extends State<_HoldToFinish> with SingleTickerProviderStateMixin {
  late final _progress = AnimationController(vsync: this, duration: const Duration(milliseconds: 900));

  @override
  void dispose() {
    _progress.dispose();
    super.dispose();
  }

  void _down() {
    _progress
        .animateTo(
          1,
          duration: Duration(milliseconds: (900 * (1 - _progress.value)).round()),
          curve: Curves.fastOutSlowIn,
        )
        .then((_) {
          if (!mounted || _progress.value < 1) return;
          HapticFeedback.vibrate(); // LongPress haptic, as in the Compose app
          widget.onFinish();
        });
  }

  void _up() {
    if (_progress.value >= 1) return;
    if (_progress.value < 0.2) widget.onTap();
    _progress.animateTo(0, duration: const Duration(milliseconds: 200), curve: Curves.fastOutSlowIn);
  }

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    return Semantics(
      label: 'Selesai dan simpan',
      button: true,
      onTap: widget.onFinish,
      excludeSemantics: true,
      child: Listener(
        onPointerDown: (_) => _down(),
        onPointerUp: (_) => _up(),
        onPointerCancel: (_) => _up(),
        child: SizedBox.square(
          dimension: 80,
          child: AnimatedBuilder(
            animation: _progress,
            builder: (context, child) =>
                CustomPaint(painter: _RingPainter(_progress.value, Palette.coral, jc.cardLine), child: child),
            child: Center(
              child: Container(
                width: 64,
                height: 64,
                decoration: BoxDecoration(color: jc.ink, shape: BoxShape.circle),
                child: Icon(Icons.stop_rounded, size: 30, color: jc.onInk),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class _RingPainter extends CustomPainter {
  _RingPainter(this.progress, this.ring, this.track);
  final double progress;
  final Color ring, track;

  @override
  void paint(Canvas canvas, Size size) {
    const stroke = 6.0;
    final rect = Rect.fromLTWH(stroke / 2, stroke / 2, size.width - stroke, size.height - stroke);
    canvas.drawArc(
      rect,
      0,
      6.2832,
      false,
      Paint()
        ..color = track
        ..style = PaintingStyle.stroke
        ..strokeWidth = stroke,
    );
    if (progress > 0) {
      canvas.drawArc(
        rect,
        -1.5708,
        6.2832 * progress,
        false,
        Paint()
          ..color = ring
          ..style = PaintingStyle.stroke
          ..strokeWidth = stroke
          ..strokeCap = StrokeCap.round,
      );
    }
  }

  @override
  bool shouldRepaint(_RingPainter old) => old.progress != progress || old.track != track;
}
