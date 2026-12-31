import 'dart:math' as math;
import 'dart:ui' as ui;

import 'package:flutter/foundation.dart';
import 'package:flutter/painting.dart';

import '../theme/typography.dart';
import '../widgets/route_shape.dart';
import '../widgets/topo.dart';

/// Port of the Kotlin ShareRenderer: draws share images at exactly 1080x1920 (Instagram Story size)
/// on every phone. The overlay is rendered separately as a movable [Sticker] and composed over the
/// background at export time. All coordinates below are canvas pixels, as in the Kotlin code.

enum ShareTemplate {
  minimal('Minimal'),
  bold('Bold'),
  card('Kartu');

  const ShareTemplate(this.label);
  final String label;
}

enum OverlayColor {
  white('Putih', Color(0xFFFFFFFF), Color(0xFFFFFFFF)),
  emerald('Emerald', Color(0xFFFFFFFF), Color(0xFF34D399)),
  ink('Tinta', Color(0xFF0E1A16), Color(0xFF059669));

  const OverlayColor(this.label, this.text, this.route);
  final String label;
  final Color text, route;
}

/// Everything printed on the share image, already formatted.
class ShareContent {
  const ShareContent({
    required this.title,
    required this.subtitle,
    required this.distanceKm,
    required this.duration,
    required this.speedValue,
    required this.speedUnit,
    required this.speedLabel,
    required this.extraLabel,
    required this.extraValue,
    required this.route,
    this.profile = const [],
  });

  final String title, subtitle, distanceKm, duration, speedValue, speedUnit, speedLabel;

  /// The fourth figure: elevation outdoors, calories on a treadmill.
  final String extraLabel, extraValue;
  final List<(double, double)> route;

  /// Treadmill: speed samples drawn as a line where the route would go (no route to draw).
  final List<double> profile;
}

/// The overlay cropped to its visible pixels; [home] is where the template places it on the canvas.
class Sticker {
  Sticker(this.image, this.home);
  final ui.Image image;
  final Rect home;
}

/// Sticker placement on the 1080x1920 canvas: centre point, scale, rotation in degrees.
@immutable
class StickerTransform {
  const StickerTransform(this.cx, this.cy, {this.scale = 1, this.rotation = 0});
  factory StickerTransform.home(Sticker s) => StickerTransform(s.home.center.dx, s.home.center.dy);

  final double cx, cy, scale, rotation;

  StickerTransform copyWith({double? cx, double? cy, double? scale, double? rotation}) =>
      StickerTransform(cx ?? this.cx, cy ?? this.cy, scale: scale ?? this.scale, rotation: rotation ?? this.rotation);

  @override
  bool operator ==(Object other) =>
      other is StickerTransform &&
      other.cx == cx &&
      other.cy == cy &&
      other.scale == scale &&
      other.rotation == rotation;

  @override
  int get hashCode => Object.hash(cx, cy, scale, rotation);
}

enum _Align { left, center, right }

abstract final class ShareRenderer {
  static const width = 1080, height = 1920;
  static const _w = 1080.0, _h = 1920.0;
  static const _emerald = Color(0xFF059669);
  static const _emeraldLight = Color(0xFF34D399);
  static const _emeraldDeep = Color(0xFF047857);
  static const _amber = Color(0xFFF4A63B);

  /// Photo or brand background; null for the transparent "Stiker" mode.
  static Future<ui.Image?> renderBackground(OverlayColor color, {ui.Image? photo, required bool transparent}) {
    if (transparent) return Future.value();
    final rec = ui.PictureRecorder();
    final c = Canvas(rec);
    photo != null ? _drawPhoto(c, photo) : _drawBrandBackground(c, color);
    return rec.endRecording().toImage(width, height);
  }

