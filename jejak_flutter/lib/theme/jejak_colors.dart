import 'package:flutter/material.dart';

import 'palette.dart';

/// Extra semantic colours Material 3 has no slot for. Read with `context.jc`.
@immutable
class JejakColors extends ThemeExtension<JejakColors> {
  const JejakColors({
    required this.ink,
    required this.onInk,
    required this.onInkMuted,
    required this.card,
    required this.cardLine,
    required this.mint,
    required this.onMint,
    required this.amberSoft,
    required this.amber,
    required this.mist,
    required this.mistDeep,
    required this.muted,
    required this.route,
    required this.topo,
  });

  /// High-contrast pill / CTA background.
  final Color ink;
  final Color onInk;
  final Color onInkMuted;

  /// White-ish content cards.
  final Color card;
  final Color cardLine;

  /// Emerald tinted container.
  final Color mint;
  final Color onMint;
  final Color amberSoft;
  final Color amber;
  final Color mist;
  final Color mistDeep;
  final Color muted;
  final Color route;

  /// Decorative contour lines.
  final Color topo;

  static const light = JejakColors(
    ink: Palette.ink,
    onInk: Colors.white,
    onInkMuted: Color(0xFF9DB0A8),
    card: Colors.white,
    cardLine: Palette.line,
    mint: Palette.emerald100,
    onMint: Palette.emerald900,
    amberSoft: Palette.amberSoft,
    amber: Color(0xFFB86E0A),
    mist: Palette.mist,
    mistDeep: Palette.mistDeep,
    muted: Palette.stone,
    route: Palette.emerald600,
    topo: Color(0x1A059669), // emerald600 @ 10%
  );

  static const dark = JejakColors(
    ink: Color(0xFFE6F2EC),
    onInk: Palette.ink,
    onInkMuted: Color(0xFF51625B),
    card: Color(0xFF15211C),
    cardLine: Color(0xFF223229),
    mint: Color(0xFF123829),
    onMint: Palette.emerald100,
    amberSoft: Color(0xFF3A2A12),
    amber: Palette.amber,
    mist: Color(0xFF13303B),
    mistDeep: Color(0xFF8CCBE3),
    muted: Color(0xFF93A59D),
    route: Palette.emerald400,
    topo: Color(0x1434D399), // emerald400 @ 8%
  );

  @override
  JejakColors copyWith({
    Color? ink,
    Color? onInk,
    Color? onInkMuted,
    Color? card,
    Color? cardLine,
    Color? mint,
    Color? onMint,
    Color? amberSoft,
    Color? amber,
    Color? mist,
    Color? mistDeep,
    Color? muted,
    Color? route,
    Color? topo,
  }) =>
      JejakColors(
        ink: ink ?? this.ink,
        onInk: onInk ?? this.onInk,
        onInkMuted: onInkMuted ?? this.onInkMuted,
        card: card ?? this.card,
        cardLine: cardLine ?? this.cardLine,
        mint: mint ?? this.mint,
        onMint: onMint ?? this.onMint,
        amberSoft: amberSoft ?? this.amberSoft,
        amber: amber ?? this.amber,
        mist: mist ?? this.mist,
        mistDeep: mistDeep ?? this.mistDeep,
        muted: muted ?? this.muted,
        route: route ?? this.route,
        topo: topo ?? this.topo,
      );

  @override
  JejakColors lerp(JejakColors? other, double t) {
    if (other == null) return this;
    Color l(Color a, Color b) => Color.lerp(a, b, t)!;
    return JejakColors(
      ink: l(ink, other.ink),
      onInk: l(onInk, other.onInk),
      onInkMuted: l(onInkMuted, other.onInkMuted),
      card: l(card, other.card),
      cardLine: l(cardLine, other.cardLine),
      mint: l(mint, other.mint),
      onMint: l(onMint, other.onMint),
      amberSoft: l(amberSoft, other.amberSoft),
      amber: l(amber, other.amber),
      mist: l(mist, other.mist),
      mistDeep: l(mistDeep, other.mistDeep),
      muted: l(muted, other.muted),
      route: l(route, other.route),
      topo: l(topo, other.topo),
    );
  }
}

extension JejakThemeX on BuildContext {
  /// Shorthand: `context.jc.ink`
  JejakColors get jc => Theme.of(this).extension<JejakColors>()!;
  ColorScheme get cs => Theme.of(this).colorScheme;
  TextTheme get tt => Theme.of(this).textTheme;
  bool get isDark => Theme.of(this).brightness == Brightness.dark;
}
