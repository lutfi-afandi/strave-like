import 'dart:io';

import 'package:flutter/material.dart' hide Split;
import 'package:path_provider/path_provider.dart';
import 'package:share_plus/share_plus.dart';

import '../../app/motion.dart';
import '../../app/services.dart';
import '../../data/activity_repository.dart';
import '../../domain/format.dart';
import '../../domain/gpx.dart';
import '../../domain/models.dart';
import '../../theme/jejak_colors.dart';
import '../../theme/typography.dart';
import '../../widgets/activity_row.dart';
import '../../widgets/area_chart.dart';
import '../../widgets/brand_text.dart';
import '../../widgets/cards.dart';
import '../../widgets/controls.dart';
import '../../widgets/route_map.dart';
import '../../widgets/stat_pill.dart';
import '../../widgets/topo.dart';
import '../share/share_screen.dart';
import 'distance_sheet.dart';
import 'title_sheet.dart';

const _mapHeight = 380.0;
const _pillOverlap = 44.0;

class DetailScreen extends StatefulWidget {
  const DetailScreen({super.key, required this.activityId, this.fresh = false});
  final int activityId;

  /// True only when arriving straight from a finished recording: asks for a title.
  final bool fresh;

  @override
  State<DetailScreen> createState() => _DetailScreenState();
}

class _DetailScreenState extends State<DetailScreen> {
  late final ActivityRepository _repo = context.services.activities;
  final _scroll = ScrollController();
  ActivityDetail? _detail;
  late String _title;
  bool _scrolledPastMap = false;

  @override
  void initState() {
    super.initState();
    _scroll.addListener(() {
      final past = _scroll.offset > _mapHeight - 100;
      if (past != _scrolledPastMap) setState(() => _scrolledPastMap = past);
    });
    _repo.detail(widget.activityId).then((d) {
      if (!mounted || d == null) return;
      setState(() {
        _detail = d;
        _title = d.activity.title;
      });
      // Straight after finishing a recording, ask for a title (like Strava's save screen).
      // A treadmill first asks for the distance its display showed.
      if (widget.fresh) {
        WidgetsBinding.instance.addPostFrameCallback((_) async {
          if (!d.type.hasRoute) await _editDistance(calibrate: true);
          if (mounted) await _editTitle();
        });
      }
    });
  }

  /// Treadmill: corrects the distance from the treadmill's display. Right after recording with a
  /// step counter, the correction also tunes the stride length for next time.
  Future<void> _editDistance({bool calibrate = false}) async {
    final d = _detail;
    if (d == null) return;
    final meters = await showDistanceSheet(
      context,
      estimateM: d.stats.distanceM,
      prompt: calibrate ? 'Berapa jaraknya?' : 'Ubah jarak',
    );
    if (meters == null || !mounted) return;
    final services = context.services;
    final before = await _repo.setTreadmillDistance(widget.activityId, meters);
    // Only a reasonably long step-based estimate says something about the stride.
    if (calibrate && before >= 100) {
      await services.settings.setStride(services.settings.current.strideM * meters / before);
    }
    final fresh = await _repo.detail(widget.activityId);
    if (mounted && fresh != null) setState(() => _detail = fresh);
  }

  @override
  void dispose() {
    _scroll.dispose();
    super.dispose();
  }

  Future<void> _editTitle() async {
    final d = _detail;
    if (d == null) return;
    final t = await showTitleSheet(
      context,
      current: _title,
      defaultTitle: Format.defaultTitle(d.type, d.activity.startTime),
      type: d.type,
      prompt: widget.fresh && _title == d.activity.title ? 'Beri judul, yuk' : 'Ubah judul',
    );
    if (t == null || !mounted) return;
    setState(() => _title = t);
    _repo.rename(widget.activityId, t);
  }

  Future<void> _exportGpx() async {
    final d = _detail!;
    final dir = Directory('${(await getTemporaryDirectory()).path}/shared')..createSync(recursive: true);
    final file = File('${dir.path}/jejak_${d.activity.id}.gpx');
    await file.writeAsString(GpxWriter.write(name: _title, type: d.type.name.toLowerCase(), points: d.points));
    await SharePlus.instance.share(
      ShareParams(
        files: [XFile(file.path, mimeType: 'application/gpx+xml')],
        title: 'Ekspor GPX',
      ),
    );
  }

