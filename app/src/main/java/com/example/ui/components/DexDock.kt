package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.InstalledApp

/**
 * Pure floating Samsung DeX home screen icon row matching the clean One UI DeX
 * desktop look (no heavy box backdrop behind the icons).
 */
@Composable
fun DexDock(
    apps: List<InstalledApp>,
    showLabels: Boolean,
    ramSaverMode: Boolean,
    onAppClick: (InstalledApp) -> Unit,
    onAppLongClick: (InstalledApp) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (apps.isEmpty()) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(if (ramSaverMode) 12.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(apps, key = { it.uniqueKey }) { app ->
                DexAppTile(
                    app = app,
                    showLabel = showLabels,
                    iconSize = if (ramSaverMode) 42.dp else 46.dp,
                    labelColor = Color.White,
                    labelShadow = true,
                    ramSaverMode = ramSaverMode,
                    testTag = "dock_app_${app.uniqueKey}",
                    onClick = { onAppClick(app) },
                    onLongClick = { onAppLongClick(app) },
                )
            }
        }
    }
}
