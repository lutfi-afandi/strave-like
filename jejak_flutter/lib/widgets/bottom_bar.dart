import 'package:flutter/material.dart';

import '../theme/jejak_colors.dart';

class NavItem {
  const NavItem(this.route, this.label, this.icon);
  final String route, label;
  final IconData icon;
}

/// White rounded bar; the selected tab gets an emerald top marker (reference 1).
class JejakBottomBar extends StatelessWidget {
  const JejakBottomBar({super.key, required this.items, required this.selected, required this.onSelect});
  final List<NavItem> items;
  final String? selected;
  final ValueChanged<NavItem> onSelect;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    return Material(
      color: jc.card,
      elevation: 12,
      shadowColor: Colors.black26,
      borderRadius: const BorderRadius.vertical(top: Radius.circular(28)),
      child: SafeArea(
        top: false,
        child: SizedBox(
          height: 72,
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 12),
            child: Row(
              children: [for (final item in items) Expanded(child: _tab(context, jc, item, item.route == selected))],
            ),
          ),
        ),
      ),
    );
  }

  Widget _tab(BuildContext context, JejakColors jc, NavItem item, bool isSel) {
    final primary = context.cs.primary;
    return Semantics(
      selected: isSel,
      button: true,
      label: item.label,
      excludeSemantics: true,
      child: InkWell(
        borderRadius: BorderRadius.circular(16),
        onTap: () => onSelect(item),
        child: TweenAnimationBuilder<Color?>(
          tween: ColorTween(end: isSel ? primary : jc.muted),
          duration: const Duration(milliseconds: 200),
          builder: (context, tint, _) => Column(
            children: [
              AnimatedContainer(
                duration: const Duration(milliseconds: 200),
                width: 28,
                height: 3,
                decoration: BoxDecoration(
                  color: isSel ? primary : Colors.transparent,
                  borderRadius: const BorderRadius.vertical(bottom: Radius.circular(3)),
                ),
              ),
              const SizedBox(height: 10),
              Icon(item.icon, size: 24, color: tint),
              const SizedBox(height: 2),
              Text(item.label, style: context.tt.labelSmall?.copyWith(color: tint)),
            ],
          ),
        ),
      ),
    );
  }
}
