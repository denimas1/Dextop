package com.example.data

import android.app.ActivityManager
import android.app.role.RoleManager
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DeviceIntegration {

    private val idLocale = Locale.forLanguageTag("id-ID")

    fun loadInstalledApps(context: Context, iconSizePx: Int = 96): List<InstalledApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        } catch (_: Exception) {
            emptyList()
        }

        val myPkg = context.packageName
        return resolveInfos
            .asSequence()
            .filter { it.activityInfo != null && it.activityInfo.packageName != myPkg }
            .mapNotNull { info ->
                try {
                    val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank {
                        info.activityInfo.packageName
                    }
                    val iconDrawable = info.loadIcon(pm)
                    val bitmap = drawableToBitmap(iconDrawable, iconSizePx)
                    InstalledApp(
                        packageName = info.activityInfo.packageName,
                        activityName = info.activityInfo.name,
                        label = label,
                        icon = bitmap?.asImageBitmap(),
                        isBuiltIn = false,
                    )
                } catch (_: Exception) {
                    null
                }
            }
            .distinctBy { it.uniqueKey }
            .sortedBy { it.label.lowercase(idLocale) }
            .toList()
    }

    private fun drawableToBitmap(drawable: Drawable, targetSizePx: Int): Bitmap? {
        return try {
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                Bitmap.createScaledBitmap(drawable.bitmap, targetSizePx, targetSizePx, true)
            } else {
                val bitmap = Bitmap.createBitmap(
                    targetSizePx,
                    targetSizePx,
                    Bitmap.Config.ARGB_8888,
                )
                val canvas = Canvas(bitmap)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                bitmap
            }
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private const val WINDOWING_MODE_FREEFORM = 5

    fun getFreeformSupportInfo(context: Context): FreeformSupportInfo {
        val hasFeature = try {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)
        } catch (_: Exception) {
            false
        }
        val devFreeform = try {
            Settings.Global.getInt(context.contentResolver, "enable_freeform_support", 0) != 0
        } catch (_: Exception) {
            false
        }
        val forceResizable = try {
            Settings.Global.getInt(context.contentResolver, "force_resizable_activities", 0) != 0
        } catch (_: Exception) {
            false
        }
        val (wPx, hPx) = getScreenSizePx(context)
        return FreeformSupportInfo(
            hasSystemFeature = hasFeature,
            developerFreeformEnabled = devFreeform,
            forceResizableEnabled = forceResizable,
            screenWidthPx = wPx,
            screenHeightPx = hPx,
        )
    }

    private fun getScreenSizePx(context: Context): Pair<Int, Int> {
        return try {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bounds = wm.currentWindowMetrics.bounds
                bounds.width() to bounds.height()
            } else {
                val dm = android.util.DisplayMetrics()
                @Suppress("DEPRECATION")
                wm.defaultDisplay.getRealMetrics(dm)
                dm.widthPixels to dm.heightPixels
            }
        } catch (_: Exception) {
            val dm = context.resources.displayMetrics
            dm.widthPixels to dm.heightPixels
        }
    }

    fun computeFreeformBounds(
        context: Context,
        preset: FreeformWindowPreset,
        cascadeIndex: Int = 0,
    ): android.graphics.Rect? {
        if (preset == FreeformWindowPreset.FULLSCREEN) return null
        val (rawW, rawH) = getScreenSizePx(context)
        val screenW = rawW.coerceAtLeast(480)
        val screenH = rawH.coerceAtLeast(480)
        val isPortrait = screenH > screenW
        val density = context.resources.displayMetrics.density
        val taskbarReservePx = (44f * density).toInt()
        val usableH = (screenH - taskbarReservePx).coerceAtLeast(320)
        val step = (cascadeIndex % 4) * (20f * density).toInt()

        return when (preset) {
            FreeformWindowPreset.FLOATING_MEDIUM -> {
                val w = (screenW * if (isPortrait) 0.86f else 0.62f).toInt()
                val h = (usableH * if (isPortrait) 0.56f else 0.80f).toInt()
                val left = ((screenW - w) / 2 + step / 2).coerceIn(12, (screenW - w - 12).coerceAtLeast(12))
                val top = ((usableH - h) / 2 + step / 2).coerceIn(12, (usableH - h - 8).coerceAtLeast(12))
                android.graphics.Rect(left, top, left + w, top + h)
            }
            FreeformWindowPreset.FLOATING_SMALL -> {
                val w = (screenW * if (isPortrait) 0.68f else 0.42f).toInt()
                val h = (usableH * if (isPortrait) 0.44f else 0.72f).toInt()
                val left = ((screenW - w) - (20f * density).toInt() - step / 2).coerceIn(12, (screenW - w - 12).coerceAtLeast(12))
                val top = ((usableH - h) / 2 + step / 2).coerceIn(12, (usableH - h - 8).coerceAtLeast(12))
                android.graphics.Rect(left, top, left + w, top + h)
            }
            FreeformWindowPreset.LEFT_HALF -> {
                val pad = (8f * density).toInt()
                if (isPortrait) {
                    android.graphics.Rect(pad, pad, screenW - pad, usableH / 2 - pad / 2)
                } else {
                    android.graphics.Rect(pad, pad, screenW / 2 - pad / 2, usableH - pad)
                }
            }
            FreeformWindowPreset.RIGHT_HALF -> {
                val pad = (8f * density).toInt()
                if (isPortrait) {
                    android.graphics.Rect(pad, usableH / 2 + pad / 2, screenW - pad, usableH - pad)
                } else {
                    android.graphics.Rect(screenW / 2 + pad / 2, pad, screenW - pad, usableH - pad)
                }
            }
            FreeformWindowPreset.FULLSCREEN -> null
        }
    }

    fun launchInstalledApp(
        context: Context,
        app: InstalledApp,
        preset: FreeformWindowPreset = FreeformWindowPreset.FULLSCREEN,
        cascadeIndex: Int = 0,
    ): Boolean {
        val useFreeform = preset != FreeformWindowPreset.FULLSCREEN
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.activityName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            if (useFreeform) {
                addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            }
        }

        val optionsBundle = if (useFreeform) {
            try {
                val options = android.app.ActivityOptions.makeBasic()
                computeFreeformBounds(context, preset, cascadeIndex)?.let { bounds ->
                    options.setLaunchBounds(bounds)
                }
                // Best-effort request for native Android WINDOWING_MODE_FREEFORM on API 28+
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    try {
                        val method = android.app.ActivityOptions::class.java.getMethod(
                            "setLaunchWindowingMode",
                            Int::class.javaPrimitiveType,
                        )
                        method.invoke(options, WINDOWING_MODE_FREEFORM)
                    } catch (_: Exception) {
                        // Gracefully ignored if OEM restricts hidden method
                    }
                }
                options.toBundle()
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }

        return try {
            if (optionsBundle != null) {
                context.startActivity(intent, optionsBundle)
            } else {
                context.startActivity(intent)
            }
            true
        } catch (_: Exception) {
            try {
                val fallback = context.packageManager.getLaunchIntentForPackage(app.packageName)
                    ?: return false
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (optionsBundle != null) {
                    context.startActivity(fallback, optionsBundle)
                } else {
                    context.startActivity(fallback)
                }
                true
            } catch (_: Exception) {
                try {
                    val plain = context.packageManager.getLaunchIntentForPackage(app.packageName)
                        ?: return false
                    plain.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(plain)
                    true
                } catch (_: Exception) {
                    false
                }
            }
        }
    }

    fun openDeveloperOptions(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            openSystemSettings(context, Settings.ACTION_DEVICE_INFO_SETTINGS)
        }
    }

    fun openAppInfo(context: Context, packageName: String) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    fun uninstallApp(context: Context, packageName: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            openAppInfo(context, packageName)
            false
        }
    }

    fun openSystemSettings(context: Context, action: String) {
        try {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            } catch (_: Exception) {
            }
        }
    }

    fun openExternalUrl(context: Context, url: String) {
        try {
            val normalized = if (url.startsWith("http://") || url.startsWith("https://")) {
                url
            } else {
                "https://$url"
            }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    fun openSystemFileManager(context: Context) {
        try {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "*/*"
                addCategory(Intent.CATEGORY_OPENABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            openSystemSettings(context, Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
        }
    }

    fun isDefaultLauncher(context: Context): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
            }
            val resolveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.resolveActivity(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            resolveInfo?.activityInfo?.packageName == context.packageName
        } catch (_: Exception) {
            false
        }
    }

    fun requestDefaultLauncher(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val roleManager = context.getSystemService(RoleManager::class.java)
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    openSystemSettings(context, Settings.ACTION_HOME_SETTINGS)
                    return
                }
            } catch (_: Exception) {
            }
        }
        openSystemSettings(context, Settings.ACTION_HOME_SETTINGS)
    }

    fun setMediaVolumePercent(context: Context, percent: Int) {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val target = ((percent.coerceIn(0, 100) / 100f) * max).toInt()
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        } catch (_: Exception) {
        }
    }

    fun getSystemStatus(context: Context): SystemStatus {
        val now = Date()
        val timeText = SimpleDateFormat("HH:mm", idLocale).format(now)
        val dateText = SimpleDateFormat("EEE, dd/MM", idLocale).format(now)
            .replaceFirstChar { it.uppercase(idLocale) }

        // Battery
        var batteryPercent = 100
        var isCharging = false
        try {
            val batteryIntent = context.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            )
            val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level >= 0 && scale > 0) {
                batteryPercent = (level * 100) / scale
            }
            val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
        } catch (_: Exception) {
        }

        // Network
        var wifiConnected = false
        var mobileConnected = false
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val net = cm.activeNetwork
            val caps = cm.getNetworkCapabilities(net)
            if (caps != null) {
                wifiConnected = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                mobileConnected = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
            }
        } catch (_: Exception) {
        }

        // Bluetooth
        val bluetoothEnabled = try {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            bm?.adapter?.isEnabled == true
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }

        // Volume
        var volumePercent = 60
        var isMuted = false
        try {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            volumePercent = (cur * 100) / max
            isMuted = cur == 0
        } catch (_: Exception) {
        }

        // Memory (great for Oppo A3s monitoring!)
        var totalRamMb = 0L
        var freeRamMb = 0L
        var isLowRam = false
        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(memInfo)
            totalRamMb = memInfo.totalMem / (1024L * 1024L)
            freeRamMb = memInfo.availMem / (1024L * 1024L)
            isLowRam = am.isLowRamDevice || totalRamMb in 1..3200
        } catch (_: Exception) {
        }
        val usedRamMb = (totalRamMb - freeRamMb).coerceAtLeast(0L)

        // Internal Storage
        var totalStorageGb = 0f
        var usedStorageGb = 0f
        try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.blockCountLong * stat.blockSizeLong
            val avail = stat.availableBlocksLong * stat.blockSizeLong
            totalStorageGb = total / (1024f * 1024f * 1024f)
            usedStorageGb = (total - avail) / (1024f * 1024f * 1024f)
        } catch (_: Exception) {
        }

        return SystemStatus(
            timeText = timeText,
            dateText = dateText,
            batteryPercent = batteryPercent,
            isCharging = isCharging,
            isWifiConnected = wifiConnected,
            isBluetoothEnabled = bluetoothEnabled,
            isMobileDataAvailable = mobileConnected,
            volumePercent = volumePercent,
            isMuted = isMuted,
            usedRamMb = usedRamMb,
            totalRamMb = totalRamMb,
            freeRamMb = freeRamMb,
            usedStorageGb = usedStorageGb,
            totalStorageGb = totalStorageGb,
            deviceModel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            androidVersion = Build.VERSION.RELEASE ?: "",
            sdkInt = Build.VERSION.SDK_INT,
            isLowRamDevice = isLowRam,
        )
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        return try {
            val expected = "${context.packageName}/com.example.service.DexTaskbarAccessibilityService"
            val expectedShort = "${context.packageName}/.service.DexTaskbarAccessibilityService"
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
            enabledServices.split(':').any {
                it.equals(expected, ignoreCase = true) || it.equals(expectedShort, ignoreCase = true)
            }
        } catch (_: Exception) {
            false
        }
    }

    fun openAccessibilitySettings(context: Context) {
        openSystemSettings(context, Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }

    fun isFreeformAccessibilityEnabled(context: Context): Boolean {
        return try {
            val expected = "${context.packageName}/com.example.service.DexFreeformAccessibilityService"
            val expectedShort = "${context.packageName}/.service.DexFreeformAccessibilityService"
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
            enabledServices.split(':').any {
                it.equals(expected, ignoreCase = true) || it.equals(expectedShort, ignoreCase = true)
            }
        } catch (_: Exception) {
            false
        }
    }

    fun isPcModeAccessibilityEnabled(context: Context): Boolean {
        return try {
            val expected = "${context.packageName}/com.example.service.DexPcModeAccessibilityService"
            val expectedShort = "${context.packageName}/.service.DexPcModeAccessibilityService"
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
            enabledServices.split(':').any {
                it.equals(expected, ignoreCase = true) || it.equals(expectedShort, ignoreCase = true)
            }
        } catch (_: Exception) {
            false
        }
    }

    fun isOverlayPermissionGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                Settings.canDrawOverlays(context)
            } catch (_: Exception) {
                false
            }
        } else {
            true
        }
    }

    fun openOverlayPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}"),
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }
        openAppInfo(context, context.packageName)
    }

    fun isWifiEnabled(context: Context): Boolean {
        return try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
            wm?.isWifiEnabled == true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Toggles Wi-Fi directly in-place on Android 9 (API 28) and below (e.g. Oppo A3s Android 8.1).
     * Returns false on Android 10+ where OS restricts apps from toggling Wi-Fi directly.
     */
    @Suppress("DEPRECATION")
    fun setWifiEnabledInPlace(context: Context, enabled: Boolean): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return false
        return try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
                ?: return false
            wm.setWifiEnabled(enabled)
        } catch (_: Exception) {
            false
        }
    }

    @Suppress("DEPRECATION")
    fun getWifiNetworkLabel(context: Context): String {
        return try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
                ?: return "Wi-Fi"
            val info = wm.connectionInfo
            val raw = info?.ssid?.trim('"').orEmpty()
            when {
                !wm.isWifiEnabled -> "Wi-Fi nonaktif"
                raw.isBlank() || raw.equals("<unknown ssid>", ignoreCase = true) -> "Wi-Fi aktif"
                else -> raw
            }
        } catch (_: Exception) {
            "Wi-Fi"
        }
    }

    fun openWifiPanelOrSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val intent = Intent(Settings.Panel.ACTION_WIFI).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }
        openSystemSettings(context, Settings.ACTION_WIFI_SETTINGS)
    }

    fun openInternetPanelOrSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val intent = Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }
        openSystemSettings(context, Settings.ACTION_DATA_ROAMING_SETTINGS)
    }

    /**
     * Toggles Bluetooth directly in-place on Android 11 (API 30) and below (e.g. Oppo A3s Android 8.1).
     */
    @Suppress("DEPRECATION")
    fun setBluetoothEnabledInPlace(context: Context, enabled: Boolean): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return false
        return try {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = bm?.adapter ?: return false
            if (enabled) adapter.enable() else adapter.disable()
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun getPairedBluetoothDeviceNames(context: Context): List<String> {
        return try {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val devices = bm?.adapter?.bondedDevices ?: return emptyList()
            devices.mapNotNull { it.name?.takeIf(String::isNotBlank) }.distinct().take(6)
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun computeWallpaperEdgeColorArgb(bitmap: Bitmap): Int {
        return try {
            val w = bitmap.width
            val h = bitmap.height
            if (w <= 0 || h <= 0) return android.graphics.Color.rgb(88, 90, 98)
            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var count = 0L
            val yStart = (h * 0.68f).toInt().coerceIn(0, h - 1)
            val stepX = (w / 14).coerceAtLeast(1)
            val stepY = ((h - yStart) / 6).coerceAtLeast(1)
            var y = yStart
            while (y < h) {
                var x = 0
                while (x < w) {
                    val px = bitmap.getPixel(x, y)
                    rSum += android.graphics.Color.red(px)
                    gSum += android.graphics.Color.green(px)
                    bSum += android.graphics.Color.blue(px)
                    count++
                    x += stepX
                }
                y += stepY
            }
            if (count == 0L) {
                android.graphics.Color.rgb(88, 90, 98)
            } else {
                android.graphics.Color.rgb(
                    (rSum / count).toInt().coerceIn(0, 255),
                    (gSum / count).toInt().coerceIn(0, 255),
                    (bSum / count).toInt().coerceIn(0, 255),
                )
            }
        } catch (_: Exception) {
            android.graphics.Color.rgb(88, 90, 98)
        }
    }

    fun importCustomImageWallpaper(context: Context, uri: Uri): Pair<String, Int>? {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            val original = input.use { android.graphics.BitmapFactory.decodeStream(it) } ?: return null
            val maxDim = 1600
            val scaled = if (maxOf(original.width, original.height) > maxDim) {
                val ratio = maxDim.toFloat() / maxOf(original.width, original.height).toFloat()
                val nw = (original.width * ratio).toInt().coerceAtLeast(1)
                val nh = (original.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(original, nw, nh, true).also {
                    if (it !== original) original.recycle()
                }
            } else {
                original
            }
            val colorArgb = computeWallpaperEdgeColorArgb(scaled)
            val outFile = java.io.File(context.filesDir, "custom_wallpaper.jpg")
            java.io.FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 86, fos)
            }
            scaled.recycle()
            outFile.absolutePath to colorArgb
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    fun importCustomVideoWallpaper(context: Context, uri: Uri): Pair<String, Int>? {
        return try {
            val outFile = java.io.File(context.filesDir, "custom_wallpaper.mp4")
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { ins ->
                java.io.FileOutputStream(outFile).use { outs ->
                    val buf = ByteArray(16 * 1024)
                    var read: Int
                    var total = 0L
                    val maxBytes = 120L * 1024L * 1024L // 120 MB safety guard for low-storage phones
                    while (ins.read(buf).also { read = it } != -1) {
                        total += read
                        if (total > maxBytes) {
                            outs.close()
                            outFile.delete()
                            return null
                        }
                        outs.write(buf, 0, read)
                    }
                }
            }
            val colorArgb = try {
                val retriever = android.media.MediaMetadataRetriever()
                retriever.setDataSource(outFile.absolutePath)
                val frame = retriever.getFrameAtTime(0L)
                retriever.release()
                if (frame != null) {
                    val c = computeWallpaperEdgeColorArgb(frame)
                    frame.recycle()
                    c
                } else {
                    android.graphics.Color.rgb(86, 88, 96)
                }
            } catch (_: Exception) {
                android.graphics.Color.rgb(86, 88, 96)
            }
            outFile.absolutePath to colorArgb
        } catch (_: Exception) {
            null
        }
    }

    fun clearCustomWallpaperFiles(context: Context) {
        try {
            java.io.File(context.filesDir, "custom_wallpaper.jpg").delete()
            java.io.File(context.filesDir, "custom_wallpaper.mp4").delete()
        } catch (_: Exception) {
        }
    }

    fun getPresetBaseColorArgb(preset: WallpaperPreset): Int = when (preset) {
        WallpaperPreset.WARM_SILK -> android.graphics.Color.rgb(104, 102, 108) // smoky warm taupe-slate matching ref!
        WallpaperPreset.OBSIDIAN -> android.graphics.Color.rgb(31, 36, 48)
        WallpaperPreset.MIDNIGHT_BLUE -> android.graphics.Color.rgb(24, 49, 83)
        WallpaperPreset.EMERALD_SILK -> android.graphics.Color.rgb(28, 59, 56)
        WallpaperPreset.TWILIGHT_SLATE -> android.graphics.Color.rgb(56, 48, 68)
    }

    fun getTaskbarTintArgb(
        preset: WallpaperPreset,
        customColorArgb: Int?,
        darkMode: Boolean,
        alpha: Int = 214,
    ): Int {
        val base = customColorArgb ?: getPresetBaseColorArgb(preset)
        val r = android.graphics.Color.red(base)
        val g = android.graphics.Color.green(base)
        val b = android.graphics.Color.blue(base)
        return if (darkMode) {
            // Softly deepen custom/bright colors so white taskbar icons remain crisp & legible
            val factor = 0.72f
            android.graphics.Color.argb(
                alpha,
                (r * factor).toInt().coerceIn(22, 130),
                (g * factor).toInt().coerceIn(22, 130),
                (b * factor).toInt().coerceIn(24, 135),
            )
        } else {
            // Harmonized light smoky frosted glass tinted by wallpaper
            android.graphics.Color.argb(
                alpha,
                (r * 0.35f + 232 * 0.65f).toInt().coerceIn(195, 245),
                (g * 0.35f + 234 * 0.65f).toInt().coerceIn(195, 245),
                (b * 0.35f + 238 * 0.65f).toInt().coerceIn(198, 248),
            )
        }
    }

    fun getBuiltInAppEntries(): List<InstalledApp> {
        return BuiltInAppId.entries.map { builtIn ->
            InstalledApp(
                packageName = "litedex.builtin",
                activityName = builtIn.id,
                label = builtIn.title,
                icon = null,
                isBuiltIn = true,
                builtInId = builtIn,
            )
        }
    }
}
