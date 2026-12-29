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
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.data.DeviceIntegration
import com.example.data.DexPreferences

/**
 * Separate AccessibilityService dedicated to Samsung DeX PC Window mode.
 * Adds an independent ON/OFF toggle ("LiteDeX Mode PC") inside Android System Accessibility.
 * Displays a crisp, thin 26dp DeX PC window title bar along the top of foreground apps
 * with minimize, split-screen, optional PC Web switch, and close buttons.
 * Never reads screen text content (canRetrieveWindowContent = false).
 */
class DexPcModeAccessibilityService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var titleBarView: LinearLayout? = null
    private var currentForegroundPkg: String? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        DexPreferences(this).savePcModeEnabled(true)
        syncTitleBar()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val type = event?.eventType ?: return
        if (type == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            if (!isLiteDexInForeground && !isViewHealthy(titleBarView)) {
                handler.post { syncTitleBar() }
            }
            return
        }
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (isIgnoredSystemPackage(pkg)) return
        val changed = currentForegroundPkg != pkg
        currentForegroundPkg = pkg
        isLiteDexInForeground = false
        handler.post {
            if (changed || !isViewHealthy(titleBarView)) {
                syncTitleBar(forceRebuild = changed)
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        DexPreferences(this).savePcModeEnabled(false)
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
            pkg.contains("gboard", ignoreCase = true) ||
            pkg.contains("launcher", ignoreCase = true)
    }

    private fun isViewHealthy(view: View?): Boolean {
        if (view == null) return false
        return try {
            view.windowToken != null && view.isAttachedToWindow && view.visibility == View.VISIBLE
        } catch (_: Exception) {
            false
        }
    }

    private fun syncTitleBar(forceRebuild: Boolean = false) {
        val wm = windowManager ?: return
        val prefs = DexPreferences(this)
        val activePkg = currentForegroundPkg
        val shouldShow = !isLiteDexInForeground && prefs.loadPcModeEnabled() && !activePkg.isNullOrBlank()
        if (!shouldShow) {
            cleanup()
            return
        }
        if (!forceRebuild && isViewHealthy(titleBarView)) return
        cleanup()

        val bar = buildPcTitleBar(activePkg!!)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            dp(26),
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.FILL_HORIZONTAL
            x = 0
            y = 0
        }
        try {
            wm.addView(bar, params)
            titleBarView = bar
        } catch (_: Exception) {
            titleBarView = null
        }
    }

    private fun buildPcTitleBar(pkg: String): LinearLayout {
        val prefs = DexPreferences(this)
        val dark = prefs.loadDarkMode()
        val tint = DeviceIntegration.getTaskbarTintArgb(
            preset = prefs.loadWallpaper(),
            customColorArgb = prefs.loadCustomWallpaperColorArgb(),
            darkMode = dark,
            alpha = 240,
        )
        val fg = if (dark) Color.rgb(243, 246, 252) else Color.rgb(21, 25, 34)
        val subtle = Color.argb(190, Color.red(fg), Color.green(fg), Color.blue(fg))
        val borderColor = if (dark) Color.argb(46, 255, 255, 255) else Color.argb(32, 0, 0, 0)
        val appLabel = resolveAppLabel(pkg)

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(tint)

            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), 0, dp(4), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            }

            // Back arrow (real system back!)
            row.addView(makeActionButton(DexOverlayIcons.Glyph.BACK_CHEVRON, subtle, 12, 26) {
                performGlobalAction(GLOBAL_ACTION_BACK)
            })

            // App icon
            loadAppBitmap(pkg)?.let { bmp ->
                row.addView(ImageView(context).apply {
                    setImageBitmap(bmp)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply {
                        marginStart = dp(2)
                        marginEnd = dp(6)
                    }
                })
            }

            // Clean app title (Samsung DeX Multi-Window style)
            row.addView(TextView(context).apply {
                text = appLabel
                textSize = 10.2f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(fg)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })

            // Spacer
            row.addView(View(context).apply {
                layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
            })

            // Minimize (—) to Home
            row.addView(TextView(context).apply {
                text = "—"
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(subtle)
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(24))
                setOnClickListener { performGlobalAction(GLOBAL_ACTION_HOME) }
            })

            // Split / Restore (▢)
            row.addView(makeActionButton(DexOverlayIcons.Glyph.SPLIT_DESKTOP, subtle, 12, 26) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                }
            })

            // Close (✕) to Recents
            row.addView(makeActionButton(DexOverlayIcons.Glyph.CLOSE, fg, 11, 26) {
                performGlobalAction(GLOBAL_ACTION_RECENTS)
            })

            addView(row)

            // Crisp bottom window divider hairline
            addView(View(context).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1.coerceAtLeast(dp(0.6f)))
                setBackgroundColor(borderColor)
            })
        }
    }

    private fun makeActionButton(
        glyph: DexOverlayIcons.Glyph,
        color: Int,
        iconDp: Int,
        widthDp: Int,
        onClick: () -> Unit,
    ): LinearLayout {
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(widthDp), dp(24))
            addView(ImageView(context).apply {
                setImageDrawable(DexOverlayIcons.glyph(glyph, color))
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(dp(iconDp), dp(iconDp))
            })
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
            DexOverlayIcons.roundedAppBitmap(packageManager.getApplicationIcon(pkg), dp(18).coerceAtLeast(24))
        } catch (_: Exception) {
            null
        }
    }

    private fun cleanup() {
        titleBarView?.let { v ->
            try {
                windowManager?.removeView(v)
            } catch (_: Exception) {
            }
        }
        titleBarView = null
    }

    companion object {
        @Volatile
        private var instance: DexPcModeAccessibilityService? = null

        @Volatile
        var isLiteDexInForeground: Boolean = true
            private set

        fun setLiteDexForeground(inForeground: Boolean) {
            isLiteDexInForeground = inForeground
            val svc = instance ?: return
            svc.handler.post {
                svc.syncTitleBar(forceRebuild = !inForeground)
            }
        }

        fun refreshFromApp() {
            val svc = instance ?: return
            svc.handler.post {
                svc.syncTitleBar(forceRebuild = true)
            }
        }
    }
}
