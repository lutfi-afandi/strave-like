import 'dart:math' as math;
import 'dart:ui' as ui;

import 'package:flutter/material.dart';
import 'package:flutter/semantics.dart';
import 'package:flutter/services.dart';

import 'share_renderer.dart';

const stickerMinScale = 0.3;

/// Above ~1.6x the bitmap starts to look soft; the overlay is rendered at 1x.
const stickerMaxScale = 1.6;

/// Snap distance to the centre lines, in canvas pixels (1080-wide).
const _snap = 18.0;
const _w = 1080.0, _h = 1920.0;

/// Live 9:16 preview where the record overlay behaves like an Instagram story sticker:
/// drag to move, pinch to resize, twist to rotate, double-tap to put it back.
/// Centre guides appear (with a light haptic tick) when it snaps to the middle.
/// Coordinates are kept in the 1080x1920 canvas space, so export matches the preview exactly.
class StickerCanvas extends StatefulWidget {
  const StickerCanvas({
    super.key,
    required this.background,
    required this.sticker,
    required this.transform,
    required this.onTransform,
  });

  final ui.Image? background;
  final Sticker? sticker;
  final StickerTransform? transform;
  final ValueChanged<StickerTransform> onTransform;

  @override
  State<StickerCanvas> createState() => _StickerCanvasState();
}

class _StickerCanvasState extends State<StickerCanvas> {
  bool _guideX = false, _guideY = false;
  StickerTransform? _start;

  void _reset() {
    final s = widget.sticker;
    if (s != null) widget.onTransform(StickerTransform.home(s));
  }

  void _rescale(double f) {
    final t = widget.transform;
    if (t != null) widget.onTransform(t.copyWith(scale: (t.scale * f).clamp(stickerMinScale, stickerMaxScale)));
  }

  void _update(ScaleUpdateDetails d, double viewWidth) {
    final t = widget.transform, start = _start;
    if (t == null || start == null) return;
    final k = viewWidth / _w;
    var cx = (t.cx + d.focalPointDelta.dx / k).clamp(0.0, _w);
    var cy = (t.cy + d.focalPointDelta.dy / k).clamp(0.0, _h);
    final snapX = (cx - _w / 2).abs() < _snap;
    final snapY = (cy - _h / 2).abs() < _snap;
    if (snapX) cx = _w / 2;
    if (snapY) cy = _h / 2;
    if ((snapX && !_guideX) || (snapY && !_guideY)) HapticFeedback.selectionClick();
    if (snapX != _guideX || snapY != _guideY) {
      setState(() {
        _guideX = snapX;
        _guideY = snapY;
      });
    }
    widget.onTransform(
      StickerTransform(
        cx,
        cy,
        // ScaleUpdateDetails reports scale and rotation since the gesture started.
        scale: (start.scale * d.scale).clamp(stickerMinScale, stickerMaxScale),
        rotation: start.rotation + d.rotation * 180 / math.pi,
      ),
    );
  }

  @override
  Widget build(BuildContext context) => LayoutBuilder(
    builder: (context, box) => Semantics(
      label:
          'Pratinjau. Seret untuk memindahkan stiker, cubit untuk mengubah ukuran, ketuk dua kali untuk mengatur ulang.',
      customSemanticsActions: {
        const CustomSemanticsAction(label: 'Perbesar stiker'): () => _rescale(1.15),
        const CustomSemanticsAction(label: 'Perkecil stiker'): () => _rescale(1 / 1.15),
        const CustomSemanticsAction(label: 'Atur ulang posisi stiker'): _reset,
      },
      child: GestureDetector(
        behavior: HitTestBehavior.opaque,
        onScaleStart: (_) => _start = widget.transform,
        onScaleUpdate: (d) => _update(d, box.maxWidth),
        // Hide the guides once every finger is lifted.
        onScaleEnd: (_) => setState(() {
          _guideX = false;
          _guideY = false;
        }),
        onDoubleTap: _reset,
        child: CustomPaint(
          size: Size.infinite,
          painter: _CanvasPainter(widget.background, widget.sticker, widget.transform, _guideX, _guideY),
        ),
      ),
    ),
  );
}

class _CanvasPainter extends CustomPainter {
  _CanvasPainter(this.bg, this.sticker, this.t, this.guideX, this.guideY);
  final ui.Image? bg;
  final Sticker? sticker;
  final StickerTransform? t;
  final bool guideX, guideY;

  @override
  void paint(Canvas canvas, Size size) {
    final k = size.width / _w;
    final bg = this.bg;
    if (bg != null) {
      canvas.drawImageRect(
        bg,
        Rect.fromLTWH(0, 0, bg.width.toDouble(), bg.height.toDouble()),
        Offset.zero & size,
        Paint()..filterQuality = FilterQuality.medium,
      );
    }
    final s = sticker, tr = t;
    if (s != null && tr != null) {
      canvas
        ..save()
        ..scale(k);
      ShareRenderer.paintSticker(canvas, s, tr);
      canvas.restore();
    }
    final guide = Paint()
      ..color = const Color(0xFFF4A63B)
      ..strokeWidth = 1.5;
    if (guideX) _dashed(canvas, Offset(size.width / 2, 0), Offset(size.width / 2, size.height), guide);
    if (guideY) _dashed(canvas, Offset(0, size.height / 2), Offset(size.width, size.height / 2), guide);
  }

  /// 10 dp dashes with 6 dp gaps, like the Compose dashPathEffect.
  static void _dashed(Canvas c, Offset a, Offset b, Paint p) {
    final len = (b - a).distance;
    final dir = (b - a) / len;
    for (var d = 0.0; d < len; d += 16) {
      c.drawLine(a + dir * d, a + dir * math.min(d + 10, len), p);
    }
  }

  @override
  bool shouldRepaint(_CanvasPainter old) =>
      old.bg != bg || old.sticker != sticker || old.t != t || old.guideX != guideX || old.guideY != guideY;
}
