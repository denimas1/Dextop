package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.example.MainActivity
import com.example.data.BuiltInAppId
import com.example.data.DeviceIntegration
import com.example.data.DexPreferences
import com.example.data.FreeformWindowPreset
import com.example.data.InstalledApp
import com.example.data.OrientationMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight AccessibilityService rendering a wallpaper-matched Samsung DeX taskbar
 * over other apps using TYPE_ACCESSIBILITY_OVERLAY (no SYSTEM_ALERT_WINDOW needed).
 * It never reads screen text content (canRetrieveWindowContent = false).
 */
class DexTaskbarAccessibilityService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var powerManager: PowerManager? = null
    private var rootBarView: LinearLayout? = null
    private var collapsedPillView: LinearLayout? = null
    private var freeformPopupView: LinearLayout? = null
    private var quickSettingsPopupView: LinearLayout? = null
    private var controlPanelPage: ControlPanelPage = ControlPanelPage.MAIN
    private var clockView: TextView? = null
    private var dateView: TextView? = null
    private var batteryTextView: TextView? = null
    private var chargingIconView: ImageView? = null
    private var wifiIconView: ImageView? = null
    private var volumeIconView: ImageView? = null
    private var recentAppsContainer: LinearLayout? = null
    private var isCollapsed = false
    private var lastIsCompact = false
    private var lastDarkMode: Boolean? = null
    private var lastTintArgb: Int? = null
    private var lastPinnedKeySignature: String = ""
    private var retryAttempts = 0
    private var lastTrayUpdateMs = 0L

    private val recentExternalPackages = mutableListOf<String>()
    private var currentForegroundPkg: String? = null
    private val appIconCache = LinkedHashMap<String, Bitmap>(10, 0.75f, true)

    private val handler = Handler(Looper.getMainLooper())
    private val idLocale = Locale.forLanguageTag("id-ID")
    private val timeFormat = SimpleDateFormat("HH:mm", idLocale)
    private val dateFormat = SimpleDateFormat("EEE, d/M", idLocale)

    private val retryRunnable = Runnable {
        if (!isLiteDexInForeground) {
            syncOverlayState(forceRebuild = true)
        }
    }

    private val watchdogRunnable = object : Runnable {
        override fun run() {
            val interactive = try {
                powerManager?.isInteractive != false
            } catch (_: Exception) {
                true
            }
            if (interactive && !isLiteDexInForeground) {
                val prefs = DexPreferences(this@DexTaskbarAccessibilityService)
                if (prefs.loadPersistentTaskbarEnabled()) {
                    val activeView: View? = if (isCollapsed) collapsedPillView else rootBarView
                    if (!isViewHealthy(activeView)) {
                        syncOverlayState(forceRebuild = true)
                    } else if (System.currentTimeMillis() - lastTrayUpdateMs >= 15_000L) {
                        updateSystemTray()
                    }
                }
            }
            handler.postDelayed(this, 3_000L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isCollapsed = false
        retryAttempts = 0
        syncOverlayState(forceRebuild = true)
        handler.removeCallbacks(watchdogRunnable)
        handler.post(watchdogRunnable)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        handler.post {
            val compactNow = isCompactScreenWidth()
            if (compactNow != lastIsCompact || !isViewHealthy(rootBarView)) {
                syncOverlayState(forceRebuild = true)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val type = event?.eventType ?: return

        if (type == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            // Re-attach quickly if an external app switch detached the overlay window
            if (!isLiteDexInForeground) {
                handler.post {
                    val activeView: View? = if (isCollapsed) collapsedPillView else rootBarView
                    if (!isViewHealthy(activeView)) {
                        syncOverlayState(forceRebuild = true)
                    }
                }
            }
            return
        }

        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        // Only MainActivity.onResume() hides the taskbar so stray closing/toast events
        // with our packageName never wrongly hide the taskbar while inside another app.
        if (pkg == packageName) return

        // Ignore transient system bars/keyboards/dialogs for icon history,
        // yet still ensure the overlay stays visible after entering another app.
        if (isIgnoredSystemPackage(pkg)) {
            if (!isLiteDexInForeground && !isViewHealthy(if (isCollapsed) collapsedPillView else rootBarView)) {
                handler.post { syncOverlayState() }
            }
            return
        }

        isLiteDexInForeground = false
        val pkgChanged = currentForegroundPkg != pkg
        currentForegroundPkg = pkg
        if (recentExternalPackages.firstOrNull() != pkg) {
            recentExternalPackages.remove(pkg)
            recentExternalPackages.add(0, pkg)
            while (recentExternalPackages.size > 3) {
                recentExternalPackages.removeAt(recentExternalPackages.lastIndex)
            }
        }
        handler.post {
            val activeView: View? = if (isCollapsed) collapsedPillView else rootBarView
            if (!isViewHealthy(activeView)) {
                syncOverlayState(forceRebuild = true)
            } else if (pkgChanged) {
                rebuildAppIconsStrip()
                updateSystemTray()
            }
            // Schedule gentle follow-up check after ColorOS app transition animation finishes
            handler.removeCallbacks(retryRunnable)
            handler.postDelayed(retryRunnable, 450L)
        }
    }

    override fun onInterrupt() = Unit

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_MODERATE) {
            appIconCache.clear()
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cleanupOverlay()
        handler.removeCallbacks(watchdogRunnable)
        handler.removeCallbacks(retryRunnable)
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanupOverlay()
        handler.removeCallbacks(watchdogRunnable)
        handler.removeCallbacks(retryRunnable)
        instance = null
        super.onDestroy()
    }

    private fun isViewHealthy(view: View?): Boolean {
        if (view == null) return false
        return try {
            view.windowToken != null && view.isAttachedToWindow && view.visibility == View.VISIBLE
        } catch (_: Exception) {
            false
        }
    }

    private fun isIgnoredSystemPackage(pkg: String): Boolean {
        return pkg == "com.android.systemui" ||
            pkg == "android" ||
            pkg.contains("inputmethod", ignoreCase = true) ||
            pkg.contains("keyboard", ignoreCase = true) ||
            pkg.contains("gboard", ignoreCase = true) ||
            pkg.contains("permissioncontroller", ignoreCase = true) ||
            pkg.contains("packageinstaller", ignoreCase = true)
    }

    private fun dp(value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics,
    ).toInt()

    private fun dp(value: Int): Int = dp(value.toFloat())

    private fun isCompactScreenWidth(): Boolean {
        val widthDp = resources.displayMetrics.widthPixels / resources.displayMetrics.density
        return widthDp < 540f
    }

    private fun getCurrentTintArgb(): Int {
        val prefs = DexPreferences(this)
        return DeviceIntegration.getTaskbarTintArgb(
            preset = prefs.loadWallpaper(),
            customColorArgb = prefs.loadCustomWallpaperColorArgb(),
            darkMode = prefs.loadDarkMode(),
            alpha = if (prefs.loadRamSaverMode()) 244 else 218,
        )
    }

    private fun isDarkMode(): Boolean = DexPreferences(this).loadDarkMode()

    private fun getForegroundArgb(dark: Boolean = isDarkMode()): Int {
        return if (dark) Color.rgb(243, 246, 252) else Color.rgb(21, 25, 34)
    }

    private fun getSubtleArgb(dark: Boolean = isDarkMode()): Int {
        val fg = getForegroundArgb(dark)
        return Color.argb(214, Color.red(fg), Color.green(fg), Color.blue(fg))
    }

    fun syncOverlayState(forceRebuild: Boolean = false) {
        val prefs = DexPreferences(this)
        val shouldShow = prefs.loadPersistentTaskbarEnabled() && !isLiteDexInForeground
        if (!shouldShow) {
            cleanupOverlay()
            return
        }
        val wm = windowManager ?: return
        val dark = prefs.loadDarkMode()
        val tint = getCurrentTintArgb()
        val compact = isCompactScreenWidth()
        val pinnedSig = prefs.loadPinnedDockKeys().joinToString(",")

        if (isCollapsed) {
            removeViewSafely(rootBarView)
            rootBarView = null
            if (!isViewHealthy(collapsedPillView) || forceRebuild || lastDarkMode != dark) {
                removeViewSafely(collapsedPillView)
                collapsedPillView = null
                val dm = resources.displayMetrics
                val estW = dp(76)
                val estH = dp(34)
                val maxX = (dm.widthPixels - estW).coerceAtLeast(0)
                val maxY = (dm.heightPixels - estH).coerceAtLeast(0)
                val savedX = prefs.loadCollapsedPillX()
                val savedY = prefs.loadCollapsedPillY()
                val initialX = if (savedX >= 0) savedX.coerceIn(0, maxX) else (maxX - dp(10)).coerceAtLeast(0)
                val initialY = if (savedY >= 0) savedY.coerceIn(0, maxY) else (maxY - dp(10)).coerceAtLeast(0)
                val params = createOverlayParams(
                    width = WindowManager.LayoutParams.WRAP_CONTENT,
                    height = WindowManager.LayoutParams.WRAP_CONTENT,
                    gravity = Gravity.TOP or Gravity.START,
                ).apply {
                    x = initialX
                    y = initialY
                }
                val pill = buildCollapsedPill(tint, dark, params)
                try {
                    wm.addView(pill, params)
                    collapsedPillView = pill
                    retryAttempts = 0
                } catch (_: Exception) {
                    collapsedPillView = null
                    scheduleRetryIfNeeded()
                }
            } else {
                styleCollapsedPill(collapsedPillView!!, tint, dark)
            }
            lastDarkMode = dark
            lastTintArgb = tint
            return
        }

        removeViewSafely(collapsedPillView)
        collapsedPillView = null

        val needsRebuild = !isViewHealthy(rootBarView) ||
            forceRebuild ||
            lastDarkMode != dark ||
            lastIsCompact != compact ||
            lastPinnedKeySignature != pinnedSig

        if (needsRebuild) {
            removeViewSafely(rootBarView)
            rootBarView = null
            val bar = buildTaskbarView(tint, dark, compact)
            val params = createOverlayParams(
                width = WindowManager.LayoutParams.MATCH_PARENT,
                height = dp(40),
                gravity = Gravity.BOTTOM or Gravity.FILL_HORIZONTAL,
            )
            try {
                wm.addView(bar, params)
                rootBarView = bar
                retryAttempts = 0
            } catch (_: Exception) {
                rootBarView = null
                scheduleRetryIfNeeded()
                return
            }
            lastIsCompact = compact
            lastDarkMode = dark
            lastTintArgb = tint
            lastPinnedKeySignature = pinnedSig
        } else if (lastTintArgb != tint) {
            rootBarView?.setBackgroundColor(tint)
            lastTintArgb = tint
        }
        rebuildAppIconsStrip()
        updateSystemTray()
    }

    private fun scheduleRetryIfNeeded() {
        if (retryAttempts < 3) {
            retryAttempts++
            handler.removeCallbacks(retryRunnable)
            handler.postDelayed(retryRunnable, 550L)
        }
    }

    private fun createOverlayParams(
        width: Int,
        height: Int,
        gravity: Int,
        watchOutsideTouch: Boolean = false,
    ): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        if (watchOutsideTouch) {
            flags = flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        }
        return WindowManager.LayoutParams(
            width,
            height,
            type,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            this.gravity = gravity
            this.x = 0
            this.y = 0
        }
    }

    private fun buildCollapsedPill(
        tint: Int,
        dark: Boolean,
        params: WindowManager.LayoutParams,
    ): LinearLayout {
        val fg = getForegroundArgb(dark)
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(11), dp(7), dp(11), dp(7))
        }
        val grid = ImageView(this).apply {
            setImageDrawable(DexOverlayIcons.glyph(DexOverlayIcons.Glyph.APPS_GRID, fg))
            layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply {
                marginEnd = dp(5)
            }
        }
        val label = TextView(this).apply {
            text = "DeX"
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(fg)
        }
        pill.addView(grid)
        pill.addView(label)
        styleCollapsedPill(pill, tint, dark)

        // Freely draggable "DeX" pill anywhere on screen; plain tap expands the taskbar
        val dragThreshold = dp(6)
        var startX = 0
        var startY = 0
        var downRawX = 0f
        var downRawY = 0f
        var moved = false
        pill.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (ev.rawX - downRawX).toInt()
                    val dy = (ev.rawY - downRawY).toInt()
                    if (!moved && (kotlin.math.abs(dx) > dragThreshold || kotlin.math.abs(dy) > dragThreshold)) {
                        moved = true
                    }
                    if (moved) {
                        val dm = resources.displayMetrics
                        val viewW = v.width.takeIf { it > 0 } ?: dp(72)
                        val viewH = v.height.takeIf { it > 0 } ?: dp(32)
                        params.x = (startX + dx).coerceIn(0, (dm.widthPixels - viewW).coerceAtLeast(0))
                        params.y = (startY + dy).coerceIn(0, (dm.heightPixels - viewH).coerceAtLeast(0))
                        try {
                            windowManager?.updateViewLayout(v, params)
                        } catch (_: Exception) {
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        DexPreferences(this@DexTaskbarAccessibilityService)
                            .saveCollapsedPillPos(params.x, params.y)
                    } else {
                        isCollapsed = false
                        syncOverlayState(forceRebuild = true)
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (moved) {
                        DexPreferences(this@DexTaskbarAccessibilityService)
                            .saveCollapsedPillPos(params.x, params.y)
                    }
                    true
                }
                else -> false
            }
        }
        return pill
    }

    private fun styleCollapsedPill(pill: LinearLayout, tint: Int, dark: Boolean) {
        val fg = getForegroundArgb(dark)
        pill.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(18).toFloat()
            setColor(tint)
            setStroke(dp(1), Color.argb(65, Color.red(fg), Color.green(fg), Color.blue(fg)))
        }
    }

    private fun buildTaskbarView(tint: Int, dark: Boolean, compact: Boolean): LinearLayout {
        val fg = getForegroundArgb(dark)
        val subtle = getSubtleArgb(dark)
        val hairlineColor = if (dark) Color.argb(42, 255, 255, 255) else Color.argb(32, 0, 0, 0)

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(tint)
        }

        // Top hairline matching authentic Samsung DeX translucent bar
        val hairline = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1.coerceAtLeast(dp(0.6f)))
            setBackgroundColor(hairlineColor)
        }
        outer.addView(hairline)

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            setPadding(dp(if (compact) 4 else 8), 0, dp(if (compact) 4 else 8), 0)
        }

        // ---- LEFT: Authentic Samsung DeX Navigation (III  ○  <) ----
        val leftGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        leftGroup.addView(makeIconButton(DexOverlayIcons.Glyph.RECENTS, subtle, 16, 30) {
            performGlobalAction(GLOBAL_ACTION_RECENTS)
        })
        leftGroup.addView(makeIconButton(DexOverlayIcons.Glyph.HOME_CIRCLE, subtle, 14, 30) {
            openLiteDexAction(ACTION_HOME)
        })
        leftGroup.addView(makeIconButton(DexOverlayIcons.Glyph.BACK_CHEVRON, subtle, 17, 30) {
            performGlobalAction(GLOBAL_ACTION_BACK)
        })

        // ---- CENTER: Search + 3x3 Apps Grid + Divider + Real App Icons ----
        val centerGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        }
        centerGroup.addView(makeIconButton(DexOverlayIcons.Glyph.SEARCH, subtle, 16, 30) {
            openLiteDexAction(ACTION_SEARCH)
        })
        centerGroup.addView(makeIconButton(DexOverlayIcons.Glyph.APPS_GRID, fg, 17, 32) {
            openLiteDexAction(ACTION_DRAWER)
        })

        // Subtle vertical divider between Apps Grid and dock apps
        val divider = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(1), dp(18)).apply {
                marginStart = dp(5)
                marginEnd = dp(5)
            }
            setBackgroundColor(Color.argb(56, Color.red(fg), Color.green(fg), Color.blue(fg)))
        }
        centerGroup.addView(divider)

        val appsStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        recentAppsContainer = appsStrip
        centerGroup.addView(appsStrip)

        // ---- RIGHT: Authentic DeX System Tray ----
        val rightGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(if (compact) 2 else 6), dp(2), dp(if (compact) 2 else 4), dp(2))
            setOnClickListener { toggleQuickSettingsPopup() }
        }

        if (!compact) {
            // Freeform & Desktop Window Mode popup (authentic DeX accessibility control)
            rightGroup.addView(makeIconButton(DexOverlayIcons.Glyph.SPLIT_DESKTOP, fg, 15, 28) {
                toggleFreeformPopup()
            })

            volumeIconView = ImageView(this).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply {
                    marginStart = dp(3)
                    marginEnd = dp(6)
                }
            }
            rightGroup.addView(volumeIconView)

            val signalView = ImageView(this).apply {
                setImageDrawable(DexOverlayIcons.glyph(DexOverlayIcons.Glyph.SIGNAL, subtle))
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply {
                    marginEnd = dp(6)
                }
            }
            rightGroup.addView(signalView)
        } else {
            // Keep Freeform & Desktop popup accessible even in narrow portrait
            rightGroup.addView(makeIconButton(DexOverlayIcons.Glyph.SPLIT_DESKTOP, fg, 14, 26) {
                toggleFreeformPopup()
            })
        }

        wifiIconView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply {
                marginEnd = dp(6)
            }
        }
        rightGroup.addView(wifiIconView)

        // Oval Battery Pill (One UI / DeX exact look!)
        val batteryPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(5), dp(1), dp(5), dp(1))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                setColor(Color.argb(38, Color.red(fg), Color.green(fg), Color.blue(fg)))
                setStroke(1.coerceAtLeast(dp(0.8f)), Color.argb(105, Color.red(fg), Color.green(fg), Color.blue(fg)))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginEnd = dp(if (compact) 4 else 6)
            }
        }
        chargingIconView = ImageView(this).apply {
            setImageDrawable(DexOverlayIcons.glyph(DexOverlayIcons.Glyph.CHARGING_BOLT, Color.rgb(67, 196, 125)))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(9), dp(9)).apply {
                marginEnd = dp(1)
            }
        }
        batteryTextView = TextView(this).apply {
            textSize = 9.2f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(fg)
            includeFontPadding = false
        }
        batteryPill.addView(chargingIconView)
        batteryPill.addView(batteryTextView)
        rightGroup.addView(batteryPill)

        // 2-line Clock & Date stack
        val timeStack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginEnd = dp(2)
            }
        }
        clockView = TextView(this).apply {
            textSize = 9.8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(fg)
            includeFontPadding = false
            gravity = Gravity.END
        }
        dateView = TextView(this).apply {
            textSize = 8.2f
            setTextColor(Color.argb(200, Color.red(fg), Color.green(fg), Color.blue(fg)))
            includeFontPadding = false
            gravity = Gravity.END
            visibility = if (compact) View.GONE else View.VISIBLE
        }
        timeStack.addView(clockView)
        timeStack.addView(dateView)
        rightGroup.addView(timeStack)

        // Subtle collapse button on far right
        rightGroup.addView(makeIconButton(DexOverlayIcons.Glyph.COLLAPSE_DOWN, subtle, 13, 22) {
            dismissFreeformPopup()
            dismissQuickSettingsPopup()
            isCollapsed = true
            syncOverlayState(forceRebuild = true)
        })

        bar.addView(leftGroup)
        bar.addView(centerGroup)
        bar.addView(rightGroup)
        outer.addView(bar)
        return outer
    }

    private fun rebuildAppIconsStrip() {
        val strip = recentAppsContainer ?: return
        strip.removeAllViews()
        val prefs = DexPreferences(this)
        val compact = isCompactScreenWidth()
        val maxPinned = if (compact) 2 else 4
        val maxRecent = if (compact) 1 else 3
        val fg = getForegroundArgb(isDarkMode())

        val builtInMap = BuiltInAppId.entries.associateBy { it.id }
        val pinnedBuiltIns = prefs.loadPinnedDockKeys()
            .mapNotNull { builtInMap[it] }
            .ifEmpty {
                listOf(BuiltInAppId.FILES, BuiltInAppId.NOTES, BuiltInAppId.CALCULATOR, BuiltInAppId.SETTINGS)
            }
            .take(maxPinned)

        pinnedBuiltIns.forEach { appId ->
            strip.addView(makeAppIconSlot(
                iconView = ImageView(this).apply {
                    setImageDrawable(DexOverlayIcons.builtInBadge(appId))
                },
                isOpen = false,
                isActive = false,
                indicatorColor = fg,
            ) {
                openLiteDexBuiltIn(appId.id)
            })
        }

        val extToShow = recentExternalPackages.take(maxRecent)
        if (extToShow.isNotEmpty()) {
            // Subtle dot divider between pinned DeX apps and open external apps
            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(3), dp(3)).apply {
                    marginStart = dp(4)
                    marginEnd = dp(4)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(95, Color.red(fg), Color.green(fg), Color.blue(fg)))
                }
            }
            strip.addView(dot)
        }

        extToShow.forEach { pkg ->
            val bitmap = loadCachedAppBitmap(pkg) ?: return@forEach
            val isActive = pkg == currentForegroundPkg
            strip.addView(makeAppIconSlot(
                iconView = ImageView(this).apply {
                    setImageBitmap(bitmap)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                },
                isOpen = true,
                isActive = isActive,
                indicatorColor = if (isActive) Color.rgb(76, 163, 255) else Color.argb(180, 255, 255, 255),
            ) {
                launchExternalPackage(pkg)
            })
        }
    }

    private fun makeAppIconSlot(
        iconView: ImageView,
        isOpen: Boolean,
        isActive: Boolean,
        indicatorColor: Int,
        onClick: () -> Unit,
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(34)).apply {
                marginStart = dp(1)
                marginEnd = dp(1)
            }
            if (isActive) {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(8).toFloat()
                    setColor(Color.argb(38, 255, 255, 255))
                }
            }
            iconView.layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
            addView(iconView)

            val barW = when {
                isActive -> dp(14)
                isOpen -> dp(5)
                else -> 0
            }
            val indicator = View(this@DexTaskbarAccessibilityService).apply {
                layoutParams = LinearLayout.LayoutParams(barW, dp(2)).apply {
                    topMargin = dp(2)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(2).toFloat()
                    setColor(indicatorColor)
                }
            }
            addView(indicator)
            setOnClickListener { onClick() }
        }
    }

    private fun makeIconButton(
        glyph: DexOverlayIcons.Glyph,
        color: Int,
        iconDp: Int,
        slotWidthDp: Int,
        onClick: () -> Unit,
    ): LinearLayout {
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(slotWidthDp), dp(34))
            val img = ImageView(this@DexTaskbarAccessibilityService).apply {
                setImageDrawable(DexOverlayIcons.glyph(glyph, color))
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(dp(iconDp), dp(iconDp))
            }
            addView(img)
            setOnClickListener { onClick() }
        }
    }

    private fun loadCachedAppBitmap(pkg: String): Bitmap? {
        appIconCache[pkg]?.let { return it }
        return try {
            val drawable = packageManager.getApplicationIcon(pkg)
            val bmp = DexOverlayIcons.roundedAppBitmap(drawable, dp(24).coerceAtLeast(36))
            if (appIconCache.size >= 10) {
                val eldest = appIconCache.entries.firstOrNull()?.key
                if (eldest != null) appIconCache.remove(eldest)
            }
            appIconCache[pkg] = bmp
            bmp
        } catch (_: Exception) {
            null
        }
    }

    private fun toggleFreeformPopup() {
        if (freeformPopupView != null) {
            dismissFreeformPopup()
            return
        }
        dismissQuickSettingsPopup()
        val wm = windowManager ?: return
        val popup = buildFreeformPopupView().apply {
            setOnTouchListener { _, ev ->
                if (ev.action == MotionEvent.ACTION_OUTSIDE) {
                    dismissFreeformPopup()
                    true
                } else {
                    false
                }
            }
        }
        val params = createOverlayParams(
            width = dp(268),
            height = WindowManager.LayoutParams.WRAP_CONTENT,
            gravity = Gravity.BOTTOM or Gravity.END,
            watchOutsideTouch = true,
        ).apply {
            x = dp(10)
            y = dp(46)
        }
        try {
            wm.addView(popup, params)
            freeformPopupView = popup
        } catch (_: Exception) {
            freeformPopupView = null
        }
    }

    private fun dismissFreeformPopup() {
        removeViewSafely(freeformPopupView)
        freeformPopupView = null
    }

    private enum class ControlPanelPage { MAIN, WIFI, BLUETOOTH, DATA }

    private fun toggleQuickSettingsPopup() {
        if (quickSettingsPopupView != null) {
            dismissQuickSettingsPopup()
            return
        }
        controlPanelPage = ControlPanelPage.MAIN
        showQuickSettingsPopup()
    }

    private fun showQuickSettingsPopup() {
        dismissFreeformPopup()
        removeViewSafely(quickSettingsPopupView)
        quickSettingsPopupView = null
        val wm = windowManager ?: return
        val popupWidth = dp(288).coerceAtMost((resources.displayMetrics.widthPixels - dp(16)).coerceAtLeast(dp(240)))
        val popup = buildQuickSettingsPopupView().apply {
            setOnTouchListener { _, ev ->
                if (ev.action == MotionEvent.ACTION_OUTSIDE) {
                    dismissQuickSettingsPopup()
                    true
                } else {
                    false
                }
            }
        }
        val params = createOverlayParams(
            width = popupWidth,
            height = WindowManager.LayoutParams.WRAP_CONTENT,
            gravity = Gravity.BOTTOM or Gravity.END,
            watchOutsideTouch = true,
        ).apply {
            x = dp(8)
            y = dp(46)
        }
        try {
            wm.addView(popup, params)
            quickSettingsPopupView = popup
        } catch (_: Exception) {
            quickSettingsPopupView = null
        }
    }

    private fun dismissQuickSettingsPopup() {
        controlPanelPage = ControlPanelPage.MAIN
        removeViewSafely(quickSettingsPopupView)
        quickSettingsPopupView = null
    }

    private fun buildSubPanelHeader(
        title: String,
        subtitle: String,
        fg: Int,
        subtle: Int,
        chipBg: Int,
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(10) }

            addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(8) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(chipBg)
                }
                addView(ImageView(context).apply {
                    setImageDrawable(DexOverlayIcons.glyph(DexOverlayIcons.Glyph.BACK_CHEVRON, fg))
                    layoutParams = LinearLayout.LayoutParams(dp(14), dp(14))
                })
                setOnClickListener {
                    controlPanelPage = ControlPanelPage.MAIN
                    showQuickSettingsPopup()
                }
            })

            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(context).apply {
                text = title
                textSize = 12.2f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(fg)
            })
            col.addView(TextView(context).apply {
                text = subtitle
                textSize = 9.0f
                setTextColor(subtle)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            addView(col)

            addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
                addView(ImageView(context).apply {
                    setImageDrawable(DexOverlayIcons.glyph(DexOverlayIcons.Glyph.CLOSE, subtle))
                    layoutParams = LinearLayout.LayoutParams(dp(12), dp(12))
                })
                setOnClickListener { dismissQuickSettingsPopup() }
            })
        }
    }

    private fun buildSubToggleRow(
        glyph: DexOverlayIcons.Glyph,
        title: String,
        subtitle: String,
        enabled: Boolean,
        fg: Int,
        subtle: Int,
        accent: Int,
        cardBg: Int,
        onClick: () -> Unit,
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(9), dp(10), dp(9))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(if (enabled) Color.argb(66, 76, 163, 255) else cardBg)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(8) }

            addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(10) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (enabled) Color.WHITE else Color.argb(38, Color.red(fg), Color.green(fg), Color.blue(fg)))
                }
                addView(ImageView(context).apply {
                    setImageDrawable(DexOverlayIcons.glyph(glyph, if (enabled) Color.rgb(24, 32, 45) else fg))
                    layoutParams = LinearLayout.LayoutParams(dp(15), dp(15))
                })
            })

            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(context).apply {
                text = title
                textSize = 11.2f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(fg)
            })
            col.addView(TextView(context).apply {
                text = subtitle
                textSize = 9.0f
                setTextColor(subtle)
                maxLines = 2
            })
            addView(col)

            // Crisp pill status switch indicator
            addView(TextView(context).apply {
                text = if (enabled) "ON" else "OFF"
                textSize = 9.2f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setPadding(dp(9), dp(4), dp(9), dp(4))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(12).toFloat()
                    setColor(if (enabled) accent else Color.argb(85, 160, 168, 180))
                }
            })

            setOnClickListener { onClick() }
        }
    }

    private fun buildQuickSettingsPopupView(): LinearLayout {
        val prefs = DexPreferences(this)
        val dark = prefs.loadDarkMode()
        val ramSaver = prefs.loadRamSaverMode()
        val freeformOn = prefs.loadFreeformEnabled()
        val orientationMode = prefs.loadOrientationMode()
        val status = DeviceIntegration.getSystemStatus(this)
        val tint = DeviceIntegration.getTaskbarTintArgb(
            preset = prefs.loadWallpaper(),
            customColorArgb = prefs.loadCustomWallpaperColorArgb(),
            darkMode = dark,
            alpha = if (ramSaver) 248 else 238,
        )
        val fg = getForegroundArgb(dark)
        val subtle = Color.argb(198, Color.red(fg), Color.green(fg), Color.blue(fg))
        val accent = Color.rgb(76, 163, 255)
        val cardBg = if (dark) Color.argb(26, 255, 255, 255) else Color.argb(16, 0, 0, 0)
        val borderArgb = if (dark) Color.argb(48, 255, 255, 255) else Color.argb(36, 0, 0, 0)
        val activeIconColor = Color.rgb(24, 32, 45)
        val inactiveCircleBg = Color.argb(38, Color.red(fg), Color.green(fg), Color.blue(fg))

        fun makeWidePill(
            glyph: DexOverlayIcons.Glyph,
            label: String,
            active: Boolean,
            onClick: () -> Unit,
        ): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(6), dp(10), dp(6))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(20).toFloat()
                    setColor(if (active) Color.argb(72, 76, 163, 255) else cardBg)
                }
                layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f)
                val badge = LinearLayout(context).apply {
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply {
                        marginEnd = dp(8)
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (active) Color.WHITE else inactiveCircleBg)
                    }
                    addView(ImageView(context).apply {
                        setImageDrawable(DexOverlayIcons.glyph(glyph, if (active) activeIconColor else fg))
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        layoutParams = LinearLayout.LayoutParams(dp(15), dp(15))
                    })
                }
                addView(badge)
                addView(TextView(context).apply {
                    text = label
                    textSize = 11.5f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(fg)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                setOnClickListener { onClick() }
            }
        }

        fun makeCircleTile(
            glyph: DexOverlayIcons.Glyph,
            label: String,
            active: Boolean,
            onClick: () -> Unit,
        ): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(2), dp(5), dp(2), dp(5))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                val circle = LinearLayout(context).apply {
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply {
                        bottomMargin = dp(4)
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (active) Color.WHITE else inactiveCircleBg)
                    }
                    addView(ImageView(context).apply {
                        setImageDrawable(DexOverlayIcons.glyph(glyph, if (active) activeIconColor else fg))
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        layoutParams = LinearLayout.LayoutParams(dp(16), dp(16))
                    })
                }
                addView(circle)
                addView(TextView(context).apply {
                    text = label
                    textSize = 9.2f
                    gravity = Gravity.CENTER
                    setTextColor(if (active) fg else subtle)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                setOnClickListener { onClick() }
            }
        }

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(tint)
                setStroke(1.coerceAtLeast(dp(0.8f)), borderArgb)
            }

            if (controlPanelPage == ControlPanelPage.WIFI) {
                val wifiOn = DeviceIntegration.isWifiEnabled(this@DexTaskbarAccessibilityService)
                val netLabel = DeviceIntegration.getWifiNetworkLabel(this@DexTaskbarAccessibilityService)
                addView(buildSubPanelHeader("Wi-Fi", netLabel, fg, subtle, cardBg))
                addView(
                    buildSubToggleRow(
                        glyph = if (wifiOn) DexOverlayIcons.Glyph.WIFI_ON else DexOverlayIcons.Glyph.WIFI_OFF,
                        title = "Wi-Fi",
                        subtitle = if (wifiOn) {
                            if (status.isWifiConnected) "Terhubung • $netLabel" else "Aktif • Mencari jaringan"
                        } else {
                            "Ketuk untuk menyalakan Wi-Fi"
                        },
                        enabled = wifiOn,
                        fg = fg,
                        subtle = subtle,
                        accent = accent,
                        cardBg = cardBg,
                    ) {
                        val toggled = DeviceIntegration.setWifiEnabledInPlace(this@DexTaskbarAccessibilityService, !wifiOn)
                        if (toggled) {
                            handler.postDelayed({
                                updateSystemTray()
                                if (quickSettingsPopupView != null) showQuickSettingsPopup()
                            }, 350L)
                        } else {
                            dismissQuickSettingsPopup()
                            DeviceIntegration.openWifiPanelOrSettings(this@DexTaskbarAccessibilityService)
                        }
                    },
                )
                addView(TextView(context).apply {
                    text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        "Android 10+ membatasi tombol Wi-Fi langsung; gunakan panel cepat di bawah untuk memilih jaringan."
                    } else {
                        "Status jaringan diperbarui langsung di sini tanpa meninggalkan aplikasi Anda."
                    }
                    textSize = 8.9f
                    setTextColor(subtle)
                    setPadding(dp(4), 0, dp(4), dp(8))
                })
                addView(makePopupActionRow(
                    label = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "Buka Panel Wi-Fi Cepat" else "Pilih Jaringan Wi-Fi Lain",
                    textColor = accent,
                    bgColor = Color.argb(38, 76, 163, 255),
                ) {
                    dismissQuickSettingsPopup()
                    DeviceIntegration.openWifiPanelOrSettings(this@DexTaskbarAccessibilityService)
                })
                return@apply
            }

            if (controlPanelPage == ControlPanelPage.BLUETOOTH) {
                val btOn = status.isBluetoothEnabled
                val paired = DeviceIntegration.getPairedBluetoothDeviceNames(this@DexTaskbarAccessibilityService)
                addView(buildSubPanelHeader("Bluetooth", if (btOn) "Aktif" else "Nonaktif", fg, subtle, cardBg))
                addView(
                    buildSubToggleRow(
                        glyph = if (btOn) DexOverlayIcons.Glyph.BLUETOOTH_ON else DexOverlayIcons.Glyph.BLUETOOTH_OFF,
                        title = "Bluetooth",
                        subtitle = if (btOn) "Terlihat & siap terhubung" else "Ketuk untuk menyalakan Bluetooth",
                        enabled = btOn,
                        fg = fg,
                        subtle = subtle,
                        accent = accent,
                        cardBg = cardBg,
                    ) {
                        val toggled = DeviceIntegration.setBluetoothEnabledInPlace(this@DexTaskbarAccessibilityService, !btOn)
                        if (toggled) {
                            handler.postDelayed({
                                if (quickSettingsPopupView != null) showQuickSettingsPopup()
                            }, 450L)
                        } else {
                            dismissQuickSettingsPopup()
                            DeviceIntegration.openSystemSettings(this@DexTaskbarAccessibilityService, Settings.ACTION_BLUETOOTH_SETTINGS)
                        }
                    },
                )
                val listCard = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(10), dp(8), dp(10), dp(8))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(14).toFloat()
                        setColor(cardBg)
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ).apply { bottomMargin = dp(8) }
                }
                listCard.addView(TextView(context).apply {
                    text = "Perangkat Tersimpan"
                    textSize = 9.2f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(subtle)
                    setPadding(0, 0, 0, dp(4))
                })
                if (paired.isEmpty()) {
                    listCard.addView(TextView(context).apply {
                        text = if (btOn) "Belum ada perangkat tersimpan" else "Nyalakan Bluetooth untuk melihat daftar perangkat"
                        textSize = 9.0f
                        setTextColor(fg)
                    })
                } else {
                    paired.forEach { name ->
                        listCard.addView(TextView(context).apply {
                            text = "• $name"
                            textSize = 9.8f
                            setTextColor(fg)
                            setPadding(0, dp(3), 0, dp(3))
                        })
                    }
                }
                addView(listCard)
                addView(makePopupActionRow("Pasangkan Perangkat Baru", accent, Color.argb(38, 76, 163, 255)) {
                    dismissQuickSettingsPopup()
                    DeviceIntegration.openSystemSettings(this@DexTaskbarAccessibilityService, Settings.ACTION_BLUETOOTH_SETTINGS)
                })
                return@apply
            }

            if (controlPanelPage == ControlPanelPage.DATA) {
                val mobileOn = status.isMobileDataAvailable
                addView(buildSubPanelHeader("Data Seluler", if (mobileOn) "Aktif" else "Tidak aktif", fg, subtle, cardBg))
                addView(
                    buildSubToggleRow(
                        glyph = DexOverlayIcons.Glyph.DATA_SWAP,
                        title = "Data Seluler",
                        subtitle = if (mobileOn) "Koneksi data seluler aktif" else "Menggunakan Wi-Fi atau offline",
                        enabled = mobileOn,
                        fg = fg,
                        subtle = subtle,
                        accent = accent,
                        cardBg = cardBg,
                    ) {
                        dismissQuickSettingsPopup()
                        DeviceIntegration.openInternetPanelOrSettings(this@DexTaskbarAccessibilityService)
                    },
                )
                addView(makePopupActionRow("Atur Kartu SIM & Data", accent, Color.argb(38, 76, 163, 255)) {
                    dismissQuickSettingsPopup()
                    DeviceIntegration.openInternetPanelOrSettings(this@DexTaskbarAccessibilityService)
                })
                return@apply
            }

            // Row 1: Wide Wi-Fi & Bluetooth pills (open dedicated in-place sub-panels!)
            val topRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(9) }
            }
            topRow.addView(
                makeWidePill(
                    glyph = if (status.isWifiConnected) DexOverlayIcons.Glyph.WIFI_ON else DexOverlayIcons.Glyph.WIFI_OFF,
                    label = "Wi-Fi",
                    active = status.isWifiConnected || DeviceIntegration.isWifiEnabled(this@DexTaskbarAccessibilityService),
                ) {
                    controlPanelPage = ControlPanelPage.WIFI
                    showQuickSettingsPopup()
                }.apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
                },
            )
            topRow.addView(
                makeWidePill(
                    glyph = if (status.isBluetoothEnabled) DexOverlayIcons.Glyph.BLUETOOTH_ON else DexOverlayIcons.Glyph.BLUETOOTH_OFF,
                    label = "Bluetooth",
                    active = status.isBluetoothEnabled,
                ) {
                    controlPanelPage = ControlPanelPage.BLUETOOTH
                    showQuickSettingsPopup()
                },
            )
            addView(topRow)

            // Middle 2x4 rounded circular quick-toggles cluster
            val gridCard = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(6), dp(8), dp(6), dp(8))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(16).toFloat()
                    setColor(cardBg)
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(9) }
            }

            val row1 = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(4) }
            }
            row1.addView(
                makeCircleTile(
                    glyph = if (status.isMuted) DexOverlayIcons.Glyph.VOLUME_MUTED else DexOverlayIcons.Glyph.VOLUME_ON,
                    label = "Suara",
                    active = !status.isMuted,
                ) {
                    val nextVol = if (status.isMuted || status.volumePercent == 0) 60 else 0
                    DeviceIntegration.setMediaVolumePercent(this@DexTaskbarAccessibilityService, nextVol)
                    updateSystemTray()
                    showQuickSettingsPopup()
                },
            )
            row1.addView(
                makeCircleTile(
                    glyph = DexOverlayIcons.Glyph.DATA_SWAP,
                    label = "Data",
                    active = status.isMobileDataAvailable,
                ) {
                    controlPanelPage = ControlPanelPage.DATA
                    showQuickSettingsPopup()
                },
            )
            row1.addView(
                makeCircleTile(
                    glyph = if (dark) DexOverlayIcons.Glyph.DARK_MODE else DexOverlayIcons.Glyph.LIGHT_MODE,
                    label = "Gelap",
                    active = dark,
                ) {
                    prefs.saveDarkMode(!dark)
                    syncOverlayState(forceRebuild = true)
                    showQuickSettingsPopup()
                },
            )
            row1.addView(
                makeCircleTile(
                    glyph = DexOverlayIcons.Glyph.ROTATE,
                    label = orientationMode.label.substringBefore(" "),
                    active = orientationMode != OrientationMode.PORTRAIT,
                ) {
                    val next = when (orientationMode) {
                        OrientationMode.LANDSCAPE -> OrientationMode.AUTO
                        OrientationMode.AUTO -> OrientationMode.PORTRAIT
                        OrientationMode.PORTRAIT -> OrientationMode.LANDSCAPE
                    }
                    prefs.saveOrientationMode(next)
                    showQuickSettingsPopup()
                },
            )
            gridCard.addView(row1)

            val row2 = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                )
            }
            row2.addView(
                makeCircleTile(
                    glyph = DexOverlayIcons.Glyph.RAM_SAVER,
                    label = "Hemat RAM",
                    active = ramSaver,
                ) {
                    prefs.saveRamSaverMode(!ramSaver)
                    syncOverlayState(forceRebuild = true)
                    showQuickSettingsPopup()
                },
            )
            row2.addView(
                makeCircleTile(
                    glyph = DexOverlayIcons.Glyph.FREEFORM,
                    label = "Freeform",
                    active = freeformOn,
                ) {
                    prefs.saveFreeformEnabled(!freeformOn)
                    showQuickSettingsPopup()
                },
            )
            row2.addView(
                makeCircleTile(
                    glyph = DexOverlayIcons.Glyph.SPLIT_DESKTOP,
                    label = "Jendela",
                    active = false,
                ) {
                    toggleFreeformPopup()
                },
            )
            row2.addView(
                makeCircleTile(
                    glyph = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        DexOverlayIcons.Glyph.LOCK
                    } else {
                        DexOverlayIcons.Glyph.NOTIFICATIONS
                    },
                    label = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) "Kunci" else "Notif",
                    active = false,
                ) {
                    dismissQuickSettingsPopup()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                    } else {
                        performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
                    }
                },
            )
            gridCard.addView(row2)
            addView(gridCard)

            // Volume slider pill
            val volPctLabel = TextView(context).apply {
                text = "${status.volumePercent}%"
                textSize = 9.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(subtle)
                layoutParams = LinearLayout.LayoutParams(dp(30), LinearLayout.LayoutParams.WRAP_CONTENT)
                gravity = Gravity.END
            }
            val volIcon = ImageView(context).apply {
                setImageDrawable(
                    DexOverlayIcons.glyph(
                        if (status.isMuted) DexOverlayIcons.Glyph.VOLUME_MUTED else DexOverlayIcons.Glyph.VOLUME_ON,
                        fg,
                    ),
                )
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply {
                    marginEnd = dp(4)
                }
            }
            val seekBar = SeekBar(context).apply {
                max = 100
                progress = status.volumePercent
                thumbTintList = ColorStateList.valueOf(Color.WHITE)
                progressTintList = ColorStateList.valueOf(if (dark) Color.WHITE else accent)
                progressBackgroundTintList = ColorStateList.valueOf(Color.argb(60, Color.red(fg), Color.green(fg), Color.blue(fg)))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                        if (fromUser) {
                            DeviceIntegration.setMediaVolumePercent(this@DexTaskbarAccessibilityService, progress)
                            volPctLabel.text = "$progress%"
                            volIcon.setImageDrawable(
                                DexOverlayIcons.glyph(
                                    if (progress == 0) DexOverlayIcons.Glyph.VOLUME_MUTED else DexOverlayIcons.Glyph.VOLUME_ON,
                                    fg,
                                ),
                            )
                            updateSystemTray()
                        }
                    }

                    override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                    override fun onStopTrackingTouch(sb: SeekBar?) = Unit
                })
            }
            val volRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), 0, dp(12), 0)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(18).toFloat()
                    setColor(cardBg)
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(34),
                ).apply { bottomMargin = dp(9) }
                addView(volIcon)
                addView(seekBar)
                addView(volPctLabel)
            }
            addView(volRow)

            // Bottom device/battery pill + explicit close button (never jumps into LiteDeX)
            val footerRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), 0, dp(6), 0)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(18).toFloat()
                    setColor(cardBg)
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(34),
                )
            }
            footerRow.addView(TextView(context).apply {
                text = "Output media • ${status.deviceModel}"
                textSize = 9.6f
                setTextColor(Color.argb(220, Color.red(fg), Color.green(fg), Color.blue(fg)))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            footerRow.addView(TextView(context).apply {
                text = "${status.batteryPercent}%"
                textSize = 9.8f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(accent)
                setPadding(dp(6), 0, dp(6), 0)
            })
            footerRow.addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
                addView(ImageView(context).apply {
                    setImageDrawable(DexOverlayIcons.glyph(DexOverlayIcons.Glyph.CLOSE, subtle))
                    layoutParams = LinearLayout.LayoutParams(dp(12), dp(12))
                })
                setOnClickListener { dismissQuickSettingsPopup() }
            })
            addView(footerRow)
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        return try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            pkg.substringAfterLast('.')
        }
    }

    private fun buildFreeformPopupView(): LinearLayout {
        val dark = isDarkMode()
        val tint = DeviceIntegration.getTaskbarTintArgb(
            preset = DexPreferences(this).loadWallpaper(),
            customColorArgb = DexPreferences(this).loadCustomWallpaperColorArgb(),
            darkMode = dark,
            alpha = 238,
        )
        val fg = getForegroundArgb(dark)
        val subtle = getSubtleArgb(dark)
        val accent = Color.rgb(76, 163, 255)
        val borderArgb = if (dark) Color.argb(56, 255, 255, 255) else Color.argb(38, 0, 0, 0)
        val chipBg = if (dark) Color.argb(38, 255, 255, 255) else Color.argb(22, 0, 0, 0)
        val activePkg = currentForegroundPkg ?: recentExternalPackages.firstOrNull()
        val activeLabel = activePkg?.let { resolveAppLabel(it) } ?: "Aplikasi Aktif"

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(tint)
                setStroke(1.coerceAtLeast(dp(0.8f)), borderArgb)
            }

            // Header with app icon, title & close button
            val header = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(8) }
            }
            if (activePkg != null) {
                loadCachedAppBitmap(activePkg)?.let { bmp ->
                    header.addView(ImageView(context).apply {
                        setImageBitmap(bmp)
                        layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply {
                            marginEnd = dp(8)
                        }
                    })
                }
            }
            val titleCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            titleCol.addView(TextView(context).apply {
                text = "Freeform DeX • $activeLabel"
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(fg)
                maxLines = 1
            })
            titleCol.addView(TextView(context).apply {
                text = "Kontrol jendela mengambang via Aksesibilitas"
                textSize = 8.8f
                setTextColor(subtle)
            })
            header.addView(titleCol)
            header.addView(TextView(context).apply {
                text = "✕"
                textSize = 13f
                setTextColor(subtle)
                setPadding(dp(8), dp(2), dp(4), dp(2))
                setOnClickListener { dismissFreeformPopup() }
            })
            addView(header)

            // Freeform snap size buttons (Mini, Kiri, Kanan, Sedang)
            if (activePkg != null) {
                val snapRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ).apply { bottomMargin = dp(8) }
                }
                listOf(
                    FreeformWindowPreset.FLOATING_SMALL to "Mini",
                    FreeformWindowPreset.LEFT_HALF to "Kiri",
                    FreeformWindowPreset.RIGHT_HALF to "Kanan",
                    FreeformWindowPreset.FLOATING_MEDIUM to "Sedang",
                ).forEachIndexed { idx, (preset, label) ->
                    val btn = TextView(context).apply {
                        text = label
                        textSize = 10f
                        typeface = Typeface.DEFAULT_BOLD
                        gravity = Gravity.CENTER
                        setTextColor(if (preset == FreeformWindowPreset.FLOATING_MEDIUM) Color.WHITE else fg)
                        setPadding(0, dp(8), 0, dp(8))
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = dp(10).toFloat()
                            setColor(if (preset == FreeformWindowPreset.FLOATING_MEDIUM) accent else chipBg)
                        }
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (idx > 0) marginStart = dp(4)
                        }
                        setOnClickListener {
                            dismissFreeformPopup()
                            launchExternalPackage(activePkg, preset)
                        }
                    }
                    snapRow.addView(btn)
                }
                addView(snapRow)
            }

            // Split-Screen button
            addView(makePopupActionRow("Layar Bagi (Split-Screen)", fg, chipBg) {
                dismissFreeformPopup()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                }
            })

            // Hapus Semua Aplikasi (clears taskbar history, LiteDeX windows, & opens Recents)
            addView(makePopupActionRow("Hapus Semua Aplikasi", Color.rgb(255, 112, 112), Color.argb(38, 255, 92, 92)) {
                dismissFreeformPopup()
                recentExternalPackages.clear()
                currentForegroundPkg = null
                rebuildAppIconsStrip()
                sendCloseAllToLiteDex()
                performGlobalAction(GLOBAL_ACTION_RECENTS)
            })
        }
    }

    private fun makePopupActionRow(label: String, textColor: Int, bgColor: Int, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(textColor)
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(10).toFloat()
                setColor(bgColor)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(5) }
            setOnClickListener { onClick() }
        }
    }

    private fun launchExternalPackage(pkg: String, overridePreset: FreeformWindowPreset? = null) {
        try {
            val prefs = DexPreferences(this)
            val launchIntent = packageManager.getLaunchIntentForPackage(pkg) ?: return
            val comp = launchIntent.component
            if (comp != null && (overridePreset != null || prefs.loadFreeformEnabled())) {
                val app = InstalledApp(
                    packageName = pkg,
                    activityName = comp.className,
                    label = resolveAppLabel(pkg),
                    icon = null,
                )
                val preset = overridePreset
                    ?: prefs.loadFreeformPreset().takeIf { it != FreeformWindowPreset.FULLSCREEN }
                    ?: FreeformWindowPreset.FLOATING_MEDIUM
                if (DeviceIntegration.launchInstalledApp(this, app, preset, 0)) {
                    return
                }
            }
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            startActivity(launchIntent)
        } catch (_: Exception) {
        }
    }

    private fun sendCloseAllToLiteDex() {
        try {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_CLOSE_ALL_WINDOWS, true)
            }
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun openLiteDexAction(action: String) {
        dismissFreeformPopup()
        dismissQuickSettingsPopup()
        try {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                when (action) {
                    ACTION_DRAWER -> putExtra(EXTRA_OPEN_DRAWER, true)
                    ACTION_SEARCH -> putExtra(EXTRA_OPEN_SEARCH, true)
                }
            }
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun openLiteDexBuiltIn(builtInId: String) {
        dismissFreeformPopup()
        dismissQuickSettingsPopup()
        try {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_OPEN_BUILTIN_ID, builtInId)
            }
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun updateSystemTray() {
        lastTrayUpdateMs = System.currentTimeMillis()
        val now = Date()
        clockView?.text = timeFormat.format(now)
        dateView?.text = dateFormat.format(now)

        val batteryIntent = try {
            registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Exception) {
            null
        }
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        batteryTextView?.text = if (pct >= 0) "$pct" else "--"
        chargingIconView?.visibility = if (charging) View.VISIBLE else View.GONE

        val subtle = getSubtleArgb(isDarkMode())
        val wifiConnected = isWifiConnected()
        wifiIconView?.setImageDrawable(
            DexOverlayIcons.glyph(
                if (wifiConnected) DexOverlayIcons.Glyph.WIFI_ON else DexOverlayIcons.Glyph.WIFI_OFF,
                subtle,
            ),
        )
        val muted = isMediaMuted()
        volumeIconView?.setImageDrawable(
            DexOverlayIcons.glyph(
                if (muted) DexOverlayIcons.Glyph.VOLUME_MUTED else DexOverlayIcons.Glyph.VOLUME_ON,
                subtle,
            ),
        )
    }

    private fun isWifiConnected(): Boolean {
        return try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val net = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(net) ?: return false
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            } else {
                @Suppress("DEPRECATION")
                cm.getNetworkInfo(ConnectivityManager.TYPE_WIFI)?.isConnected == true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun isMediaMuted(): Boolean {
        return try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
        } catch (_: Exception) {
            false
        }
    }

    private fun removeViewSafely(view: View?) {
        if (view == null) return
        try {
            windowManager?.removeView(view)
        } catch (_: Exception) {
        }
    }

    private fun cleanupOverlay() {
        removeViewSafely(quickSettingsPopupView)
        removeViewSafely(freeformPopupView)
        removeViewSafely(rootBarView)
        removeViewSafely(collapsedPillView)
        quickSettingsPopupView = null
        freeformPopupView = null
        rootBarView = null
        collapsedPillView = null
        clockView = null
        dateView = null
        batteryTextView = null
        chargingIconView = null
        wifiIconView = null
        volumeIconView = null
        recentAppsContainer = null
    }

    companion object {
        const val EXTRA_OPEN_DRAWER = "litedex_open_drawer"
        const val EXTRA_OPEN_SEARCH = "litedex_open_search"
        const val EXTRA_OPEN_QUICK_SETTINGS = "litedex_open_quick_settings"
        const val EXTRA_OPEN_BUILTIN_ID = "litedex_open_builtin_id"
        const val EXTRA_CLOSE_ALL_WINDOWS = "litedex_close_all_windows"

        private const val ACTION_HOME = "home"
        private const val ACTION_DRAWER = "drawer"
        private const val ACTION_SEARCH = "search"

        @Volatile
        private var instance: DexTaskbarAccessibilityService? = null

        @Volatile
        var isLiteDexInForeground: Boolean = true
            private set

        fun setLiteDexForeground(context: Context, inForeground: Boolean) {
            isLiteDexInForeground = inForeground
            val svc = instance ?: return
            svc.handler.post {
                if (!inForeground) {
                    svc.retryAttempts = 0
                    svc.syncOverlayState(forceRebuild = true)
                    svc.handler.removeCallbacks(svc.retryRunnable)
                    svc.handler.postDelayed(svc.retryRunnable, 350L)
                } else {
                    svc.dismissQuickSettingsPopup()
                    svc.dismissFreeformPopup()
                    svc.handler.removeCallbacks(svc.retryRunnable)
                    svc.syncOverlayState(forceRebuild = false)
                }
            }
        }

        fun clearRecentExternalApps() {
            val svc = instance ?: return
            svc.handler.post {
                svc.recentExternalPackages.clear()
                svc.currentForegroundPkg = null
                svc.rebuildAppIconsStrip()
            }
        }

        fun refreshOverlayFromApp(context: Context) {
            val svc = instance ?: return
            svc.handler.post {
                svc.isCollapsed = false
                svc.dismissQuickSettingsPopup()
                svc.dismissFreeformPopup()
                svc.syncOverlayState(forceRebuild = true)
            }
        }
    }
}