  /// Draws [template] on a transparent canvas and crops it to the drawn pixels.
  static Future<Sticker> renderSticker(
    ShareContent content,
    ShareTemplate template,
    OverlayColor color, {
    required bool shadow,
  }) async {
    final rec = ui.PictureRecorder();
    final c = Canvas(rec);
    switch (template) {
      case ShareTemplate.minimal:
        _minimal(c, content, color, shadow);
      case ShareTemplate.bold:
        _bold(c, content, color, shadow);
      case ShareTemplate.card:
        _card(c, content, color);
    }
    final full = await rec.endRecording().toImage(width, height);
    final bytes = (await full.toByteData(format: ui.ImageByteFormat.rawRgba))!.buffer.asUint8List();
    final b = await compute(_opaqueBounds, bytes);
    final crop = ui.PictureRecorder();
    Canvas(crop).drawImageRect(full, b, Offset.zero & b.size, Paint());
    final image = await crop.endRecording().toImage(b.width.round(), b.height.round());
    full.dispose();
    return Sticker(image, b);
  }

  /// Final image exactly as previewed: background, then the sticker at [t].
  static Future<ui.Image> compose(ui.Image? background, Sticker sticker, StickerTransform t) {
    final rec = ui.PictureRecorder();
    final c = Canvas(rec);
    if (background != null) c.drawImage(background, Offset.zero, Paint());
    paintSticker(c, sticker, t);
    return rec.endRecording().toImage(width, height);
  }

  /// Shared by the export and the live preview, so both place the sticker identically.
  static void paintSticker(Canvas c, Sticker sticker, StickerTransform t) {
    final img = sticker.image;
    c
      ..save()
      ..translate(t.cx, t.cy)
      ..rotate(t.rotation * math.pi / 180)
      ..scale(t.scale)
      ..drawImage(img, Offset(-img.width / 2, -img.height / 2), Paint()..filterQuality = FilterQuality.medium)
      ..restore();
  }

  /// Smallest rectangle holding every visibly drawn pixel (shadows included), with a little margin.
  static Rect _opaqueBounds(Uint8List px) {
    var minX = width, minY = height, maxX = -1, maxY = -1;
    for (var y = 0; y < height; y++) {
      final row = y * width * 4;
      for (var x = 0; x < width; x++) {
        if (px[row + x * 4 + 3] > 6) {
          if (x < minX) minX = x;
          if (x > maxX) maxX = x;
          if (y < minY) minY = y;
          maxY = y;
        }
      }
    }
    if (maxX < 0) return const Rect.fromLTWH(0, 0, _w, _h);
    const m = 12;
    return Rect.fromLTRB(
      math.max(minX - m, 0).toDouble(),
      math.max(minY - m, 0).toDouble(),
      math.min(maxX + m + 1, width).toDouble(),
      math.min(maxY + m + 1, height).toDouble(),
    );
  }

  // ---------- backgrounds ----------

  static void _drawPhoto(Canvas c, ui.Image photo) {
    const target = _w / _h;
    final pw = photo.width.toDouble(), ph = photo.height.toDouble();
    final Rect src;
    if (pw / ph > target) {
      final w = ph * target;
      src = Rect.fromLTWH((pw - w) / 2, 0, w, ph);
    } else {
      final h = pw / target;
      src = Rect.fromLTWH(0, (ph - h) / 2, pw, h);
    }
    c.drawImageRect(photo, src, const Rect.fromLTWH(0, 0, _w, _h), Paint()..filterQuality = FilterQuality.medium);
    c.drawRect(
      const Rect.fromLTWH(0, 0, _w, 560),
      Paint()
        ..shader = ui.Gradient.linear(Offset.zero, const Offset(0, 560), const [Color(0x88000000), Color(0x00000000)]),
    );
    c.drawRect(
      const Rect.fromLTWH(0, _h - 900, _w, 900),
      Paint()
        ..shader = ui.Gradient.linear(const Offset(0, _h - 900), const Offset(0, _h), const [
          Color(0x00000000),
          Color(0xB0000000),
        ]),
    );
  }

