package com.example.data

import androidx.compose.ui.graphics.ImageBitmap

enum class WallpaperPreset(val id: String, val label: String) {
    WARM_SILK("warm_silk", "Sutra Hangat"),
    OBSIDIAN("obsidian", "Obsidian Gelap"),
    MIDNIGHT_BLUE("midnight_blue", "Samudra Malam"),
    EMERALD_SILK("emerald_silk", "Zamrud Halus"),
    TWILIGHT_SLATE("twilight_slate", "Senja Grafit"),
}

enum class WallpaperSourceType(val id: String) {
    PRESET("preset"),
    IMAGE("image"),
    VIDEO("video"),
}

enum class OrientationMode(val id: String, val label: String) {
    AUTO("auto", "Otomatis"),
    LANDSCAPE("landscape", "Lanskap DeX"),
    PORTRAIT("portrait", "Potret"),
}

enum class DrawerStyle(val id: String, val label: String) {
    FLOATING("floating", "Mengambang"),
    FULLSCREEN("fullscreen", "Layar Penuh"),
}

enum class BuiltInAppId(
    val id: String,
    val title: String,
    val subtitle: String,
    val isSystemTool: Boolean = false,
) {
    FILES("dex_files", "File Saya", "Penyimpanan & folder", isSystemTool = true),
    NOTES("dex_notes", "Catatan", "Editor teks cepat", isSystemTool = false),
    CALCULATOR("dex_calc", "Kalkulator", "Hitung cepat", isSystemTool = false),
    MONITOR("dex_monitor", "Performa", "RAM & Oppo A3s", isSystemTool = true),
    SETTINGS("dex_settings", "Pengaturan", "Tema & launcher", isSystemTool = true),
}

data class InstalledApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: ImageBitmap?,
    val isBuiltIn: Boolean = false,
    val builtInId: BuiltInAppId? = null,
) {
    val uniqueKey: String
        get() = if (isBuiltIn && builtInId != null) builtInId.id else "$packageName/$activityName"
}

data class DesktopWindow(
    val appId: BuiltInAppId,
    val title: String,
    val offsetXFraction: Float,
    val offsetYFraction: Float,
    val widthFraction: Float,
    val heightFraction: Float,
    val isMinimized: Boolean = false,
    val isMaximized: Boolean = false,
    val isPinned: Boolean = false,
    val isTranslucent: Boolean = false,
    val zIndex: Int = 0,
)

data class DexNote(
    val id: String,
    val title: String,
    val content: String,
    val updatedAtMillis: Long,
)

data class SystemStatus(
    val timeText: String = "12:00",
    val dateText: String = "Sen, 28/12",
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val isWifiConnected: Boolean = true,
    val isBluetoothEnabled: Boolean = false,
    val isMobileDataAvailable: Boolean = true,
    val volumePercent: Int = 60,
    val isMuted: Boolean = false,
    val usedRamMb: Long = 0L,
    val totalRamMb: Long = 0L,
    val freeRamMb: Long = 0L,
    val usedStorageGb: Float = 0f,
    val totalStorageGb: Float = 0f,
    val deviceModel: String = "Android",
    val androidVersion: String = "",
    val sdkInt: Int = 0,
    val isLowRamDevice: Boolean = false,
)

enum class FreeformWindowPreset(val id: String, val label: String, val shortLabel: String) {
    FLOATING_MEDIUM("floating_medium", "Mengambang Sedang", "Sedang"),
    FLOATING_SMALL("floating_small", "Mini Pop-Up", "Mini"),
    LEFT_HALF("left_half", "Setengah Kiri", "Kiri"),
    RIGHT_HALF("right_half", "Setengah Kanan", "Kanan"),
    FULLSCREEN("fullscreen", "Layar Penuh", "Penuh"),
}

data class FreeformSupportInfo(
    val hasSystemFeature: Boolean = false,
    val developerFreeformEnabled: Boolean = false,
    val forceResizableEnabled: Boolean = false,
    val screenWidthPx: Int = 0,
    val screenHeightPx: Int = 0,
) {
    val isReady: Boolean
        get() = hasSystemFeature || developerFreeformEnabled || forceResizableEnabled
}

data class DexUiState(
    val wallpaper: WallpaperPreset = WallpaperPreset.WARM_SILK,
    val wallpaperSourceType: WallpaperSourceType = WallpaperSourceType.PRESET,
    val customWallpaperPath: String? = null,
    val customWallpaperColorArgb: Int? = null,
    val darkMode: Boolean = true,
    val lightWindows: Boolean = true,
    val ramSaverMode: Boolean = false,
    val orientationMode: OrientationMode = OrientationMode.AUTO,
    val drawerStyle: DrawerStyle = DrawerStyle.FLOATING,
    val showDock: Boolean = true,
    val showDesktopLabels: Boolean = true,
    val keepAliveInBackground: Boolean = true,
    val persistentTaskbarEnabled: Boolean = true,
    val accessibilityServiceEnabled: Boolean = false,
    val freeformServiceEnabled: Boolean = false,
    val pcModeServiceEnabled: Boolean = false,
    val pcModeEnabled: Boolean = true,
    val overlayPermissionGranted: Boolean = false,
    val storageTreeLabel: String? = null,
    val freeformEnabled: Boolean = true,
    val freeformPreset: FreeformWindowPreset = FreeformWindowPreset.FLOATING_MEDIUM,
    val freeformSupport: FreeformSupportInfo = FreeformSupportInfo(),
    val recentExternalKeys: List<String> = emptyList(),
    val isDrawerOpen: Boolean = false,
    val drawerTab: Int = 0, // 0 = Personal, 1 = Alat DeX
    val drawerSearchQuery: String = "",
    val isQuickSettingsOpen: Boolean = false,
    val isRecentsOpen: Boolean = false,
    val isLocked: Boolean = false,
    val isLoadingApps: Boolean = true,
    val installedApps: List<InstalledApp> = emptyList(),
    val pinnedDesktopKeys: List<String> = BuiltInAppId.entries.map { it.id },
    val pinnedDockKeys: List<String> = listOf(
        BuiltInAppId.FILES.id,
        BuiltInAppId.NOTES.id,
        BuiltInAppId.CALCULATOR.id,
        BuiltInAppId.MONITOR.id,
        BuiltInAppId.SETTINGS.id,
    ),
    val windows: List<DesktopWindow> = emptyList(),
    val activeWindowId: BuiltInAppId? = null,
    val notes: List<DexNote> = emptyList(),
    val selectedNoteId: String? = null,
    val systemStatus: SystemStatus = SystemStatus(),
    val toastMessage: String? = null,
    val pendingLaunchApp: InstalledApp? = null,
    val isDefaultLauncher: Boolean = false,
)

