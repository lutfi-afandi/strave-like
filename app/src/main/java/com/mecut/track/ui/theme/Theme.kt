package com.mecut.track.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Brand = Color(0xFFFF5A1F)
val BrandDeep = Color(0xFFE63E0A)
val RouteColor = Color(0xFFFF5A1F)

private val Light = lightColorScheme(
    primary = Brand, onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBCF), onPrimaryContainer = Color(0xFF3A0B00),
    secondary = Color(0xFF2B2D31), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE3D8), onSecondaryContainer = Color(0xFF3A0B00),
    background = Color(0xFFF7F7F8), surface = Color.White,
    surfaceContainer = Color(0xFFF7F3F1), surfaceContainerLow = Color(0xFFFBF8F7),
    surfaceContainerHigh = Color(0xFFF1ECEA), surfaceContainerHighest = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEFEFF1), onSurfaceVariant = Color(0xFF5C5F66),
)

private val Dark = darkColorScheme(
    primary = Brand, onPrimary = Color.White,
    primaryContainer = Color(0xFF5C1A00), onPrimaryContainer = Color(0xFFFFDBCF),
    secondary = Color(0xFFE3E3E6), onSecondary = Color(0xFF111214),
    secondaryContainer = Color(0xFF4A1E0E), onSecondaryContainer = Color(0xFFFFDBCF),
    background = Color(0xFF111214), surface = Color(0xFF1A1B1E),
    surfaceContainer = Color(0xFF1E1F23), surfaceContainerLow = Color(0xFF18191C),
    surfaceContainerHigh = Color(0xFF242529), surfaceContainerHighest = Color(0xFF2A2B30),
    surfaceVariant = Color(0xFF26272B), onSurfaceVariant = Color(0xFFB4B6BC),
)

/** Big tabular numbers for live stats, like a sports watch. */
val StatNumber = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Black,
    fontSize = 64.sp,
    letterSpacing = (-1.5).sp,
    fontFeatureSettings = "tnum",
)

@Composable
fun JejakTheme(dynamicColor: Boolean = false, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= 31 -> {
            val ctx = LocalContext.current
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        dark -> Dark
        else -> Light
    }
    val base = Typography()
    val typography = base.copy(
        headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Black),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    )
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
