package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import com.example.data.DesktopWebAppCatalog
import com.example.data.DeviceIntegration
import com.example.data.DexPreferences
import com.example.data.FreeformWindowPreset
import com.example.data.InstalledApp
import kotlin.math.abs

/**
 * Separate AccessibilityService dedicated solely to Freeform Windows controls so users get
 * an independent On/Off toggle ("LiteDeX Freeform Windows") inside Android System Accessibility.
 * It never reads screen text content (canRetrieveWindowContent = false).
 */
class DexFreeformAccessibilityService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var handleView: LinearLayout? = null
    private var popupView: LinearLayout? = null
    private var handleParams: WindowManager.LayoutParams? = null
    private var currentForegroundPkg: String? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        DexPreferences(this).saveFreeformEnabled(true)
        syncHandleVisibility()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val type = event?.eventType ?: return
        if (type == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            if (!isLiteDexInForeground && !isViewHealthy(handleView)) {
                handler.post { syncHandleVisibility() }
            }
            return
        }
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (isIgnoredSystemPackage(pkg)) return
        currentForegroundPkg = pkg
        isLiteDexInForeground = false
        handler.post {
            if (!isViewHealthy(handleView)) {
                syncHandleVisibility()
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        DexPreferences(this).saveFreeformEnabled(false)
        cleanup()
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        instance = null
        super.onDestroy()
    }

    private fun dp(value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics,
    ).toInt()

    private fun dp(value: Int): Int = dp(value.toFloat())

    private fun isIgnoredSystemPackage(pkg: String): Boolean {
        return pkg == "com.android.systemui" ||
            pkg == "android" ||
            pkg.contains("inputmethod", ignoreCase = true) ||
            pkg.contains("keyboard", ignoreCase = true) ||
            pkg.contains("gboard", ignoreCase = true)
    }

    private fun isViewHealthy(view: View?): Boolean {
        if (view == null) return false
        return try {
            view.windowToken != null && view.isAttachedToWindow && view.visibility == View.VISIBLE
        } catch (_: Exception) {
            false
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
        }
    }

    private fun syncHandleVisibility() {
        val wm = windowManager ?: return
        val prefs = DexPreferences(this)
        if (isLiteDexInForeground || !prefs.loadFreeformEnabled()) {
            dismissPopup()
            removeViewSafely(handleView)
            handleView = null
            return
        }
        if (isViewHealthy(handleView)) return
        removeViewSafely(handleView)
        handleView = null

        val dark = prefs.loadDarkMode()
        val tint = DeviceIntegration.getTaskbarTintArgb(
            preset = prefs.loadWallpaper(),
            customColorArgb = prefs.loadCustomWallpaperColorArgb(),
            darkMode = dark,
            alpha = 232,
        )
        val fg = if (dark) Color.rgb(243, 246, 252) else Color.rgb(21, 25, 34)
        val border = if (dark) Color.argb(66, 255, 255, 255) else Color.argb(44, 0, 0, 0)

        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(9), dp(7), dp(10), dp(7))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(tint)
                setStroke(1.coerceAtLeast(dp(0.8f)), border)
            }
            addView(ImageView(context).apply {
                setImageDrawable(DexOverlayIcons.glyph(DexOverlayIcons.Glyph.FREEFORM, Color.rgb(76, 163, 255)))
                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply {
                    marginEnd = dp(5)
                }
            })
            addView(TextView(context).apply {
                text = "Freeform"
                textSize = 9.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(fg)
            })
        }

        val params = createOverlayParams(
            width = WindowManager.LayoutParams.WRAP_CONTENT,
            height = WindowManager.LayoutParams.WRAP_CONTENT,
            gravity = Gravity.TOP or Gravity.END,
        ).apply {
            x = dp(8)
            y = dp(120)
        }
        handleParams = params

        var startY = 0
        var startX = 0
        var downRawX = 0f
        var downRawY = 0f
        var moved = false
        pill.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (downRawX - ev.rawX).toInt()
                    val dy = (ev.rawY - downRawY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) {
                        moved = true
                    }
                    if (moved) {
                        params.x = (startX + dx).coerceIn(0, (resources.displayMetrics.widthPixels - dp(90)).coerceAtLeast(0))
                        params.y = (startY + dy).coerceIn(dp(24), (resources.displayMetrics.heightPixels - dp(90)).coerceAtLeast(dp(24)))
                        try {
                            wm.updateViewLayout(pill, params)
                        } catch (_: Exception) {
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        togglePopup()
                    }
                    true
                }
                else -> false
            }
        }

        try {
            wm.addView(pill, params)
            handleView = pill
        } catch (_: Exception) {
            handleView = null
        }
    }

    private fun togglePopup() {
        if (popupView != null) {
            dismissPopup()
            return
        }
        val wm = windowManager ?: return
        val popup = buildFreeformPopup().apply {
            setOnTouchListener { _, ev ->
                if (ev.action == MotionEvent.ACTION_OUTSIDE) {
                    dismissPopup()
                    true
                } else {
                    false
                }
            }
        }
        val params = createOverlayParams(
            width = dp(268).coerceAtMost((resources.displayMetrics.widthPixels - dp(16)).coerceAtLeast(dp(230))),
            height = WindowManager.LayoutParams.WRAP_CONTENT,
            gravity = Gravity.CENTER_VERTICAL or Gravity.END,
            watchOutsideTouch = true,
        ).apply {
            x = dp(10)
        }
        try {
            wm.addView(popup, params)
            popupView = popup
        } catch (_: Exception) {
            popupView = null
        }
    }

    private fun dismissPopup() {
        removeViewSafely(popupView)
        popupView = null
    }

    private fun buildFreeformPopup(): LinearLayout {
        val prefs = DexPreferences(this)
        val dark = prefs.loadDarkMode()
        val tint = DeviceIntegration.getTaskbarTintArgb(
            preset = prefs.loadWallpaper(),
            customColorArgb = prefs.loadCustomWallpaperColorArgb(),
            darkMode = dark,
            alpha = 240,
        )
        val fg = if (dark) Color.rgb(243, 246, 252) else Color.rgb(21, 25, 34)
        val subtle = Color.argb(198, Color.red(fg), Color.green(fg), Color.blue(fg))
        val accent = Color.rgb(76, 163, 255)
        val borderArgb = if (dark) Color.argb(56, 255, 255, 255) else Color.argb(38, 0, 0, 0)
        val chipBg = if (dark) Color.argb(36, 255, 255, 255) else Color.argb(22, 0, 0, 0)
        val activePkg = currentForegroundPkg
        val activeLabel = activePkg?.let { resolveAppLabel(it) } ?: "Aplikasi Aktif"

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()
                setColor(tint)
                setStroke(1.coerceAtLeast(dp(0.8f)), borderArgb)
            }

            val header = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(8) }
            }
            if (activePkg != null) {
                loadAppBitmap(activePkg)?.let { bmp ->
                    header.addView(ImageView(context).apply {
                        setImageBitmap(bmp)
                        layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(8) }
                    })
                }
            }
            val titleCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            titleCol.addView(TextView(context).apply {
                text = "Freeform • $activeLabel"
                textSize = 11.2f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(fg)
                maxLines = 1
            })
            titleCol.addView(TextView(context).apply {
                text = "Layanan Aksesibilitas Freeform terpisah"
                textSize = 8.6f
                setTextColor(subtle)
            })
            header.addView(titleCol)
            header.addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
                addView(ImageView(context).apply {
                    setImageDrawable(DexOverlayIcons.glyph(DexOverlayIcons.Glyph.CLOSE, subtle))
                    layoutParams = LinearLayout.LayoutParams(dp(12), dp(12))
                })
                setOnClickListener { dismissPopup() }
            })
            addView(header)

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
                    snapRow.addView(TextView(context).apply {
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
                            dismissPopup()
                            launchInFreeform(activePkg, preset)
                        }
                    })
                }
                addView(snapRow)
            }

            addView(makeActionRow("Layar Bagi (Split-Screen)", fg, chipBg) {
                dismissPopup()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                }
            })

            val webEntry = activePkg?.let { DesktopWebAppCatalog.findByPackage(it) }
            if (webEntry != null) {
                addView(makeActionRow("Buka ${webEntry.label} (Mode Web PC)", accent, Color.argb(42, 76, 163, 255)) {
                    dismissPopup()
                    val intent = Intent(this@DexFreeformAccessibilityService, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        putExtra(DexTaskbarAccessibilityService.EXTRA_OPEN_PC_URL, webEntry.desktopUrl)
                        putExtra(DexTaskbarAccessibilityService.EXTRA_OPEN_PC_TITLE, "${webEntry.label} — DeX PC")
                    }
                    try {
                        startActivity(intent)
                    } catch (_: Exception) {
                    }
                })
            }

            addView(makeActionRow("Hapus Semua Aplikasi", Color.rgb(255, 112, 112), Color.argb(38, 255, 92, 92)) {
                dismissPopup()
                DexTaskbarAccessibilityService.clearRecentExternalApps()
                performGlobalAction(GLOBAL_ACTION_RECENTS)
            })
        }
    }

    private fun makeActionRow(label: String, textColor: Int, bgColor: Int, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 10.3f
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

    private fun resolveAppLabel(pkg: String): String {
        return try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            pkg.substringAfterLast('.')
        }
    }

    private fun loadAppBitmap(pkg: String): Bitmap? {
        return try {
            DexOverlayIcons.roundedAppBitmap(packageManager.getApplicationIcon(pkg), dp(22).coerceAtLeast(32))
        } catch (_: Exception) {
            null
        }
    }

    private fun launchInFreeform(pkg: String, preset: FreeformWindowPreset) {
        try {
            val launchIntent = packageManager.getLaunchIntentForPackage(pkg) ?: return
            val comp = launchIntent.component
            if (comp != null) {
                val app = InstalledApp(pkg, comp.className, resolveAppLabel(pkg), icon = null)
                if (DeviceIntegration.launchInstalledApp(this, app, preset, 0)) {
                    return
                }
            }
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            startActivity(launchIntent)
        } catch (_: Exception) {
        }
    }

    private fun removeViewSafely(view: View?) {
        if (view == null) return
        try {
            windowManager?.removeView(view)
        } catch (_: Exception) {
        }
    }

    private fun cleanup() {
        dismissPopup()
        removeViewSafely(handleView)
        handleView = null
    }

    companion object {
        @Volatile
        private var instance: DexFreeformAccessibilityService? = null

        @Volatile
        var isLiteDexInForeground: Boolean = true
            private set

        fun setLiteDexForeground(inForeground: Boolean) {
            isLiteDexInForeground = inForeground
            val svc = instance ?: return
            svc.handler.post {
                svc.syncHandleVisibility()
            }
        }

        fun refreshFromApp() {
            val svc = instance ?: return
            svc.handler.post {
                svc.syncHandleVisibility()
            }
        }
    }
}