  /// Deep emerald (or paper, for ink text) with topographic contour lines.
  static void _drawBrandBackground(Canvas c, OverlayColor color) {
    final light = color == OverlayColor.ink;
    c.drawRect(
      const Rect.fromLTWH(0, 0, _w, _h),
      Paint()
        ..shader = light
            ? ui.Gradient.linear(Offset.zero, const Offset(0, _h), const [Color(0xFFF5F7F2), Color(0xFFD3F1E3)])
            : ui.Gradient.linear(Offset.zero, const Offset(_w, _h), const [Color(0xFF065F46), Color(0xFF022C22)]),
    );
    final line = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = 2.5
      ..color = light ? const Color(0x1F059669) : const Color(0x2634D399);
    const side = _h;
    for (final loop in TopoLines.loops(seed: 5, hills: 3, rings: 9)) {
      final path = Path();
      for (final (i, p) in loop.indexed) {
        final px = p.dx * side - (side - _w) / 2, py = p.dy * side;
        i == 0 ? path.moveTo(px, py) : path.lineTo(px, py);
      }
      c.drawPath(path, line);
    }
  }

  // ---------- templates ----------

  /// Strava-like centred sticker: three stats stacked, route underneath.
  static void _minimal(Canvas c, ShareContent s, OverlayColor color, bool shadow) {
    const cx = _w / 2;
    _scriptText(c, s.title, cx, 300, 92, _gradientFor(color), null, _Align.center, true, _w - 160);
    var y = 420.0;
    final rows = [
      ('Jarak', '${s.distanceKm} km'),
      (s.speedLabel, '${s.speedValue}${s.speedUnit}'),
      ('Waktu', s.duration),
    ];
    for (final (label, value) in rows) {
      _text(
        c,
        label.toUpperCase(),
        cx,
        y,
        34,
        FontWeight.w500,
        color.text,
        _Align.center,
        shadow,
        alpha: 200,
        spacing: 0.18,
      );
      _text(c, value, cx, y + 112, 108, FontWeight.w700, color.text, _Align.center, shadow, spacing: -0.02);
      y += 240;
    }
    // y ends at 1140: route box 1170..1670, wordmark at 1790 (canvas is 1920 tall).
    _trace(c, s, Rect.fromLTRB(cx - 250, y + 30, cx + 250, y + 530), color.route, 14, shadow);
    _wordmark(c, cx, y + 650, color.text, _Align.center, shadow);
  }

  /// Huge distance number with a large route: magazine-cover feel.
  static void _bold(Canvas c, ShareContent s, OverlayColor color, bool shadow) {
    const left = 80.0;
    _scriptText(
      c,
      s.title,
      left,
      220,
      84,
      [color.text, color.text],
      _outlineFor(color),
      _Align.left,
      true,
      _w - left * 2,
    );
    _text(c, s.subtitle, left, 282, 34, FontWeight.w500, color.text, _Align.left, shadow, alpha: 200);
    final g = _gradientFor(color);
    // Kotlin's gradient runs from 220 px above the baseline to the baseline.
    final b = _paragraph(s.distanceKm, 300, FontWeight.w700, color: g[0], spacing: -0.05).alphabeticBaseline;
    final dist = _paragraph(
      s.distanceKm,
      300,
      FontWeight.w700,
      foreground: Paint()..shader = ui.Gradient.linear(Offset(0, b - 220), Offset(0, b), g),
      spacing: -0.05,
      shadow: true,
    );
    _drawAt(c, dist, Offset(left - 14, 580 - dist.alphabeticBaseline));
    final w = dist.maxIntrinsicWidth;
    _text(
      c,
      'km',
      left + w + 6,
      580,
      80,
      FontWeight.w600,
      color == OverlayColor.white ? color.text : color.route,
      _Align.left,
      shadow,
    );

    _trace(c, s, const Rect.fromLTRB(150, 680, _w - 150, 1460), color.route, 18, shadow);

    final cols = [(s.speedLabel, '${s.speedValue}${s.speedUnit}'), ('Waktu', s.duration), (s.extraLabel, s.extraValue)];
    const colW = (_w - left * 2) / 3;
    for (final (i, (label, value)) in cols.indexed) {
      final x = left + colW * i;
      _text(
        c,
        label.toUpperCase(),
        x,
        1640,
        30,
        FontWeight.w500,
        color.text,
        _Align.left,
        shadow,
        alpha: 200,
        spacing: 0.15,
      );
      _text(c, value, x, 1716, 60, FontWeight.w700, color.text, _Align.left, shadow, maxWidth: colW - 24);
    }
    _wordmark(c, _w - left, 1840, color.text, _Align.right, shadow);
  }

