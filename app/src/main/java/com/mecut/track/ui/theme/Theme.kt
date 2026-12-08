package com.mecut.track.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Light = lightColorScheme(
    primary = Palette.Emerald600, onPrimary = Color.White,
    primaryContainer = Palette.Emerald100, onPrimaryContainer = Palette.Emerald900,
    secondary = Palette.Ink, onSecondary = Color.White,
    secondaryContainer = Palette.Emerald100, onSecondaryContainer = Palette.Emerald900,
    tertiary = Palette.MistDeep, onTertiary = Color.White,
    tertiaryContainer = Palette.Mist, onTertiaryContainer = Color(0xFF0B3446),
    background = Palette.Paper, onBackground = Palette.Ink,
    surface = Palette.Paper, onSurface = Palette.Ink,
    surfaceVariant = Color(0xFFEAEFE9), onSurfaceVariant = Palette.Stone,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFAFBF8),
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Color.White,
    outline = Color(0xFFC9D2CB), outlineVariant = Palette.Line,
    error = Palette.Coral,
)

private val Dark = darkColorScheme(
    primary = Palette.Emerald400, onPrimary = Palette.Emerald950,
    primaryContainer = Color(0xFF123829), onPrimaryContainer = Palette.Emerald100,
    secondary = Color(0xFFE6F2EC), onSecondary = Palette.Ink,
    secondaryContainer = Color(0xFF123829), onSecondaryContainer = Palette.Emerald100,
    tertiary = Color(0xFF8CCBE3), onTertiary = Color(0xFF0B3446),
    tertiaryContainer = Color(0xFF13303B), onTertiaryContainer = Palette.Mist,
    background = Color(0xFF0B1310), onBackground = Color(0xFFE6F2EC),
    surface = Color(0xFF0B1310), onSurface = Color(0xFFE6F2EC),
    surfaceVariant = Color(0xFF1A2721), onSurfaceVariant = Color(0xFF93A59D),
    surfaceContainerLowest = Color(0xFF080F0C), surfaceContainerLow = Color(0xFF101A16),
    surfaceContainer = Color(0xFF15211C), surfaceContainerHigh = Color(0xFF1A2721), surfaceContainerHighest = Color(0xFF203029),
    outline = Color(0xFF3A4C44), outlineVariant = Color(0xFF223229),
    error = Palette.Coral,
)

/** Corner radii hierarchy: chips 12, cards 24, sheets 32. */
val JejakShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun JejakTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalJejakColors provides if (dark) DarkJejakColors else LightJejakColors) {
        MaterialTheme(
            colorScheme = if (dark) Dark else Light,
            typography = JejakTypography,
            shapes = JejakShapes,
            content = content,
        )
    }
}

/** Shorthand: `Jejak.colors.ink` */
object Jejak {
    val colors: JejakColors
        @Composable @ReadOnlyComposable get() = LocalJejakColors.current
}

// Kept for existing call sites.
val Brand = Palette.Emerald600
