package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BuiltInAppId
import com.example.data.DesktopWindow
import com.example.data.DeviceIntegration
import com.example.data.SystemStatus
import com.example.ui.theme.DexBlue
import com.example.ui.theme.DexEmerald
import com.example.ui.theme.JetBrainsMono

@Composable
fun DexRecentsOverlay(
    windows: List<DesktopWindow>,
    ramSaverMode: Boolean,
    onSelectWindow: (BuiltInAppId) -> Unit,
    onCloseWindow: (BuiltInAppId) -> Unit,
    onCloseAll: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lookup = DeviceIntegration.getBuiltInAppEntries().associateBy { it.builtInId }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0x9E0E1117))
            .clickable(onClick = onDismiss)
            .testTag("recents_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        if (windows.isEmpty()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Tidak ada jendela yang sedang berjalan",
                    style = MaterialTheme.typography.titleSmall.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Buka aplikasi dari ikon desktop atau laci aplikasi.",
                    style = MaterialTheme.typography.labelMedium.copy(color = Color.White.copy(alpha = 0.7f)),
                )
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(horizontal = 24.dp),
                ) {
                    items(windows.sortedByDescending { it.zIndex }, key = { it.appId.id }) { win ->
                        val entry = lookup[win.appId]
                        val cardShape = RoundedCornerShape(14.dp)
                        Column(
                            modifier = Modifier
                                .width(196.dp)
                                .height(126.dp)
                                .let { if (ramSaverMode) it else it.shadow(16.dp, cardShape) }
                                .clip(cardShape)
                                .background(Color(0xFFF6F8FC))
                                .border(1.dp, Color.White.copy(alpha = 0.35f), cardShape)
                                .clickable { onSelectWindow(win.appId) },
                        ) {
                            // Mini Samsung DeX titlebar chrome inside Recents card
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(26.dp)
                                    .background(Color(0xFFE7ECF3))
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (entry != null) {
                                    DexAppBadge(entry, size = 14.dp, ramSaverMode = true)
                                }
                                Text(
                                    text = win.title,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color(0xFF1A202C),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 9.5.sp,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .clickable { onCloseWindow(win.appId) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Tutup",
                                        tint = Color(0xFF4A5568),
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                            // Preview body placeholder matching app identity
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .background(Color.White),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (entry != null) {
                                        DexAppBadge(entry, size = 34.dp, ramSaverMode = ramSaverMode)
                                    }
                                    Text(
                                        text = if (win.isMinimized) "Diperkecil di taskbar" else "Jendela aktif",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = Color(0xFF6B7280),
                                            fontSize = 9.sp,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }

                // One UI pill Close All button
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xE02A303C))
                        .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        .clickable(onClick = onCloseAll)
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                        .testTag("recents_close_all_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Tutup semua",
                        style = MaterialTheme.typography.labelMedium.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
fun DexLockScreen(
    systemStatus: SystemStatus,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xB80E1218))
            .clickable(onClick = onUnlock)
            .testTag("dex_lock_screen"),
    ) {
        // Top-right mini status icons (One UI lock screen style)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (systemStatus.isWifiConnected) {
                Icon(Icons.Rounded.Wifi, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(15.dp))
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
                    .border(0.7.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (systemStatus.isCharging) {
                    Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = DexEmerald, modifier = Modifier.size(11.dp))
                }
                Text(
                    text = "${systemStatus.batteryPercent}%",
                    style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontFamily = JetBrainsMono, fontSize = 9.5.sp),
                )
            }
        }

        // Center tall One UI clock & lock icon
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = systemStatus.timeText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = JetBrainsMono,
                    fontSize = 62.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Light,
                ),
            )
            Text(
                text = systemStatus.dateText,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = Color.White.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Medium,
                ),
            )
        }

        // Bottom frosted unlock pill
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp)
                .clip(CircleShape)
                .background(DexBlue.copy(alpha = 0.28f))
                .border(0.8.dp, Color.White.copy(alpha = 0.38f), CircleShape)
                .clickable(onClick = onUnlock)
                .padding(horizontal = 20.dp, vertical = 9.dp)
                .testTag("unlock_dex_btn"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Text(
                text = "Ketuk untuk membuka kunci DeX",
                style = MaterialTheme.typography.labelMedium.copy(color = Color.White, fontWeight = FontWeight.Medium),
            )
        }
    }
}
