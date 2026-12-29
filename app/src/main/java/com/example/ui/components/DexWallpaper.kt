package com.example.ui.components

import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.WallpaperPreset
import com.example.data.WallpaperSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun DexWallpaper(
    preset: WallpaperPreset,
    sourceType: WallpaperSourceType = WallpaperSourceType.PRESET,
    customWallpaperPath: String? = null,
    ramSaverMode: Boolean,
    modifier: Modifier = Modifier,
) {
    when {
        sourceType == WallpaperSourceType.IMAGE && !customWallpaperPath.isNullOrBlank() -> {
            CustomImageWallpaper(
                path = customWallpaperPath,
                fallbackPreset = preset,
                ramSaverMode = ramSaverMode,
                modifier = modifier,
            )
        }
        sourceType == WallpaperSourceType.VIDEO && !customWallpaperPath.isNullOrBlank() -> {
            CustomVideoWallpaper(
                path = customWallpaperPath,
                fallbackPreset = preset,
                ramSaverMode = ramSaverMode,
                modifier = modifier,
            )
        }
        else -> {
            PresetSilkWallpaper(
                preset = preset,
                ramSaverMode = ramSaverMode,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun CustomImageWallpaper(
    path: String,
    fallbackPreset: WallpaperPreset,
    ramSaverMode: Boolean,
    modifier: Modifier = Modifier,
) {
    var imageBitmap by remember(path) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(path) {
        imageBitmap = withContext(Dispatchers.IO) {
            try {
                val file = File(path)
                if (file.exists() && file.length() > 0L) {
                    BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            } catch (_: OutOfMemoryError) {
                null
            }
        }
    }

    val bmp = imageBitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.fillMaxSize(),
        )
    } else {
        PresetSilkWallpaper(preset = fallbackPreset, ramSaverMode = ramSaverMode, modifier = modifier)
    }
}

@Composable
private fun CustomVideoWallpaper(
    path: String,
    fallbackPreset: WallpaperPreset,
    ramSaverMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var failed by remember(path) { mutableStateOf(!File(path).exists()) }
    var playerRef by remember(path) { mutableStateOf<MediaPlayer?>(null) }

    // Always draw fallback underneath so first frame / error state never flashes black
    PresetSilkWallpaper(preset = fallbackPreset, ramSaverMode = ramSaverMode, modifier = modifier)

    if (failed) return

    DisposableEffect(lifecycleOwner, path) {
        val observer = LifecycleEventObserver { _, event ->
            val mp = playerRef ?: return@LifecycleEventObserver
            try {
                when (event) {
                    Lifecycle.Event.ON_RESUME -> if (!mp.isPlaying) mp.start()
                    Lifecycle.Event.ON_PAUSE -> if (mp.isPlaying) mp.pause()
                    else -> Unit
                }
            } catch (_: Exception) {
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            try {
                playerRef?.stop()
            } catch (_: Exception) {
            }
            try {
                playerRef?.release()
            } catch (_: Exception) {
            }
            playerRef = null
        }
    }

    fun updateCenterCropTransform(tv: TextureView, videoW: Int, videoH: Int) {
        val viewW = tv.width.toFloat()
        val viewH = tv.height.toFloat()
        if (viewW <= 0f || viewH <= 0f || videoW <= 0 || videoH <= 0) return
        val scaleX = viewW / videoW.toFloat()
        val scaleY = viewH / videoH.toFloat()
        val maxScale = maxOf(scaleX, scaleY)
        val scaledW = videoW * maxScale
        val scaledH = videoH * maxScale
        val dx = (viewW - scaledW) / 2f
        val dy = (viewH - scaledH) / 2f
        val matrix = Matrix().apply {
            setScale(scaledW / viewW, scaledH / viewH)
            postTranslate(dx, dy)
        }
        tv.setTransform(matrix)
    }

    androidx.compose.runtime.key(path) {
        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    val textureView = this
                    isOpaque = false
                    var vidW = 0
                    var vidH = 0
                    var videoSurface: Surface? = null
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                            try {
                                playerRef?.release()
                                videoSurface?.release()
                                val outSurface = Surface(surface)
                                videoSurface = outSurface
                                val mp = MediaPlayer().apply {
                                    setSurface(outSurface)
                                    setDataSource(path)
                                    isLooping = true
                                    setVolume(0f, 0f)
                                    setOnVideoSizeChangedListener { _, w, h ->
                                        vidW = w
                                        vidH = h
                                        updateCenterCropTransform(textureView, w, h)
                                    }
                                    setOnPreparedListener { ready ->
                                        vidW = ready.videoWidth
                                        vidH = ready.videoHeight
                                        updateCenterCropTransform(textureView, vidW, vidH)
                                        ready.start()
                                    }
                                    setOnErrorListener { _, _, _ ->
                                        failed = true
                                        true
                                    }
                                    prepareAsync()
                                }
                                playerRef = mp
                            } catch (_: Exception) {
                                failed = true
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                            updateCenterCropTransform(textureView, vidW, vidH)
                        }

                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                            try {
                                playerRef?.stop()
                            } catch (_: Exception) {
                            }
                            try {
                                playerRef?.release()
                            } catch (_: Exception) {
                            }
                            try {
                                videoSurface?.release()
                            } catch (_: Exception) {
                            }
                            videoSurface = null
                            playerRef = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                    }
                }
            },
        )
    }
}

@Composable
private fun PresetSilkWallpaper(
    preset: WallpaperPreset,
    ramSaverMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = when (preset) {
        WallpaperPreset.WARM_SILK -> WallpaperPalette(
            bgTop = Color(0xFF7C7D84),
            bgBottom = Color(0xFF5D5E66),
            ribbonBack = Color(0xFF423934),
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

        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(palette.bgTop, palette.bgBottom),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
        )

        if (!ramSaverMode) {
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

        val backPath = Path().apply {
            moveTo(w * 0.28f, 0f)
            cubicTo(w * 0.24f, h * 0.26f, w * 0.62f, h * 0.36f, w * 0.72f, h * 0.68f)
            cubicTo(w * 0.76f, h * 0.84f, w * 0.70f, h * 0.94f, w * 0.64f, h)
            lineTo(w * 0.48f, h)
            cubicTo(w * 0.54f, h * 0.78f, w * 0.42f, h * 0.58f, w * 0.30f, h * 0.35f)
            cubicTo(w * 0.22f, h * 0.20f, w * 0.22f, h * 0.08f, w * 0.26f, 0f)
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

        val frontPath = Path().apply {
            moveTo(w * 0.48f, 0f)
            cubicTo(w * 0.62f, h * 0.20f, w * 0.32f, h * 0.40f, w * 0.34f, h * 0.68f)
            cubicTo(w * 0.35f, h * 0.85f, w * 0.42f, h * 0.94f, w * 0.48f, h)
            lineTo(w * 0.68f, h)
            cubicTo(w * 0.64f, h * 0.78f, w * 0.72f, h * 0.55f, w * 0.58f, h * 0.30f)
            cubicTo(w * 0.52f, h * 0.18f, w * 0.52f, h * 0.08f, w * 0.56f, 0f)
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
