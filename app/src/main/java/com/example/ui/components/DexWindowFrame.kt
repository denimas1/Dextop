package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.DesktopWindow
import com.example.ui.theme.DexBlue
import com.example.ui.theme.DexDarkText
import com.example.ui.theme.DexDarkWindowBody
import com.example.ui.theme.DexDarkWindowHeader
import com.example.ui.theme.DexLightText
import com.example.ui.theme.DexLightWindowBody
import com.example.ui.theme.DexLightWindowHeader
import kotlin.math.roundToInt

@Composable
fun DexWindowFrame(
    window: DesktopWindow,
    containerWidthPx: Float,
    containerHeightPx: Float,
    isPortrait: Boolean = false,
    isActive: Boolean,
    darkMode: Boolean,
    ramSaverMode: Boolean,
    onFocus: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onResize: (Float, Float) -> Unit,
    onTogglePin: () -> Unit,
    onToggleTranslucent: () -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val effectiveMaximized = window.isMaximized

    val rawWPx = if (effectiveMaximized) {
        containerWidthPx
    } else if (isPortrait) {
        containerWidthPx * 0.94f
    } else {
        containerWidthPx * window.widthFraction
    }
    val rawHPx = if (effectiveMaximized) {
        containerHeightPx
    } else if (isPortrait) {
        containerHeightPx * window.heightFraction.coerceIn(0.42f, 0.56f)
    } else {
        containerHeightPx * window.heightFraction
    }

    val xPx = if (effectiveMaximized) {
        0f
    } else if (isPortrait) {
        (containerWidthPx - rawWPx) / 2f
    } else {
        (window.offsetXFraction * containerWidthPx).coerceIn(0f, (containerWidthPx - rawWPx).coerceAtLeast(0f))
    }
    val yPx = if (effectiveMaximized) {
        0f
    } else if (isPortrait) {
        // Keep staggered windows separated neatly top-and-bottom in Portrait
        val base = if (window.offsetXFraction > 0.45f) 0.44f else 0.04f
        (base * containerHeightPx).coerceIn(0f, (containerHeightPx - rawHPx).coerceAtLeast(0f))
    } else {
        (window.offsetYFraction * containerHeightPx).coerceIn(0f, (containerHeightPx - rawHPx).coerceAtLeast(0f))
    }

    val wDp = with(density) { rawWPx.toDp() }
    val hDp = with(density) { rawHPx.toDp() }

    val shape = RoundedCornerShape(if (effectiveMaximized) 0.dp else 12.dp)
    val headerBg = if (darkMode) DexDarkWindowHeader else DexLightWindowHeader
    val bodyBg = if (darkMode) DexDarkWindowBody else DexLightWindowBody
    val fgColor = if (darkMode) DexDarkText else DexLightText
    val borderColor = when {
        isActive -> if (darkMode) Color.White.copy(alpha = 0.28f) else DexBlue.copy(alpha = 0.55f)
        darkMode -> Color.White.copy(alpha = 0.14f)
        else -> Color.Black.copy(alpha = 0.14f)
    }

    val elevationMod = if (ramSaverMode || effectiveMaximized) {
        Modifier
    } else {
        Modifier.shadow(if (isActive) 16.dp else 7.dp, shape, clip = false)
    }

    val effectiveZ = if (window.isPinned) (window.zIndex + 500).toFloat() else window.zIndex.toFloat()

    Box(
        modifier = Modifier
            .zIndex(effectiveZ)
            .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
            .width(wDp)
            .height(hDp)
            .alpha(if (window.isTranslucent) 0.80f else 1f)
            .then(elevationMod)
            .clip(shape)
            .background(bodyBg)
            .border(
                width = if (isActive && !effectiveMaximized) 1.dp else 0.75.dp,
                color = borderColor,
                shape = shape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFocus,
            )
            .testTag("dex_window_${window.appId.id}"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Clean 30dp Samsung DeX Multi-Window Titlebar matching reference images
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .background(headerBg)
                    .pointerInput(window.appId, effectiveMaximized) {
                        if (!effectiveMaximized) {
                            detectDragGestures(
                                onDragStart = { onFocus() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    if (containerWidthPx > 0f && containerHeightPx > 0f) {
                                        onDrag(
                                            dragAmount.x / containerWidthPx,
                                            dragAmount.y / containerHeightPx,
                                        )
                                    }
                                },
                            )
                        }
                    }
                    .padding(start = 6.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Classic Samsung DeX window back arrow (Reference 1!)
                DexHeaderAction(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali",
                    tint = fgColor.copy(alpha = 0.65f),
                    iconSize = 13.dp,
                    testTag = "win_back_${window.appId.id}",
                    onClick = onFocus,
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = builtInAppIcon(window.appId),
                    contentDescription = null,
                    tint = if (isActive) DexBlue else fgColor.copy(alpha = 0.6f),
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = window.title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = fgColor.copy(alpha = 0.90f),
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                // Classic 5 DeX Window Controls: Opacity, Pin, Minimize, Maximize, Close
                DexHeaderAction(
                    icon = Icons.Rounded.Diamond,
                    contentDescription = "Transparansi Jendela",
                    tint = if (window.isTranslucent) DexBlue else fgColor.copy(alpha = 0.60f),
                    iconSize = 13.dp,
                    testTag = "win_opacity_${window.appId.id}",
                    onClick = onToggleTranslucent,
                )
                DexHeaderAction(
                    icon = Icons.Rounded.PushPin,
                    contentDescription = "Sematkan di Atas",
                    tint = if (window.isPinned) DexBlue else fgColor.copy(alpha = 0.60f),
                    iconSize = 13.dp,
                    testTag = "win_pin_${window.appId.id}",
                    onClick = onTogglePin,
                )
                DexHeaderAction(
                    icon = Icons.Rounded.HorizontalRule,
                    contentDescription = "Perkecil",
                    tint = fgColor.copy(alpha = 0.72f),
                    iconSize = 14.dp,
                    testTag = "win_min_${window.appId.id}",
                    onClick = onMinimize,
                )
                DexHeaderAction(
                    icon = if (window.isMaximized) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                    contentDescription = if (window.isMaximized) "Pulihkan Ukuran" else "Perbesar",
                    tint = fgColor.copy(alpha = 0.72f),
                    iconSize = 12.dp,
                    testTag = "win_max_${window.appId.id}",
                    onClick = onToggleMaximize,
                )
                DexHeaderAction(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Tutup Jendela",
                    tint = fgColor.copy(alpha = 0.80f),
                    iconSize = 14.dp,
                    testTag = "win_close_${window.appId.id}",
                    onClick = onClose,
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = fgColor.copy(alpha = 0.12f))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                content()
            }
        }

        // Bottom-right Resize Grip
        if (!effectiveMaximized) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
                    .pointerInput(window.appId) {
                        detectDragGestures(
                            onDragStart = { onFocus() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                if (containerWidthPx > 0f && containerHeightPx > 0f) {
                                    onResize(
                                        dragAmount.x / containerWidthPx,
                                        dragAmount.y / containerHeightPx,
                                    )
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.BottomEnd,
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = "Ubah Ukuran Jendela",
                    tint = fgColor.copy(alpha = 0.35f),
                    modifier = Modifier
                        .padding(2.dp)
                        .size(13.dp),
                )
            }
        }
    }
}

@Composable
private fun DexHeaderAction(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    iconSize: Dp,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 28.dp, height = 26.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}
