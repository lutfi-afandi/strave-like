import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../theme/jejak_colors.dart';

/// Segmented control in a soft track; the selected option is a raised white pill.
///
/// With [collapse] (for more options than fit as labels), the selected pill widens to show its icon
/// and label while the others shrink to their icon; widths animate on every change.
class PillTabs<T> extends StatelessWidget {
  const PillTabs({
    super.key,
    required this.options,
    required this.selected,
    required this.label,
    required this.onSelect,
    this.icon,
    this.trackColor,
    this.collapse = false,
  }) : assert(!collapse || icon != null, 'collapsed pills show only their icon');

  final List<T> options;
  final T selected;
  final String Function(T) label;
  final ValueChanged<T> onSelect;
  final IconData Function(T)? icon;

  /// Defaults to translucent white, for use on tinted cards.
  final Color? trackColor;
  final bool collapse;

  static const _gap = 4.0;

  /// Share of the width the selected pill takes compared with one collapsed pill.
  static const _selectedWeight = 2.4;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    return Container(
      padding: const EdgeInsets.all(4),
      decoration: BoxDecoration(
        color: trackColor ?? Colors.white.withValues(alpha: 0.55),
        borderRadius: BorderRadius.circular(16),
      ),
      child: collapse
          ? LayoutBuilder(
              builder: (context, constraints) {
                final free = constraints.maxWidth - _gap * (options.length - 1);
                final unit = free / (options.length - 1 + _selectedWeight);
                return Row(
                  children: [
                    for (final (i, option) in options.indexed) ...[
                      if (i > 0) const SizedBox(width: _gap),
                      AnimatedContainer(
                        duration: const Duration(milliseconds: 260),
                        curve: Curves.fastOutSlowIn,
                        width: option == selected ? unit * _selectedWeight : unit,
                        child: _pill(context, jc, option, option == selected),
                      ),
                    ],
                  ],
                );
              },
            )
          : Row(
              children: [
                for (final (i, option) in options.indexed) ...[
                  if (i > 0) const SizedBox(width: _gap),
                  Expanded(child: _pill(context, jc, option, option == selected)),
                ],
              ],
            ),
    );
  }

  Widget _pill(BuildContext context, JejakColors jc, T option, bool isSelected) {
    final fg = isSelected ? context.cs.onSurface : jc.muted;
    final showLabel = !collapse || isSelected;
    return Semantics(
      selected: isSelected,
      button: true,
      inMutuallyExclusiveGroup: true,
      label: collapse ? label(option) : null,
      excludeSemantics: collapse,
      child: AnimatedContainer(
        duration: const Duration(milliseconds: 200),
        height: 44,
        decoration: BoxDecoration(
          color: isSelected ? jc.card : Colors.transparent,
          borderRadius: BorderRadius.circular(12),
        ),
        child: Material(
          type: MaterialType.transparency,
          child: InkWell(
            borderRadius: BorderRadius.circular(12),
            onTap: () => onSelect(option),
            child: ClipRect(
              child: Row(
                mainAxisAlignment: MainAxisAlignment.center,
                children: [
                  if (icon != null) Icon(icon!(option), size: 18, color: isSelected ? context.cs.primary : jc.muted),
                  if (icon != null && showLabel) const SizedBox(width: 6),
                  if (showLabel)
                    Flexible(
                      child: Text(
                        label(option),
                        maxLines: 1,
                        softWrap: false,
                        overflow: collapse ? TextOverflow.clip : TextOverflow.ellipsis,
                        style: context.tt.labelLarge?.copyWith(color: fg),
                      ),
                    ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}

/// Primary call-to-action: ink pill with a double chevron, as in the reference "Start" buttons.
class InkButton extends StatelessWidget {
  const InkButton(this.text, {super.key, required this.onPressed, this.leading});
  final String text;

  /// Null shows the button faded and ignores taps (e.g. until a form is valid).
  final VoidCallback? onPressed;
  final IconData? leading;

  @override
  Widget build(BuildContext context) {
    final jc = context.jc;
    final action = onPressed;
    return SizedBox(
      width: double.infinity,
      height: 56,
      child: Material(
        color: action == null ? jc.ink.withValues(alpha: 0.38) : jc.ink,
        borderRadius: BorderRadius.circular(16),
        child: InkWell(
          borderRadius: BorderRadius.circular(16),
          onTap: action == null
              ? null
              : () {
                  HapticFeedback.vibrate(); // Android LONG_PRESS, as in the Compose app
                  action();
                },
          child: Row(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              if (leading != null) ...[Icon(leading, size: 20, color: jc.onInk), const SizedBox(width: 8)],
              Text(text, style: context.tt.titleSmall?.copyWith(color: jc.onInk)),
              const SizedBox(width: 6),
              DoubleChevron(color: jc.onInk),
            ],
          ),
        ),
      ),
    );
  }
}

class DoubleChevron extends StatelessWidget {
  const DoubleChevron({super.key, this.color});
  final Color? color;

  @override
  Widget build(BuildContext context) {
    final c = color ?? context.jc.onInk;
    return ExcludeSemantics(
      child: SizedBox(
        width: 24,
        height: 18,
        child: Stack(
          children: [
            Icon(Icons.chevron_right_rounded, size: 18, color: c),
            Positioned(left: 6, child: Icon(Icons.chevron_right_rounded, size: 18, color: c)),
          ],
        ),
      ),
    );
  }
}

/// Small square button floating over maps (back, star, menu).
class SquareIconButton extends StatelessWidget {
  const SquareIconButton({super.key, required this.icon, required this.tooltip, required this.onPressed});
  final IconData icon;
  final String tooltip;
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) => Tooltip(
    message: tooltip,
    child: Material(
      color: context.jc.card,
      elevation: 2,
      shadowColor: Colors.black38,
      borderRadius: BorderRadius.circular(14),
      child: InkWell(
        borderRadius: BorderRadius.circular(14),
        onTap: onPressed,
        child: SizedBox(width: 48, height: 48, child: Icon(icon, size: 22, color: context.cs.onSurface)),
      ),
    ),
  );
}

/// Big round control used while recording.
class RoundAction extends StatelessWidget {
  const RoundAction({
    super.key,
    required this.icon,
    required this.tooltip,
    required this.color,
    required this.contentColor,
    required this.size,
    required this.onPressed,
  });

  final IconData icon;
  final String tooltip;
  final Color color;
  final Color contentColor;
  final double size;
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) => Tooltip(
    message: tooltip,
    child: Material(
      color: color,
      shape: const CircleBorder(),
      child: InkWell(
        customBorder: const CircleBorder(),
        onTap: () {
          HapticFeedback.vibrate();
          onPressed();
        },
        child: SizedBox(
          width: size,
          height: size,
          child: Icon(icon, size: size * 0.42, color: contentColor),
        ),
      ),
    ),
  );
}
