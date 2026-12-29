package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.example.data.WallpaperPreset

@Composable
fun DexWallpaper(
    preset: WallpaperPreset,
    ramSaverMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = when (preset) {
        WallpaperPreset.WARM_SILK -> WallpaperPalette(
            bgTop = Color(0xFF747880),
            bgBottom = Color(0xFF474B53),
            ribbonBack = Color(0xFF3A322E),
            ribbonMid = Color(0xFFB5967D),
            ribbonGlow = Color(0xFFE3CBB3),
            accentDot = Color(0xFFF5DFCA),
        )
        WallpaperPreset.OBSIDIAN -> WallpaperPalette(
            bgTop = Color(0xFF1F2430),
            bgBottom = Color(0xFF0E1117),
            ribbonBack = Color(0xFF141821),
            ribbonMid = Color(0xFF2B3A52),
            ribbonGlow = Color(0xFF4D6B94),
            accentDot = Color(0xFF6EA8FF),
        )
        WallpaperPreset.MIDNIGHT_BLUE -> WallpaperPalette(
            bgTop = Color(0xFF183153),
            bgBottom = Color(0xFF0B1424),
            ribbonBack = Color(0xFF0E213B),
            ribbonMid = Color(0xFF1F5D8C),
            ribbonGlow = Color(0xFF4AB0E8),
            accentDot = Color(0xFF8CD6FF),
        )
        WallpaperPreset.EMERALD_SILK -> WallpaperPalette(
            bgTop = Color(0xFF1C3B38),
            bgBottom = Color(0xFF0D1D1C),
            ribbonBack = Color(0xFF112926),
            ribbonMid = Color(0xFF287368),
            ribbonGlow = Color(0xFF5DC4B1),
            accentDot = Color(0xFF9DF0DF),
        )
        WallpaperPreset.TWILIGHT_SLATE -> WallpaperPalette(
            bgTop = Color(0xFF383044),
            bgBottom = Color(0xFF1B1924),
            ribbonBack = Color(0xFF221D2D),
            ribbonMid = Color(0xFF6A536C),
            ribbonGlow = Color(0xFFC69484),
            accentDot = Color(0xFFF2C8B6),
        )
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Base atmospheric gradient
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(palette.bgTop, palette.bgBottom),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
        )

        if (!ramSaverMode) {
            // Soft ambient center glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.ribbonGlow.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(w * 0.50f, h * 0.48f),
                    radius = maxOf(w, h) * 0.55f,
                ),
                radius = maxOf(w, h) * 0.55f,
                center = Offset(w * 0.50f, h * 0.48f),
            )
        }

        // Back curved silk ribbon (evokes Samsung DeX Reference 4)
        val backPath = Path().apply {
            moveTo(w * 0.28f, 0f)
            cubicTo(
                w * 0.24f, h * 0.26f,
                w * 0.62f, h * 0.36f,
                w * 0.72f, h * 0.68f,
            )
            cubicTo(
                w * 0.76f, h * 0.84f,
                w * 0.70f, h * 0.94f,
                w * 0.64f, h,
            )
            lineTo(w * 0.48f, h)
            cubicTo(
                w * 0.54f, h * 0.78f,
                w * 0.42f, h * 0.58f,
                w * 0.30f, h * 0.35f,
            )
            cubicTo(
                w * 0.22f, h * 0.20f,
                w * 0.22f, h * 0.08f,
                w * 0.26f, 0f,
            )
            close()
        }
        drawPath(
            path = backPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    palette.ribbonBack.copy(alpha = 0.72f),
                    palette.ribbonBack.copy(alpha = 0.45f),
                    palette.ribbonBack.copy(alpha = 0.85f),
                ),
                start = Offset(w * 0.3f, 0f),
                end = Offset(w * 0.7f, h),
            ),
        )

        // Foreground silky luminous curve
        val frontPath = Path().apply {
            moveTo(w * 0.48f, 0f)
            cubicTo(
                w * 0.62f, h * 0.20f,
                w * 0.32f, h * 0.40f,
                w * 0.34f, h * 0.68f,
            )
            cubicTo(
                w * 0.35f, h * 0.85f,
                w * 0.42f, h * 0.94f,
                w * 0.48f, h,
            )
            lineTo(w * 0.68f, h)
            cubicTo(
                w * 0.64f, h * 0.78f,
                w * 0.72f, h * 0.55f,
                w * 0.58f, h * 0.30f,
            )
            cubicTo(
                w * 0.52f, h * 0.18f,
                w * 0.52f, h * 0.08f,
                w * 0.56f, 0f,
            )
            close()
        }
        drawPath(
            path = frontPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    palette.ribbonMid.copy(alpha = 0.55f),
                    palette.ribbonGlow.copy(alpha = 0.78f),
                    palette.ribbonMid.copy(alpha = 0.48f),
                ),
            ),
        )

        if (!ramSaverMode) {
            // Subtle inner sheen arc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.accentDot.copy(alpha = 0.24f), Color.Transparent),
                    center = Offset(w * 0.50f, h * 0.52f),
                    radius = minOf(w, h) * 0.42f,
                ),
                radius = minOf(w, h) * 0.42f,
                center = Offset(w * 0.50f, h * 0.52f),
            )
        }
    }
}

private data class WallpaperPalette(
    val bgTop: Color,
    val bgBottom: Color,
    val ribbonBack: Color,
    val ribbonMid: Color,
    val ribbonGlow: Color,
    val accentDot: Color,
)
