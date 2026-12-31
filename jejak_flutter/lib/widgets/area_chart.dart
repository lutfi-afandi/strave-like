import 'dart:math' as math;

import 'package:flutter/material.dart';

import '../domain/models.dart';
import '../theme/jejak_colors.dart';

/// Minimal area chart drawn on a canvas; avoids pulling in a charting library.
class AreaChart extends StatelessWidget {
  const AreaChart({
    super.key,
    required this.title,
    required this.series,
    required this.color,
    required this.minLabel,
    required this.maxLabel,
  });

  final String title;
  final List<SeriesPoint> series;
  final Color color;
  final String minLabel, maxLabel;

  /// Leading/trailing zeros are start/stop artefacts, not real data.
  static List<SeriesPoint> _trim(List<SeriesPoint> s) {
    var a = 0, b = s.length;
    while (a < b && s[a].value <= 0) {
      a++;
    }
    while (b > a && s[b - 1].value <= 0) {
      b--;
    }
    return s.sublist(a, b);
  }

  @override
  Widget build(BuildContext context) => Column(
    children: [
      Row(
        children: [
          Expanded(child: Text(title, style: context.tt.titleMedium)),
          Text('$minLabel – $maxLabel', style: context.tt.bodySmall?.copyWith(color: context.cs.onSurfaceVariant)),
        ],
      ),
      Padding(
        padding: const EdgeInsets.only(top: 8),
        child: CustomPaint(size: const Size(double.infinity, 112), painter: _AreaPainter(_trim(series), color)),
      ),
    ],
  );
}

class _AreaPainter extends CustomPainter {
  _AreaPainter(this.series, this.color);
  final List<SeriesPoint> series;
  final Color color;

  @override
  void paint(Canvas canvas, Size size) {
    if (series.length < 2) return;
    final minX = series.first.distanceM;
    final spanX = series.last.distanceM - minX > 0 ? series.last.distanceM - minX : 1.0;
    final lowY = series.map((p) => p.value).reduce(math.min);
    final maxY = series.map((p) => p.value).reduce(math.max);
    // A floor of 5% of the peak keeps a steady pace flat (and centred) instead of magnifying tiny
    // wobbles, e.g. an evenly spread treadmill distance. Real GPS variation is far larger.
    final floor = maxY.abs() * 0.05;
    final narrow = maxY - lowY < floor;
    final spanY = narrow ? (floor > 0 ? floor : 1.0) : maxY - lowY;
    final minY = narrow ? (lowY + maxY) / 2 - spanY / 2 : lowY;
    double x(SeriesPoint p) => (p.distanceM - minX) / spanX * size.width;
    double y(SeriesPoint p) => size.height - (p.value - minY) / spanY * size.height * 0.9;
    final line = Path();
    for (final (i, p) in series.indexed) {
      i == 0 ? line.moveTo(x(p), y(p)) : line.lineTo(x(p), y(p));
    }
    final area = Path.from(line)
      ..lineTo(size.width, size.height)
      ..lineTo(0, size.height)
      ..close();
    canvas.drawPath(
      area,
      Paint()
        ..shader = LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: [color.withValues(alpha: 0.35), color.withValues(alpha: 0)],
        ).createShader(Offset.zero & size),
    );
    canvas.drawPath(
      line,
      Paint()
        ..color = color
        ..style = PaintingStyle.stroke
        ..strokeWidth = 2.5
        ..strokeCap = StrokeCap.round
        ..strokeJoin = StrokeJoin.round,
    );
  }

  @override
  bool shouldRepaint(_AreaPainter old) => old.series != series || old.color != color;
}
