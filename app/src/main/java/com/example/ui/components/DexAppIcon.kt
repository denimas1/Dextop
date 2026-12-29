package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BuiltInAppId
import com.example.data.InstalledApp
import com.example.ui.theme.IconBrowser
import com.example.ui.theme.IconCalc
import com.example.ui.theme.IconFiles
import com.example.ui.theme.IconMonitor
import com.example.ui.theme.IconNotes
import com.example.ui.theme.IconSettings

fun builtInAppIcon(id: BuiltInAppId): ImageVector = when (id) {
    BuiltInAppId.FILES -> Icons.Rounded.Folder
    BuiltInAppId.NOTES -> Icons.Rounded.Description
    BuiltInAppId.CALCULATOR -> Icons.Rounded.Calculate
    BuiltInAppId.BROWSER -> Icons.Rounded.Language
    BuiltInAppId.MONITOR -> Icons.Rounded.Memory
    BuiltInAppId.SETTINGS -> Icons.Rounded.Settings
}

fun builtInAppGradient(id: BuiltInAppId): List<Color> = when (id) {
    BuiltInAppId.FILES -> listOf(Color(0xFFFFD066), IconFiles)
    BuiltInAppId.NOTES -> listOf(Color(0xFFFF726F), IconNotes)
    BuiltInAppId.CALCULATOR -> listOf(Color(0xFF71DA78), IconCalc)
    BuiltInAppId.BROWSER -> listOf(Color(0xFF5CA8FF), IconBrowser)
    BuiltInAppId.MONITOR -> listOf(Color(0xFF3CE0CF), IconMonitor)
    BuiltInAppId.SETTINGS -> listOf(Color(0xFF7A8BA3), IconSettings)
}

@Composable
fun DexAppBadge(
    app: InstalledApp,
    size: Dp = 38.dp,
    ramSaverMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(size * 0.31f)
    val shadowMod = if (ramSaverMode) modifier else modifier.shadow(4.dp, shape, clip = false)

    if (app.isBuiltIn && app.builtInId != null) {
        val gradient = builtInAppGradient(app.builtInId)
        Box(
            modifier = shadowMod
                .size(size)
                .clip(shape)
                .background(Brush.linearGradient(gradient)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = builtInAppIcon(app.builtInId),
                contentDescription = app.label,
                tint = Color.White,
                modifier = Modifier.size(size * 0.54f),
            )
        }
    } else if (app.icon != null) {
        Image(
            bitmap = app.icon,
            contentDescription = app.label,
            contentScale = ContentScale.Crop,
            modifier = shadowMod
                .size(size)
                .clip(shape),
        )
    } else {
        Box(
            modifier = shadowMod
                .size(size)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF4F8DFF), Color(0xFF2B5CD9)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = app.label.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium.copy(
                    color = Color.White,
                    fontSize = (size.value * 0.42f).sp,
                ),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DexAppTile(
    app: InstalledApp,
    showLabel: Boolean = true,
    iconSize: Dp = 36.dp,
    labelColor: Color = Color.White,
    labelShadow: Boolean = true,
    ramSaverMode: Boolean = false,
    testTag: String = "app_tile_${app.uniqueKey}",
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .widthIn(min = 52.dp, max = 72.dp)
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 3.dp, vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        DexAppBadge(
            app = app,
            size = iconSize,
            ramSaverMode = ramSaverMode,
        )
        if (showLabel) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = app.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = labelColor,
                    fontSize = 10.sp,
                    lineHeight = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    shadow = if (labelShadow) {
                        Shadow(
                            color = Color.Black.copy(alpha = 0.72f),
                            offset = Offset(0f, 1f),
                            blurRadius = 3f,
                        )
                    } else {
                        null
                    },
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
