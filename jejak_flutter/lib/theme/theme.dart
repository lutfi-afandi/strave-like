import 'package:flutter/material.dart';

import 'jejak_colors.dart';
import 'palette.dart';
import 'typography.dart';

const _light = ColorScheme(
  brightness: Brightness.light,
  primary: Palette.emerald600,
  onPrimary: Colors.white,
  primaryContainer: Palette.emerald100,
  onPrimaryContainer: Palette.emerald900,
  secondary: Palette.ink,
  onSecondary: Colors.white,
  secondaryContainer: Palette.emerald100,
  onSecondaryContainer: Palette.emerald900,
  tertiary: Palette.mistDeep,
  onTertiary: Colors.white,
  tertiaryContainer: Palette.mist,
  onTertiaryContainer: Color(0xFF0B3446),
  surface: Palette.paper,
  onSurface: Palette.ink,
  surfaceContainerHighest: Colors.white,
  surfaceContainerHigh: Colors.white,
  surfaceContainer: Colors.white,
  surfaceContainerLow: Color(0xFFFAFBF8),
  surfaceContainerLowest: Colors.white,
  onSurfaceVariant: Palette.stone,
  outline: Color(0xFFC9D2CB),
  outlineVariant: Palette.line,
  error: Palette.coral,
  onError: Colors.white,
);

const _dark = ColorScheme(
  brightness: Brightness.dark,
  primary: Palette.emerald400,
  onPrimary: Palette.emerald950,
  primaryContainer: Color(0xFF123829),
  onPrimaryContainer: Palette.emerald100,
  secondary: Color(0xFFE6F2EC),
  onSecondary: Palette.ink,
  secondaryContainer: Color(0xFF123829),
  onSecondaryContainer: Palette.emerald100,
  tertiary: Color(0xFF8CCBE3),
  onTertiary: Color(0xFF0B3446),
  tertiaryContainer: Color(0xFF13303B),
  onTertiaryContainer: Palette.mist,
  surface: Color(0xFF0B1310),
  onSurface: Color(0xFFE6F2EC),
  surfaceContainerHighest: Color(0xFF203029),
  surfaceContainerHigh: Color(0xFF1A2721),
  surfaceContainer: Color(0xFF15211C),
  surfaceContainerLow: Color(0xFF101A16),
  surfaceContainerLowest: Color(0xFF080F0C),
  onSurfaceVariant: Color(0xFF93A59D),
  outline: Color(0xFF3A4C44),
  outlineVariant: Color(0xFF223229),
  error: Palette.coral,
  onError: Colors.white,
);

/// The Compose theme's `surfaceVariant` (used for soft tracks) has no M3 slot in Flutter any more.
Color surfaceVariantOf(BuildContext context) =>
    Theme.of(context).brightness == Brightness.dark ? const Color(0xFF1A2721) : const Color(0xFFEAEFE9);

/// Corner radii hierarchy: chips 12, cards 24, sheets 32.
abstract final class Radii {
  static const xs = 8.0, sm = 12.0, md = 18.0, lg = 24.0, xl = 32.0;
}

ThemeData _build(ColorScheme scheme, JejakColors jc) {
  final text = jejakTextTheme.apply(bodyColor: scheme.onSurface, displayColor: scheme.onSurface);
  return ThemeData(
    useMaterial3: true,
    colorScheme: scheme,
    scaffoldBackgroundColor: scheme.surface,
    fontFamily: Fonts.poppins,
    textTheme: text,
    extensions: [jc],
    splashFactory: InkSparkle.splashFactory,
    bottomSheetTheme: BottomSheetThemeData(
      backgroundColor: scheme.surface,
      shape: const RoundedRectangleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(Radii.xl))),
    ),
    inputDecorationTheme: InputDecorationTheme(border: OutlineInputBorder(borderRadius: BorderRadius.circular(14))),
    // Compose Material 3 1.4 (BOM 2025.12) draws the 2024 slider and spinner; Flutter needs opting in.
    // ignore: deprecated_member_use
    sliderTheme: const SliderThemeData(year2023: false),
    // ignore: deprecated_member_use
    progressIndicatorTheme: const ProgressIndicatorThemeData(year2023: false),
    snackBarTheme: const SnackBarThemeData(behavior: SnackBarBehavior.floating),
  );
}

final jejakLightTheme = _build(_light, JejakColors.light);
final jejakDarkTheme = _build(_dark, JejakColors.dark);
