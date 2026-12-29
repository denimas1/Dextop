package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OrientationMode
import com.example.data.SystemStatus
import com.example.ui.theme.DexBlue
import com.example.ui.theme.DexDarkBorder
import com.example.ui.theme.DexDarkPanel
import com.example.ui.theme.DexDarkText
import com.example.ui.theme.DexLightBorder
import com.example.ui.theme.DexLightPanel
import com.example.ui.theme.DexLightText

@Composable
fun DexQuickSettingsPanel(
    darkMode: Boolean,
    ramSaverMode: Boolean,
    freeformEnabled: Boolean,
    orientationMode: OrientationMode,
    systemStatus: SystemStatus,
    onWifiClick: () -> Unit,
    onBluetoothClick: () -> Unit,
    onToggleMute: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onMobileDataClick: () -> Unit,
    onToggleDarkMode: () -> Unit,
    onCycleOrientation: () -> Unit,
    onToggleRamSaver: () -> Unit,
    onToggleFreeform: () -> Unit,
    onLockClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onExitClick: () -> Unit,
    panelBgColor: Color? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var panelPage by remember { mutableIntStateOf(0) } // 0=Main, 1=Wi-Fi, 2=Bluetooth, 3=Data
    val panelBg = panelBgColor ?: when {
        darkMode && ramSaverMode -> Color(0xF542444C)
        darkMode -> Color(0xE055565F)
        ramSaverMode -> Color(0xF5EAEFF6)
        else -> DexLightPanel
    }
    val cardBg = if (darkMode) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.05f)
    val fg = if (darkMode) DexDarkText else DexLightText
    val subtle = fg.copy(alpha = 0.76f)
    val border = if (darkMode) Color.White.copy(alpha = 0.16f) else DexLightBorder
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier = modifier
            .width(288.dp)
            .let { if (ramSaverMode) it else it.shadow(22.dp, shape) }
            .clip(shape)
            .background(panelBg)
            .border(0.7.dp, border, shape)
            .padding(12.dp)
            .testTag("quick_settings_panel"),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        if (panelPage == 1) {
            val wifiOn = com.example.data.DeviceIntegration.isWifiEnabled(context)
            val netLabel = com.example.data.DeviceIntegration.getWifiNetworkLabel(context)
            QuickSubHeader("Wi-Fi", netLabel, fg, subtle, cardBg) { panelPage = 0 }
            QuickSubToggleCard(
                icon = if (wifiOn) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                title = "Wi-Fi",
                subtitle = if (wifiOn) "Aktif • $netLabel" else "Ketuk untuk menyalakan Wi-Fi",
                enabled = wifiOn,
                fg = fg,
                subtle = subtle,
                cardBg = cardBg,
                onClick = onWifiClick,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(DexBlue.copy(alpha = 0.18f))
                    .clickable(onClick = { com.example.data.DeviceIntegration.openWifiPanelOrSettings(context) })
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text(
                    "Pilih Jaringan Wi-Fi Lain",
                    style = MaterialTheme.typography.labelMedium.copy(color = DexBlue, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp),
                )
            }
            return@Column
        }
        if (panelPage == 2) {
            val btOn = systemStatus.isBluetoothEnabled
            val paired = remember(btOn) { com.example.data.DeviceIntegration.getPairedBluetoothDeviceNames(context) }
            QuickSubHeader("Bluetooth", if (btOn) "Aktif" else "Nonaktif", fg, subtle, cardBg) { panelPage = 0 }
            QuickSubToggleCard(
                icon = if (btOn) Icons.Rounded.Bluetooth else Icons.Rounded.BluetoothDisabled,
                title = "Bluetooth",
                subtitle = if (btOn) "Siap terhubung" else "Ketuk untuk menyalakan Bluetooth",
                enabled = btOn,
                fg = fg,
                subtle = subtle,
                cardBg = cardBg,
                onClick = onBluetoothClick,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardBg)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text("Perangkat Tersimpan", style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontWeight = FontWeight.Bold, fontSize = 9.5.sp))
                if (paired.isEmpty()) {
                    Text(if (btOn) "Belum ada perangkat tersimpan" else "Nyalakan Bluetooth untuk melihat perangkat", style = MaterialTheme.typography.labelSmall.copy(color = fg, fontSize = 9.5.sp))
                } else {
                    paired.forEach { name ->
                        Text("• $name", style = MaterialTheme.typography.labelSmall.copy(color = fg, fontSize = 10.sp))
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(DexBlue.copy(alpha = 0.18f))
                    .clickable(onClick = { com.example.data.DeviceIntegration.openSystemSettings(context, android.provider.Settings.ACTION_BLUETOOTH_SETTINGS) })
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text(
                    "Pasangkan Perangkat Baru",
                    style = MaterialTheme.typography.labelMedium.copy(color = DexBlue, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp),
                )
            }
            return@Column
        }
        if (panelPage == 3) {
            QuickSubHeader("Data Seluler", if (systemStatus.isMobileDataAvailable) "Aktif" else "Tidak aktif", fg, subtle, cardBg) { panelPage = 0 }
            QuickSubToggleCard(
                icon = Icons.Rounded.SwapVert,
                title = "Data Seluler",
                subtitle = if (systemStatus.isMobileDataAvailable) "Koneksi data seluler aktif" else "Offline / memakai Wi-Fi",
                enabled = systemStatus.isMobileDataAvailable,
                fg = fg,
                subtle = subtle,
                cardBg = cardBg,
                onClick = onMobileDataClick,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(DexBlue.copy(alpha = 0.18f))
                    .clickable(onClick = { com.example.data.DeviceIntegration.openInternetPanelOrSettings(context) })
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text(
                    "Atur Kartu SIM & Data",
                    style = MaterialTheme.typography.labelMedium.copy(color = DexBlue, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp),
                )
            }
            return@Column
        }

        // Row 1: Wide Wi-Fi & Bluetooth pills (open in-place sub-panels!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuickWidePill(
                icon = if (systemStatus.isWifiConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                label = "Wi-Fi",
                active = systemStatus.isWifiConnected,
                fg = fg,
                cardBg = cardBg,
                testTag = "qs_wifi",
                onClick = { panelPage = 1 },
                modifier = Modifier.weight(1f),
            )
            QuickWidePill(
                icon = if (systemStatus.isBluetoothEnabled) Icons.Rounded.Bluetooth else Icons.Rounded.BluetoothDisabled,
                label = "Bluetooth",
                active = systemStatus.isBluetoothEnabled,
                fg = fg,
                cardBg = cardBg,
                testTag = "qs_bluetooth",
                onClick = { panelPage = 2 },
                modifier = Modifier.weight(1f),
            )
        }

        // Middle Grid Block (Reference 4 circular toggle cluster)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardBg)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                QuickCircleTile(
                    icon = if (systemStatus.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    label = "Suara",
                    active = !systemStatus.isMuted,
                    fg = fg,
                    subtle = subtle,
                    testTag = "qs_sound",
                    onClick = onToggleMute,
                    modifier = Modifier.weight(1f),
                )
                QuickCircleTile(
                    icon = Icons.Rounded.SwapVert,
                    label = "Data",
                    active = systemStatus.isMobileDataAvailable,
                    fg = fg,
                    subtle = subtle,
                    testTag = "qs_data",
                    onClick = { panelPage = 3 },
                    modifier = Modifier.weight(1f),
                )
                QuickCircleTile(
                    icon = if (darkMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                    label = "Gelap",
                    active = darkMode,
                    fg = fg,
                    subtle = subtle,
                    testTag = "qs_dark_mode",
                    onClick = onToggleDarkMode,
                    modifier = Modifier.weight(1f),
                )
                QuickCircleTile(
                    icon = Icons.Rounded.ScreenRotation,
                    label = orientationMode.label.substringBefore(" "),
                    active = orientationMode != OrientationMode.AUTO,
                    fg = fg,
                    subtle = subtle,
                    testTag = "qs_rotate",
                    onClick = onCycleOrientation,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                QuickCircleTile(
                    icon = Icons.Rounded.Speed,
                    label = "Hemat RAM",
                    active = ramSaverMode,
                    fg = fg,
                    subtle = subtle,
                    testTag = "qs_ram_saver",
                    onClick = onToggleRamSaver,
                    modifier = Modifier.weight(1f),
                )
                QuickCircleTile(
                    icon = Icons.Rounded.Lock,
                    label = "Kunci",
                    active = false,
                    fg = fg,
                    subtle = subtle,
                    testTag = "qs_lock",
                    onClick = onLockClick,
                    modifier = Modifier.weight(1f),
                )
                QuickCircleTile(
                    icon = Icons.Rounded.PictureInPictureAlt,
                    label = "Freeform",
                    active = freeformEnabled,
                    fg = fg,
                    subtle = subtle,
                    testTag = "qs_freeform",
                    onClick = onToggleFreeform,
                    modifier = Modifier.weight(1f),
                )
                QuickCircleTile(
                    icon = Icons.AutoMirrored.Rounded.ExitToApp,
                    label = "Keluar",
                    active = false,
                    fg = fg,
                    subtle = subtle,
                    testTag = "qs_exit",
                    onClick = onExitClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Volume Slider Pill (Reference 4!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(CircleShape)
                .background(cardBg)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (systemStatus.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = "Volume Media",
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
            Slider(
                value = systemStatus.volumePercent / 100f,
                onValueChange = { onVolumeChange((it * 100).toInt()) },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = if (darkMode) Color.White else DexBlue,
                    inactiveTrackColor = fg.copy(alpha = 0.2f),
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("qs_volume_slider"),
            )
            Text(
                text = "${systemStatus.volumePercent}%",
                style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontWeight = FontWeight.SemiBold),
            )
        }

        // Bottom pill row matching Samsung DeX Reference 4 (Device status / Media output)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(CircleShape)
                .background(cardBg)
                .clickable(onClick = onOpenSettings)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Output media • ${systemStatus.deviceModel}",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = fg.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${systemStatus.batteryPercent}%",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = DexBlue,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                ),
            )
        }
    }
}

