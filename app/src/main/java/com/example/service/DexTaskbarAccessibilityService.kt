package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import com.example.data.BuiltInAppId
import com.example.data.DeviceIntegration
import com.example.data.DexPreferences
import com.example.data.FreeformWindowPreset
import com.example.data.InstalledApp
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
    private var rootBarView: LinearLayout? = null
    private var collapsedPillView: LinearLayout? = null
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

    private val recentExternalPackages = mutableListOf<String>()
    private var currentForegroundPkg: String? = null
    private val appIconCache = LinkedHashMap<String, Bitmap>(12, 0.75f, true)

    private val handler = Handler(Looper.getMainLooper())
    private val idLocale = Locale.forLanguageTag("id-ID")

    private val tickRunnable = object : Runnable {
        override fun run() {
            updateSystemTray()
            handler.postDelayed(this, 20_000L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        syncOverlayState(forceRebuild = true)
        handler.post(tickRunnable)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        handler.post {
            val compactNow = isCompactScreenWidth()
            if (compactNow != lastIsCompact) {
                syncOverlayState(forceRebuild = true)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val wasLiteDex = isLiteDexInForeground
        val isNowLiteDex = (pkg == packageName)

        if (isNowLiteDex) {
            isLiteDexInForeground = true
            handler.post { syncOverlayState() }
            return
        }

        // Ignore transient system overlays/keyboards so taskbar icon tracking stays clean
        if (isIgnoredSystemPackage(pkg)) {
            if (wasLiteDex) {
                isLiteDexInForeground = false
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
            if (rootBarView == null) {
                syncOverlayState()
            } else if (pkgChanged) {
                rebuildAppIconsStrip()
                updateSystemTray()
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        cleanupOverlay()
        handler.removeCallbacks(tickRunnable)
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanupOverlay()
        handler.removeCallbacks(tickRunnable)
        instance = null
        super.onDestroy()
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
            if (collapsedPillView == null || forceRebuild || lastDarkMode != dark) {
                removeViewSafely(collapsedPillView)
                val pill = buildCollapsedPill(tint, dark)
                val params = createOverlayParams(
                    width = WindowManager.LayoutParams.WRAP_CONTENT,
                    height = WindowManager.LayoutParams.WRAP_CONTENT,
                    gravity = Gravity.BOTTOM or Gravity.END,
                ).apply {
                    x = dp(10)
                    y = dp(10)
                }
                try {
                    wm.addView(pill, params)
                    collapsedPillView = pill
                } catch (_: Exception) {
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

        val needsRebuild = rootBarView == null ||
            forceRebuild ||
            lastDarkMode != dark ||
            lastIsCompact != compact ||
            lastPinnedKeySignature != pinnedSig

        if (needsRebuild) {
            removeViewSafely(rootBarView)
            val bar = buildTaskbarView(tint, dark, compact)
            val params = createOverlayParams(
                width = WindowManager.LayoutParams.MATCH_PARENT,
                height = dp(40),
                gravity = Gravity.BOTTOM,
            )
            try {
                wm.addView(bar, params)
                rootBarView = bar
            } catch (_: Exception) {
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

    private fun createOverlayParams(width: Int, height: Int, gravity: Int): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        return WindowManager.LayoutParams(
            width,
            height,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            this.gravity = gravity
        }
    }

    private fun buildCollapsedPill(tint: Int, dark: Boolean): LinearLayout {
        val fg = getForegroundArgb(dark)
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(11), dp(6), dp(11), dp(6))
            setOnClickListener {
                isCollapsed = false
                syncOverlayState(forceRebuild = true)
            }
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
            setOnClickListener { openLiteDexAction(ACTION_QUICK_SETTINGS) }
        }

        if (!compact) {
            // Desktop / Split-Screen shortcut icon
            rightGroup.addView(makeIconButton(DexOverlayIcons.Glyph.SPLIT_DESKTOP, subtle, 15, 26) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                } else {
                    openLiteDexAction(ACTION_HOME)
                }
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
            // Keep compact Split/Desktop icon accessible even in portrait
            rightGroup.addView(makeIconButton(DexOverlayIcons.Glyph.SPLIT_DESKTOP, subtle, 14, 24) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                }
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
                listOf(BuiltInAppId.FILES, BuiltInAppId.BROWSER, BuiltInAppId.NOTES, BuiltInAppId.SETTINGS)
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
            if (appIconCache.size >= 12) {
                val eldest = appIconCache.entries.firstOrNull()?.key
                if (eldest != null) appIconCache.remove(eldest)
            }
            appIconCache[pkg] = bmp
            bmp
        } catch (_: Exception) {
            null
        }
    }

    private fun launchExternalPackage(pkg: String) {
        try {
            val prefs = DexPreferences(this)
            val launchIntent = packageManager.getLaunchIntentForPackage(pkg) ?: return
            val comp = launchIntent.component
            if (comp != null && prefs.loadFreeformEnabled()) {
                val app = InstalledApp(
                    packageName = pkg,
                    activityName = comp.className,
                    label = pkg,
                    icon = null,
                )
                val preset = prefs.loadFreeformPreset().takeIf { it != FreeformWindowPreset.FULLSCREEN }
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

    private fun openLiteDexAction(action: String) {
        try {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                when (action) {
                    ACTION_DRAWER -> putExtra(EXTRA_OPEN_DRAWER, true)
                    ACTION_SEARCH -> putExtra(EXTRA_OPEN_SEARCH, true)
                    ACTION_QUICK_SETTINGS -> putExtra(EXTRA_OPEN_QUICK_SETTINGS, true)
                }
            }
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun openLiteDexBuiltIn(builtInId: String) {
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
        val now = Date()
        clockView?.text = SimpleDateFormat("HH:mm", idLocale).format(now)
        dateView?.text = SimpleDateFormat("EEE, d/M", idLocale).format(now)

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
        removeViewSafely(rootBarView)
        removeViewSafely(collapsedPillView)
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

        private const val ACTION_HOME = "home"
        private const val ACTION_DRAWER = "drawer"
        private const val ACTION_SEARCH = "search"
        private const val ACTION_QUICK_SETTINGS = "quick_settings"

        @Volatile
        private var instance: DexTaskbarAccessibilityService? = null

        @Volatile
        var isLiteDexInForeground: Boolean = true
            private set

        fun setLiteDexForeground(context: Context, inForeground: Boolean) {
            isLiteDexInForeground = inForeground
            instance?.handler?.post { instance?.syncOverlayState() }
        }

        fun refreshOverlayFromApp(context: Context) {
            instance?.handler?.post { instance?.syncOverlayState(forceRebuild = true) }
        }
    }
}
