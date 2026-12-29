package com.example.ui.windows

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.DeviceIntegration
import com.example.data.DexUiState
import com.example.data.DrawerStyle
import com.example.data.FreeformWindowPreset
import com.example.data.OrientationMode
import com.example.data.SystemStatus
import com.example.data.WallpaperPreset
import com.example.data.WallpaperSourceType
import com.example.ui.theme.DexBlue
import com.example.ui.theme.DexEmerald
import com.example.ui.theme.DexTeal
import com.example.ui.theme.JetBrainsMono
import java.util.Locale

// ---- 4. SAMSUNG INTERNET DeX STYLE (Reference 1 top-right browser!) ----

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserWindowContent(
    currentUrl: String,
    desktopMode: Boolean,
    onToggleDesktopMode: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    val context = LocalContext.current
    var addressInput by remember(currentUrl) { mutableStateOf(currentUrl) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var rendererCrashed by remember { mutableStateOf(false) }
    var useSoftwareLayer by remember { mutableStateOf(false) }
    var reloadNonce by remember { mutableStateOf(0) }
    var lastAppliedDesktopMode by remember { mutableStateOf(desktopMode) }
    val fg = MaterialTheme.colorScheme.onSurface
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant

    val bookmarks = listOf(
        "YouTube" to (if (desktopMode) "https://www.youtube.com" else "https://m.youtube.com"),
        "Google" to "https://www.google.com",
        "Instagram" to "https://www.instagram.com",
        "WhatsApp" to "https://web.whatsapp.com",
        "Facebook" to (if (desktopMode) "https://www.facebook.com" else "https://m.facebook.com"),
        "Maps" to "https://maps.google.com",
        "Wikipedia" to "https://id.wikipedia.org",
        "Berita" to "https://news.google.com",
        "Spotify" to "https://open.spotify.com",
    )

    fun destroySafely(wv: WebView?) {
        if (wv == null) return
        try {
            wv.stopLoading()
            (wv.parent as? android.view.ViewGroup)?.removeView(wv)
            wv.removeAllViews()
            wv.destroy()
        } catch (_: Exception) {
        }
    }

    fun applyDesktopMode(wv: WebView, enabled: Boolean) {
        wv.settings.apply {
            userAgentString = if (enabled) {
                DESKTOP_USER_AGENT
            } else {
                android.webkit.WebSettings.getDefaultUserAgent(context)
            }
            useWideViewPort = enabled
            loadWithOverviewMode = enabled
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
        }
    }

    // Properly release the Chromium renderer when the floating window closes/rebuilds
    androidx.compose.runtime.DisposableEffect(webViewRef) {
        val current = webViewRef
        onDispose {
            destroySafely(current)
            if (webViewRef === current) {
                webViewRef = null
            }
        }
    }

    LaunchedEffect(currentUrl, reloadNonce) {
        if (!rendererCrashed) {
            webViewRef?.let { wv ->
                if (wv.url != currentUrl && wv.originalUrl != currentUrl) {
                    wv.loadUrl(currentUrl)
                }
            }
        }
    }

    LaunchedEffect(desktopMode) {
        if (desktopMode != lastAppliedDesktopMode) {
            lastAppliedDesktopMode = desktopMode
            if (!rendererCrashed) {
                webViewRef?.let { wv ->
                    applyDesktopMode(wv, desktopMode)
                    wv.loadUrl(currentUrl)
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sleek desktop browser toolbar (Back / Forward / Refresh / Rounded URL Pill / PC Mode / External)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(fg.copy(alpha = 0.04f))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            BrowserIconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Mundur", fg) {
                if (!rendererCrashed && webViewRef?.canGoBack() == true) webViewRef?.goBack()
            }
            BrowserIconBtn(Icons.AutoMirrored.Rounded.ArrowForward, "Maju", fg) {
                if (!rendererCrashed && webViewRef?.canGoForward() == true) webViewRef?.goForward()
            }
            BrowserIconBtn(Icons.Rounded.Refresh, "Muat Ulang", fg, "browser_refresh_btn") {
                if (rendererCrashed) {
                    rendererCrashed = false
                    reloadNonce++
                } else {
                    webViewRef?.reload()
                }
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(fg.copy(alpha = 0.075f))
                    .border(0.5.dp, fg.copy(alpha = 0.1f), CircleShape)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = DexEmerald,
                    modifier = Modifier.size(11.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                BasicTextField(
                    value = addressInput,
                    onValueChange = { addressInput = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelSmall.copy(color = fg, fontSize = 10.5.sp),
                    cursorBrush = SolidColor(DexBlue),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        if (rendererCrashed) {
                            rendererCrashed = false
                            reloadNonce++
                        }
                        onNavigate(addressInput)
                    }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("browser_url_input"),
                )
            }
            Row(
                modifier = Modifier
                    .height(26.dp)
                    .clip(CircleShape)
                    .background(if (desktopMode) DexBlue.copy(alpha = 0.16f) else fg.copy(alpha = 0.07f))
                    .border(
                        0.6.dp,
                        if (desktopMode) DexBlue.copy(alpha = 0.45f) else fg.copy(alpha = 0.12f),
                        CircleShape,
                    )
                    .clickable(onClick = onToggleDesktopMode)
                    .padding(horizontal = 8.dp)
                    .testTag("browser_pc_mode_btn"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DesktopWindows,
                    contentDescription = "Mode Desktop PC",
                    tint = if (desktopMode) DexBlue else subtle,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = if (desktopMode) "PC" else "HP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (desktopMode) DexBlue else subtle,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 9.sp,
                    ),
                )
            }
            BrowserIconBtn(Icons.AutoMirrored.Rounded.OpenInNew, "Buka Eksternal", fg, "browser_external_btn") {
                DeviceIntegration.openExternalUrl(context, currentUrl)
            }
        }

        // Bookmark bar (DeX Web Apps)
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(fg.copy(alpha = 0.025f))
                .padding(horizontal = 10.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(bookmarks) { (name, url) ->
                val active = currentUrl.startsWith(url)
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (active) DexBlue else subtle,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 9.5.sp,
                    ),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) DexBlue.copy(alpha = 0.14f) else fg.copy(alpha = 0.055f))
                        .clickable {
                            if (rendererCrashed) {
                                rendererCrashed = false
                                reloadNonce++
                            }
                            onNavigate(url)
                        }
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                )
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = fg.copy(alpha = 0.1f))

        if (rendererCrashed) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = DexBlue,
                    modifier = Modifier.size(32.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Renderer browser berhenti sementara",
                    style = MaterialTheme.typography.titleSmall.copy(color = fg, fontWeight = FontWeight.SemiBold),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "LiteDeX otomatis melindungi aplikasi agar tidak tertutup. Muat ulang dalam mode ringan atau buka di browser eksternal.",
                    style = MaterialTheme.typography.labelSmall.copy(color = subtle),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(DexBlue)
                            .clickable {
                                useSoftwareLayer = true
                                rendererCrashed = false
                                reloadNonce++
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Muat Ulang (Ringan)",
                            style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(fg.copy(alpha = 0.09f))
                            .clickable { DeviceIntegration.openExternalUrl(context, currentUrl) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Browser HP",
                            style = MaterialTheme.typography.labelSmall.copy(color = fg, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }
        } else {
            androidx.compose.runtime.key(reloadNonce, useSoftwareLayer) {
                AndroidView(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            if (useSoftwareLayer) {
                                setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
                            }
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true)
                            }
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            applyDesktopMode(this, desktopMode)
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: android.webkit.WebResourceRequest?,
                                ): Boolean {
                                    val uri = request?.url ?: return false
                                    return if (uri.scheme == "http" || uri.scheme == "https") {
                                        false // keep inside the floating DeX window
                                    } else {
                                        true
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (!url.isNullOrBlank()) {
                                        addressInput = url
                                    }
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: android.webkit.RenderProcessGoneDetail?,
                                ): Boolean {
                                    // Prevent Android from killing the entire LiteDeX process when Chromium crashes
                                    destroySafely(view)
                                    webViewRef = null
                                    useSoftwareLayer = true
                                    rendererCrashed = true
                                    return true
                                }
                            }
                            loadUrl(currentUrl)
                            webViewRef = this
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun BrowserIconBtn(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    testTag: String? = null,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .let { if (testTag != null) it.testTag(testTag) else it },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint.copy(alpha = 0.78f), modifier = Modifier.size(14.dp))
    }
}

// ---- 5. SAMSUNG DEVICE CARE DeX DASHBOARD (Two-Column Ring Score!) ----

@Composable
fun MonitorWindowContent(
    systemStatus: SystemStatus,
    ramSaverMode: Boolean,
    onToggleRamSaver: (Boolean) -> Unit,
    onRefresh: () -> Unit,
) {
    val fg = MaterialTheme.colorScheme.onSurface
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    val ramPct = if (systemStatus.totalRamMb > 0L) {
        (systemStatus.usedRamMb.toFloat() / systemStatus.totalRamMb.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val storagePct = if (systemStatus.totalStorageGb > 0f) {
        (systemStatus.usedStorageGb / systemStatus.totalStorageGb).coerceIn(0f, 1f)
    } else {
        0f
    }
    val healthScore = (100 - (ramPct * 22f).toInt() - (storagePct * 12f).toInt() + if (ramSaverMode) 8 else 0).coerceIn(40, 100)
    val scoreColor = when {
        healthScore >= 80 -> DexEmerald
        healthScore >= 60 -> DexBlue
        else -> Color(0xFFFFA53B)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isNarrow = maxWidth < 430.dp

        @Composable
        fun ScoreRing(ringSize: androidx.compose.ui.unit.Dp, scoreFontSize: androidx.compose.ui.unit.TextUnit) {
            Box(
                modifier = Modifier.size(ringSize),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(
                        color = fg.copy(alpha = 0.1f),
                        startAngle = 140f,
                        sweepAngle = 260f,
                        useCenter = false,
                        style = stroke,
                    )
                    drawArc(
                        color = scoreColor,
                        startAngle = 140f,
                        sweepAngle = 260f * (healthScore / 100f),
                        useCenter = false,
                        style = stroke,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$healthScore",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMono,
                            color = scoreColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = scoreFontSize,
                        ),
                    )
                    Text(
                        text = if (healthScore >= 80) "Bagus" else "Normal",
                        style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 8.5.sp),
                    )
                }
            }
        }

        @Composable
        fun TelemetryStack(modifier: Modifier, spaced: androidx.compose.ui.unit.Dp) {
            Column(
                modifier = modifier,
                verticalArrangement = Arrangement.spacedBy(spaced),
            ) {
                TelemetryMiniRow(
                    icon = Icons.Rounded.Memory,
                    label = "Memori RAM",
                    detail = "${systemStatus.usedRamMb} / ${systemStatus.totalRamMb} MB",
                    sub = "Sisa ${systemStatus.freeRamMb} MB",
                    progress = ramPct,
                    accent = if (ramPct > 0.8f) Color(0xFFF06A6A) else DexBlue,
                )
                TelemetryMiniRow(
                    icon = Icons.Rounded.Storage,
                    label = "Penyimpanan",
                    detail = String.format(Locale.US, "%.1f / %.1f GB", systemStatus.usedStorageGb, systemStatus.totalStorageGb),
                    sub = "${((1f - storagePct) * 100).toInt()}% tersedia",
                    progress = storagePct,
                    accent = Color(0xFFFFB53B),
                )
                TelemetryMiniRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    label = "Baterai",
                    detail = "${systemStatus.batteryPercent}%",
                    sub = if (systemStatus.isCharging) "Mengisi daya" else "Normal",
                    progress = systemStatus.batteryPercent / 100f,
                    accent = DexEmerald,
                )

                // One UI RAM Saver Pill Switch row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(DexTeal.copy(alpha = 0.12f))
                        .clickable { onToggleRamSaver(!ramSaverMode) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = DexTeal, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hemat RAM (Oppo A3s)",
                            style = MaterialTheme.typography.labelSmall.copy(color = fg, fontWeight = FontWeight.SemiBold, fontSize = 10.sp),
                        )
                        Text(
                            text = "Kurangi bayangan & ikon ringan",
                            style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 8.5.sp),
                        )
                    }
                    OneUiSwitch(
                        checked = ramSaverMode,
                        onCheckedChange = onToggleRamSaver,
                        testTag = "monitor_ram_saver_switch",
                    )
                }
            }
        }

        if (isNarrow) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(fg.copy(alpha = 0.04f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ScoreRing(ringSize = 62.dp, scoreFontSize = 18.sp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = systemStatus.deviceModel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = fg,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Android ${systemStatus.androidVersion}",
                            style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 9.sp),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(DexBlue.copy(alpha = 0.14f))
                            .clickable(onClick = onRefresh)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("monitor_refresh_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = DexBlue, modifier = Modifier.size(12.dp))
                        Text("Cek", style = MaterialTheme.typography.labelSmall.copy(color = DexBlue, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold))
                    }
                }
                TelemetryStack(modifier = Modifier.fillMaxWidth(), spaced = 6.dp)
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Left: Samsung Device Care Score Ring
                Column(
                    modifier = Modifier
                        .width(126.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(fg.copy(alpha = 0.04f))
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    ScoreRing(ringSize = 76.dp, scoreFontSize = 22.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = systemStatus.deviceModel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = fg,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.5.sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Android ${systemStatus.androidVersion}",
                        style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 8.5.sp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(DexBlue.copy(alpha = 0.14f))
                            .clickable(onClick = onRefresh)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("monitor_refresh_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = DexBlue, modifier = Modifier.size(11.dp))
                        Text("Cek Ulang", style = MaterialTheme.typography.labelSmall.copy(color = DexBlue, fontSize = 9.sp, fontWeight = FontWeight.SemiBold))
                    }
                }

                // Right: Sleek One UI Telemetry Breakdown
                TelemetryStack(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    spaced = 6.dp,
                )
            }
        }
    }
}

