package com.example.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BuiltInAppId
import com.example.data.DesktopWebAppCatalog
import com.example.data.DeviceIntegration
import com.example.data.DrawerStyle
import com.example.data.FreeformWindowPreset
import com.example.data.InstalledApp
import com.example.ui.components.DexAppBadge
import com.example.ui.components.DexAppDrawer
import com.example.ui.components.DexAppTile
import com.example.ui.components.DexDock
import com.example.ui.components.DexLockScreen
import com.example.ui.components.DexQuickSettingsPanel
import com.example.ui.components.DexRecentsOverlay
import com.example.ui.components.DexTaskbar
import com.example.ui.components.DexWallpaper
import com.example.ui.components.DexWindowFrame
import com.example.ui.theme.DexBlue
import com.example.ui.theme.LiteDeXTheme
import com.example.ui.windows.BrowserWindowContent
import com.example.ui.windows.CalculatorWindowContent
import com.example.ui.windows.FilesWindowContent
import com.example.ui.windows.MonitorWindowContent
import com.example.ui.windows.NotesWindowContent
import com.example.ui.windows.SettingsWindowContent

@Composable
fun DexLauncherScreen(
    viewModel: DexViewModel,
    onExitToBackground: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var contextMenuApp by remember { mutableStateOf<InstalledApp?>(null) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.applyCustomImageWallpaper(uri)
        }
    }
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.applyCustomVideoWallpaper(uri)
        }
    }
    val storageFolderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            viewModel.saveStorageTreeUri(uri)
        }
    }

    LaunchedEffect(uiState.toastMessage) {
        uiState.toastMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.consumeToast()
        }
    }

    BackHandler(enabled = true) {
        val handled = viewModel.onBackPressed()
        if (!handled) {
            if (uiState.keepAliveInBackground) {
                (context as? Activity)?.moveTaskToBack(true)
            } else {
                (context as? Activity)?.finish()
            }
        }
    }

    val appLookup = remember(uiState.installedApps) {
        uiState.installedApps.associateBy { it.uniqueKey }
    }
    val desktopApps = remember(uiState.pinnedDesktopKeys, appLookup) {
        uiState.pinnedDesktopKeys.mapNotNull { appLookup[it] }
    }
    val dockApps = remember(uiState.pinnedDockKeys, appLookup) {
        uiState.pinnedDockKeys.mapNotNull { appLookup[it] }
    }
    val recentExternalApps = remember(uiState.recentExternalKeys, appLookup) {
        uiState.recentExternalKeys.mapNotNull { appLookup[it] }
    }
    val hasVisibleWindow = remember(uiState.windows) {
        uiState.windows.any { !it.isMinimized }
    }

    val taskbarBgColor = remember(
        uiState.wallpaper,
        uiState.customWallpaperColorArgb,
        uiState.darkMode,
        uiState.ramSaverMode,
    ) {
        Color(
            DeviceIntegration.getTaskbarTintArgb(
                preset = uiState.wallpaper,
                customColorArgb = uiState.customWallpaperColorArgb,
                darkMode = uiState.darkMode,
                alpha = if (uiState.ramSaverMode) 246 else 214,
            ),
        )
    }
    val panelBgColor = remember(
        uiState.wallpaper,
        uiState.customWallpaperColorArgb,
        uiState.darkMode,
        uiState.ramSaverMode,
    ) {
        Color(
            DeviceIntegration.getTaskbarTintArgb(
                preset = uiState.wallpaper,
                customColorArgb = uiState.customWallpaperColorArgb,
                darkMode = uiState.darkMode,
                alpha = if (uiState.ramSaverMode) 246 else 224,
            ),
        )
    }

    // Use authentic crisp white DeX window bodies against the wallpaper-tinted translucent taskbar
    val windowUsesDarkTheme = uiState.darkMode && !uiState.lightWindows

    LiteDeXTheme(darkTheme = uiState.darkMode) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Full-bleed silky curved DeX monitor, custom image, or muted looping video wallpaper
            DexWallpaper(
                preset = uiState.wallpaper,
                sourceType = uiState.wallpaperSourceType,
                customWallpaperPath = uiState.customWallpaperPath,
                ramSaverMode = uiState.ramSaverMode,
            )

            // Borderless Full-Screen Desktop Workspace + Slim 40dp Bottom Taskbar
            Column(modifier = Modifier.fillMaxSize()) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { viewModel.dismissOverlays() },
                        ),
                ) {
                    val density = LocalDensity.current
                    val isPortrait = maxHeight > maxWidth
                    val isCompactWidth = maxWidth < 680.dp
                    val containerWidthPx = with(density) { maxWidth.toPx() }
                    val containerHeightPx = with(density) { maxHeight.toPx() }

                    // 1. Optional User-Pinned Desktop Shortcuts (empty by default so home screen stays pure Samsung DeX!)
                    if (desktopApps.isNotEmpty()) {
                        LazyVerticalGrid(
                            columns = if (isPortrait) GridCells.Fixed(3) else GridCells.Fixed(2),
                            contentPadding = PaddingValues(
                                start = if (isPortrait) 12.dp else 10.dp,
                                top = if (isPortrait) 16.dp else 12.dp,
                                end = if (isPortrait) 12.dp else 10.dp,
                                bottom = if (isPortrait && uiState.showDock) 92.dp else 14.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(if (isPortrait) 10.dp else 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(if (isPortrait) 6.dp else 4.dp),
                            modifier = if (isPortrait) {
                                Modifier.fillMaxSize()
                            } else {
                                Modifier
                                    .width(146.dp)
                                    .fillMaxSize()
                            },
                        ) {
                            items(desktopApps, key = { it.uniqueKey }) { app ->
                                DexAppTile(
                                    app = app,
                                    showLabel = uiState.showDesktopLabels,
                                    iconSize = 38.dp,
                                    labelColor = Color.White,
                                    labelShadow = true,
                                    ramSaverMode = uiState.ramSaverMode,
                                    testTag = "desktop_app_${app.uniqueKey}",
                                    onClick = { viewModel.launchApp(app) },
                                    onLongClick = { contextMenuApp = app },
                                )
                            }
                        }
                    }

                    // 2. Centered Floating Desktop Icon Row (exact Samsung DeX Home Screen!)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = uiState.showDock && !hasVisibleWindow,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 18.dp),
                    ) {
                        DexDock(
                            apps = dockApps,
                            showLabels = uiState.showDesktopLabels,
                            ramSaverMode = uiState.ramSaverMode,
                            onAppClick = { viewModel.launchApp(it) },
                            onAppLongClick = { contextMenuApp = it },
                        )
                    }

                    // 3. Floating Draggable & Resizable DeX Windows (Reference 1 & 2 exact chrome!)
                    LiteDeXTheme(darkTheme = windowUsesDarkTheme) {
                        uiState.windows
                            .filter { !it.isMinimized }
                            .sortedBy { it.zIndex }
                            .forEach { win ->
                                DexWindowFrame(
                                    window = win,
                                    containerWidthPx = containerWidthPx,
                                    containerHeightPx = containerHeightPx,
                                    isPortrait = isPortrait,
                                    isActive = uiState.activeWindowId == win.appId,
                                    darkMode = windowUsesDarkTheme,
                                    ramSaverMode = uiState.ramSaverMode,
                                    onFocus = { viewModel.bringWindowToFront(win.appId) },
                                    onDrag = { dx, dy -> viewModel.moveWindow(win.appId, dx, dy) },
                                    onResize = { dw, dh -> viewModel.resizeWindow(win.appId, dw, dh) },
                                    onTogglePin = { viewModel.togglePinWindow(win.appId) },
                                    onToggleTranslucent = { viewModel.toggleTranslucentWindow(win.appId) },
                                    onMinimize = { viewModel.toggleMinimizeWindow(win.appId) },
                                    onToggleMaximize = { viewModel.toggleMaximizeWindow(win.appId) },
                                    onClose = { viewModel.closeWindow(win.appId) },
                                ) {
                                    when (win.appId) {
                                        BuiltInAppId.NOTES -> NotesWindowContent(
                                            notes = uiState.notes,
                                            selectedNoteId = uiState.selectedNoteId,
                                            onSelectNote = viewModel::selectNote,
                                            onCreateNote = viewModel::createNewNote,
                                            onUpdateNote = viewModel::updateNote,
                                            onDeleteNote = viewModel::deleteNote,
                                        )
                                        BuiltInAppId.FILES -> FilesWindowContent(
                                            systemStatus = uiState.systemStatus,
                                            installedAppsCount = uiState.installedApps.size,
                                        )
                                        BuiltInAppId.CALCULATOR -> CalculatorWindowContent()
                                        BuiltInAppId.BROWSER -> BrowserWindowContent(
                                            currentUrl = uiState.browserUrl,
                                            desktopMode = uiState.browserDesktopMode,
                                            onToggleDesktopMode = { viewModel.toggleBrowserDesktopMode() },
                                            onNavigate = viewModel::setBrowserUrl,
                                        )
                                        BuiltInAppId.MONITOR -> MonitorWindowContent(
                                            systemStatus = uiState.systemStatus,
                                            ramSaverMode = uiState.ramSaverMode,
                                            onToggleRamSaver = { viewModel.toggleRamSaverMode(it) },
                                            onRefresh = viewModel::refreshSystemStatusNow,
                                        )
                                        BuiltInAppId.SETTINGS -> SettingsWindowContent(
                                            uiState = uiState,
                                            onSetWallpaper = viewModel::setWallpaper,
                                            onPickImageWallpaper = {
                                                imagePickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                                )
                                            },
                                            onPickVideoWallpaper = {
                                                videoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                                )
                                            },
                                            onResetCustomWallpaper = viewModel::resetCustomWallpaper,
                                            onToggleDarkMode = { viewModel.toggleDarkMode(it) },
                                            onToggleRamSaver = { viewModel.toggleRamSaverMode(it) },
                                            onSetOrientation = viewModel::setOrientationMode,
                                            onSetDrawerStyle = viewModel::setDrawerStyle,
                                            onToggleShowDock = { viewModel.toggleShowDock(it) },
                                            onToggleShowLabels = { viewModel.toggleShowDesktopLabels(it) },
                                            onClearDesktopShortcuts = viewModel::clearDesktopShortcuts,
                                            onClearRecentApps = viewModel::clearRecentExternalApps,
                                            onCloseAllApps = viewModel::closeAllWindows,
                                            onToggleFreeform = { viewModel.toggleFreeformEnabled(it) },
                                            onSetFreeformPreset = viewModel::setFreeformPreset,
                                            onToggleKeepAlive = { viewModel.toggleKeepAliveInBackground(it) },
                                            onTogglePersistentTaskbar = { viewModel.togglePersistentTaskbar(it) },
                                            onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                                            onOpenOverlayPermission = viewModel::openOverlayPermissionSettings,
                                            onRequestStorageAccess = { storageFolderPickerLauncher.launch(null) },
                                            onOpenDeveloperOptions = viewModel::openDeveloperOptions,
                                            onSetDefaultLauncher = viewModel::openDefaultLauncherSettings,
                                        )
                                    }
                                }
                            }
                    }

                    // 4. Floating / Fullscreen App Drawer (Reference 2 & 3!)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = uiState.isDrawerOpen,
                        enter = fadeIn() + scaleIn(initialScale = 0.94f),
                        exit = fadeOut() + scaleOut(targetScale = 0.95f),
                        modifier = Modifier.zIndex(900f),
                    ) {
                        DexAppDrawer(
                            apps = uiState.installedApps,
                            isLoading = uiState.isLoadingApps,
                            drawerStyle = uiState.drawerStyle,
                            selectedTab = uiState.drawerTab,
                            searchQuery = uiState.drawerSearchQuery,
                            darkMode = uiState.darkMode,
                            ramSaverMode = uiState.ramSaverMode,
                            freeformEnabled = uiState.freeformEnabled,
                            freeformReady = uiState.freeformSupport.isReady,
                            isCompactWidth = isCompactWidth,
                            panelBgColor = panelBgColor,
                            onTabChange = viewModel::setDrawerTab,
                            onSearchChange = viewModel::setDrawerSearchQuery,
                            onToggleStyle = {
                                val next = if (uiState.drawerStyle == DrawerStyle.FLOATING) {
                                    DrawerStyle.FULLSCREEN
                                } else {
                                    DrawerStyle.FLOATING
                                }
                                viewModel.setDrawerStyle(next)
                            },
                            onToggleFreeform = { viewModel.toggleFreeformEnabled() },
                            onAppClick = { viewModel.launchApp(it) },
                            onAppLongClick = { contextMenuApp = it },
                            onLockClick = { viewModel.setLocked(true) },
                            onExitClick = onExitToBackground,
                            onRamSaverClick = { viewModel.toggleRamSaverMode() },
                            onDismiss = { viewModel.toggleDrawer(false) },
                        )
                    }

                    // 5. Glassmorphic Quick Settings Panel (Reference 4!)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = uiState.isQuickSettingsOpen,
                        enter = fadeIn() + slideInVertically { it / 5 },
                        exit = fadeOut() + slideOutVertically { it / 5 },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 10.dp, bottom = 8.dp)
                            .zIndex(950f),
                    ) {
                        DexQuickSettingsPanel(
                            darkMode = uiState.darkMode,
                            ramSaverMode = uiState.ramSaverMode,
                            freeformEnabled = uiState.freeformEnabled,
                            orientationMode = uiState.orientationMode,
                            systemStatus = uiState.systemStatus,
                            panelBgColor = panelBgColor,
                            onWifiClick = { viewModel.toggleWifiInPlace() },
                            onBluetoothClick = { viewModel.toggleBluetoothInPlace() },
                            onToggleMute = { viewModel.toggleMute() },
                            onVolumeChange = { viewModel.setVolumePercent(it) },
                            onMobileDataClick = { viewModel.openMobileDataSettings() },
                            onToggleDarkMode = { viewModel.toggleDarkMode() },
                            onCycleOrientation = { viewModel.cycleOrientationMode() },
                            onToggleRamSaver = { viewModel.toggleRamSaverMode() },
                            onToggleFreeform = { viewModel.toggleFreeformEnabled() },
                            onLockClick = { viewModel.setLocked(true) },
                            onOpenSettings = { viewModel.openBuiltInWindow(BuiltInAppId.SETTINGS) },
                            onExitClick = onExitToBackground,
                        )
                    }

                    // 6. Recents Windows Overlay
                    androidx.compose.animation.AnimatedVisibility(
                        visible = uiState.isRecentsOpen,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.zIndex(960f),
                    ) {
                        DexRecentsOverlay(
                            windows = uiState.windows,
                            recentExternalApps = recentExternalApps,
                            ramSaverMode = uiState.ramSaverMode,
                            onSelectWindow = viewModel::bringWindowToFront,
                            onCloseWindow = viewModel::closeWindow,
                            onSelectExternalApp = { viewModel.launchApp(it) },
                            onRemoveExternalApp = viewModel::removeFromRecents,
                            onCloseAll = viewModel::closeAllWindows,
                            onDismiss = { viewModel.toggleRecents(false) },
                        )
                    }
                }

                // Slim 40dp Authentic Samsung DeX Bottom Taskbar
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isCompactWidth = maxWidth < 680.dp
                    DexTaskbar(
                        isCompactWidth = isCompactWidth,
                        darkMode = uiState.darkMode,
                        ramSaverMode = uiState.ramSaverMode,
                        taskbarBgColor = taskbarBgColor,
                        systemStatus = uiState.systemStatus,
                        windows = uiState.windows,
                        pinnedDockApps = dockApps,
                        recentExternalApps = recentExternalApps,
                        activeWindowId = uiState.activeWindowId,
                        isDrawerOpen = uiState.isDrawerOpen,
                        isQuickSettingsOpen = uiState.isQuickSettingsOpen,
                        isRecentsOpen = uiState.isRecentsOpen,
                        onRecentsClick = { viewModel.toggleRecents() },
                        onHomeClick = { viewModel.onHomePressed() },
                        onBackClick = {
                            if (!viewModel.onBackPressed()) {
                                viewModel.showToast("Desktop LiteDeX siap digunakan")
                            }
                        },
                        onSearchClick = { viewModel.openDrawerWithSearch() },
                        onDrawerClick = { viewModel.toggleDrawer() },
                        onAppIconClick = { viewModel.launchApp(it) },
                        onWindowIconClick = { appId ->
                            val win = uiState.windows.firstOrNull { it.appId == appId }
                            if (win != null && !win.isMinimized && uiState.activeWindowId == appId) {
                                viewModel.toggleMinimizeWindow(appId)
                            } else {
                                viewModel.bringWindowToFront(appId)
                            }
                        },
                        onRotateClick = { viewModel.cycleOrientationMode() },
                        onQuickSettingsClick = { viewModel.toggleQuickSettings() },
                    )
                }
            }

            // Lock DeX Screen Overlay
            androidx.compose.animation.AnimatedVisibility(
                visible = uiState.isLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.zIndex(1200f),
            ) {
                DexLockScreen(
                    systemStatus = uiState.systemStatus,
                    onUnlock = { viewModel.setLocked(false) },
                )
            }

            // Sleek Samsung DeX Right-Click Popup Context Menu (replaces stock Material AlertDialog!)
            contextMenuApp?.let { app ->
                val isDesktopPinned = app.uniqueKey in uiState.pinnedDesktopKeys
                val isDockPinned = app.uniqueKey in uiState.pinnedDockKeys
                val menuBg = if (uiState.darkMode) Color(0xEC242934) else Color(0xF2F4F7FC)
                val menuFg = if (uiState.darkMode) Color(0xFFF3F6FC) else Color(0xFF151922)
                val menuBorder = if (uiState.darkMode) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f)
                val menuShape = RoundedCornerShape(16.dp)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { contextMenuApp = null },
                        )
                        .zIndex(1300f),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .width(236.dp)
                            .clip(menuShape)
                            .background(menuBg)
                            .border(0.75.dp, menuBorder, menuShape)
                            .clickable(enabled = false, onClick = {})
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            DexAppBadge(app, size = 28.dp, ramSaverMode = uiState.ramSaverMode)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.titleSmall.copy(color = menuFg, fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
                                    maxLines = 1,
                                )
                                Text(
                                    text = if (app.isBuiltIn) "Alat LiteDeX" else "Aplikasi terpasang",
                                    style = MaterialTheme.typography.labelSmall.copy(color = menuFg.copy(alpha = 0.6f), fontSize = 9.sp),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .size(height = 0.6.dp, width = 1.dp)
                                .background(menuBorder),
                        )
                        if (!app.isBuiltIn) {
                            val webEntry = DesktopWebAppCatalog.findForApp(app)
                            if (webEntry != null) {
                                ContextMenuRow(
                                    icon = Icons.Rounded.DesktopWindows,
                                    label = "Buka di Jendela DeX (Mode PC)",
                                    fg = DexBlue,
                                    onClick = {
                                        val url = if (uiState.browserDesktopMode) webEntry.desktopUrl else webEntry.mobileUrl
                                        viewModel.openUrlInDexBrowser(url, "${webEntry.label} — DeX PC")
                                        contextMenuApp = null
                                    },
                                )
                            }
                            ContextMenuRow(
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                label = "Buka Mengambang (Freeform)",
                                fg = menuFg,
                                onClick = {
                                    viewModel.launchApp(app, FreeformWindowPreset.FLOATING_MEDIUM)
                                    contextMenuApp = null
                                },
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(
                                    FreeformWindowPreset.FLOATING_SMALL to "Mini",
                                    FreeformWindowPreset.LEFT_HALF to "Kiri",
                                    FreeformWindowPreset.RIGHT_HALF to "Kanan",
                                    FreeformWindowPreset.FULLSCREEN to "Penuh",
                                ).forEach { (preset, label) ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(menuFg.copy(alpha = 0.10f))
                                            .clickable {
                                                viewModel.launchApp(app, preset)
                                                contextMenuApp = null
                                            }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = menuFg,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 9.5.sp,
                                            ),
                                        )
                                    }
                                }
                            }
                        } else {
                            ContextMenuRow(
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                label = "Buka",
                                fg = menuFg,
                                onClick = {
                                    viewModel.launchApp(app)
                                    contextMenuApp = null
                                },
                            )
                        }
                        ContextMenuRow(
                            icon = Icons.Rounded.DesktopWindows,
                            label = if (isDesktopPinned) "Hapus dari Desktop" else "Tambah ke Desktop",
                            fg = menuFg,
                            onClick = {
                                viewModel.toggleDesktopPin(app.uniqueKey)
                                contextMenuApp = null
                            },
                        )
                        ContextMenuRow(
                            icon = Icons.Rounded.PushPin,
                            label = if (isDockPinned) "Lepas dari Taskbar" else "Sematkan ke Taskbar",
                            fg = menuFg,
                            onClick = {
                                viewModel.toggleDockPin(app.uniqueKey)
                                contextMenuApp = null
                            },
                        )
                        if (!app.isBuiltIn && app.uniqueKey in uiState.recentExternalKeys) {
                            ContextMenuRow(
                                icon = Icons.Rounded.Close,
                                label = "Hapus dari Riwayat Taskbar",
                                fg = menuFg,
                                onClick = {
                                    viewModel.removeFromRecents(app.uniqueKey)
                                    contextMenuApp = null
                                },
                            )
                        }
                        ContextMenuRow(
                            icon = if (app.isBuiltIn) Icons.Rounded.Apps else Icons.Rounded.Info,
                            label = if (app.isBuiltIn) "Pengaturan DeX" else "Info aplikasi",
                            fg = menuFg,
                            onClick = {
                                viewModel.openAppInfo(app)
                                contextMenuApp = null
                            },
                        )
                        if (!app.isBuiltIn) {
                            ContextMenuRow(
                                icon = Icons.Rounded.DeleteOutline,
                                label = "Hapus Aplikasi (Uninstall)",
                                fg = Color(0xFFFF6B6B),
                                onClick = {
                                    viewModel.uninstallApp(app)
                                    contextMenuApp = null
                                },
                            )
                        }
                    }
                }
            }

            // Guided Samsung DeX Popup when OS Freeform is not enabled yet
            uiState.pendingLaunchApp?.let { pendingApp ->
                val webEntry = DesktopWebAppCatalog.findForApp(pendingApp)
                val menuBg = if (uiState.darkMode) Color(0xF0242934) else Color(0xF5F4F7FC)
                val menuFg = if (uiState.darkMode) Color(0xFFF3F6FC) else Color(0xFF151922)
                val subtle = menuFg.copy(alpha = 0.72f)
                val menuBorder = if (uiState.darkMode) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f)
                val menuShape = RoundedCornerShape(18.dp)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.42f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { viewModel.dismissPendingLaunch() },
                        )
                        .zIndex(1350f),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .width(304.dp)
                            .clip(menuShape)
                            .background(menuBg)
                            .border(0.8.dp, menuBorder, menuShape)
                            .clickable(enabled = false, onClick = {})
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            DexAppBadge(pendingApp, size = 34.dp, ramSaverMode = uiState.ramSaverMode)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pendingApp.label,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = menuFg,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                    ),
                                    maxLines = 1,
                                )
                                Text(
                                    text = "Mode Freeform belum aktif di sistem HP",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color(0xFFFFA53B),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 9.5.sp,
                                    ),
                                )
                            }
                        }

                        Text(
                            text = if (webEntry != null) {
                                "Android membatasi launcher mengubah tampilan aplikasi ${pendingApp.label}. Pilih buka di Jendela DeX (Mode PC) agar mengambang dengan taskbar, atau aktifkan kontrol Freeform lewat Aksesibilitas."
                            } else {
                                "Sistem HP ini membatasi mode jendela mengambang otomatis untuk aplikasi luar. Gunakan kontrol Freeform & Split-Screen lewat tombol Aksesibilitas di taskbar."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = subtle,
                                fontSize = 10.5.sp,
                                lineHeight = 15.sp,
                            ),
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (webEntry != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(DexBlue)
                                        .clickable {
                                            val url = if (uiState.browserDesktopMode) webEntry.desktopUrl else webEntry.mobileUrl
                                            viewModel.openUrlInDexBrowser(url, "${webEntry.label} — DeX PC")
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.DesktopWindows, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Buka di Jendela DeX (Mode PC)",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp,
                                        ),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(menuFg.copy(alpha = 0.09f))
                                    .clickable { viewModel.confirmLaunchExternalFullscreen(pendingApp) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = menuFg, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "Buka Aplikasi Asli (Layar Penuh)",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = menuFg,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 10.5.sp,
                                    ),
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFFFA53B).copy(alpha = 0.16f))
                                    .clickable {
                                    viewModel.dismissPendingLaunch()
                                    viewModel.openAccessibilitySettings()
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.Apps, contentDescription = null, tint = Color(0xFFFFA53B), modifier = Modifier.size(15.dp))
                                Text(
                                    text = "Atur Freeform di Aksesibilitas",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = Color(0xFFFFA53B),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.5.sp,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextMenuRow(
    icon: ImageVector,
    label: String,
    fg: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = fg.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(color = fg, fontWeight = FontWeight.Medium, fontSize = 11.5.sp),
        )
    }
}
