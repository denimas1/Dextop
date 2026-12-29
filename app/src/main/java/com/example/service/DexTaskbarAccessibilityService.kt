package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import com.example.data.DeviceIntegration
import com.example.data.DexPreferences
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
    private var collapsedPillView: TextView? = null
    private var clockView: TextView? = null
    private var batteryView: TextView? = null
    private var isCollapsed = false
    private val handler = Handler(Looper.getMainLooper())
    private val idLocale = Locale.forLanguageTag("id-ID")

    private val tickRunnable = object : Runnable {
        override fun run() {
            updateStatusText()
            handler.postDelayed(this, 30_000L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        syncOverlayState()
        handler.post(tickRunnable)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // React immediately when user switches between LiteDeX and another app
        val pkg = event?.packageName?.toString() ?: return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            isLiteDexInForeground = (pkg == packageName)
            handler.post { syncOverlayState() }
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

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics,
    ).toInt()

    private fun getCurrentTintArgb(): Int {
        val prefs = DexPreferences(this)
        return DeviceIntegration.getTaskbarTintArgb(
            preset = prefs.loadWallpaper(),
            customColorArgb = prefs.loadCustomWallpaperColorArgb(),
            darkMode = prefs.loadDarkMode(),
            alpha = 224,
        )
    }

    private fun getForegroundArgb(): Int {
        val prefs = DexPreferences(this)
        return if (prefs.loadDarkMode()) Color.rgb(244, 246, 252) else Color.rgb(24, 28, 36)
    }

    fun syncOverlayState() {
        val prefs = DexPreferences(this)
        val shouldShow = prefs.loadPersistentTaskbarEnabled() && !isLiteDexInForeground
        if (!shouldShow) {
            cleanupOverlay()
            return
        }
        val wm = windowManager ?: return
        if (isCollapsed) {
            removeViewSafely(rootBarView)
            rootBarView = null
            if (collapsedPillView == null) {
                val pill = buildCollapsedPill()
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
                styleCollapsedPill(collapsedPillView!!)
            }
        } else {
            removeViewSafely(collapsedPillView)
            collapsedPillView = null
            if (rootBarView == null) {
                val bar = buildTaskbarView()
                val params = createOverlayParams(
                    width = WindowManager.LayoutParams.MATCH_PARENT,
                    height = dp(36),
                    gravity = Gravity.BOTTOM,
                )
                try {
                    wm.addView(bar, params)
                    rootBarView = bar
                } catch (_: Exception) {
                }
            } else {
                styleTaskbarBackground(rootBarView!!)
            }
            updateStatusText()
        }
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

    private fun buildCollapsedPill(): TextView {
        return TextView(this).apply {
            text = "DeX ▲"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setOnClickListener {
                isCollapsed = false
                syncOverlayState()
            }
            styleCollapsedPill(this)
        }
    }

    private fun styleCollapsedPill(pill: TextView) {
        val tint = getCurrentTintArgb()
        val fg = getForegroundArgb()
        pill.setTextColor(fg)
        pill.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(18).toFloat()
            setColor(tint)
            setStroke(dp(1), Color.argb(60, Color.red(fg), Color.green(fg), Color.blue(fg)))
        }
    }

    private fun styleTaskbarBackground(bar: LinearLayout) {
        val tint = getCurrentTintArgb()
        val fg = getForegroundArgb()
        bar.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(tint)
        }
        for (i in 0 until bar.childCount) {
            val child = bar.getChildAt(i)
            if (child is TextView) {
                child.setTextColor(fg)
            } else if (child is LinearLayout) {
                for (j in 0 until child.childCount) {
                    val inner = child.getChildAt(j)
                    if (inner is TextView) inner.setTextColor(fg)
                }
            }
        }
    }

    private fun buildTaskbarView(): LinearLayout {
        val fg = getForegroundArgb()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), 0, dp(10), 0)
        }

        // Left: Global Android Navigation (Recents, Home Desktop, Back)
        val leftGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        leftGroup.addView(makeActionButton("III", fg, 14f) {
            performGlobalAction(GLOBAL_ACTION_RECENTS)
        })
        leftGroup.addView(makeActionButton("○", fg, 15f) {
            openLiteDexHome(openDrawer = false)
        })
        leftGroup.addView(makeActionButton("‹", fg, 20f) {
            performGlobalAction(GLOBAL_ACTION_BACK)
        })

        // Center: App Drawer + Split-Screen Desktop Mode shortcut
        val centerGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        }
        centerGroup.addView(makePillButton("⋮⋮ Apps", fg) {
            openLiteDexHome(openDrawer = true)
        })
        centerGroup.addView(makePillButton("⊞ Desktop", fg) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
            } else {
                openLiteDexHome(openDrawer = false)
            }
        })

        // Right: Battery + Clock + Collapse
        val rightGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        batteryView = TextView(this).apply {
            textSize = 10.5f
            typeface = Typeface.MONOSPACE
            setTextColor(fg)
            setPadding(dp(6), 0, dp(6), 0)
        }
        clockView = TextView(this).apply {
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(fg)
            setPadding(dp(2), 0, dp(6), 0)
        }
        val collapseBtn = makeActionButton("▾", fg, 15f) {
            isCollapsed = true
            syncOverlayState()
        }
        rightGroup.addView(batteryView)
        rightGroup.addView(clockView)
        rightGroup.addView(collapseBtn)

        root.addView(leftGroup)
        root.addView(centerGroup)
        root.addView(rightGroup)
        styleTaskbarBackground(root)
        return root
    }

    private fun makeActionButton(label: String, fg: Int, textSp: Float, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = textSp
            gravity = Gravity.CENTER
            setTextColor(fg)
            minWidth = dp(34)
            minHeight = dp(32)
            setPadding(dp(8), 0, dp(8), 0)
            setOnClickListener { onClick() }
        }
    }

    private fun makePillButton(label: String, fg: Int, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(fg)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                setColor(Color.argb(42, 255, 255, 255))
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(26),
            ).apply {
                marginStart = dp(4)
                marginEnd = dp(4)
            }
            layoutParams = lp
            setPadding(dp(10), 0, dp(10), 0)
            setOnClickListener { onClick() }
        }
    }

    private fun openLiteDexHome(openDrawer: Boolean) {
        try {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                if (openDrawer) {
                    putExtra(EXTRA_OPEN_DRAWER, true)
                }
            }
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun updateStatusText() {
        val timeText = SimpleDateFormat("HH:mm", idLocale).format(Date())
        clockView?.text = timeText
        val batteryPct = try {
            val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val lvl = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (lvl >= 0 && scale > 0) "${(lvl * 100) / scale}%" else ""
        } catch (_: Exception) {
            ""
        }
        batteryView?.text = batteryPct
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
        batteryView = null
    }

    companion object {
        const val EXTRA_OPEN_DRAWER = "litedex_open_drawer"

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
            instance?.handler?.post { instance?.syncOverlayState() }
        }
    }
}
