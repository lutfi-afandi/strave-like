import 'package:flutter/material.dart';

import '../../app/services.dart';
import '../../data/activity_repository.dart';
import '../../domain/format.dart';
import '../../domain/models.dart';
import '../../domain/week.dart';
import '../../theme/jejak_colors.dart';
import '../../theme/theme.dart';
import '../../theme/typography.dart';
import '../../widgets/activity_row.dart';
import '../../widgets/brand_text.dart';
import '../../widgets/cards.dart';
import '../../widgets/controls.dart';
import '../../widgets/topo.dart';
import '../../widgets/week.dart';

enum _Filter {
  all('Semua', null),
  run('Lari', ActivityType.RUN),
  walk('Jalan', ActivityType.WALK),
  ride('Sepeda', ActivityType.RIDE),
  treadmill('Treadmill', ActivityType.TREADMILL);

  const _Filter(this.label, this.type);
  final String label;
  final ActivityType? type;

  IconData get icon => type?.icon ?? Icons.grid_view_rounded;
}

const _months = [
  'Januari', 'Februari', 'Maret', 'April', 'Mei', 'Juni', //
  'Juli', 'Agustus', 'September', 'Oktober', 'November', 'Desember',
];

class HistoryScreen extends StatefulWidget {
  const HistoryScreen({super.key, required this.onOpen, required this.onStartNew});
  final ValueChanged<int> onOpen;
  final VoidCallback onStartNew;

  @override
  State<HistoryScreen> createState() => _HistoryScreenState();
}

class _HistoryScreenState extends State<HistoryScreen> {
  var _filter = _Filter.all;

  static List<(String, List<ActivityRecord>)> _groupByMonth(List<ActivityRecord> items) {
    final out = <(String, List<ActivityRecord>)>[];
    for (final a in items) {
      final d = DateTime.fromMillisecondsSinceEpoch(a.startTime);
      final month = '${_months[d.month - 1]} ${d.year}';
      if (out.isEmpty || out.last.$1 != month) out.add((month, []));
      out.last.$2.add(a);
    }
    return out;
  }

  @override
  Widget build(BuildContext context) => ValueListenableBuilder<List<ActivityRecord>>(
    valueListenable: context.services.history,
    builder: (context, all, _) {
      final jc = context.jc;
      final type = _filter.type;
      final items = [
        for (final a in all)
          if (type == null || a.type == type) a,
      ];
      final week = WeekCalc.summarize([
        for (final a in all) ActivityBrief(a.startTime, a.distanceM, a.movingTimeMs, a.calories),
      ], DateTime.now().millisecondsSinceEpoch);
      final total = all.fold(0.0, (s, a) => s + a.distanceM);

      final children = <Widget>[
        Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Semantics(header: true, child: Text('Riwayat', style: context.tt.headlineLarge)),
            Text(
              '${all.length} aktivitas · ${Format.distanceKm(total)} km total',
              style: context.tt.bodySmall?.copyWith(color: jc.muted),
            ),
          ],
        ),
        if (all.isEmpty)
          _EmptyHistory(onStart: widget.onStartNew)
        else ...[
          JCard(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('Minggu ini', style: context.tt.labelLarge?.copyWith(color: jc.muted)),
                Row(
                  crossAxisAlignment: CrossAxisAlignment.end,
                  children: [
                    Text(Format.distanceKm(week.distanceM), style: statStyle(36)),
                    Padding(
                      padding: const EdgeInsets.only(bottom: 7),
                      child: Text(
                        ' km · ${week.count} aktivitas',
                        style: context.tt.bodySmall?.copyWith(color: jc.muted),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 16),
                WeeklyBars(week.days),
              ],
            ),
          ),
          PillTabs<_Filter>(
            options: _Filter.values,
            selected: _filter,
            label: (f) => f.label,
            icon: (f) => f.icon,
            onSelect: (f) => setState(() => _filter = f),
            trackColor: surfaceVariantOf(context),
            collapse: true,
          ),
          if (items.isEmpty)
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 24),
              child: Text(
                'Belum ada aktivitas ${_filter.label.toLowerCase()}.',
                style: context.tt.bodyMedium?.copyWith(color: jc.muted),
              ),
            ),
          for (final (month, list) in _groupByMonth(items)) ...[
            Padding(
              padding: const EdgeInsets.only(top: 8),
              child: Semantics(header: true, child: Text(month, style: context.tt.titleLarge)),
            ),
            for (final a in list) ActivityRow(a, key: ValueKey(a.id), onTap: () => widget.onOpen(a.id)),
          ],
        ],
      ];

      return Stack(
        children: [
          ListView.separated(
            padding: EdgeInsets.fromLTRB(20, MediaQuery.paddingOf(context).top + 12, 20, 24),
            itemCount: children.length,
            separatorBuilder: (_, _) => const SizedBox(height: 12),
            itemBuilder: (_, i) => children[i],
          ),
          StatusBarScrim(color: context.cs.surface),
        ],
      );
    },
  );
}

class _EmptyHistory extends StatelessWidget {
  const _EmptyHistory({required this.onStart});
  final VoidCallback onStart;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    return Padding(
      padding: const EdgeInsets.only(top: 16),
      child: ClipRRect(
        borderRadius: BorderRadius.circular(28),
        child: ColoredBox(
          color: jc.mint,
          child: TopoBox(
            color: jc.topo.withValues(alpha: 0.14),
            seed: 23,
            hills: 2,
            rings: 7,
            child: Padding(
              padding: const EdgeInsets.all(24),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  ScriptText('Jejak pertamamu\nmenunggu.', fontSize: 32, color: jc.onMint, maxLines: 2),
                  const SizedBox(height: 8),
                  Text(
                    'Setiap lari, jalan, dan gowes akan tersimpan di sini bersama peta rutenya.',
                    style: context.tt.bodyMedium?.copyWith(color: jc.onMint.withValues(alpha: 0.75)),
                  ),
                  const SizedBox(height: 20),
                  InkButton('Mulai merekam', onPressed: onStart, leading: Icons.play_arrow_rounded),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}
