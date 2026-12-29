package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DexDarkColorScheme = darkColorScheme(
    primary = DexBlue,
    onPrimary = Color(0xFF062140),
    primaryContainer = Color(0xFF1D3554),
    onPrimaryContainer = Color(0xFFD6E8FF),
    secondary = DexTeal,
    onSecondary = Color(0xFF062622),
    tertiary = DexAmber,
    background = DexDarkBg,
    onBackground = DexDarkText,
    surface = DexDarkSurface,
    onSurface = DexDarkText,
    surfaceVariant = DexDarkSurfaceElevated,
    onSurfaceVariant = DexDarkTextSecondary,
    outline = DexDarkBorder,
    error = DexCoral,
)

private val DexLightColorScheme = lightColorScheme(
    primary = DexBlueDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEBFF),
    onPrimaryContainer = Color(0xFF0E2B5C),
    secondary = Color(0xFF1E8E81),
    onSecondary = Color.White,
    tertiary = Color(0xFF9C6C3B),
    background = DexLightBg,
    onBackground = DexLightText,
    surface = DexLightSurface,
    onSurface = DexLightText,
    surfaceVariant = DexLightSurfaceElevated,
    onSurfaceVariant = DexLightTextSecondary,
    outline = DexLightBorder,
    error = Color(0xFFC63939),
)

val DexShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun LiteDeXTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DexDarkColorScheme else DexLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = DexTypography,
        shapes = DexShapes,
        content = content,
    )
}