  Future<void> _confirmDelete() async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Hapus aktivitas?'),
        content: const Text('Rute dan statistiknya akan dihapus permanen.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Batal')),
          TextButton(onPressed: () => Navigator.pop(context, true), child: const Text('Hapus')),
        ],
      ),
    );
    if (ok != true) return;
    await _repo.delete(widget.activityId);
    if (mounted) Navigator.of(context).pop();
  }

  void _share() => Navigator.of(context).push(SharedAxisRoute<void>(ShareScreen(activityId: widget.activityId)));

  @override
  Widget build(BuildContext context) {
    final d = _detail;
    if (d == null) return const Scaffold(body: Center(child: CircularProgressIndicator()));
    final jc = context.jc;
    final s = d.stats;
    final (avg, unit) = Format.speedValue(d.type, s.avgSpeedMps);
    final (best, _) = Format.speedValue(d.type, s.maxSpeedMps);
    final padding = MediaQuery.paddingOf(context);
    final bg = context.cs.surface;

    return Scaffold(
      body: Stack(
        children: [
          SingleChildScrollView(
            controller: _scroll,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                SizedBox(
                  height: _mapHeight,
                  child: Stack(
                    children: [
                      Positioned.fill(
                        child: d.type.hasRoute
                            ? RouteMap(points: d.points, bottomInset: _pillOverlap + 48, topInset: 72)
                            : _IndoorHero(d.type),
                      ),
                      // Fade the map into the page so the overlapping pill reads as part of the content.
                      Positioned(
                        left: 0,
                        right: 0,
                        bottom: 0,
                        height: 64,
                        child: IgnorePointer(
                          child: DecoratedBox(
                            decoration: BoxDecoration(
                              gradient: LinearGradient(
                                begin: Alignment.topCenter,
                                end: Alignment.bottomCenter,
                                colors: [bg.withValues(alpha: 0), bg],
                              ),
                            ),
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
                Transform.translate(
                  offset: const Offset(0, -_pillOverlap),
                  child: Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 20),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        StatPill(
                          items: [
                            StatItem('Durasi', Format.duration(s.movingTimeMs)),
                            StatItem('Jarak', Format.distanceKm(s.distanceM), 'km'),
                            StatItem(d.type.usesPace ? 'Pace' : 'Kecepatan', avg, unit),
                          ],
                        ),
                        const SizedBox(height: 20),
                        Row(
                          children: [
                            Flexible(
                              child: Semantics(
                                header: true,
                                button: true,
                                onTapHint: 'Ubah judul',
                                child: GestureDetector(
                                  onTap: _editTitle,
                                  child: ScriptText(
                                    _title,
                                    fontSize: 38,
                                    gradient: brandGradient(context),
                                    maxLines: 2,
                                    shadows: [
                                      Shadow(
                                        color: context.cs.primary.withValues(alpha: 0.18),
                                        offset: const Offset(0, 3),
                                        blurRadius: 6,
                                      ),
                                    ],
                                  ),
                                ),
                              ),
                            ),
                            IconButton(
                              onPressed: _editTitle,
                              tooltip: 'Ubah judul',
                              icon: Icon(Icons.edit_rounded, size: 20, color: jc.muted),
                            ),
                          ],
                        ),
                        Text(Format.date(d.activity.startTime), style: context.tt.bodySmall?.copyWith(color: jc.muted)),
                        const SizedBox(height: 16),
                        MetricRow(
                          title: d.type.usesPace ? 'Pace terbaik' : 'Kecepatan terbaik',
                          helper: 'Rata-rata 10 detik tercepat',
                          value: best,
                          unit: unit,
                          accent: context.cs.primary,
                        ),
                        const SizedBox(height: 10),
                        MetricRow(
                          title: 'Kalori',
                          helper: 'Perkiraan energi terbakar',
                          value: '${s.calories}',
                          unit: 'kkal',
                        ),
                        if (d.type.hasRoute) ...[
                          const SizedBox(height: 10),
                          MetricRow(
                            title: 'Elevasi naik',
                            helper: 'Total tanjakan',
                            value: '${s.elevationGainM.truncate()}',
                            unit: 'm',
                          ),
                        ],
                        if (d.type.usesPace) ...[
                          const SizedBox(height: 10),
                          MetricRow(
                            title: 'Kecepatan rata-rata',
                            helper: 'Selama bergerak',
                            value: Format.speedKmh(s.avgSpeedMps),
                            unit: 'km/j',
                          ),
                        ],
                        if (s.splits.isNotEmpty) ...[
                          const SizedBox(height: 24),
                          const SectionHeader('Split per km'),
                          JCard(child: _Splits(s.splits, d.type.usesPace, showElevation: d.type.hasRoute)),
                        ],
                        if (s.speedSeries.length > 2) ...[
                          const SizedBox(height: 24),
                          JCard(
                            child: AreaChart(
                              title: 'Kecepatan',
                              series: [for (final p in s.speedSeries) SeriesPoint(p.distanceM, p.value * 3.6)],
                              color: context.cs.primary,
                              minLabel: '0',
                              maxLabel: '${Format.speedKmh(s.maxSpeedMps)} km/j',
                            ),
                          ),
                        ],
                        if (s.elevationSeries.length > 2) ...[
                          const SizedBox(height: 12),
                          JCard(
                            child: AreaChart(
                              title: 'Elevasi',
                              series: s.elevationSeries,
                              color: jc.mistDeep,
                              minLabel:
                                  '${s.elevationSeries.map((p) => p.value).reduce((a, b) => a < b ? a : b).truncate()} m',
                              maxLabel:
                                  '${s.elevationSeries.map((p) => p.value).reduce((a, b) => a > b ? a : b).truncate()} m',
                            ),
                          ),
                        ],
                        const SizedBox(height: 96),
                      ],
                    ),
                  ),
                ),
              ],
            ),
          ),

          // Floating top controls over the map; they gain a solid backdrop once content scrolls under them.
          Positioned(
            top: 0,
            left: 0,
            right: 0,
            child: AnimatedContainer(
              duration: const Duration(milliseconds: 300),
              color: _scrolledPastMap ? bg : bg.withValues(alpha: 0),
              padding: EdgeInsets.fromLTRB(20, padding.top + 8, 20, 8),
              child: Row(
                children: [
                  SquareIconButton(
                    icon: Icons.arrow_back_rounded,
                    tooltip: 'Kembali',
                    onPressed: () => Navigator.of(context).pop(),
                  ),
                  const Spacer(),
                  Container(
                    padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 6),
                    decoration: BoxDecoration(color: jc.card, borderRadius: BorderRadius.circular(100)),
                    child: Text('Ringkasan', style: context.tt.titleSmall),
                  ),
                  const Spacer(),
                  MenuAnchor(
                    menuChildren: [
                      MenuItemButton(
                        leadingIcon: const Icon(Icons.edit_rounded),
                        onPressed: _editTitle,
                        child: const Text('Ubah judul'),
                      ),
                      if (d.type.hasRoute)
                        MenuItemButton(
                          leadingIcon: const Icon(Icons.file_download_rounded),
                          onPressed: _exportGpx,
                          child: const Text('Ekspor GPX'),
                        )
                      else
                        MenuItemButton(
                          leadingIcon: const Icon(Icons.straighten_rounded),
                          onPressed: _editDistance,
                          child: const Text('Ubah jarak'),
                        ),
                      MenuItemButton(
                        leadingIcon: const Icon(Icons.delete_rounded),
                        onPressed: _confirmDelete,
                        child: const Text('Hapus'),
                      ),
                    ],
                    builder: (context, menu, _) => SquareIconButton(
                      icon: Icons.more_horiz_rounded,
                      tooltip: 'Lainnya',
                      onPressed: () => menu.isOpen ? menu.close() : menu.open(),
                    ),
                  ),
                ],
              ),
            ),
          ),

          // Sticky share CTA with a fade so content scrolls under it gracefully.
          Positioned(
            left: 0,
            right: 0,
            bottom: 0,
            child: Container(
              decoration: BoxDecoration(
                gradient: LinearGradient(
                  begin: Alignment.topCenter,
                  end: Alignment.bottomCenter,
                  colors: [bg.withValues(alpha: 0), bg, bg],
                ),
              ),
              padding: EdgeInsets.fromLTRB(20, 28, 20, 16 + padding.bottom),
              child: InkButton('Bagikan Hasil', onPressed: _share, leading: Icons.share_rounded),
            ),
          ),
        ],
      ),
    );
  }
}

