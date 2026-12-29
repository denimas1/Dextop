package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BuiltInAppId
import com.example.data.DesktopWindow
import com.example.data.DeviceIntegration
import com.example.data.InstalledApp
import com.example.data.SystemStatus
import com.example.ui.theme.DexBlue
import com.example.ui.theme.JetBrainsMono

@Composable
fun DexTaskbar(
    isCompactWidth: Boolean,
    darkMode: Boolean,
    ramSaverMode: Boolean,
    systemStatus: SystemStatus,
    windows: List<DesktopWindow>,
    pinnedDockApps: List<InstalledApp>,
    recentExternalApps: List<InstalledApp>,
    activeWindowId: BuiltInAppId?,
    isDrawerOpen: Boolean,
    isQuickSettingsOpen: Boolean,
    isRecentsOpen: Boolean,
    onRecentsClick: () -> Unit,
    onHomeClick: () -> Unit,
    onBackClick: () -> Unit,
    onSearchClick: () -> Unit,
    onDrawerClick: () -> Unit,
    onAppIconClick: (InstalledApp) -> Unit,
    onWindowIconClick: (BuiltInAppId) -> Unit,
    onRotateClick: () -> Unit,
    onQuickSettingsClick: () -> Unit,
    taskbarBgColor: Color? = null,
    modifier: Modifier = Modifier,
) {
    // Sleek One UI / Samsung DeX translucent bar dynamically tinted by the active wallpaper color
    val barBg = taskbarBgColor ?: when {
        darkMode && ramSaverMode -> Color(0xFA42444C)
        darkMode -> Color(0xD850525C)
        ramSaverMode -> Color(0xF5DDE3EC)
        else -> Color(0xDCE4E9F1)
    }
    val topHairline = if (darkMode) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f)
    val fgColor = if (darkMode) Color(0xFFF3F6FC) else Color(0xFF151922)
    val subtleColor = fgColor.copy(alpha = 0.84f)
    val builtInLookup = remember { DeviceIntegration.getBuiltInAppEntries().associateBy { it.builtInId } }
    val windowById = remember(windows) { windows.associateBy { it.appId } }

    // Combine pinned dock icons + any open non-pinned windows right inside the taskbar (true DeX style!)
    val pinnedBuiltInIds = remember(pinnedDockApps) { pinnedDockApps.mapNotNull { it.builtInId }.toSet() }
    val extraOpenWindows = remember(windows, pinnedBuiltInIds) {
        windows.filter { it.appId !in pinnedBuiltInIds }.sortedBy { it.appId.ordinal }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(barBg)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.6.dp)
                .background(topHairline),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(horizontal = if (isCompactWidth) 6.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // LEFT: Authentic Samsung DeX virtual nav buttons (III  ○  <) — Reference 1, 2, 3, 4
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SlimTaskbarIconButton(
                    icon = Icons.Rounded.Menu,
                    contentDescription = "Jendela Aktif",
                    tint = if (isRecentsOpen) DexBlue else subtleColor,
                    iconSize = 16.dp,
                    testTag = "taskbar_recents",
                    onClick = onRecentsClick,
                )
                SlimTaskbarIconButton(
                    icon = Icons.Outlined.Circle,
                    contentDescription = "Beranda Desktop",
                    tint = subtleColor,
                    iconSize = 13.dp,
                    testTag = "taskbar_home",
                    onClick = onHomeClick,
                )
                SlimTaskbarIconButton(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Kembali",
                    tint = subtleColor,
                    iconSize = 19.dp,
                    testTag = "taskbar_back",
                    onClick = onBackClick,
                )
            }

            // CENTER: Search + App Drawer Grid + Divider + Pinned & Running Apps (Exact Reference 2 & 4!)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                SlimTaskbarIconButton(
                    icon = Icons.Rounded.Search,
                    contentDescription = "Cari Aplikasi",
                    tint = subtleColor,
                    iconSize = 17.dp,
                    testTag = "taskbar_search",
                    onClick = onSearchClick,
                )

                Box(
                    modifier = Modifier
                        .size(width = 34.dp, height = 32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isDrawerOpen) DexBlue.copy(alpha = 0.28f) else Color.Transparent)
                        .clickable(onClick = onDrawerClick)
                        .testTag("taskbar_drawer"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = "Laci Aplikasi",
                        tint = if (isDrawerOpen) DexBlue else fgColor,
                        modifier = Modifier.size(19.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .width(1.dp)
                        .height(18.dp)
                        .background(fgColor.copy(alpha = 0.22f)),
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(pinnedDockApps, key = { "pin_${it.uniqueKey}" }) { app ->
                        val win = app.builtInId?.let { windowById[it] }
                        val isActive = win != null && activeWindowId == win.appId && !win.isMinimized
                        TaskbarAppIconSlot(
                            app = app,
                            isOpen = win != null,
                            isActive = isActive,
                            ramSaverMode = ramSaverMode,
                            accent = DexBlue,
                            testTag = "taskbar_app_${app.uniqueKey}",
                            onClick = {
                                if (win != null) {
                                    onWindowIconClick(win.appId)
                                } else {
                                    onAppIconClick(app)
                                }
                            },
                        )
                    }
                    items(extraOpenWindows, key = { "open_${it.appId.id}" }) { win ->
                        val app = builtInLookup[win.appId]
                        if (app != null) {
                            TaskbarAppIconSlot(
                                app = app,
                                isOpen = true,
                                isActive = activeWindowId == win.appId && !win.isMinimized,
                                ramSaverMode = ramSaverMode,
                                accent = DexBlue,
                                testTag = "taskbar_win_${app.uniqueKey}",
                                onClick = { onWindowIconClick(win.appId) },
                            )
                        }
                    }
                    items(recentExternalApps, key = { "ext_${it.uniqueKey}" }) { app ->
                        TaskbarAppIconSlot(
                            app = app,
                            isOpen = true,
                            isActive = false,
                            ramSaverMode = ramSaverMode,
                            accent = Color(0xFF43C47D),
                            testTag = "taskbar_ext_${app.uniqueKey}",
                            onClick = { onAppIconClick(app) },
                        )
                    }
                }
            }

            // RIGHT: Authentic DeX System Tray (adapts cleanly for narrow portrait vs full landscape!)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isQuickSettingsOpen) DexBlue.copy(alpha = 0.25f) else Color.Transparent)
                    .clickable(onClick = onQuickSettingsClick)
                    .padding(horizontal = if (isCompactWidth) 4.dp else 6.dp, vertical = 2.dp)
                    .testTag("taskbar_quick_settings"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 4.dp else 7.dp),
            ) {
                if (!isCompactWidth) {
                    Icon(
                        imageVector = Icons.Rounded.Keyboard,
                        contentDescription = "Keyboard",
                        tint = subtleColor.copy(alpha = 0.72f),
                        modifier = Modifier.size(14.dp),
                    )
                    Icon(
                        imageVector = Icons.Rounded.DesktopWindows,
                        contentDescription = "Mode Layar",
                        tint = subtleColor.copy(alpha = 0.85f),
                        modifier = Modifier
                            .size(14.dp)
                            .clickable(onClick = onRotateClick),
                    )
                    Icon(
                        imageVector = if (systemStatus.isMuted) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = "Volume",
                        tint = subtleColor,
                        modifier = Modifier.size(14.dp),
                    )
                    // Notification bubble with subtle orange indicator dot (Reference 2, 3, 4!)
                    Box(modifier = Modifier.size(15.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "Notifikasi",
                            tint = subtleColor,
                            modifier = Modifier.size(13.dp),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 1.dp, y = (-1).dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF7A30)),
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.SignalCellularAlt,
                        contentDescription = "Sinyal",
                        tint = subtleColor,
                        modifier = Modifier.size(14.dp),
                    )
                }

                Icon(
                    imageVector = if (systemStatus.isWifiConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                    contentDescription = "Wi-Fi",
                    tint = subtleColor,
                    modifier = Modifier.size(14.dp),
                )

                // Oval Battery Pill (Exact One UI 7/8 DeX style!)
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(fgColor.copy(alpha = 0.16f))
                        .border(0.7.dp, fgColor.copy(alpha = 0.42f), CircleShape)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (systemStatus.isCharging) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = "Mengisi Daya",
                            tint = Color(0xFF43C47D),
                            modifier = Modifier.size(10.dp),
                        )
                    }
                    Text(
                        text = "${systemStatus.batteryPercent}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            color = fgColor,
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                        ),
                    )
                }

                // 2-line Clock & Date Stack
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = systemStatus.timeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold,
                            color = fgColor,
                            fontSize = 10.sp,
                            lineHeight = 11.sp,
                        ),
                    )
                    if (!isCompactWidth) {
                        Text(
                            text = systemStatus.dateText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = subtleColor.copy(alpha = 0.8f),
                                fontSize = 8.5.sp,
                                lineHeight = 10.sp,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SlimTaskbarIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    iconSize: Dp,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 32.dp, height = 32.dp)
            .clip(RoundedCornerShape(8.dp))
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

@Composable
private fun TaskbarAppIconSlot(
    app: InstalledApp,
    isOpen: Boolean,
    isActive: Boolean,
    ramSaverMode: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .size(width = 34.dp, height = 34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isActive) Color.White.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        DexAppBadge(
            app = app,
            size = 22.dp,
            ramSaverMode = ramSaverMode,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .width(if (isActive) 14.dp else if (isOpen) 5.dp else 0.dp)
                .height(2.dp)
                .clip(CircleShape)
                .background(if (isActive) accent else Color.White.copy(alpha = 0.7f)),
        )
    }
}