  /// Rounded card at the bottom: mini route on a contour tile plus a 2x2 stat grid.
  static void _card(Canvas c, ShareContent s, OverlayColor color) {
    final lightCard = color == OverlayColor.ink;
    const card = Rect.fromLTRB(60, _h - 760, _w - 60, _h - 120);
    c.drawRRect(
      RRect.fromRectAndRadius(card, const Radius.circular(56)),
      Paint()..color = lightCard ? const Color(0xF2FFFFFF) : const Color(0xE60E1A16),
    );
    final fg = lightCard ? const Color(0xFF0E1A16) : const Color(0xFFFFFFFF);
    const pad = 60.0;
    _scriptText(
      c,
      s.title,
      card.left + pad,
      card.top + 112,
      66,
      lightCard ? const [_emeraldDeep, _emerald] : const [Color(0xFFFFFFFF), _emeraldLight],
      null,
      _Align.left,
      false,
      card.width - pad * 2,
    );
    _text(c, s.subtitle, card.left + pad, card.top + 166, 32, FontWeight.w500, fg, _Align.left, false, alpha: 170);

    final tile = Rect.fromLTRB(card.left + pad, card.top + 210, card.left + pad + 320, card.top + 530);
    c.drawRRect(
      RRect.fromRectAndRadius(tile, const Radius.circular(36)),
      Paint()..color = lightCard ? const Color(0xFFD3F1E3) : const Color(0x14FFFFFF),
    );
    _trace(c, s, tile.deflate(36), lightCard ? _emerald : _emeraldLight, 11, false);

    final gx = tile.right + 56;
    final gw = (card.right - pad - gx) / 2;
    final cells = [
      ('Jarak', '${s.distanceKm} km'),
      ('Waktu', s.duration),
      (s.speedLabel, '${s.speedValue}${s.speedUnit}'),
      (s.extraLabel, s.extraValue),
    ];
    for (final (i, (label, value)) in cells.indexed) {
      final x = gx + (i % 2) * gw;
      final y = tile.top + 56 + (i ~/ 2) * 180;
      _text(c, label.toUpperCase(), x, y, 26, FontWeight.w500, fg, _Align.left, false, alpha: 160, spacing: 0.15);
      _text(c, value, x, y + 70, 52, FontWeight.w700, fg, _Align.left, false, maxWidth: gw - 20);
    }
    _wordmark(c, card.right - pad, card.bottom - 44, lightCard ? _emerald : _emeraldLight, _Align.right, false);
  }

  // ---------- helpers ----------

  /// Android Paint.setShadowLayer(radius, dx, dy, color) for text; Flutter's blurRadius uses the same
  /// radius-to-sigma conversion as Skia, so the values carry over unchanged.
  static List<Shadow> _shadow(double radius, double dy, Color color) => [
    Shadow(color: color, offset: Offset(0, dy), blurRadius: radius),
  ];

  static ui.Paragraph _paragraph(
    String text,
    double size,
    FontWeight weight, {
    String family = Fonts.poppins,
    Color? color,
    Paint? foreground,
    double spacing = 0,
    bool shadow = false,
    List<Shadow>? shadows,
  }) {
    final b = ui.ParagraphBuilder(ui.ParagraphStyle(maxLines: 1))
      ..pushStyle(
        ui.TextStyle(
          fontFamily: family,
          fontSize: size,
          fontWeight: weight,
          color: foreground == null ? color : null,
          foreground: foreground,
          // Android letterSpacing is in em.
          letterSpacing: spacing * size,
          shadows: shadows ?? (shadow ? _shadow(10, 3, const Color(0x66000000)) : null),
        ),
      )
      ..addText(text);
    return b.build()..layout(const ui.ParagraphConstraints(width: double.infinity));
  }