/// Horizontal pace bars: longer = faster, fastest full km highlighted with a trophy.
class _Splits extends StatelessWidget {
  const _Splits(this.splits, this.usesPace, {this.showElevation = true});
  final List<Split> splits;
  final bool usesPace;

  /// Off for treadmill, which has no altitude.
  final bool showElevation;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    final full = splits.where((s) => s.distanceM >= 1000);
    final fastest = full.isEmpty ? null : full.map((s) => s.paceSecPerKm).reduce((a, b) => a < b ? a : b);
    final quickest = splits.map((s) => s.paceSecPerKm).reduce((a, b) => a < b ? a : b).clamp(1.0, double.infinity);
    return Column(
      children: [
        for (final (i, sp) in splits.indexed) ...[
          if (i > 0) const SizedBox(height: 12),
          _splitRow(context, jc, sp, sp.paceSecPerKm == fastest, quickest),
        ],
      ],
    );
  }

  Widget _splitRow(BuildContext context, JejakColors jc, Split sp, bool isBest, double quickest) {
    final label = sp.distanceM >= 1000 ? '${sp.index}' : (sp.distanceM / 1000).toStringAsFixed(1);
    final value = usesPace
        ? Format.paceFromSeconds(sp.paceSecPerKm)
        : Format.speedKmh(sp.distanceM / (sp.durationMs / 1000.0));
    // Faster split = longer bar; keep a minimum so slow splits remain visible.
    final fraction = (0.35 + 0.65 * quickest / sp.paceSecPerKm.clamp(1.0, double.infinity)).clamp(0.35, 1.0);
    final delta = sp.elevationDeltaM;
    return Semantics(
      label: 'Kilometer $label, $value${isBest ? ', tercepat' : ''}',
      excludeSemantics: true,
      child: Row(
        children: [
          SizedBox(width: 32, child: Text(label, style: context.tt.labelLarge)),
          Expanded(
            child: SizedBox(
              height: 28,
              child: Stack(
                alignment: Alignment.centerLeft,
                children: [
                  FractionallySizedBox(
                    widthFactor: fraction,
                    heightFactor: 1,
                    child: DecoratedBox(
                      decoration: BoxDecoration(
                        color: isBest ? context.cs.primary : jc.mint,
                        borderRadius: BorderRadius.circular(10),
                      ),
                    ),
                  ),
                  Padding(
                    padding: const EdgeInsets.only(left: 10),
                    child: Row(
                      children: [
                        Text(value, style: statStyle(13).copyWith(color: isBest ? context.cs.onPrimary : jc.onMint)),
                        if (isBest) ...[
                          const SizedBox(width: 6),
                          Icon(Icons.emoji_events_rounded, size: 14, color: jc.amberSoft),
                          const SizedBox(width: 6),
                          HandNote('tercepat!', color: jc.amberSoft, fontSize: 17),
                        ],
                      ],
                    ),
                  ),
                ],
              ),
            ),
          ),
          if (showElevation)
            SizedBox(
              width: 48,
              child: Padding(
                padding: const EdgeInsets.only(left: 8),
                child: Text(
                  '${delta >= 0 ? '+' : ''}${delta.truncate()} m',
                  style: context.tt.labelSmall?.copyWith(color: jc.muted),
                ),
              ),
            ),
        ],
      ),
    );
  }
}

/// Treadmill header in place of the map: contour backdrop with the activity icon.
class _IndoorHero extends StatelessWidget {
  const _IndoorHero(this.type);
  final ActivityType type;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    return ColoredBox(
      color: jc.mint,
      child: TopoBox(
        color: jc.topo.withValues(alpha: 0.16),
        seed: 5,
        child: Padding(
          padding: const EdgeInsets.only(top: 40, bottom: _pillOverlap + 24),
          child: Center(
            child: Container(
              width: 112,
              height: 112,
              decoration: BoxDecoration(color: jc.card, shape: BoxShape.circle),
              child: Icon(type.icon, size: 48, color: context.cs.primary),
            ),
          ),
        ),
      ),
    );
  }
}
