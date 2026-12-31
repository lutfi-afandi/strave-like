import 'dart:math' as math;

import 'package:flutter/material.dart';

/// Projects lat/lon pairs into a box keeping the route's real proportions.
/// Shared by list thumbnails and the share image renderer.
abstract final class RouteProjection {
  /// Returns x,y pairs normalised to [0,1] inside a square, centred.
  static List<Offset> normalize(List<(double, double)> latLon) {
    if (latLon.length < 2) return const [];
    final midLat = latLon.fold(0.0, (s, p) => s + p.$1) / latLon.length;
    final k = math.cos(midLat * math.pi / 180);
    final xs = [for (final p in latLon) p.$2 * k];
    final ys = [for (final p in latLon) -p.$1];
    final minX = xs.reduce(math.min), maxX = xs.reduce(math.max);
    final minY = ys.reduce(math.min), maxY = ys.reduce(math.max);
    final span = math.max(maxX - minX, maxY - minY);
    if (span <= 0) return const [];
    final offX = (span - (maxX - minX)) / 2;
    final offY = (span - (maxY - minY)) / 2;
    return [for (var i = 0; i < xs.length; i++) Offset((xs[i] - minX + offX) / span, (ys[i] - minY + offY) / span)];
  }
}

/// Lightweight route outline drawn without a map, e.g. for history thumbnails.
class RouteShape extends StatelessWidget {
  const RouteShape(this.latLon, {super.key, this.color = const Color(0xFF059669), this.strokeWidth = 3});

  final List<(double, double)> latLon;
  final Color color;
  final double strokeWidth;

  @override
  Widget build(BuildContext context) =>
      CustomPaint(painter: _RoutePainter(RouteProjection.normalize(latLon), color, strokeWidth), size: Size.infinite);
}

class _RoutePainter extends CustomPainter {
  _RoutePainter(this.points, this.color, this.strokeWidth);
  final List<Offset> points;
  final Color color;
  final double strokeWidth;

  @override
  void paint(Canvas canvas, Size size) {
    if (points.isEmpty) return;
    final pad = strokeWidth * 2;
    final side = math.min(size.width, size.height) - pad * 2;
    final dx = (size.width - side) / 2, dy = (size.height - side) / 2;
    Offset at(Offset p) => Offset(dx + p.dx * side, dy + p.dy * side);
    final path = Path();
    for (final (i, p) in points.indexed) {
      final o = at(p);
      i == 0 ? path.moveTo(o.dx, o.dy) : path.lineTo(o.dx, o.dy);
    }
    canvas.drawPath(
      path,
      Paint()
        ..color = color
        ..style = PaintingStyle.stroke
        ..strokeWidth = strokeWidth
        ..strokeCap = StrokeCap.round
        ..strokeJoin = StrokeJoin.round,
    );
    final start = at(points.first);
    canvas.drawCircle(start, strokeWidth * 1.1, Paint()..color = Colors.white);
    canvas.drawCircle(start, strokeWidth * 0.7, Paint()..color = color);
  }

  @override
  bool shouldRepaint(_RoutePainter old) => old.points != points || old.color != color || old.strokeWidth != strokeWidth;
}