@Composable
private fun TelemetryMiniRow(
    icon: ImageVector,
    label: String,
    detail: String,
    sub: String,
    progress: Float,
    accent: Color,
) {
    val fg = MaterialTheme.colorScheme.onSurface
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(fg.copy(alpha = 0.04f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(color = fg, fontWeight = FontWeight.SemiBold, fontSize = 10.sp), modifier = Modifier.weight(1f))
            Text(detail, style = MaterialTheme.typography.labelSmall.copy(color = accent, fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = 9.5.sp))
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.5.dp)
                .clip(CircleShape),
            color = accent,
            trackColor = fg.copy(alpha = 0.12f),
        )
        Text(sub, style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 8.sp), modifier = Modifier.padding(top = 2.dp))
    }
}

// ---- 6. SAMSUNG ONE UI / DeX TWO-PANE SETTINGS ----

@Composable
fun SettingsWindowContent(
    uiState: DexUiState,
    onSetWallpaper: (WallpaperPreset) -> Unit,
    onPickImageWallpaper: () -> Unit,
    onPickVideoWallpaper: () -> Unit,
    onResetCustomWallpaper: () -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleRamSaver: (Boolean) -> Unit,
    onSetOrientation: (OrientationMode) -> Unit,
    onSetDrawerStyle: (DrawerStyle) -> Unit,
    onToggleShowDock: (Boolean) -> Unit,
    onToggleShowLabels: (Boolean) -> Unit,
    onClearDesktopShortcuts: () -> Unit,
    onClearRecentApps: () -> Unit,
    onCloseAllApps: () -> Unit,
    onToggleFreeform: (Boolean) -> Unit,
    onSetFreeformPreset: (FreeformWindowPreset) -> Unit,
    onToggleKeepAlive: (Boolean) -> Unit,
    onTogglePersistentTaskbar: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onRequestStorageAccess: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onSetDefaultLauncher: () -> Unit,
) {
    var activeCategory by remember { mutableStateOf(0) }
    val fg = MaterialTheme.colorScheme.onSurface
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant

    val categories = listOf(
        Triple("Wallpaper", Icons.Rounded.Palette, Color(0xFF8B5CF6)),
        Triple("Desktop", Icons.Rounded.DesktopWindows, Color(0xFF2E86FF)),
        Triple("Aksesibilitas", Icons.Rounded.AccessibilityNew, Color(0xFF43C47D)),
        Triple("Layar & Mode", Icons.Rounded.ScreenRotation, Color(0xFF17A2B8)),
        Triple("Performa", Icons.Rounded.Speed, Color(0xFF00B8A9)),
        Triple("Launcher", Icons.Rounded.Home, Color(0xFFFF9F43)),
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isNarrow = maxWidth < 430.dp

        @Composable
        fun SettingsPane(modifier: Modifier) {
            LazyColumn(
                modifier = modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
            when (activeCategory) {
                0 -> {
                    item {
                        SettingsSectionTitle("Wallpaper Desktop & Sinkronisasi Taskbar")
                        Spacer(modifier = Modifier.height(6.dp))
                        val syncedTint = Color(
                            DeviceIntegration.getTaskbarTintArgb(
                                preset = uiState.wallpaper,
                                customColorArgb = uiState.customWallpaperColorArgb,
                                darkMode = uiState.darkMode,
                                alpha = 255,
                            ),
                        )
                        val sourceLabel = when (uiState.wallpaperSourceType) {
                            WallpaperSourceType.IMAGE -> "Gambar Kustom Aktif"
                            WallpaperSourceType.VIDEO -> "Video Wallpaper Aktif (berulang, tanpa suara)"
                            WallpaperSourceType.PRESET -> "Tema Bawaan: ${uiState.wallpaper.label}"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(fg.copy(alpha = 0.05f))
                                .border(0.6.dp, fg.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(syncedTint)
                                    .border(1.dp, fg.copy(alpha = 0.3f), CircleShape),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sourceLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = fg,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.5.sp,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Warna taskbar, panel cepat & laci otomatis mengikuti wallpaper",
                                    style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 8.5.sp),
                                )
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DexBlue.copy(alpha = 0.15f))
                                    .border(0.6.dp, DexBlue.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .clickable(onClick = onPickImageWallpaper)
                                    .padding(horizontal = 10.dp, vertical = 12.dp)
                                    .testTag("settings_pick_image_wallpaper"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = "Pilih gambar wallpaper", tint = DexBlue, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Pilih Gambar",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = DexBlue,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                    ),
                                    maxLines = 1,
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DexTeal.copy(alpha = 0.15f))
                                    .border(0.6.dp, DexTeal.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .clickable(onClick = onPickVideoWallpaper)
                                    .padding(horizontal = 10.dp, vertical = 12.dp)
                                    .testTag("settings_pick_video_wallpaper"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(Icons.Rounded.VideoLibrary, contentDescription = "Pilih video wallpaper", tint = DexTeal, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Video Wallpaper",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = DexTeal,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                    ),
                                    maxLines = 1,
                                )
                            }
                            if (uiState.wallpaperSourceType != WallpaperSourceType.PRESET) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(fg.copy(alpha = 0.08f))
                                        .clickable(onClick = onResetCustomWallpaper)
                                        .padding(horizontal = 12.dp, vertical = 12.dp)
                                        .testTag("settings_reset_wallpaper"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset wallpaper ke bawaan", tint = fg, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    item {
                        SettingsSectionTitle("Preset Tema Bawaan")
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(WallpaperPreset.entries) { preset ->
                                val selected = uiState.wallpaperSourceType == WallpaperSourceType.PRESET && uiState.wallpaper == preset
                                val swatch = when (preset) {
                                    WallpaperPreset.WARM_SILK -> listOf(Color(0xFF747880), Color(0xFFD6BCA3))
                                    WallpaperPreset.OBSIDIAN -> listOf(Color(0xFF1F2430), Color(0xFF4D6B94))
                                    WallpaperPreset.MIDNIGHT_BLUE -> listOf(Color(0xFF183153), Color(0xFF4AB0E8))
                                    WallpaperPreset.EMERALD_SILK -> listOf(Color(0xFF1C3B38), Color(0xFF5DC4B1))
                                    WallpaperPreset.TWILIGHT_SLATE -> listOf(Color(0xFF383044), Color(0xFFC69484))
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSetWallpaper(preset) }
                                        .padding(2.dp)
                                        .testTag("wallpaper_${preset.id}"),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 88.dp, height = 52.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(
                                                width = if (selected) 2.dp else 0.75.dp,
                                                color = if (selected) DexBlue else fg.copy(alpha = 0.22f),
                                                shape = RoundedCornerShape(10.dp),
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            drawRect(Brush.linearGradient(swatch))
                                        }
                                        if (selected) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(DexBlue),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (selected) DexBlue else subtle,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            fontSize = 9.5.sp,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    item {
                        OneUiSettingsGroup {
                            OneUiSwitchRow("Mode Gelap Taskbar", "Sesuaikan tingkat gelap warna taskbar yang mengikuti wallpaper", uiState.darkMode, "settings_dark_mode", onToggleDarkMode)
                        }
                    }
                }
                1 -> {
                    item {
                        SettingsSectionTitle("Tampilan Desktop & Laci Aplikasi")
                        Spacer(modifier = Modifier.height(6.dp))
                        OneUiSettingsGroup {
                            OneUiSwitchRow("Dock Favorit di Desktop", "Tampil saat tidak ada jendela terbuka", uiState.showDock, "settings_show_dock", onToggleShowDock)
                            HorizontalDivider(thickness = 0.5.dp, color = fg.copy(alpha = 0.08f))
                            OneUiSwitchRow("Label Nama Ikon", "Tampilkan teks di bawah pintasan desktop", uiState.showDesktopLabels, "settings_show_labels", onToggleShowLabels)
                        }
                    }
                    item {
                        SettingsSectionTitle("Gaya Laci Aplikasi")
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DrawerStyle.entries.forEach { style ->
                                val selected = uiState.drawerStyle == style
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) DexBlue else fg.copy(alpha = 0.07f))
                                        .clickable { onSetDrawerStyle(style) }
                                        .padding(vertical = 10.dp)
                                        .testTag("drawer_style_${style.id}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = style.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (selected) Color.White else fg,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    item {
                        SettingsSectionTitle("Kelola Pintasan & Riwayat")
                        Spacer(modifier = Modifier.height(6.dp))
                        OneUiSettingsGroup {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onClearDesktopShortcuts)
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("settings_clear_desktop_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(19.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Bersihkan Ikon Desktop",
                                        style = MaterialTheme.typography.titleSmall.copy(color = fg, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
                                    )
                                    Text(
                                        text = "${uiState.pinnedDesktopKeys.size} pintasan tersimpan di desktop",
                                        style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 9.sp),
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = subtle, modifier = Modifier.size(16.dp))
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = fg.copy(alpha = 0.08f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onClearRecentApps)
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("settings_clear_recents_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = DexBlue, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Hapus Riwayat Aplikasi Taskbar",
                                        style = MaterialTheme.typography.titleSmall.copy(color = fg, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
                                    )
                                    Text(
                                        text = "${uiState.recentExternalKeys.size} aplikasi terakhir di taskbar",
                                        style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 9.sp),
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = subtle, modifier = Modifier.size(16.dp))
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = fg.copy(alpha = 0.08f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onCloseAllApps)
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("settings_close_all_apps_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(19.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Hapus Semua Aplikasi Terbuka",
                                        style = MaterialTheme.typography.titleSmall.copy(color = Color(0xFFFF6B6B), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
                                    )
                                    Text(
                                        text = "Tutup semua jendela DeX & bersihkan riwayat taskbar",
                                        style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 9.sp),
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = subtle, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        SettingsSectionTitle("Dua Layanan Aksesibilitas Terpisah (Setelan HP)")
                        Spacer(modifier = Modifier.height(6.dp))
                        val taskbarA11yOn = uiState.accessibilityServiceEnabled
                        val freeformA11yOn = uiState.freeformServiceEnabled
                        OneUiSettingsGroup {
                            // 1. Separate toggle status: LiteDeX Taskbar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenAccessibilitySettings)
                                    .padding(horizontal = 14.dp, vertical = 11.dp)
                                    .testTag("settings_a11y_taskbar_service"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Rounded.AccessibilityNew,
                                    contentDescription = null,
                                    tint = if (taskbarA11yOn) DexEmerald else Color(0xFFFFA53B),
                                    modifier = Modifier.size(19.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "LiteDeX Taskbar",
                                        style = MaterialTheme.typography.titleSmall.copy(color = fg, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
                                    )
                                    Text(
                                        text = if (taskbarA11yOn) "Aktif • Taskbar & Control Center mengambang" else "Nonaktif • Nyalakan di Aksesibilitas HP",
                                        style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 8.8.sp),
                                    )
                                }
                                Text(
                                    text = if (taskbarA11yOn) "ON" else "OFF",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (taskbarA11yOn) DexEmerald else Color(0xFFFFA53B),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                    ),
                                )
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = fg.copy(alpha = 0.08f))
                            // 2. Separate toggle status: LiteDeX Freeform Windows
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenAccessibilitySettings)
                                    .padding(horizontal = 14.dp, vertical = 11.dp)
                                    .testTag("settings_a11y_freeform_service"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Rounded.DesktopWindows,
                                    contentDescription = null,
                                    tint = if (freeformA11yOn) DexEmerald else Color(0xFFFFA53B),
                                    modifier = Modifier.size(19.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "LiteDeX Freeform Windows",
                                        style = MaterialTheme.typography.titleSmall.copy(color = fg, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
                                    )
                                    Text(
                                        text = if (freeformA11yOn) "Aktif • Tombol Freeform terpisah di semua layar" else "Nonaktif • Toggle ON/OFF terpisah di Aksesibilitas HP",
                                        style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 8.8.sp),
                                    )
                                }
                                Text(
                                    text = if (freeformA11yOn) "ON" else "OFF",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (freeformA11yOn) DexEmerald else Color(0xFFFFA53B),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                    ),
                                )
                            }
                        }
                    }
                    item {
                        SettingsSectionTitle("Izin Jendela Mengambang & Penyimpanan")
                        Spacer(modifier = Modifier.height(6.dp))
                        val overlayOn = uiState.overlayPermissionGranted
                        val storageLabel = uiState.storageTreeLabel
                        OneUiSettingsGroup {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenOverlayPermission)
                                    .padding(horizontal = 14.dp, vertical = 11.dp)
                                    .testTag("settings_overlay_permission_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Rounded.Layers,
                                    contentDescription = null,
                                    tint = if (overlayOn) DexEmerald else DexBlue,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Izin Jendela Mengambang (Overlay)",
                                        style = MaterialTheme.typography.titleSmall.copy(color = fg, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
                                    )
                                    Text(
                                        text = if (overlayOn) "Diizinkan • Tampil di atas aplikasi lain" else "Belum diizinkan • Ketuk untuk membuka izin HP",
                                        style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 8.8.sp),
                                    )
                                }
                                Text(
                                    text = if (overlayOn) "AKTIF" else "IZINKAN",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (overlayOn) DexEmerald else DexBlue,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.2.sp,
                                    ),
                                )
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = fg.copy(alpha = 0.08f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onRequestStorageAccess)
                                    .padding(horizontal = 14.dp, vertical = 11.dp)
                                    .testTag("settings_storage_access_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Rounded.Storage,
                                    contentDescription = null,
                                    tint = if (!storageLabel.isNullOrBlank()) DexEmerald else DexBlue,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Akses Folder Penyimpanan",
                                        style = MaterialTheme.typography.titleSmall.copy(color = fg, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
                                    )
                                    Text(
                                        text = if (!storageLabel.isNullOrBlank()) "Diizinkan: $storageLabel" else "Pilih folder aman (tanpa izin baca semua file)",
                                        style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 8.8.sp),
                                    )
                                }
                                Text(
                                    text = if (!storageLabel.isNullOrBlank()) "UBAH" else "PILIH",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (!storageLabel.isNullOrBlank()) DexEmerald else DexBlue,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.2.sp,
                                    ),
                                )
                            }
                        }
                    }
                    item {
                        OneUiSettingsGroup {
                            OneUiSwitchRow(
                                title = "Taskbar di Semua Aplikasi",
                                subtitle = "Tampilkan taskbar DeX & Control Center mengambang",
                                checked = uiState.persistentTaskbarEnabled,
                                testTag = "settings_persistent_taskbar_toggle",
                                onCheckedChange = onTogglePersistentTaskbar,
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = fg.copy(alpha = 0.08f))
                            OneUiSwitchRow(
                                title = "Aktifkan Freeform Windows",
                                subtitle = "Tampilkan kontrol & ukuran jendela mengambang",
                                checked = uiState.freeformEnabled,
                                testTag = "settings_freeform_toggle",
                                onCheckedChange = onToggleFreeform,
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = fg.copy(alpha = 0.08f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenAccessibilitySettings)
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("settings_open_accessibility_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.AccessibilityNew, contentDescription = null, tint = DexBlue, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Buka Pengaturan Aksesibilitas HP",
                                        style = MaterialTheme.typography.titleSmall.copy(color = DexBlue, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
                                    )
                                    Text(
                                        text = "Nyalakan \"LiteDeX Taskbar\" & \"LiteDeX Freeform Windows\"",
                                        style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 8.8.sp),
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = DexBlue, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    item {
                        SettingsSectionTitle("Ukuran & Posisi Awal Freeform")
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(FreeformWindowPreset.entries) { preset ->
                                val selected = uiState.freeformPreset == preset
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) DexBlue else fg.copy(alpha = 0.07f))
                                        .clickable { onSetFreeformPreset(preset) }
                                        .padding(horizontal = 11.dp, vertical = 8.dp)
                                        .testTag("freeform_preset_${preset.id}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = preset.shortLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (selected) Color.White else fg,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 10.sp,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
                3 -> {
                    item {
                        SettingsSectionTitle("Orientasi Layar Samsung DeX")
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OrientationMode.entries.forEach { mode ->
                                val selected = uiState.orientationMode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) DexBlue else fg.copy(alpha = 0.07f))
                                        .clickable { onSetOrientation(mode) }
                                        .padding(vertical = 10.dp)
                                        .testTag("orientation_${mode.id}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (selected) Color.White else fg,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Text(
                            text = "Mode Auto menyesuaikan tampilan desktop, jendela mengambang, dan taskbar secara otomatis saat HP diputar antara Potret dan Lanskap.",
                            style = MaterialTheme.typography.labelSmall.copy(color = subtle),
                        )
                    }
                }
                4 -> {
                    item {
                        SettingsSectionTitle("Optimasi Performa Oppo A3s")
                        Spacer(modifier = Modifier.height(6.dp))
                        OneUiSettingsGroup {
                            OneUiSwitchRow("Mode Hemat RAM", "Matikan bayangan & perkecil ikon untuk RAM 2GB/3GB", uiState.ramSaverMode, "settings_ram_saver", onToggleRamSaver)
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(DexTeal.copy(alpha = 0.12f))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = DexTeal, modifier = Modifier.size(20.dp))
                            Column {
                                Text(uiState.systemStatus.deviceModel, style = MaterialTheme.typography.labelMedium.copy(color = fg, fontWeight = FontWeight.Bold))
                                Text(
                                    "RAM tersisa ${uiState.systemStatus.freeRamMb} MB dari ${uiState.systemStatus.totalRamMb} MB",
                                    style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontFamily = JetBrainsMono),
                                )
                            }
                        }
                    }
                }
                else -> {
                    item {
                        SettingsSectionTitle("Aplikasi Layar Utama")
                        Spacer(modifier = Modifier.height(6.dp))
                        OneUiSettingsGroup {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onSetDefaultLauncher)
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("settings_default_launcher_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, tint = DexBlue, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (uiState.isDefaultLauncher) "LiteDeX sudah Launcher Utama" else "Jadikan Launcher Utama",
                                        style = MaterialTheme.typography.titleSmall.copy(color = fg, fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
                                    )
                                    Text(
                                        text = "Ketuk untuk membuka pengaturan Aplikasi Beranda",
                                        style = MaterialTheme.typography.labelSmall.copy(color = subtle),
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = subtle, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    item {
                        SettingsSectionTitle("Latar Belakang & Taskbar Tetap")
                        Spacer(modifier = Modifier.height(6.dp))
                        OneUiSettingsGroup {
                            OneUiSwitchRow(
                                title = "Tetap Berjalan di Latar Belakang",
                                subtitle = "Saat ditutup, LiteDeX tetap aktif agar cepat dibuka kembali",
                                checked = uiState.keepAliveInBackground,
                                testTag = "settings_keep_alive_toggle",
                                onCheckedChange = onToggleKeepAlive,
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = fg.copy(alpha = 0.08f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenAccessibilitySettings)
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("settings_launcher_accessibility_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Rounded.Layers,
                                    contentDescription = null,
                                    tint = if (uiState.accessibilityServiceEnabled) DexEmerald else Color(0xFFFFA53B),
                                    modifier = Modifier.size(19.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (uiState.accessibilityServiceEnabled) {
                                            "Taskbar Aksesibilitas Aktif"
                                        } else {
                                            "Aktifkan Taskbar Aksesibilitas"
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(color = fg, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
                                    )
                                    Text(
                                        text = "Tampilkan taskbar LiteDeX saat memakai aplikasi lain",
                                        style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 9.sp),
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = subtle, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            }
        }

        if (isNarrow) {
            Column(modifier = Modifier.fillMaxSize()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(fg.copy(alpha = 0.035f))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(categories) { idx, (label, icon, badgeColor) ->
                        val selected = activeCategory == idx
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) DexBlue.copy(alpha = 0.16f) else fg.copy(alpha = 0.06f))
                                .clickable { activeCategory = idx }
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (selected) DexBlue else fg.copy(alpha = 0.88f),
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 9.5.sp,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.6.dp, color = fg.copy(alpha = 0.1f))
                SettingsPane(modifier = Modifier.weight(1f).fillMaxWidth())
            }
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left One UI Settings Category Rail
                Column(
                    modifier = Modifier
                        .width(138.dp)
                        .fillMaxHeight()
                        .background(fg.copy(alpha = 0.035f))
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "Pengaturan DeX",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = subtle,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                    categories.forEachIndexed { idx, (label, icon, badgeColor) ->
                        val selected = activeCategory == idx
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) DexBlue.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable { activeCategory = idx }
                                .padding(horizontal = 7.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (selected) DexBlue else fg.copy(alpha = 0.88f),
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 10.sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .width(0.6.dp)
                        .fillMaxHeight()
                        .background(fg.copy(alpha = 0.1f)),
                )

                SettingsPane(modifier = Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun SettingsSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
        ),
    )
}

@Composable
private fun OneUiSettingsGroup(content: @Composable () -> Unit) {
    val fg = MaterialTheme.colorScheme.onSurface
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(fg.copy(alpha = 0.045f))
            .border(0.5.dp, fg.copy(alpha = 0.08f), RoundedCornerShape(16.dp)),
    ) {
        content()
    }
}

@Composable
private fun OneUiSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    val fg = MaterialTheme.colorScheme.onSurface
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(color = fg, fontSize = 11.5.sp))
            Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 9.5.sp))
        }
        Spacer(modifier = Modifier.width(8.dp))
        OneUiSwitch(checked = checked, onCheckedChange = onCheckedChange, testTag = testTag)
    }
}

@Composable
fun OneUiSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val trackColor = if (checked) DexBlue else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
    Box(
        modifier = Modifier
            .width(38.dp)
            .height(22.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable { onCheckedChange(!checked) }
            .padding(2.5.dp)
            .testTag(testTag),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .size(17.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}