  static double _startX(double x, double width, _Align align) => switch (align) {
    _Align.left => x,
    _Align.center => x - width / 2,
    _Align.right => x - width,
  };

  /// Text with its baseline at [y], like Canvas.drawText on Android.
  static void _text(
    Canvas c,
    String value,
    double x,
    double y,
    double size,
    FontWeight weight,
    Color color,
    _Align align,
    bool shadow, {
    int alpha = 255,
    double spacing = 0,
    double maxWidth = 0,
  }) {
    var p = _paragraph(value, size, weight, color: color.withAlpha(alpha), spacing: spacing, shadow: shadow);
    // Shrink long values (e.g. "12:34:56") so neighbouring columns never collide.
    if (maxWidth > 0 && p.maxIntrinsicWidth > maxWidth) {
      final s = size * maxWidth / p.maxIntrinsicWidth;
      p = _paragraph(value, s, weight, color: color.withAlpha(alpha), spacing: spacing, shadow: shadow);
    }
    c.drawParagraph(p, Offset(_startX(x, p.maxIntrinsicWidth, align), y - p.alphabeticBaseline));
  }

  /// "jejak." in brush script with an amber full stop (the finish marker).
  static void _wordmark(Canvas c, double x, double y, Color color, _Align align, bool shadow) {
    final word = _paragraph('jejak', 64, FontWeight.w400, family: Fonts.kaushan, color: color, shadow: shadow);
    final dot = _paragraph('.', 64, FontWeight.w400, family: Fonts.kaushan, color: _amber, shadow: shadow);
    final start = _startX(x, word.maxIntrinsicWidth + dot.maxIntrinsicWidth, align);
    c.drawParagraph(word, Offset(start, y - word.alphabeticBaseline));
    c.drawParagraph(dot, Offset(start + word.maxIntrinsicWidth, y - dot.alphabeticBaseline));
  }

  /// Vertical fill gradient (top, bottom) for headline text in each overlay colour.
  static List<Color> _gradientFor(OverlayColor color) => switch (color) {
    OverlayColor.white => const [Color(0xFFFFFFFF), Color(0xFFD3F1E3)],
    OverlayColor.emerald => const [Color(0xFFFFFFFF), Color(0xFF6EE7B7)],
    OverlayColor.ink => const [Color(0xFF0E1A16), Color(0xFF047857)],
  };

  static Color _outlineFor(OverlayColor color) => color == OverlayColor.ink ? const Color(0xFFA7E3C8) : _emerald;

  /// Brush-script line: optional outline stroked first (carrying the shadow), then a gradient fill on top.
  /// Long titles shrink to fit [maxWidth].
  static void _scriptText(
    Canvas c,
    String value,
    double x,
    double y,
    double size,
    List<Color> gradient,
    Color? outline,
    _Align align,
    bool shadow,
    double maxWidth,
  ) {
    final probe = _paragraph(value, size, FontWeight.w400, family: Fonts.kaushan, color: gradient[0]);
    final fontSize = probe.maxIntrinsicWidth > maxWidth ? size * maxWidth / probe.maxIntrinsicWidth : size;
    final fillShadow = outline == null && shadow ? _shadow(16, 6, const Color(0x55000000)) : const <Shadow>[];
    if (outline != null) {
      final stroke = _paragraph(
        value,
        fontSize,
        FontWeight.w400,
        family: Fonts.kaushan,
        foreground: Paint()
          ..style = PaintingStyle.stroke
          ..strokeWidth = fontSize * 0.14
          ..strokeJoin = StrokeJoin.round
          ..color = outline,
        shadows: shadow ? _shadow(18, 8, const Color(0x55000000)) : const [],
      );
      c.drawParagraph(stroke, Offset(_startX(x, stroke.maxIntrinsicWidth, align), y - stroke.alphabeticBaseline));
    }
    // Gradient from one font size above the baseline down to the baseline, in the paragraph's own space.
    final base = _paragraph(
      value,
      fontSize,
      FontWeight.w400,
      family: Fonts.kaushan,
      color: gradient[0],
    ).alphabeticBaseline;
    final fill = _paragraph(
      value,
      fontSize,
      FontWeight.w400,
      family: Fonts.kaushan,
      foreground: Paint()..shader = ui.Gradient.linear(Offset(0, base - fontSize), Offset(0, base), gradient),
      shadows: fillShadow,
    );
    _drawAt(c, fill, Offset(_startX(x, fill.maxIntrinsicWidth, align), y - fill.alphabeticBaseline));
  }

