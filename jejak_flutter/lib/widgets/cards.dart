import 'package:flutter/material.dart';

import '../theme/jejak_colors.dart';
import '../theme/typography.dart';
import 'stat_pill.dart';

/// Plain content card: white, hairline border, no heavy shadow.
class JCard extends StatelessWidget {
  const JCard({super.key, this.color, this.onTap, this.padding = const EdgeInsets.all(20), required this.child});
  final Color? color;
  final VoidCallback? onTap;
  final EdgeInsetsGeometry padding;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    final c = color ?? jc.card;
    final shape = RoundedRectangleBorder(
      borderRadius: BorderRadius.circular(24),
      side: c == jc.card ? BorderSide(color: jc.cardLine) : BorderSide.none,
    );
    return Material(
      color: c,
      shape: shape,
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: Padding(padding: padding, child: child),
      ),
    );
  }
}

/// Row card: title + helper text on the left, big value + unit on the right.
class MetricRow extends StatelessWidget {
  const MetricRow({
    super.key,
    required this.title,
    required this.helper,
    required this.value,
    required this.unit,
    this.accent,
    this.trailing,
  });

  final String title, helper, value, unit;
  final Color? accent;

  /// Optional extra (e.g. a HandNote) placed above the value.
  final Widget? trailing;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    return Semantics(
      label: '$title $value $unit',
      excludeSemantics: true,
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 16),
        decoration: BoxDecoration(
          color: jc.card,
          borderRadius: BorderRadius.circular(20),
          border: Border.all(color: jc.cardLine),
        ),
        child: Row(
          children: [
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(title, style: context.tt.titleSmall),
                  Text(helper, style: context.tt.bodySmall?.copyWith(color: jc.muted)),
                ],
              ),
            ),
            Column(
              crossAxisAlignment: CrossAxisAlignment.end,
              children: [
                ?trailing,
                Text(value, style: statStyle(24).copyWith(color: accent ?? context.cs.onSurface)),
                Text(unit, style: context.tt.labelSmall?.copyWith(color: jc.muted)),
              ],
            ),
          ],
        ),
      ),
    );
  }
}

/// Tinted tile with icon badge (reference: colourful stat tiles).
class StatTile extends StatelessWidget {
  const StatTile({
    super.key,
    required this.icon,
    required this.value,
    required this.unit,
    required this.label,
    required this.container,
    required this.accent,
  });

  final IconData icon;
  final String value, unit, label;
  final Color container, accent;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    return Semantics(
      label: '$label $value $unit',
      excludeSemantics: true,
      child: Container(
        padding: const EdgeInsets.all(16),
        decoration: BoxDecoration(color: container, borderRadius: BorderRadius.circular(22)),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Container(
              width: 36,
              height: 36,
              decoration: BoxDecoration(
                color: Colors.white.withValues(alpha: 0.7),
                borderRadius: BorderRadius.circular(12),
              ),
              child: Icon(icon, size: 20, color: accent),
            ),
            const SizedBox(height: 10),
            ValueWithUnit(value: value, unit: unit, size: 22, color: context.cs.onSurface, unitColor: jc.muted),
            Text(label, style: context.tt.labelMedium?.copyWith(color: jc.muted)),
          ],
        ),
      ),
    );
  }
}

class SectionHeader extends StatelessWidget {
  const SectionHeader(this.title, {super.key, this.trailing});
  final String title;
  final Widget? trailing;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(top: 8, bottom: 12),
    child: Row(
      children: [
        Expanded(
          child: Semantics(header: true, child: Text(title, style: context.tt.titleLarge)),
        ),
        ?trailing,
      ],
    ),
  );
}
