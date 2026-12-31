import 'dart:math' as math;

import 'package:flutter/material.dart';

/// Port of `java.util.Random`, so the contour pattern matches the Kotlin app line for line.
class JavaRandom {
  JavaRandom(int seed) : _seed = (seed ^ _mult) & _mask;

  static const _mult = 0x5DEECE66D;
  static const _mask = (1 << 48) - 1;
  int _seed;

  int _next(int bits) {
    _seed = (_seed * _mult + 0xB) & _mask; // wraps at 64 bits; only the low 48 matter
    return (_seed >> (48 - bits)).toSigned(32);
  }

  double nextFloat() => _next(24) / (1 << 24);

  int nextInt(int bound) {
    if (bound & -bound == bound) return ((bound * _next(31)) >> 31).toSigned(32);
    int bits, val;
    do {
      bits = _next(31);
      val = bits % bound;
    } while ((bits - val + (bound - 1)).toSigned(32) < 0);
    return val;
  }
}

/// Procedural topographic contour lines: a few "hills", each drawn as nested wobbly loops.
/// Deterministic per seed and resolution-independent (unit square); also used by the share renderer.
abstract final class TopoLines {
  static final _cache = <(int, int, int), List<List<Offset>>>{};

  /// Each loop is a list of points in a 0..1 square (may extend past the edges).
  static List<List<Offset>> loops({int seed = 7, int hills = 3, int rings = 9}) =>
      _cache.putIfAbsent((seed, hills, rings), () {
        final rnd = JavaRandom(seed);
        final out = <List<Offset>>[];
        for (var h = 0; h < hills; h++) {
          final cx = rnd.nextFloat();
          final cy = rnd.nextFloat();
          final base = 0.05 + rnd.nextFloat() * 0.05;
          final waves = List.generate(3, (_) {
            final n = 2 + rnd.nextInt(4);
            final a = 0.04 + rnd.nextFloat() * 0.10;
            final p = rnd.nextFloat() * 2 * math.pi;
            return (n, a, p);
          });
          for (var ring = 1; ring <= rings; ring++) {
            final r = base * ring;
            out.add(
              List.generate(97, (i) {
                final t = (i / 96) * 2 * math.pi;
                // Wobble grows with the ring so outer lines look looser, like real terrain.
                var wobble = 0.0;
                for (final (n, a, p) in waves) {
                  wobble += a * math.sin(n * t + p + ring * 0.35);
                }
                final rr = r * (1 + wobble * (0.6 + ring * 0.08));
                return Offset(cx + rr * math.cos(t), cy + rr * math.sin(t) * 0.8);
              }),
            );
          }
        }
        return out;
      });
}

class TopoPainter extends CustomPainter {
  /// [strokeWidth] is in logical pixels: the Kotlin app's `strokePx` divided by the screen density (~2).
  const TopoPainter({required this.color, this.seed = 7, this.strokeWidth = 1.1, this.hills = 3, this.rings = 9});
  final Color color;
  final int seed, hills, rings;
  final double strokeWidth;

  @override
  void paint(Canvas canvas, Size size) {
    final side = math.max(size.width, size.height);
    final paint = Paint()
      ..color = color
      ..style = PaintingStyle.stroke
      ..strokeWidth = strokeWidth;
    for (final loop in TopoLines.loops(seed: seed, hills: hills, rings: rings)) {
      final path = Path()..addPolygon([for (final o in loop) o * side], false);
      canvas.drawPath(path, paint);
    }
  }

  @override
  bool shouldRepaint(TopoPainter old) =>
      old.color != color ||
      old.seed != seed ||
      old.strokeWidth != strokeWidth ||
      old.hills != hills ||
      old.rings != rings;
}

/// Opaque strip behind the status bar so scrolled content never collides with system icons.
/// Put it last in a Stack, aligned to the top.
class StatusBarScrim extends StatelessWidget {
  const StatusBarScrim({super.key, required this.color});
  final Color color;

  @override
  Widget build(BuildContext context) =>
      Container(height: MediaQuery.paddingOf(context).top, width: double.infinity, color: color);
}

/// Draws the contour pattern behind [child]; clip it with the parent's shape.
class TopoBox extends StatelessWidget {
  const TopoBox({
    super.key,
    required this.color,
    this.seed = 7,
    this.strokeWidth = 1.1,
    this.hills = 3,
    this.rings = 9,
    required this.child,
  });
  final Color color;
  final int seed, hills, rings;
  final double strokeWidth;
  final Widget child;

  @override
  Widget build(BuildContext context) => CustomPaint(
    painter: TopoPainter(color: color, seed: seed, strokeWidth: strokeWidth, hills: hills, rings: rings),
    child: child,
  );
}