  /// Paints [p] with its top-left at [origin]; shaders set on it are relative to that origin.
  static void _drawAt(Canvas c, ui.Paragraph p, Offset origin) {
    c
      ..save()
      ..translate(origin.dx, origin.dy)
      ..drawParagraph(p, Offset.zero)
      ..restore();
  }

  /// The route, or for a treadmill (no route) its speed profile, drawn in the same style.
  static void _trace(Canvas c, ShareContent s, Rect box, Color color, double width, bool shadow) {
    final pts = s.route.length >= 2 ? _routePoints(s.route, box) : _profilePoints(s.profile, box);
    if (pts.length < 2) return;
    final path = Path();
    for (final (i, p) in pts.indexed) {
      i == 0 ? path.moveTo(p.dx, p.dy) : path.lineTo(p.dx, p.dy);
    }
    Paint stroke(Color col) => Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = width
      ..color = col
      ..strokeCap = StrokeCap.round
      ..strokeJoin = StrokeJoin.round;
    if (shadow) {
      // setShadowLayer(12, 0, 4, #55000000): a blurred, offset copy underneath.
      c.drawPath(
        path.shift(const Offset(0, 4)),
        stroke(const Color(0x55000000))..maskFilter = const MaskFilter.blur(BlurStyle.normal, 12 * 0.57735 + 0.5),
      );
    }
    c.drawPath(path, stroke(color));
    // Finish marker: ringed dot at the last point.
    final end = pts.last;
    c.drawCircle(end, width * 1.4, Paint()..color = color);
    c.drawCircle(end, width * 0.6, Paint()..color = const Color(0xFFFFFFFF));
  }

  /// Route in its real proportions, centred in the largest square that fits [box].
  static List<Offset> _routePoints(List<(double, double)> latLon, Rect box) {
    final side = math.min(box.width, box.height);
    final dx = box.center.dx - side / 2, dy = box.center.dy - side / 2;
    return [for (final p in RouteProjection.normalize(latLon)) Offset(dx + p.dx * side, dy + p.dy * side)];
  }

  /// Speed over the session, left to right across [box], in a band through its middle (faster is
  /// higher). Lightly smoothed: step-counter speeds come in bursts.
  static List<Offset> _profilePoints(List<double> speeds, Rect box) {
    if (speeds.length < 2) return const [];
    final smooth = [
      for (var i = 0; i < speeds.length; i++)
        () {
          final from = math.max(0, i - 3), to = math.min(speeds.length, i + 4);
          return speeds.sublist(from, to).reduce((a, b) => a + b) / (to - from);
        }(),
    ];
    final lo = smooth.reduce(math.min), hi = smooth.reduce(math.max);
    final band = box.height * 0.42;
    final range = hi - lo;
    return [
      for (final (i, v) in smooth.indexed)
        Offset(
          box.left + box.width * i / (smooth.length - 1),
          // A steady pace stays a flat line in the middle rather than magnifying noise.
          box.center.dy + band / 2 - (range < 0.05 ? band / 2 : band * (v - lo) / range),
        ),
    ];
  }
}
