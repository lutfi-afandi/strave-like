import 'dart:ui' as ui;

import 'package:flutter/material.dart';
import 'package:image_picker/image_picker.dart';

import '../../app/services.dart';
import '../../data/activity_repository.dart';
import '../../domain/format.dart';
import '../../share/share_platform.dart';
import '../../share/share_renderer.dart';
import '../../share/sticker_canvas.dart';
import '../../theme/jejak_colors.dart';
import '../../theme/theme.dart';
import '../../widgets/controls.dart';

enum _Background {
  transparent('Stiker', Icons.grid_on_rounded),
  solid('Kontur', Icons.landscape_rounded),
  photo('Galeri', Icons.photo_library_rounded);

  const _Background(this.label, this.icon);
  final String label;
  final IconData icon;
}

class ShareScreen extends StatefulWidget {
  const ShareScreen({super.key, required this.activityId});
  final int activityId;

  @override
  State<ShareScreen> createState() => _ShareScreenState();
}

class _ShareScreenState extends State<ShareScreen> {
  var _template = ShareTemplate.minimal;
  var _color = OverlayColor.white;
  var _background = _Background.solid;
  ShareContent? _content;
  ui.Image? _photo, _bg;
  Sticker? _sticker;
  StickerTransform? _transform;
  bool _instagram = false;
  // Newer requests win: results of renders that finish after a newer one started are dropped.
  int _bgRun = 0, _stickerRun = 0;

  bool get _transparent => _background == _Background.transparent;

  @override
  void initState() {
    super.initState();
    SharePlatform.isInstagramInstalled().then((v) {
      if (mounted) setState(() => _instagram = v);
    });
    context.services.activities.detail(widget.activityId).then((d) {
      if (!mounted || d == null) return;
      _content = _toShareContent(d);
      _renderBackground();
      _renderSticker();
    });
  }

  static ShareContent _toShareContent(ActivityDetail d) {
    final (speed, unit) = Format.speedValue(d.type, d.stats.avgSpeedMps);
    return ShareContent(
      title: d.activity.title,
      subtitle: Format.shortDate(d.activity.startTime),
      distanceKm: Format.distanceKm(d.stats.distanceM),
      duration: Format.duration(d.stats.movingTimeMs),
      speedValue: speed,
      speedUnit: unit == '/km' ? ' /km' : ' $unit',
      speedLabel: d.type.usesPace ? 'Pace' : 'Kecepatan',
      extraLabel: d.type.hasRoute ? 'Elevasi' : 'Kalori',
      extraValue: d.type.hasRoute ? '${d.stats.elevationGainM.truncate()} m' : '${d.stats.calories} kkal',
      route: d.type.hasRoute ? [for (final p in d.points) (p.lat, p.lon)] : const [],
      profile: d.type.hasRoute ? const [] : [for (final p in d.stats.speedSeries) p.value],
    );
  }

  Future<void> _renderBackground() async {
    final run = ++_bgRun;
    final bg = await ShareRenderer.renderBackground(
      _color,
      photo: _background == _Background.photo ? _photo : null,
      transparent: _transparent,
    );
    if (!mounted || run != _bgRun) return;
    setState(() => _bg = bg);
  }

  Future<void> _renderSticker() async {
    final c = _content;
    if (c == null) return;
    final run = ++_stickerRun;
    // Over a photo or as a loose sticker the text needs a soft shadow to stay readable.
    final shadow = (_background == _Background.photo && _photo != null) || _transparent;
    final s = await ShareRenderer.renderSticker(c, _template, _color, shadow: shadow);
    if (!mounted || run != _stickerRun) return;
    final prev = _sticker;
    // An unmoved sticker follows its new home (shadows change the cropped size a little), so the
    // reset button only appears after the user really moved it.
    final unmoved = _transform == null || (prev != null && _transform == StickerTransform.home(prev));
    setState(() {
      _sticker = s;
      if (unmoved) _transform = StickerTransform.home(s);
    });
  }

  void _setTemplate(ShareTemplate t) {
    // A new template has a different layout, so its sticker starts from its own home position.
    setState(() {
      _template = t;
      _transform = null;
    });
    _renderSticker();
  }

  void _setColor(OverlayColor c) {
    setState(() => _color = c);
    _renderBackground();
    _renderSticker();
  }

  void _setBackground(_Background b) {
    setState(() => _background = b);
    _renderBackground();
    _renderSticker();
  }

