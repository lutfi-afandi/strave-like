import 'package:flutter/material.dart';

import '../data/activity_repository.dart';
import '../domain/format.dart';
import '../domain/models.dart';
import '../theme/jejak_colors.dart';
import '../theme/typography.dart';
import 'cards.dart';
import 'route_shape.dart';
import 'topo.dart';

extension ActivityTypeIcon on ActivityType {
  IconData get icon => switch (this) {
    ActivityType.RUN => Icons.directions_run_rounded,
    ActivityType.WALK => Icons.directions_walk_rounded,
    ActivityType.RIDE => Icons.directions_bike_rounded,
    ActivityType.TREADMILL => Icons.fitness_center_rounded,
  };
}

/// History list item: route thumbnail on a contour-lined mint tile, title, three key numbers.
class ActivityRow extends StatelessWidget {
  const ActivityRow(this.a, {super.key, required this.onTap});

  final ActivityRecord a;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    final (speed, unit) = Format.speedValue(a.type, a.avgSpeedMps);
    return JCard(
      onTap: onTap,
      child: Row(
        children: [
          ClipRRect(
            borderRadius: BorderRadius.circular(18),
            child: Container(
              width: 76,
              height: 76,
              color: jc.mint,
              child: TopoBox(
                color: jc.topo.withValues(alpha: 0.16),
                seed: a.id,
                strokeWidth: 0.7,
                hills: 1,
                rings: 6,
                child: a.type.hasRoute
                    ? Padding(
                        padding: const EdgeInsets.all(10),
                        child: RouteShape(
                          ActivityRepository.decodePreview(a.preview),
                          color: jc.route,
                          strokeWidth: 2.5,
                        ),
                      )
                    : Center(child: Icon(a.type.icon, size: 30, color: jc.route)),
              ),
            ),
          ),
          const SizedBox(width: 16),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Icon(a.type.icon, size: 14, color: context.cs.primary),
                    const SizedBox(width: 4),
                    Text(Format.shortDate(a.startTime), style: context.tt.labelSmall?.copyWith(color: jc.muted)),
                  ],
                ),
                Text(a.title, style: context.tt.titleMedium, maxLines: 1, overflow: TextOverflow.ellipsis),
                const SizedBox(height: 6),
                Row(
                  children: [
                    _MiniStat(Format.distanceKm(a.distanceM), 'km'),
                    const SizedBox(width: 16),
                    _MiniStat(speed, unit),
                    const SizedBox(width: 16),
                    _MiniStat(Format.duration(a.movingTimeMs), ''),
                  ],
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _MiniStat extends StatelessWidget {
  const _MiniStat(this.value, this.unit);
  final String value, unit;

  @override
  Widget build(BuildContext context) => Row(
    crossAxisAlignment: CrossAxisAlignment.end,
    children: [
      Text(value, style: statStyle(15)),
      if (unit.isNotEmpty)
        Padding(
          padding: const EdgeInsets.only(bottom: 1),
          child: Text(' $unit', style: context.tt.labelSmall?.copyWith(color: context.jc.muted)),
        ),
    ],
  );
}
