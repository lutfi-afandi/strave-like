import 'package:flutter/material.dart';

/// Palette: emerald as the dominant brand colour, paired with
///  - ink (deep green-black) for high-contrast pills and primary buttons,
///  - amber for achievements / calories (warm complement to green),
///  - mist blue for secondary cards (cool, calm, like the water on a map).
abstract final class Palette {
  static const emerald50 = Color(0xFFECF8F2);
  static const emerald100 = Color(0xFFD3F1E3);
  static const emerald200 = Color(0xFFA7E3C8);
  static const emerald400 = Color(0xFF34D399);
  static const emerald500 = Color(0xFF10B981);
  static const emerald600 = Color(0xFF059669);
  static const emerald700 = Color(0xFF047857);
  static const emerald800 = Color(0xFF065F46);
  static const emerald900 = Color(0xFF064E3B);
  static const emerald950 = Color(0xFF022C22);

  static const ink = Color(0xFF0E1A16);
  static const ink2 = Color(0xFF1B2A24);
  static const paper = Color(0xFFF5F7F2);
  static const stone = Color(0xFF66736E);
  static const line = Color(0xFFE3E8E2);

  static const amber = Color(0xFFF4A63B);
  static const amberSoft = Color(0xFFFCEBCF);
  static const mist = Color(0xFFD6EBF2);
  static const mistDeep = Color(0xFF2C7DA0);
  static const coral = Color(0xFFEF6B57);
}
