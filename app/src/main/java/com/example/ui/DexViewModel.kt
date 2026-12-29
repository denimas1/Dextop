package com.example.ui

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BuiltInAppId
import com.example.data.DesktopWindow
import com.example.data.DeviceIntegration
import com.example.data.DexNote
import com.example.data.DexPreferences
import com.example.data.DexUiState
import com.example.data.DrawerStyle
import com.example.data.FreeformWindowPreset
import com.example.data.InstalledApp
import com.example.data.OrientationMode
import android.net.Uri
import com.example.data.WallpaperPreset
import com.example.data.WallpaperSourceType
import com.example.service.DexTaskbarAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class DexViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val prefs = DexPreferences(context)

    private val _uiState = MutableStateFlow(
        DexUiState(
            wallpaper = prefs.loadWallpaper(),
            wallpaperSourceType = prefs.loadWallpaperSourceType(),
            customWallpaperPath = prefs.loadCustomWallpaperPath(),
            customWallpaperColorArgb = prefs.loadCustomWallpaperColorArgb(),
            darkMode = prefs.loadDarkMode(),
            ramSaverMode = prefs.loadRamSaverMode(),
            orientationMode = prefs.loadOrientationMode(),
            drawerStyle = prefs.loadDrawerStyle(),
            showDock = prefs.loadShowDock(),
            showDesktopLabels = prefs.loadShowDesktopLabels(),
            keepAliveInBackground = prefs.loadKeepAliveInBackground(),
            persistentTaskbarEnabled = prefs.loadPersistentTaskbarEnabled(),
            accessibilityServiceEnabled = DeviceIntegration.isAccessibilityServiceEnabled(context),
            freeformServiceEnabled = DeviceIntegration.isFreeformAccessibilityEnabled(context),
            overlayPermissionGranted = DeviceIntegration.isOverlayPermissionGranted(context),
            storageTreeLabel = prefs.loadStorageTreeLabel(),
            freeformEnabled = prefs.loadFreeformEnabled(),
            freeformPreset = prefs.loadFreeformPreset(),
            browserDesktopMode = prefs.loadBrowserDesktopMode(),
            freeformSupport = DeviceIntegration.getFreeformSupportInfo(context),
            pinnedDesktopKeys = prefs.loadPinnedDesktopKeys(),
            pinnedDockKeys = prefs.loadPinnedDockKeys(),
            notes = prefs.loadNotes(),
            selectedNoteId = prefs.loadNotes().firstOrNull()?.id,
            systemStatus = DeviceIntegration.getSystemStatus(context),
            isDefaultLauncher = DeviceIntegration.isDefaultLauncher(context),
        ),
    )
    val uiState: StateFlow<DexUiState> = _uiState.asStateFlow()

    private var nextZIndex = 1
    private var freeformCascadeCounter = 0

    init {
        refreshInstalledApps()
        startSystemStatusTicker()
    }

    private var lastKnownAppSignature: Int = 0

    fun refreshInstalledAppsIfChanged() {
        viewModelScope.launch {
            val currentSig = withContext(Dispatchers.IO) {
                try {
                    val intent = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
                        addCategory(android.content.Intent.CATEGORY_LAUNCHER)
                    }
                    val pkgs = context.packageManager.queryIntentActivities(intent, 0)
                        .map { "${it.activityInfo.packageName}/${it.activityInfo.name}" }
                        .sorted()
                    pkgs.hashCode()
                } catch (_: Exception) {
                    lastKnownAppSignature
                }
            }
            if (currentSig != lastKnownAppSignature) {
                refreshInstalledApps()
            }
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingApps = true) }
            val builtIns = DeviceIntegration.getBuiltInAppEntries()
            val external = withContext(Dispatchers.IO) {
                val iconPx = if (_uiState.value.ramSaverMode) 64 else 88
                DeviceIntegration.loadInstalledApps(context, iconSizePx = iconPx)
            }
            lastKnownAppSignature = external.map { it.uniqueKey }.sorted().hashCode()
            val allApps = builtIns + external
            val validKeys = allApps.map { it.uniqueKey }.toSet()
            _uiState.update { state ->
                val prunedDesktop = state.pinnedDesktopKeys.filter { it in validKeys }
                val prunedDock = state.pinnedDockKeys.filter { it in validKeys }
                val prunedRecents = state.recentExternalKeys.filter { it in validKeys }
                if (prunedDesktop.size != state.pinnedDesktopKeys.size) {
                    prefs.savePinnedDesktopKeys(prunedDesktop)
                }
                if (prunedDock.size != state.pinnedDockKeys.size) {
                    prefs.savePinnedDockKeys(prunedDock)
                }
                state.copy(
                    installedApps = allApps,
                    pinnedDesktopKeys = prunedDesktop,
                    pinnedDockKeys = prunedDock,
                    recentExternalKeys = prunedRecents,
                    isLoadingApps = false,
                    isDefaultLauncher = DeviceIntegration.isDefaultLauncher(context),
                )
            }
        }
    }

    private fun startSystemStatusTicker() {
        viewModelScope.launch {
            while (true) {
                val status = withContext(Dispatchers.IO) {
                    DeviceIntegration.getSystemStatus(context)
                }
                _uiState.update {
                    it.copy(
                        systemStatus = status,
                        isDefaultLauncher = DeviceIntegration.isDefaultLauncher(context),
                    )
                }
                delay(4_000L)
            }
        }
    }

    fun refreshSystemStatusNow() {
        viewModelScope.launch {
            val status = withContext(Dispatchers.IO) {
                DeviceIntegration.getSystemStatus(context)
            }
            val freeform = withContext(Dispatchers.IO) {
                DeviceIntegration.getFreeformSupportInfo(context)
            }
            _uiState.update {
                it.copy(
                    systemStatus = status,
                    freeformSupport = freeform,
                    accessibilityServiceEnabled = DeviceIntegration.isAccessibilityServiceEnabled(context),
                    freeformServiceEnabled = DeviceIntegration.isFreeformAccessibilityEnabled(context),
                    overlayPermissionGranted = DeviceIntegration.isOverlayPermissionGranted(context),
                    storageTreeLabel = prefs.loadStorageTreeLabel(),
                    isDefaultLauncher = DeviceIntegration.isDefaultLauncher(context),
                )
            }
        }
    }

    // ---- Navigation / Overlays ----

    fun toggleDrawer(open: Boolean? = null) {
        _uiState.update { state ->
            val target = open ?: !state.isDrawerOpen
            state.copy(
                isDrawerOpen = target,
                isQuickSettingsOpen = if (target) false else state.isQuickSettingsOpen,
                isRecentsOpen = if (target) false else state.isRecentsOpen,
                drawerSearchQuery = if (!target) "" else state.drawerSearchQuery,
            )
        }
    }

    fun openDrawerWithSearch() {
        _uiState.update {
            it.copy(
                isDrawerOpen = true,
                drawerTab = 0,
                isQuickSettingsOpen = false,
                isRecentsOpen = false,
            )
        }
    }

    fun setDrawerTab(tabIndex: Int) {
        _uiState.update { it.copy(drawerTab = tabIndex) }
    }

    fun setDrawerSearchQuery(query: String) {
        _uiState.update { it.copy(drawerSearchQuery = query) }
    }

    fun setDrawerStyle(style: DrawerStyle) {
        prefs.saveDrawerStyle(style)
        _uiState.update { it.copy(drawerStyle = style) }
    }

    fun toggleQuickSettings(open: Boolean? = null) {
        refreshSystemStatusNow()
        _uiState.update { state ->
            val target = open ?: !state.isQuickSettingsOpen
            state.copy(
                isQuickSettingsOpen = target,
                isDrawerOpen = if (target) false else state.isDrawerOpen,
                isRecentsOpen = if (target) false else state.isRecentsOpen,
            )
        }
    }

    fun toggleRecents(open: Boolean? = null) {
        _uiState.update { state ->
            val target = open ?: !state.isRecentsOpen
            state.copy(
                isRecentsOpen = target,
                isDrawerOpen = if (target) false else state.isDrawerOpen,
                isQuickSettingsOpen = if (target) false else state.isQuickSettingsOpen,
            )
        }
    }

    fun onHomePressed() {
        _uiState.update { state ->
            state.copy(
                isDrawerOpen = false,
                isQuickSettingsOpen = false,
                isRecentsOpen = false,
                windows = state.windows.map { it.copy(isMinimized = true) },
                activeWindowId = null,
            )
        }
    }

    fun onBackPressed(): Boolean {
        val state = _uiState.value
        return when {
            state.isLocked -> true
            state.pendingLaunchApp != null -> {
                dismissPendingLaunch()
                true
            }
            state.isQuickSettingsOpen -> {
                toggleQuickSettings(false)
                true
            }
            state.isDrawerOpen -> {
                toggleDrawer(false)
                true
            }
            state.isRecentsOpen -> {
                toggleRecents(false)
                true
            }
            state.activeWindowId != null -> {
                val active = state.windows.firstOrNull { it.appId == state.activeWindowId && !it.isMinimized }
                if (active != null) {
                    closeWindow(active.appId)
                    true
                } else {
                    false
                }
            }
            else -> false
        }
    }

    fun dismissOverlays() {
        _uiState.update {
            it.copy(
                isDrawerOpen = false,
                isQuickSettingsOpen = false,
                isRecentsOpen = false,
            )
        }
    }

    fun setLocked(locked: Boolean) {
        _uiState.update {
            it.copy(
                isLocked = locked,
                isQuickSettingsOpen = false,
                isDrawerOpen = false,
                isRecentsOpen = false,
            )
        }
    }

    // ---- App Launching & Pinning ----

    fun launchApp(app: InstalledApp, overridePreset: FreeformWindowPreset? = null) {
        if (app.isBuiltIn && app.builtInId != null) {
            openBuiltInWindow(app.builtInId)
        } else {
            val state = _uiState.value
            val effectivePreset = overridePreset ?: if (state.freeformEnabled) {
                state.freeformPreset
            } else {
                FreeformWindowPreset.FULLSCREEN
            }
            val freeformInfo = DeviceIntegration.getFreeformSupportInfo(context)

            // If user wants floating Freeform mode (default tap) but OS hasn't enabled Freeform,
            // show an honest DeX popup offering a real floating PC-mode web window, fullscreen native launch,
            // or Developer Options instead of silently flashing a hidden toast behind fullscreen YouTube.
            if (overridePreset == null && effectivePreset != FreeformWindowPreset.FULLSCREEN && !freeformInfo.isReady) {
                _uiState.update {
                    it.copy(
                        isDrawerOpen = false,
                        isQuickSettingsOpen = false,
                        freeformSupport = freeformInfo,
                        pendingLaunchApp = app,
                    )
                }
                return
            }

            performExternalLaunch(app, effectivePreset, freeformInfo)
        }
    }

    fun confirmLaunchExternalFullscreen(app: InstalledApp) {
        val info = DeviceIntegration.getFreeformSupportInfo(context)
        _uiState.update { it.copy(pendingLaunchApp = null) }
        performExternalLaunch(app, FreeformWindowPreset.FULLSCREEN, info)
    }

    fun dismissPendingLaunch() {
        _uiState.update { it.copy(pendingLaunchApp = null) }
    }

    private fun performExternalLaunch(
        app: InstalledApp,
        effectivePreset: FreeformWindowPreset,
        freeformInfo: com.example.data.FreeformSupportInfo,
    ) {
        val state = _uiState.value
        val updatedRecents = (listOf(app.uniqueKey) + state.recentExternalKeys.filterNot { it == app.uniqueKey }).take(4)

        _uiState.update {
            it.copy(
                isDrawerOpen = false,
                isQuickSettingsOpen = false,
                pendingLaunchApp = null,
                freeformSupport = freeformInfo,
                recentExternalKeys = updatedRecents,
            )
        }

        val launched = DeviceIntegration.launchInstalledApp(
            context = context,
            app = app,
            preset = effectivePreset,
            cascadeIndex = freeformCascadeCounter++,
        )
        if (!launched) {
            showToast("Tidak dapat membuka ${app.label}")
        } else if (effectivePreset != FreeformWindowPreset.FULLSCREEN && !freeformInfo.isReady) {
            showToast("Gunakan tombol Freeform di taskbar Aksesibilitas untuk mengatur ${app.label}")
        } else if (effectivePreset != FreeformWindowPreset.FULLSCREEN) {
            showToast("Membuka ${app.label} (${effectivePreset.shortLabel})")
        }
    }

    fun openBuiltInWindow(appId: BuiltInAppId) {
        _uiState.update { state ->
            val existing = state.windows.firstOrNull { it.appId == appId }
            val z = nextZIndex++
            val updatedWindows = if (existing != null) {
                state.windows.map {
                    if (it.appId == appId) it.copy(isMinimized = false, zIndex = z) else it
                }
            } else {
                val cascade = (state.windows.size % 4)
                val newWin = DesktopWindow(
                    appId = appId,
                    title = appId.title,
                    offsetXFraction = 0.08f + cascade * 0.05f,
                    offsetYFraction = 0.06f + cascade * 0.05f,
                    widthFraction = when (appId) {
                        BuiltInAppId.CALCULATOR -> 0.44f
                        BuiltInAppId.BROWSER -> 0.72f
                        else -> 0.62f
                    },
                    heightFraction = when (appId) {
                        BuiltInAppId.CALCULATOR -> 0.68f
                        else -> 0.66f
                    },
                    isMinimized = false,
                    isMaximized = false,
                    zIndex = z,
                )
                state.windows + newWin
            }
            state.copy(
                windows = updatedWindows,
                activeWindowId = appId,
                isDrawerOpen = false,
                isQuickSettingsOpen = false,
                isRecentsOpen = false,
            )
        }
    }

    fun toggleDesktopPin(key: String) {
        _uiState.update { state ->
            val next = if (key in state.pinnedDesktopKeys) {
                state.pinnedDesktopKeys - key
            } else {
                state.pinnedDesktopKeys + key
            }
            prefs.savePinnedDesktopKeys(next)
            state.copy(
                pinnedDesktopKeys = next,
                toastMessage = if (key in next) "Disematkan ke Desktop" else "Dilepas dari Desktop",
            )
        }
    }

    fun toggleDockPin(key: String) {
        _uiState.update { state ->
            val next = if (key in state.pinnedDockKeys) {
                state.pinnedDockKeys - key
            } else {
                (state.pinnedDockKeys + key).take(8)
            }
            prefs.savePinnedDockKeys(next)
            state.copy(
                pinnedDockKeys = next,
                toastMessage = if (key in next) "Disematkan ke Dock" else "Dilepas dari Dock",
            )
        }
        DexTaskbarAccessibilityService.refreshOverlayFromApp(context)
    }

    fun clearDesktopShortcuts() {
        prefs.savePinnedDesktopKeys(emptyList())
        _uiState.update {
            it.copy(
                pinnedDesktopKeys = emptyList(),
                toastMessage = "Semua pintasan desktop dibersihkan",
            )
        }
    }

    fun clearRecentExternalApps() {
        _uiState.update {
            it.copy(
                recentExternalKeys = emptyList(),
                toastMessage = "Riwayat aplikasi di taskbar dibersihkan",
            )
        }
    }

    fun removeFromRecents(key: String) {
        _uiState.update { state ->
            state.copy(
                recentExternalKeys = state.recentExternalKeys.filterNot { it == key },
                toastMessage = "Dihapus dari riwayat taskbar",
            )
        }
    }

    fun uninstallApp(app: InstalledApp) {
        if (app.isBuiltIn) {
            toggleDesktopPin(app.uniqueKey)
            return
        }
        val openedDialog = DeviceIntegration.uninstallApp(context, app.packageName)
        if (!openedDialog) {
            showToast("Buka Info Aplikasi untuk menghapus ${app.label}")
        }
    }

    fun openAppInfo(app: InstalledApp) {
        if (!app.isBuiltIn) {
            DeviceIntegration.openAppInfo(context, app.packageName)
        } else {
            openBuiltInWindow(BuiltInAppId.SETTINGS)
        }
    }

    // ---- Window Management ----

    fun bringWindowToFront(appId: BuiltInAppId) {
        val z = nextZIndex++
        _uiState.update { state ->
            state.copy(
                windows = state.windows.map {
                    if (it.appId == appId) it.copy(zIndex = z, isMinimized = false) else it
                },
                activeWindowId = appId,
                isRecentsOpen = false,
            )
        }
    }

    fun moveWindow(appId: BuiltInAppId, deltaXFraction: Float, deltaYFraction: Float) {
        _uiState.update { state ->
            state.copy(
                windows = state.windows.map { win ->
                    if (win.appId == appId && !win.isMaximized) {
                        val nx = (win.offsetXFraction + deltaXFraction).coerceIn(-0.12f, 0.82f)
                        val ny = (win.offsetYFraction + deltaYFraction).coerceIn(0f, 0.78f)
                        win.copy(offsetXFraction = nx, offsetYFraction = ny)
                    } else {
                        win
                    }
                },
            )
        }
    }

    fun resizeWindow(appId: BuiltInAppId, deltaWFraction: Float, deltaHFraction: Float) {
        _uiState.update { state ->
            state.copy(
                windows = state.windows.map { win ->
                    if (win.appId == appId && !win.isMaximized) {
                        win.copy(
                            widthFraction = (win.widthFraction + deltaWFraction).coerceIn(0.32f, 0.96f),
                            heightFraction = (win.heightFraction + deltaHFraction).coerceIn(0.36f, 0.94f),
                        )
                    } else {
                        win
                    }
                },
            )
        }
    }

    fun toggleMinimizeWindow(appId: BuiltInAppId) {
        _uiState.update { state ->
            val target = state.windows.firstOrNull { it.appId == appId } ?: return@update state
            val minimize = !target.isMinimized
            val z = if (!minimize) nextZIndex++ else target.zIndex
            val nextWindows = state.windows.map {
                if (it.appId == appId) it.copy(isMinimized = minimize, zIndex = z) else it
            }
            val nextActive = if (minimize) {
                nextWindows.filter { !it.isMinimized }.maxByOrNull { it.zIndex }?.appId
            } else {
                appId
            }
            state.copy(windows = nextWindows, activeWindowId = nextActive)
        }
    }

    fun toggleMaximizeWindow(appId: BuiltInAppId) {
        val z = nextZIndex++
        _uiState.update { state ->
            state.copy(
                windows = state.windows.map {
                    if (it.appId == appId) it.copy(isMaximized = !it.isMaximized, zIndex = z) else it
                },
                activeWindowId = appId,
            )
        }
    }

    fun togglePinWindow(appId: BuiltInAppId) {
        _uiState.update { state ->
            state.copy(
                windows = state.windows.map {
                    if (it.appId == appId) it.copy(isPinned = !it.isPinned) else it
                },
            )
        }
    }

    fun toggleTranslucentWindow(appId: BuiltInAppId) {
        _uiState.update { state ->
            state.copy(
                windows = state.windows.map {
                    if (it.appId == appId) it.copy(isTranslucent = !it.isTranslucent) else it
                },
            )
        }
    }

    fun closeWindow(appId: BuiltInAppId) {
        _uiState.update { state ->
            val remaining = state.windows.filterNot { it.appId == appId }
            val nextActive = remaining.filter { !it.isMinimized }.maxByOrNull { it.zIndex }?.appId
            state.copy(windows = remaining, activeWindowId = nextActive)
        }
    }

    fun closeAllWindows() {
        _uiState.update {
            it.copy(
                windows = emptyList(),
                recentExternalKeys = emptyList(),
                activeWindowId = null,
                isRecentsOpen = false,
                toastMessage = "Semua aplikasi & jendela ditutup",
            )
        }
        DexTaskbarAccessibilityService.clearRecentExternalApps()
    }

    // ---- Notes Mini-App ----

    fun selectNote(noteId: String) {
        _uiState.update { it.copy(selectedNoteId = noteId) }
    }

    fun createNewNote() {
        val newNote = DexNote(
            id = UUID.randomUUID().toString(),
            title = "Catatan Baru",
            content = "",
            updatedAtMillis = System.currentTimeMillis(),
        )
        _uiState.update { state ->
            val next = listOf(newNote) + state.notes
            prefs.saveNotes(next)
            state.copy(notes = next, selectedNoteId = newNote.id)
        }
    }

    fun updateNote(noteId: String, title: String, content: String) {
        _uiState.update { state ->
            val next = state.notes.map {
                if (it.id == noteId) {
                    it.copy(title = title, content = content, updatedAtMillis = System.currentTimeMillis())
                } else {
                    it
                }
            }
            prefs.saveNotes(next)
            state.copy(notes = next)
        }
    }

    fun deleteNote(noteId: String) {
        _uiState.update { state ->
            val next = state.notes.filterNot { it.id == noteId }
            prefs.saveNotes(next)
            val nextSelected = if (state.selectedNoteId == noteId) next.firstOrNull()?.id else state.selectedNoteId
            state.copy(notes = next, selectedNoteId = nextSelected)
        }
    }

    // ---- Browser Mini-App ----

    fun setBrowserUrl(url: String) {
        val normalized = when {
            url.isBlank() -> "https://www.google.com"
            url.startsWith("http://") || url.startsWith("https://") -> url
            url.contains(".") && !url.contains(" ") -> "https://$url"
            else -> "https://www.google.com/search?q=${java.net.URLEncoder.encode(url, "UTF-8")}"
        }
        _uiState.update { it.copy(browserUrl = normalized) }
    }

    fun toggleBrowserDesktopMode(enabled: Boolean? = null) {
        val target = enabled ?: !_uiState.value.browserDesktopMode
        prefs.saveBrowserDesktopMode(target)
        _uiState.update { state ->
            val adjustedUrl = when {
                target && state.browserUrl.startsWith("https://m.youtube.com") ->
                    state.browserUrl.replaceFirst("https://m.youtube.com", "https://www.youtube.com")
                !target && state.browserUrl.startsWith("https://www.youtube.com") ->
                    state.browserUrl.replaceFirst("https://www.youtube.com", "https://m.youtube.com")
                target && state.browserUrl.startsWith("https://m.facebook.com") ->
                    state.browserUrl.replaceFirst("https://m.facebook.com", "https://www.facebook.com")
                !target && state.browserUrl.startsWith("https://www.facebook.com") ->
                    state.browserUrl.replaceFirst("https://www.facebook.com", "https://m.facebook.com")
                else -> state.browserUrl
            }
            state.copy(
                browserDesktopMode = target,
                browserUrl = adjustedUrl,
                toastMessage = if (target) "Browser: Mode PC (Desktop) aktif" else "Browser: Mode Seluler aktif",
            )
        }
    }

    fun openUrlInDexBrowser(url: String, windowTitle: String? = null) {
        val z = nextZIndex++
        _uiState.update { state ->
            val existing = state.windows.firstOrNull { it.appId == BuiltInAppId.BROWSER }
            val resolvedTitle = windowTitle ?: BuiltInAppId.BROWSER.title
            val updatedWindows = if (existing != null) {
                state.windows.map {
                    if (it.appId == BuiltInAppId.BROWSER) {
                        it.copy(title = resolvedTitle, isMinimized = false, zIndex = z)
                    } else {
                        it
                    }
                }
            } else {
                val newWin = DesktopWindow(
                    appId = BuiltInAppId.BROWSER,
                    title = resolvedTitle,
                    offsetXFraction = 0.14f,
                    offsetYFraction = 0.05f,
                    widthFraction = 0.80f,
                    heightFraction = 0.84f,
                    isMinimized = false,
                    isMaximized = false,
                    zIndex = z,
                )
                state.windows + newWin
            }
            state.copy(
                browserUrl = url,
                windows = updatedWindows,
                activeWindowId = BuiltInAppId.BROWSER,
                pendingLaunchApp = null,
                isDrawerOpen = false,
                isQuickSettingsOpen = false,
                isRecentsOpen = false,
            )
        }
    }

    // ---- Settings & Quick Controls ----

    fun setWallpaper(preset: WallpaperPreset) {
        prefs.saveWallpaper(preset)
        prefs.saveWallpaperSourceType(WallpaperSourceType.PRESET)
        prefs.saveCustomWallpaperColorArgb(null)
        _uiState.update {
            it.copy(
                wallpaper = preset,
                wallpaperSourceType = WallpaperSourceType.PRESET,
                customWallpaperColorArgb = null,
            )
        }
        DexTaskbarAccessibilityService.refreshOverlayFromApp(context)
    }

    fun applyCustomImageWallpaper(uri: Uri) {
        viewModelScope.launch {
            showToast("Memproses gambar wallpaper...")
            val result = withContext(Dispatchers.IO) {
                DeviceIntegration.importCustomImageWallpaper(context, uri)
            }
            if (result != null) {
                val (path, colorArgb) = result
                prefs.saveWallpaperSourceType(WallpaperSourceType.IMAGE)
                prefs.saveCustomWallpaperPath(path)
                prefs.saveCustomWallpaperColorArgb(colorArgb)
                _uiState.update {
                    it.copy(
                        wallpaperSourceType = WallpaperSourceType.IMAGE,
                        customWallpaperPath = path,
                        customWallpaperColorArgb = colorArgb,
                        toastMessage = "Wallpaper gambar diterapkan & warna taskbar disesuaikan",
                    )
                }
                DexTaskbarAccessibilityService.refreshOverlayFromApp(context)
            } else {
                showToast("Gagal memuat file gambar wallpaper")
            }
        }
    }

    fun applyCustomVideoWallpaper(uri: Uri) {
        viewModelScope.launch {
            showToast("Menyiapkan video wallpaper...")
            val result = withContext(Dispatchers.IO) {
                DeviceIntegration.importCustomVideoWallpaper(context, uri)
            }
            if (result != null) {
                val (path, colorArgb) = result
                prefs.saveWallpaperSourceType(WallpaperSourceType.VIDEO)
                prefs.saveCustomWallpaperPath(path)
                prefs.saveCustomWallpaperColorArgb(colorArgb)
                _uiState.update {
                    it.copy(
                        wallpaperSourceType = WallpaperSourceType.VIDEO,
                        customWallpaperPath = path,
                        customWallpaperColorArgb = colorArgb,
                        toastMessage = "Video wallpaper aktif (tanpa suara & berulang)",
                    )
                }
                DexTaskbarAccessibilityService.refreshOverlayFromApp(context)
            } else {
                showToast("Video gagal dimuat (maks. 120 MB)")
            }
        }
    }

    fun resetCustomWallpaper() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                DeviceIntegration.clearCustomWallpaperFiles(context)
            }
            prefs.saveWallpaperSourceType(WallpaperSourceType.PRESET)
            prefs.saveCustomWallpaperPath(null)
            prefs.saveCustomWallpaperColorArgb(null)
            _uiState.update {
                it.copy(
                    wallpaperSourceType = WallpaperSourceType.PRESET,
                    customWallpaperPath = null,
                    customWallpaperColorArgb = null,
                    toastMessage = "Wallpaper dikembalikan ke bawaan",
                )
            }
            DexTaskbarAccessibilityService.refreshOverlayFromApp(context)
        }
    }

    fun toggleKeepAliveInBackground(enabled: Boolean? = null) {
        val target = enabled ?: !_uiState.value.keepAliveInBackground
        prefs.saveKeepAliveInBackground(target)
        _uiState.update {
            it.copy(
                keepAliveInBackground = target,
                toastMessage = if (target) {
                    "LiteDeX tetap berjalan di latar belakang saat ditutup"
                } else {
                    "LiteDeX akan berhenti saat keluar"
                },
            )
        }
    }

    fun togglePersistentTaskbar(enabled: Boolean? = null) {
        val target = enabled ?: !_uiState.value.persistentTaskbarEnabled
        prefs.savePersistentTaskbarEnabled(target)
        val a11yOn = DeviceIntegration.isAccessibilityServiceEnabled(context)
        _uiState.update {
            it.copy(
                persistentTaskbarEnabled = target,
                accessibilityServiceEnabled = a11yOn,
                toastMessage = if (target && !a11yOn) {
                    "Aktifkan LiteDeX Taskbar di Pengaturan Aksesibilitas"
                } else if (target) {
                    "Taskbar mengambang aktif di atas aplikasi lain"
                } else {
                    "Taskbar di atas aplikasi lain dinonaktifkan"
                },
            )
        }
        DexTaskbarAccessibilityService.refreshOverlayFromApp(context)
    }

    fun openAccessibilitySettings() {
        DeviceIntegration.openAccessibilitySettings(context)
    }

    fun openOverlayPermissionSettings() {
        DeviceIntegration.openOverlayPermissionSettings(context)
    }

    fun saveStorageTreeUri(uri: android.net.Uri) {
        try {
            val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (_: Exception) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (_: Exception) {
            }
        }
        val label = uri.lastPathSegment?.substringAfter(':')?.ifBlank { "Penyimpanan Internal" }
            ?: "Folder Penyimpanan"
        prefs.saveStorageTree(uri.toString(), label)
        _uiState.update {
            it.copy(
                storageTreeLabel = label,
                toastMessage = "Akses folder diberikan: $label",
            )
        }
    }

    fun toggleDarkMode(enabled: Boolean? = null) {
        val target = enabled ?: !_uiState.value.darkMode
        prefs.saveDarkMode(target)
        _uiState.update { it.copy(darkMode = target) }
        DexTaskbarAccessibilityService.refreshOverlayFromApp(context)
    }

    fun toggleRamSaverMode(enabled: Boolean? = null) {
        val target = enabled ?: !_uiState.value.ramSaverMode
        prefs.saveRamSaverMode(target)
        _uiState.update {
            it.copy(
                ramSaverMode = target,
                toastMessage = if (target) "Mode Hemat RAM aktif (Optimal untuk Oppo A3s)" else "Mode Visual Penuh aktif",
            )
        }
        refreshInstalledApps()
    }

    fun setOrientationMode(mode: OrientationMode) {
        prefs.saveOrientationMode(mode)
        _uiState.update {
            it.copy(
                orientationMode = mode,
                toastMessage = "Orientasi: ${mode.label}",
            )
        }
    }

    fun cycleOrientationMode() {
        val next = when (_uiState.value.orientationMode) {
            OrientationMode.AUTO -> OrientationMode.LANDSCAPE
            OrientationMode.LANDSCAPE -> OrientationMode.PORTRAIT
            OrientationMode.PORTRAIT -> OrientationMode.AUTO
        }
        setOrientationMode(next)
    }

    fun toggleShowDock(show: Boolean? = null) {
        val target = show ?: !_uiState.value.showDock
        prefs.saveShowDock(target)
        _uiState.update { it.copy(showDock = target) }
    }

    fun toggleShowDesktopLabels(show: Boolean? = null) {
        val target = show ?: !_uiState.value.showDesktopLabels
        prefs.saveShowDesktopLabels(target)
        _uiState.update { it.copy(showDesktopLabels = target) }
    }

    fun toggleFreeformEnabled(enabled: Boolean? = null) {
        val target = enabled ?: !_uiState.value.freeformEnabled
        prefs.saveFreeformEnabled(target)
        val info = DeviceIntegration.getFreeformSupportInfo(context)
        _uiState.update {
            it.copy(
                freeformEnabled = target,
                freeformSupport = info,
                toastMessage = if (target) {
                    if (info.isReady) {
                        "Mode Freeform aktif untuk semua aplikasi HP"
                    } else {
                        "Mode Freeform aktif • Nyalakan \"LiteDeX Freeform Windows\" di Aksesibilitas"
                    }
                } else {
                    "Mode Freeform nonaktif (buka layar penuh)"
                },
            )
        }
        com.example.service.DexFreeformAccessibilityService.refreshFromApp()
    }

    fun setFreeformPreset(preset: FreeformWindowPreset) {
        prefs.saveFreeformPreset(preset)
        val isFreeform = preset != FreeformWindowPreset.FULLSCREEN
        if (isFreeform && !_uiState.value.freeformEnabled) {
            prefs.saveFreeformEnabled(true)
        }
        _uiState.update {
            it.copy(
                freeformPreset = preset,
                freeformEnabled = if (isFreeform) true else false,
                toastMessage = "Ukuran jendela: ${preset.label}",
            )
        }
    }

    fun openDeveloperOptions() = DeviceIntegration.openDeveloperOptions(context)

    fun setVolumePercent(percent: Int) {
        DeviceIntegration.setMediaVolumePercent(context, percent)
        _uiState.update { state ->
            state.copy(
                systemStatus = state.systemStatus.copy(
                    volumePercent = percent.coerceIn(0, 100),
                    isMuted = percent <= 0,
                ),
            )
        }
    }

    fun toggleMute() {
        val status = _uiState.value.systemStatus
        if (status.isMuted || status.volumePercent == 0) {
            setVolumePercent(60)
        } else {
            setVolumePercent(0)
        }
    }

    fun toggleWifiInPlace() {
        val current = DeviceIntegration.isWifiEnabled(context)
        val toggled = DeviceIntegration.setWifiEnabledInPlace(context, !current)
        if (!toggled) {
            DeviceIntegration.openWifiPanelOrSettings(context)
        } else {
            viewModelScope.launch {
                delay(400L)
                refreshSystemStatusNow()
            }
        }
    }

    fun toggleBluetoothInPlace() {
        val current = _uiState.value.systemStatus.isBluetoothEnabled
        val toggled = DeviceIntegration.setBluetoothEnabledInPlace(context, !current)
        if (!toggled) {
            DeviceIntegration.openSystemSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS)
        } else {
            viewModelScope.launch {
                delay(500L)
                refreshSystemStatusNow()
            }
        }
    }

    fun openWifiSettings() = DeviceIntegration.openSystemSettings(context, Settings.ACTION_WIFI_SETTINGS)
    fun openBluetoothSettings() = DeviceIntegration.openSystemSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS)
    fun openMobileDataSettings() = DeviceIntegration.openInternetPanelOrSettings(context)
    fun openSoundSettings() = DeviceIntegration.openSystemSettings(context, Settings.ACTION_SOUND_SETTINGS)
    fun openSystemDisplaySettings() = DeviceIntegration.openSystemSettings(context, Settings.ACTION_DISPLAY_SETTINGS)
    fun openDefaultLauncherSettings() = DeviceIntegration.requestDefaultLauncher(context)

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun consumeToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }
}