@Composable
private fun QuickWidePill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    fg: Color,
    cardBg: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(if (active) DexBlue.copy(alpha = 0.26f) else cardBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (active) Color.White else fg.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color(0xFF1A2230) else fg,
                modifier = Modifier.size(15.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = fg,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuickCircleTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    fg: Color,
    subtle: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (active) Color.White else fg.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color(0xFF18202D) else fg,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (active) fg else subtle,
                fontSize = 10.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun QuickSubHeader(
    title: String,
    subtitle: String,
    fg: Color,
    subtle: Color,
    cardBg: Color,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(cardBg)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Kembali",
                tint = fg,
                modifier = Modifier.size(15.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(color = fg, fontWeight = FontWeight.Bold, fontSize = 12.sp))
            Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 9.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun QuickSubToggleCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    fg: Color,
    subtle: Color,
    cardBg: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) DexBlue.copy(alpha = 0.24f) else cardBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (enabled) Color.White else fg.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = title, tint = if (enabled) Color(0xFF18202D) else fg, modifier = Modifier.size(16.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelMedium.copy(color = fg, fontWeight = FontWeight.Bold, fontSize = 11.sp))
            Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 9.sp), maxLines = 2)
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(if (enabled) DexBlue else fg.copy(alpha = 0.22f))
                .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Text(if (enabled) "ON" else "OFF", style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.Bold, fontSize = 9.sp))
        }
    }
}