  Future<void> _pick(ImageSource source) async {
    final file = await ImagePicker().pickImage(source: source, maxWidth: 2160, maxHeight: 2160);
    if (file == null) return;
    final codec = await ui.instantiateImageCodec(await file.readAsBytes());
    final photo = (await codec.getNextFrame()).image;
    if (!mounted) return;
    _photo = photo;
    _setBackground(_Background.photo);
  }

  /// Flattens background + positioned sticker at full 1080x1920, exactly as previewed.
  Future<ui.Image?> _finalImage() async {
    final s = _sticker, t = _transform;
    if (s == null || t == null) return null;
    return ShareRenderer.compose(_bg, s, t);
  }

  Future<String?> _export() async {
    final img = await _finalImage();
    return img == null ? null : SharePlatform.encode(img, png: _transparent);
  }

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    final s = _sticker, t = _transform;
    final moved = s != null && t != null && t != StickerTransform.home(s);
    return Scaffold(
      body: SafeArea(
        child: Column(
          children: [
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 8),
              child: Row(
                children: [
                  SquareIconButton(
                    icon: Icons.arrow_back_rounded,
                    tooltip: 'Kembali',
                    onPressed: () => Navigator.of(context).pop(),
                  ),
                  const SizedBox(width: 16),
                  Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text('Bagikan', style: context.tt.headlineSmall),
                      Text(
                        _transparent ? 'PNG transparan · tempel sebagai stiker' : 'Gambar 9:16 · siap untuk Story',
                        style: context.tt.bodySmall?.copyWith(color: jc.muted),
                      ),
                    ],
                  ),
                ],
              ),
            ),
            Expanded(
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 8),
                child: Center(
                  child: AspectRatio(
                    aspectRatio: 9 / 16,
                    child: ClipRRect(
                      borderRadius: BorderRadius.circular(24),
                      child: Stack(
                        fit: StackFit.expand,
                        children: [
                          if (_transparent) const CustomPaint(painter: _Checkerboard()),
                          StickerCanvas(
                            background: _bg,
                            sticker: s,
                            transform: t,
                            onTransform: (v) => setState(() => _transform = v),
                          ),
                          if (s == null) const Center(child: CircularProgressIndicator()),
                          if (moved)
                            Positioned(
                              top: 10,
                              right: 10,
                              child: Material(
                                color: Colors.black.withValues(alpha: 0.45),
                                shape: const CircleBorder(),
                                child: IconButton(
                                  onPressed: () => setState(() => _transform = StickerTransform.home(s)),
                                  tooltip: 'Atur ulang posisi stiker',
                                  icon: const Icon(Icons.restart_alt_rounded, size: 20, color: Colors.white),
                                  constraints: const BoxConstraints.tightFor(width: 40, height: 40),
                                  padding: EdgeInsets.zero,
                                ),
                              ),
                            ),
                        ],
                      ),
                    ),
                  ),
                ),
              ),
            ),
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 0, 20, 8),
              child: Text(
                'Geser stiker · cubit untuk ubah ukuran · putar dengan dua jari · ketuk 2x untuk reset',
                textAlign: TextAlign.center,
                style: context.tt.bodySmall?.copyWith(color: jc.muted),
              ),
            ),
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 20),
              child: Column(
                children: [
                  PillTabs<ShareTemplate>(
                    options: ShareTemplate.values,
                    selected: _template,
                    label: (t) => t.label,
                    onSelect: _setTemplate,
                    trackColor: surfaceVariantOf(context),
                  ),
                  const SizedBox(height: 10),
                  SingleChildScrollView(
                    scrollDirection: Axis.horizontal,
                    child: Row(
                      children: [
                        for (final b in _Background.values) ...[
                          _OptionChip(
                            b.label,
                            b.icon,
                            b == _background,
                            () => b == _Background.photo ? _pick(ImageSource.gallery) : _setBackground(b),
                          ),
                          const SizedBox(width: 8),
                        ],
                        _OptionChip('Kamera', Icons.photo_camera_rounded, false, () => _pick(ImageSource.camera)),
                      ],
                    ),
                  ),
                  const SizedBox(height: 10),
                  Row(
                    children: [
                      SizedBox(
                        width: 56,
                        child: Text('Warna', style: context.tt.labelLarge?.copyWith(color: jc.muted)),
                      ),
                      for (final c in OverlayColor.values) ...[
                        const SizedBox(width: 10),
                        _ColorDot(c, c == _color, () => _setColor(c)),
                      ],
                      const Spacer(),
                      Text(_color.label, style: context.tt.labelLarge),
                    ],
                  ),
                  const SizedBox(height: 10),
                  Row(
                    children: [
                      Expanded(
                        child: InkButton(
                          'Bagikan',
                          leading: Icons.share_rounded,
                          onPressed: () async {
                            final path = await _export();
                            if (path == null) return;
                            await SharePlatform.share(path, _transparent ? 'image/png' : 'image/jpeg');
                          },
                        ),
                      ),
                      if (_instagram) ...[
                        const SizedBox(width: 10),
                        SizedBox(
                          height: 56,
                          child: FilledButton(
                            style: FilledButton.styleFrom(
                              shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
                            ),
                            onPressed: () async {
                              final path = await _export();
                              if (path != null) await SharePlatform.instagramStory(path, asSticker: _transparent);
                            },
                            child: const Text('Story'),
                          ),
                        ),
                      ],
                      const SizedBox(width: 10),
                      Material(
                        color: jc.mint,
                        borderRadius: BorderRadius.circular(16),
                        child: InkWell(
                          borderRadius: BorderRadius.circular(16),
                          onTap: () async {
                            final img = await _finalImage();
                            if (img != null) await SharePlatform.saveToGallery(img, png: _transparent);
                          },
                          child: SizedBox.square(
                            dimension: 56,
                            child: Icon(Icons.download_rounded, color: jc.onMint, semanticLabel: 'Simpan ke galeri'),
                          ),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 8),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _ColorDot extends StatelessWidget {
  const _ColorDot(this.c, this.selected, this.onTap);
  final OverlayColor c;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final fill = switch (c) {
      OverlayColor.white => Colors.white,
      OverlayColor.emerald => const Color(0xFF059669),
      OverlayColor.ink => const Color(0xFF0E1A16),
    };
    // Swatch with an outer ring when selected; the name is announced and shown beside the row.
    return Semantics(
      label: 'Warna ${c.label}',
      selected: selected,
      inMutuallyExclusiveGroup: true,
      button: true,
      child: GestureDetector(
        onTap: onTap,
        child: Container(
          width: 40,
          height: 40,
          padding: const EdgeInsets.all(5),
          decoration: BoxDecoration(
            shape: BoxShape.circle,
            border: selected ? Border.all(color: context.cs.primary, width: 2) : null,
          ),
          child: Container(
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              color: fill,
              border: Border.all(color: context.jc.cardLine),
            ),
            child: selected
                ? Icon(
                    Icons.check_rounded,
                    size: 16,
                    color: c == OverlayColor.white ? const Color(0xFF0E1A16) : Colors.white,
                  )
                : null,
          ),
        ),
      ),
    );
  }
}

class _OptionChip extends StatelessWidget {
  const _OptionChip(this.label, this.icon, this.selected, this.onTap);
  final String label;
  final IconData icon;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    final fg = selected ? jc.onInk : context.cs.onSurface;
    return Semantics(
      selected: selected,
      inMutuallyExclusiveGroup: true,
      child: Material(
        color: selected ? jc.ink : jc.card,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(14),
          side: selected ? BorderSide.none : BorderSide(color: jc.cardLine),
        ),
        child: InkWell(
          customBorder: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
          onTap: onTap,
          child: SizedBox(
            height: 44,
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: 14),
              child: Row(
                children: [
                  Icon(icon, size: 18, color: fg),
                  const SizedBox(width: 6),
                  Text(label, style: context.tt.labelLarge?.copyWith(color: fg)),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class _Checkerboard extends CustomPainter {
  const _Checkerboard();

  @override
  void paint(Canvas canvas, Size size) {
    // Kotlin used 24 px cells; about 12 dp here, matching the other px-to-dp conversions.
    const cell = 12.0;
    canvas.drawRect(Offset.zero & size, Paint()..color = const Color(0xFF2A3430));
    final dark = Paint()..color = const Color(0xFF1E2724);
    var row = 0;
    for (var y = 0.0; y < size.height; y += cell, row++) {
      for (var x = row.isEven ? 0.0 : cell; x < size.width; x += cell * 2) {
        canvas.drawRect(Rect.fromLTWH(x, y, cell, cell), dark);
      }
    }
  }

  @override
  bool shouldRepaint(_Checkerboard old) => false;
}
