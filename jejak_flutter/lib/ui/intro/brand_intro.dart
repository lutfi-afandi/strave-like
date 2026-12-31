import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/physics.dart';

import '../../theme/jejak_colors.dart';
import '../../theme/palette.dart';
import '../../widgets/brand_text.dart';

/// Measured size of the system splash disc (API 31+: 240 dp icon area, disc 192 dp), centred on screen.
const _disc = 192.0;

/// Animated brand intro shown right after the system splash (~1.7 s, tap to skip).
/// The system splash shows a plain emerald disc at the same size and position, so the hand-off is
/// invisible: the route then draws itself into the disc, the disc lifts, and "jejak." is written.
class BrandIntro extends StatefulWidget {
  const BrandIntro({super.key, required this.onDone});
  final VoidCallback onDone;

  @override
  State<BrandIntro> createState() => _BrandIntroState();
}

class _BrandIntroState extends State<BrandIntro> with TickerProviderStateMixin {
  late final _draw = AnimationController(vsync: this, duration: const Duration(milliseconds: 600));
  late final _finish = AnimationController.unbounded(vsync: this);
  late final _lift = AnimationController(vsync: this, duration: const Duration(milliseconds: 520));
  late final _write = AnimationController(vsync: this, duration: const Duration(milliseconds: 640));
  late final _tagline = AnimationController(vsync: this, duration: const Duration(milliseconds: 320));
  final _timers = <Timer>[];
  bool _done = false;

  void _at(int ms, VoidCallback f) => _timers.add(Timer(Duration(milliseconds: ms), f));

  @override
  void initState() {
    super.initState();
    _draw.forward();
    _at(
      540,
      () => _finish.animateWith(
        SpringSimulation(SpringDescription.withDampingRatio(mass: 1, stiffness: 500, ratio: 0.45), 0, 1, 0),
      ),
    );
    _at(500, _lift.forward);
    _at(720, _write.forward);
    _at(1150, _tagline.forward);
    _at(1750, _complete);
  }

  void _complete() {
    if (_done) return;
    _done = true;
    widget.onDone();
  }

  @override
  void dispose() {
    for (final t in _timers) {
      t.cancel();
    }
    for (final c in [_draw, _finish, _lift, _write, _tagline]) {
      c.dispose();
    }
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final all = Listenable.merge([_draw, _finish, _lift, _write, _tagline]);
    return GestureDetector(
      onTap: _complete,
      behavior: HitTestBehavior.opaque,
      child: Semantics(
        label: 'Jejak, memuat',
        child: Material(
          color: context.cs.surface,
          child: SizedBox.expand(
            child: AnimatedBuilder(
              animation: all,
              builder: (context, _) {
                final l = Curves.fastOutSlowIn.transform(_lift.value);
                final s = 1 - 0.45 * l;
                final tag = _tagline.value;
                // Full screen; children keep their own size (StackFit.loose), centred.
                return Stack(
                  alignment: Alignment.center,
                  children: [
                    Transform.translate(
                      offset: Offset(0, -l * 84),
                      child: Transform.scale(
                        scale: s,
                        child: CustomPaint(
                          size: const Size.square(_disc),
                          painter: _DiscPainter(Curves.fastOutSlowIn.transform(_draw.value), _finish.value),
                        ),
                      ),
                    ),
                    Transform.translate(
                      offset: const Offset(0, 36),
                      child: WriteOn(
                        progress: Curves.linearToEaseOut.transform(_write.value),
                        child: const Wordmark(fontSize: 56),
                      ),
                    ),
                    Transform.translate(
                      offset: Offset(0, 96 + (1 - tag) * 8),
                      child: Opacity(
                        opacity: tag,
                        child: Text(
                          'Rekam setiap langkahmu.',
                          style: context.tt.bodyLarge?.copyWith(color: context.jc.muted),
                        ),
                      ),
                    ),
                  ],
                );
              },
            ),
          ),
        ),
      ),
    );
  }
}

/// The launcher icon's route, in its 108-unit adaptive-icon viewport (visible disc = units 18..90).
class _DiscPainter extends CustomPainter {
  _DiscPainter(this.draw, this.finish);
  final double draw, finish;

  static final _route = Path()
    ..moveTo(36, 70)
    ..cubicTo(36, 56, 50, 58, 52, 48)
    ..cubicTo(54, 38, 44, 36, 48, 30)
    ..cubicTo(52, 25, 62, 28, 66, 34)
    ..cubicTo(70, 40, 64, 48, 70, 54);
  static const _start = Offset(36, 70), _end = Offset(70, 54);

  @override
  void paint(Canvas canvas, Size size) {
    // Same direction as the launcher/splash gradient: dark top-left, light bottom-right.
    canvas.drawCircle(
      size.center(Offset.zero),
      size.width / 2,
      Paint()
        ..shader = const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [Palette.emerald900, Palette.emerald500],
        ).createShader(Offset.zero & size),
    );
    final k = size.width / 72;
    canvas
      ..save()
      ..scale(k, k)
      ..translate(-18, -18);
    final metric = _route.computeMetrics().first;
    canvas.drawPath(
      metric.extractPath(0, metric.length * draw),
      Paint()
        ..color = Colors.white
        ..style = PaintingStyle.stroke
        ..strokeWidth = 6
        ..strokeCap = StrokeCap.round
        ..strokeJoin = StrokeJoin.round,
    );
    canvas.drawCircle(_start, 5, Paint()..color = Colors.white);
    if (finish > 0) {
      canvas.drawCircle(_end, 5 * finish, Paint()..color = Palette.emerald900);
      canvas.drawCircle(
        _end,
        5 * finish,
        Paint()
          ..color = Colors.white
          ..style = PaintingStyle.stroke
          ..strokeWidth = 3,
      );
    }
    canvas.restore();
  }

  @override
  bool shouldRepaint(_DiscPainter old) => old.draw != draw || old.finish != finish;
}
