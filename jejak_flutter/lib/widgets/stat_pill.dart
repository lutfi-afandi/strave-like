import 'package:flutter/material.dart';

import '../theme/jejak_colors.dart';
import '../theme/typography.dart';

class StatItem {
  const StatItem(this.label, this.value, [this.unit = '']);
  final String label, value, unit;
}

/// Dark rounded bar with up to four stats separated by hairlines (reference: "Summary" screen).
class StatPill extends StatelessWidget {
  const StatPill({super.key, required this.items, this.valueSize = 24});
  final List<StatItem> items;
  final double valueSize;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 16),
      decoration: BoxDecoration(color: jc.ink, borderRadius: BorderRadius.circular(24)),
      child: IntrinsicHeight(
        child: Row(
          children: [
            for (final (i, item) in items.indexed) ...[
              if (i > 0)
                FractionallySizedBox(
                  heightFactor: 0.7,
                  child: Container(width: 1, color: jc.onInkMuted.withValues(alpha: 0.35)),
                ),
              Expanded(
                child: Semantics(
                  label: '${item.label} ${item.value} ${item.unit}',
                  excludeSemantics: true,
                  child: Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 12),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(item.label, style: context.tt.labelMedium?.copyWith(color: jc.onInkMuted)),
                        ValueWithUnit(
                          value: item.value,
                          unit: item.unit,
                          size: valueSize,
                          color: jc.onInk,
                          unitColor: jc.onInkMuted,
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            ],
          ],
        ),
      ),
    );
  }
}

/// A figure with its unit on one line ("2:40 /km"). On narrow layouts the whole line shrinks
/// instead of the unit wrapping onto a second line.
class ValueWithUnit extends StatelessWidget {
  const ValueWithUnit({
    super.key,
    required this.value,
    required this.unit,
    required this.size,
    required this.color,
    required this.unitColor,
  });

  final String value, unit;
  final double size;
  final Color color, unitColor;

  @override
  Widget build(BuildContext context) => FittedBox(
    fit: BoxFit.scaleDown,
    alignment: AlignmentDirectional.centerStart,
    child: Text.rich(
      TextSpan(
        text: value,
        children: [
          if (unit.isNotEmpty)
            TextSpan(
              text: ' $unit',
              style: TextStyle(
                fontFamily: Fonts.poppins,
                fontWeight: FontWeight.w500,
                fontSize: 12,
                letterSpacing: 0,
                color: unitColor,
              ),
            ),
        ],
      ),
      maxLines: 1,
      softWrap: false,
      style: statStyle(size).copyWith(color: color),
    ),
  );
}
