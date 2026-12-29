package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Intent
import com.example.data.OrientationMode
import com.example.service.DexFreeformAccessibilityService
import com.example.service.DexTaskbarAccessibilityService
import com.example.ui.DexLauncherScreen
import com.example.ui.DexViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: DexViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        applyOrientationMode(viewModel.uiState.value.orientationMode)
        applyImmersiveDesktopBars()
        handleIncomingIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(uiState.orientationMode) {
                applyOrientationMode(uiState.orientationMode)
                applyImmersiveDesktopBars()
            }

            DexLauncherScreen(
                viewModel = viewModel,
                onExitToBackground = {
                    if (uiState.keepAliveInBackground) {
                        moveTaskToBack(true)
                    } else {
                        finish()
                    }
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(DexTaskbarAccessibilityService.EXTRA_OPEN_DRAWER, false)) {
            intent.removeExtra(DexTaskbarAccessibilityService.EXTRA_OPEN_DRAWER)
            viewModel.toggleDrawer(true)
        }
        if (intent.getBooleanExtra(DexTaskbarAccessibilityService.EXTRA_OPEN_SEARCH, false)) {
            intent.removeExtra(DexTaskbarAccessibilityService.EXTRA_OPEN_SEARCH)
            viewModel.openDrawerWithSearch()
        }
        if (intent.getBooleanExtra(DexTaskbarAccessibilityService.EXTRA_OPEN_QUICK_SETTINGS, false)) {
            intent.removeExtra(DexTaskbarAccessibilityService.EXTRA_OPEN_QUICK_SETTINGS)
            viewModel.toggleQuickSettings(true)
        }
        val builtInRaw = intent.getStringExtra(DexTaskbarAccessibilityService.EXTRA_OPEN_BUILTIN_ID)
        if (!builtInRaw.isNullOrBlank()) {
            intent.removeExtra(DexTaskbarAccessibilityService.EXTRA_OPEN_BUILTIN_ID)
            com.example.data.BuiltInAppId.entries.firstOrNull { it.id == builtInRaw }?.let { appId ->
                viewModel.openBuiltInWindow(appId)
            }
        }
        if (intent.getBooleanExtra(DexTaskbarAccessibilityService.EXTRA_CLOSE_ALL_WINDOWS, false)) {
            intent.removeExtra(DexTaskbarAccessibilityService.EXTRA_CLOSE_ALL_WINDOWS)
            viewModel.closeAllWindows()
        }
        val pcUrl = intent.getStringExtra(DexTaskbarAccessibilityService.EXTRA_OPEN_PC_URL)
        if (!pcUrl.isNullOrBlank()) {
            val pcTitle = intent.getStringExtra(DexTaskbarAccessibilityService.EXTRA_OPEN_PC_TITLE) ?: "DeX Browser — Mode PC"
            intent.removeExtra(DexTaskbarAccessibilityService.EXTRA_OPEN_PC_URL)
            intent.removeExtra(DexTaskbarAccessibilityService.EXTRA_OPEN_PC_TITLE)
            viewModel.openUrlInDexBrowser(pcUrl, pcTitle)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveDesktopBars()
        }
    }

    private var hasPausedOnce = false

    override fun onResume() {
        super.onResume()
        applyOrientationMode(viewModel.uiState.value.orientationMode)
        applyImmersiveDesktopBars()
        DexTaskbarAccessibilityService.setLiteDexForeground(this, true)
        DexFreeformAccessibilityService.setLiteDexForeground(true)
        viewModel.refreshSystemStatusNow()
        if (hasPausedOnce) {
            viewModel.refreshInstalledAppsIfChanged()
        }
    }

    override fun onPause() {
        super.onPause()
        hasPausedOnce = true
        DexTaskbarAccessibilityService.setLiteDexForeground(this, false)
        DexFreeformAccessibilityService.setLiteDexForeground(false)
    }

    private fun applyOrientationMode(mode: OrientationMode) {
        val target = when (mode) {
            OrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        if (requestedOrientation != target) {
            requestedOrientation = target
        }
    }

    private fun applyImmersiveDesktopBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        // Hide Android top status bar and system nav bar so it looks 100% like a real Samsung DeX monitor
        controller.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
    }
}
