import 'dart:math' as math;

import 'package:flutter/material.dart';

import '../theme/jejak_colors.dart';
import '../theme/palette.dart';
import '../theme/typography.dart';

/// Emerald → mist-blue sweep used on script lettering; lighter stops in dark mode to keep contrast.
Gradient brandGradient(BuildContext context) => context.isDark
    ? const LinearGradient(colors: [Palette.emerald400, Color(0xFF8FD3E8)])
    : const LinearGradient(colors: [Palette.emerald700, Palette.emerald600, Palette.mistDeep]);

/// Text filled with [gradient] across its laid-out box (top-left → bottom-right, as Compose does).
///
/// The gradient is a paint shader rather than a ShaderMask: script swashes reach outside the text
/// box, and a mask would leave those parts unpainted (white blobs under "g" and "j").
class GradientText extends StatelessWidget {
  const GradientText(
    this.text, {
    super.key,
    required this.style,
    required this.gradient,
    this.maxLines = 1,
    this.textAlign,
  });
  final String text;
  final TextStyle style;
  final Gradient gradient;
  final int maxLines;
  final TextAlign? textAlign;

  @override
  Widget build(BuildContext context) => LayoutBuilder(
    builder: (context, constraints) {
      final painter = TextPainter(
        text: TextSpan(text: text, style: style),
        maxLines: maxLines,
        ellipsis: '…',
        textDirection: Directionality.of(context),
        textScaler: MediaQuery.textScalerOf(context),
      )..layout(maxWidth: constraints.maxWidth);
      final g = gradient;
      final shaderGradient = g is LinearGradient
          ? LinearGradient(colors: g.colors, stops: g.stops, begin: Alignment.topLeft, end: Alignment.bottomRight)
          : g;
      final paint = Paint()..shader = shaderGradient.createShader(Offset.zero & painter.size);
      painter.dispose();
      return Text(
        text,
        style: style.copyWith(foreground: paint),
        maxLines: maxLines,
        overflow: TextOverflow.ellipsis,
        textAlign: textAlign,
      );
    },
  );
}

/// Brush-script text with optional gradient fill, outline and shadow.
///
/// Layers, bottom to top: the outline (a stroked copy) or, without an outline, a transparent copy
/// that only casts the shadow, then the fill. Only the fill is exposed to accessibility services.
class ScriptText extends StatelessWidget {
  const ScriptText(
    this.text, {
    super.key,
    this.fontSize = 28,
    this.gradient,
    this.color,
    this.outline,
    this.outlineWidth = 3,
    this.shadows,
    this.family = Fonts.kaushan,
    this.textAlign,
    this.maxLines = 1,
  });

  final String text;
  final double fontSize;
  final Gradient? gradient;
  final Color? color;
  final Color? outline;
  final double outlineWidth;
  final List<Shadow>? shadows;
  final String family;
  final TextAlign? textAlign;
  final int maxLines;

  @override
  Widget build(BuildContext context) {
    final base = TextStyle(fontFamily: family, fontSize: fontSize, height: 1.3);
    Text layer(TextStyle style) =>
        Text(text, style: style, maxLines: maxLines, overflow: TextOverflow.ellipsis, textAlign: textAlign);

    final Widget fill = gradient != null
        ? GradientText(text, style: base, gradient: gradient!, maxLines: maxLines, textAlign: textAlign)
        : layer(base.copyWith(color: color ?? context.cs.onSurface));

    final under = outline != null
        ? layer(
            base.copyWith(
              shadows: shadows,
              foreground: Paint()
                ..style = PaintingStyle.stroke
                ..strokeWidth = outlineWidth
                ..strokeJoin = StrokeJoin.round
                ..color = outline!,
            ),
          )
        : (shadows != null ? layer(base.copyWith(color: Colors.transparent, shadows: shadows)) : null);

    // Script swashes overhang their advance width; a little side room stops them being clipped.
    return Padding(
      padding: const EdgeInsets.only(left: 2, right: 8),
      child: under == null
          ? fill
          : Stack(
              children: [
                ExcludeSemantics(child: under),
                fill,
              ],
            ),
    );
  }
}

/// The "jejak." wordmark: brush lettering with an amber full stop, like a finish marker.
class Wordmark extends StatelessWidget {
  const Wordmark({super.key, this.fontSize = 30, this.color});
  final double fontSize;

  /// A flat colour instead of the brand gradient (e.g. white on photos).
  final Color? color;

  @override
  Widget build(BuildContext context) {
    final style = TextStyle(fontFamily: Fonts.kaushan, fontSize: fontSize, height: 1.3);
    final word = color == null
        ? GradientText('jejak', style: style, gradient: brandGradient(context))
        : Text('jejak', style: style.copyWith(color: color));
    return Semantics(
      label: 'jejak',
      excludeSemantics: true,
      child: Padding(
        padding: const EdgeInsets.only(right: 6),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          // Same style on both parts, so aligned tops mean aligned baselines.
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            word,
            Text('.', style: style.copyWith(color: Palette.amber)),
          ],
        ),
      ),
    );
  }
}

/// A small handwritten aside, slightly tilted like a note scribbled in the margin.
class HandNote extends StatelessWidget {
  const HandNote(this.text, {super.key, required this.color, this.fontSize = 18, this.tilt = -4});
  final String text;
  final Color color;
  final double fontSize;

  /// Degrees; negative tilts up to the right.
  final double tilt;

  @override
  Widget build(BuildContext context) => Transform.rotate(
    angle: tilt * math.pi / 180,
    child: Text(
      text,
      maxLines: 1,
      style: TextStyle(
        fontFamily: Fonts.caveat,
        fontWeight: FontWeight.w700,
        fontSize: fontSize,
        height: 1,
        color: color,
        shadows: const [Shadow(color: Color(0x1F000000), offset: Offset(0, 2), blurRadius: 4)],
      ),
    ),
  );
}

/// Reveals [child] left → right like ink being written, with a soft feathered pen edge.
class WriteOn extends StatelessWidget {
  const WriteOn({super.key, required this.progress, this.feather = 0.18, required this.child});

  /// 0 = hidden, 1 = fully written.
  final double progress;
  final double feather;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    final p = progress.clamp(0.0, 1.0);
    if (p >= 1) return child;
    return ShaderMask(
      blendMode: BlendMode.dstIn,
      shaderCallback: (rect) {
        final band = rect.width * feather;
        final edge = -band + (rect.width + band) * p;
        return const LinearGradient(
          colors: [Colors.black, Colors.transparent],
        ).createShader(Rect.fromLTWH(edge, 0, math.max(band, 1), rect.height));
      },
      child: child,
    );
  }
}
