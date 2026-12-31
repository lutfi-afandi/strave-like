import 'package:flutter/material.dart';

/// Font family names, as declared in pubspec.yaml.
abstract final class Fonts {
  /// Geometric, clean numerals: UI text and every statistic.
  static const poppins = 'Poppins';

  /// The "artsy" voice: headlines and greetings only (its old-style numerals stay out of stats).
  static const raleway = 'Raleway';

  /// Brush lettering for the brand voice (wordmark, greetings, activity titles). Never for numbers.
  static const kaushan = 'KaushanScript';

  /// Handwritten margin notes ("tercepat!"), always small and secondary.
  static const caveat = 'Caveat';
}

/// Compose sizes are given as size + line height; Flutter wants line height as a ratio.
TextStyle _t(String family, FontWeight weight, double size, double lineHeight, [double spacing = 0]) => TextStyle(
  fontFamily: family,
  fontWeight: weight,
  fontSize: size,
  height: lineHeight / size,
  letterSpacing: spacing,
);

const _r = FontWeight.w400, _m = FontWeight.w500, _sb = FontWeight.w600, _b = FontWeight.w700, _xb = FontWeight.w800;

final jejakTextTheme = TextTheme(
  displayLarge: _t(Fonts.poppins, _b, 72, 76, -2),
  displayMedium: _t(Fonts.poppins, _b, 52, 56, -1.5),
  displaySmall: _t(Fonts.poppins, _sb, 36, 42, -0.5),
  headlineLarge: _t(Fonts.raleway, _xb, 32, 38, -0.5),
  headlineMedium: _t(Fonts.raleway, _xb, 26, 32),
  headlineSmall: _t(Fonts.raleway, _b, 22, 28),
  titleLarge: _t(Fonts.raleway, _xb, 20, 26),
  titleMedium: _t(Fonts.poppins, _sb, 16, 22),
  titleSmall: _t(Fonts.poppins, _sb, 14, 20),
  bodyLarge: _t(Fonts.poppins, _r, 16, 24),
  bodyMedium: _t(Fonts.poppins, _r, 14, 20),
  bodySmall: _t(Fonts.poppins, _r, 12, 16),
  labelLarge: _t(Fonts.poppins, _m, 14, 20),
  labelMedium: _t(Fonts.poppins, _m, 12, 16),
  labelSmall: _t(Fonts.poppins, _m, 11, 14, 0.4),
);

/// Numbers: Poppins with tight tracking so big figures feel solid.
TextStyle statStyle(double size, {FontWeight weight = FontWeight.w600}) =>
    _t(Fonts.poppins, weight, size, size * 1.08, -size * 0.02);
