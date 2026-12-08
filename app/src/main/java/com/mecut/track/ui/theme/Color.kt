package com.mecut.track.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * Palette: emerald as the dominant brand colour, paired with
 *  - ink (deep green-black) for high-contrast pills and primary buttons,
 *  - amber for achievements / calories (warm complement to green),
 *  - mist blue for secondary cards (cool, calm, like the water on a map).
 */
object Palette {
    val Emerald50 = Color(0xFFECF8F2)
    val Emerald100 = Color(0xFFD3F1E3)
    val Emerald200 = Color(0xFFA7E3C8)
    val Emerald400 = Color(0xFF34D399)
    val Emerald500 = Color(0xFF10B981)
    val Emerald600 = Color(0xFF059669)
    val Emerald700 = Color(0xFF047857)
    val Emerald800 = Color(0xFF065F46)
    val Emerald900 = Color(0xFF064E3B)
    val Emerald950 = Color(0xFF022C22)

    val Ink = Color(0xFF0E1A16)
    val Ink2 = Color(0xFF1B2A24)
    val Paper = Color(0xFFF5F7F2)
    val Stone = Color(0xFF66736E)
    val Line = Color(0xFFE3E8E2)

    val Amber = Color(0xFFF4A63B)
    val AmberSoft = Color(0xFFFCEBCF)
    val Mist = Color(0xFFD6EBF2)
    val MistDeep = Color(0xFF2C7DA0)
    val Coral = Color(0xFFEF6B57)
}

/** Extra semantic colours Material 3 has no slot for. */
@Immutable
data class JejakColors(
    val ink: Color,          // high-contrast pill / CTA background
    val onInk: Color,
    val onInkMuted: Color,
    val card: Color,         // white-ish content cards
    val cardLine: Color,
    val mint: Color,         // emerald tinted container
    val onMint: Color,
    val amberSoft: Color,
    val amber: Color,
    val mist: Color,
    val mistDeep: Color,
    val muted: Color,
    val route: Color,
    val topo: Color,         // decorative contour lines
)

val LightJejakColors = JejakColors(
    ink = Palette.Ink, onInk = Color.White, onInkMuted = Color(0xFF9DB0A8),
    card = Color.White, cardLine = Palette.Line,
    mint = Palette.Emerald100, onMint = Palette.Emerald900,
    amberSoft = Palette.AmberSoft, amber = Color(0xFFB86E0A),
    mist = Palette.Mist, mistDeep = Palette.MistDeep,
    muted = Palette.Stone, route = Palette.Emerald600,
    topo = Palette.Emerald600.copy(alpha = 0.10f),
)

val DarkJejakColors = JejakColors(
    ink = Color(0xFFE6F2EC), onInk = Palette.Ink, onInkMuted = Color(0xFF51625B),
    card = Color(0xFF15211C), cardLine = Color(0xFF223229),
    mint = Color(0xFF123829), onMint = Palette.Emerald100,
    amberSoft = Color(0xFF3A2A12), amber = Palette.Amber,
    mist = Color(0xFF13303B), mistDeep = Color(0xFF8CCBE3),
    muted = Color(0xFF93A59D), route = Palette.Emerald400,
    topo = Palette.Emerald400.copy(alpha = 0.08f),
)

val LocalJejakColors = staticCompositionLocalOf { LightJejakColors }
