import 'dart:math' as math;

import 'package:flutter/material.dart';

import '../domain/format.dart';
import '../domain/week.dart';
import '../theme/jejak_colors.dart';

/// Mon..Sun strip: today is a raised pill, active days get an emerald dot.
class WeekStrip extends StatelessWidget {
  const WeekStrip(this.days, {super.key});
  final List<DayStat> days;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    return Row(
      mainAxisAlignment: MainAxisAlignment.spaceBetween,
      children: [
        for (final day in days)
          Semantics(
            label:
                '${day.label} ${day.dayOfMonth}${day.distanceM > 0 ? ', ${Format.distanceKm(day.distanceM)} km' : ''}',
            excludeSemantics: true,
            child: Material(
              color: day.isToday ? jc.card : Colors.transparent,
              elevation: day.isToday ? 3 : 0,
              shadowColor: Colors.black.withValues(alpha: 0.4),
              borderRadius: BorderRadius.circular(16),
              child: SizedBox(
                width: 44,
                child: Padding(
                  padding: const EdgeInsets.symmetric(vertical: 10),
                  child: Column(
                    children: [
                      Text(
                        day.label,
                        style: context.tt.labelSmall?.copyWith(color: day.isToday ? context.cs.onSurface : jc.muted),
                      ),
                      Text(
                        '${day.dayOfMonth}',
                        style: context.tt.titleSmall?.copyWith(color: day.isFuture ? jc.muted : context.cs.onSurface),
                      ),
                      const SizedBox(height: 4),
                      Container(
                        width: 6,
                        height: 6,
                        decoration: BoxDecoration(
                          shape: BoxShape.circle,
                          color: day.distanceM > 0
                              ? context.cs.primary
                              : day.isFuture
                              ? Colors.transparent
                              : jc.cardLine,
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
      ],
    );
  }
}

/// Seven rounded bars of km per day; today's bar is solid emerald, others mint. Grows in on first show.
class WeeklyBars extends StatelessWidget {
  const WeeklyBars(this.days, {super.key});
  final List<DayStat> days;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    final primary = context.cs.primary;
    return Column(
      children: [
        TweenAnimationBuilder<double>(
          tween: Tween(begin: 0, end: 1),
          // Compose's default animateFloatAsState spring settles in about this time.
          duration: const Duration(milliseconds: 450),
          curve: Curves.easeOutCubic,
          builder: (context, p, _) => CustomPaint(
            size: const Size(double.infinity, 120),
            painter: _BarsPainter(days, p, primary, jc.mint, jc.cardLine),
          ),
        ),
        Padding(
          padding: const EdgeInsets.only(top: 8),
          child: Row(
            children: [
              for (final d in days)
                Expanded(
                  child: Text(
                    d.label,
                    textAlign: TextAlign.center,
                    style: context.tt.labelSmall?.copyWith(color: d.isToday ? context.cs.onSurface : jc.muted),
                  ),
                ),
            ],
          ),
        ),
      ],
    );
  }
}

class _BarsPainter extends CustomPainter {
  _BarsPainter(this.days, this.progress, this.primary, this.mint, this.empty);
  final List<DayStat> days;
  final double progress;
  final Color primary, mint, empty;

  @override
  void paint(Canvas canvas, Size size) {
    final max = math.max(days.fold(0.0, (m, d) => math.max(m, d.distanceM)), 1.0);
    final slot = size.width / days.length;
    final barW = slot * 0.46;
    for (final (i, d) in days.indexed) {
      // Kotlin minimums were 10 px / 8 px; halved to logical px like the other strokes.
      final h = d.distanceM > 0 ? math.max(d.distanceM / max * size.height * progress, 5.0) : 4.0;
      final x = i * slot + (slot - barW) / 2;
      final color = d.distanceM <= 0
          ? empty
          : d.isToday
          ? primary
          : mint;
      canvas.drawRRect(
        RRect.fromRectAndRadius(Rect.fromLTWH(x, size.height - h, barW, h), Radius.circular(barW / 2)),
        Paint()..color = color,
      );
    }
  }

  @override
  bool shouldRepaint(_BarsPainter old) => old.progress != progress || old.days != days || old.primary != primary;
}
