package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DrawerStyle
import com.example.data.InstalledApp
import com.example.ui.theme.DexBlue
import com.example.ui.theme.DexDarkBorder
import com.example.ui.theme.DexDarkPanel
import com.example.ui.theme.DexDarkText
import com.example.ui.theme.DexLightBorder
import com.example.ui.theme.DexLightPanel
import com.example.ui.theme.DexLightText

@Composable
fun DexAppDrawer(
    apps: List<InstalledApp>,
    isLoading: Boolean,
    drawerStyle: DrawerStyle,
    selectedTab: Int,
    searchQuery: String,
    darkMode: Boolean,
    ramSaverMode: Boolean,
    freeformEnabled: Boolean,
    freeformReady: Boolean = false,
    isCompactWidth: Boolean,
    onTabChange: (Int) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleStyle: () -> Unit,
    onToggleFreeform: () -> Unit,
    onAppClick: (InstalledApp) -> Unit,
    onAppLongClick: (InstalledApp) -> Unit,
    onLockClick: () -> Unit,
    onExitClick: () -> Unit,
    onRamSaverClick: () -> Unit,
    onDismiss: () -> Unit,
    panelBgColor: Color? = null,
    modifier: Modifier = Modifier,
) {
    val isFullscreen = drawerStyle == DrawerStyle.FULLSCREEN
    val panelBg = when {
        isFullscreen && darkMode -> Color(0xE81C1D21)
        panelBgColor != null -> panelBgColor
        darkMode && ramSaverMode -> Color(0xF51B202B)
        darkMode -> DexDarkPanel
        ramSaverMode -> Color(0xF5EEF2F7)
        else -> DexLightPanel
    }
    val fg = if (darkMode) DexDarkText else DexLightText
    val subtle = fg.copy(alpha = 0.70f)
    val border = if (darkMode) Color.White.copy(alpha = 0.16f) else DexLightBorder

    val filteredApps = remember(apps, selectedTab, searchQuery) {
        val base = if (selectedTab == 1) {
            apps.filter { it.isBuiltIn }
        } else {
            apps
        }
        if (searchQuery.isBlank()) {
            base
        } else {
            val q = searchQuery.trim().lowercase()
            base.filter { it.label.lowercase().contains(q) }
        }
    }

    val shape = RoundedCornerShape(if (isFullscreen) 0.dp else 26.dp)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .then(
                    if (isFullscreen) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier
                            .padding(
                                horizontal = if (isCompactWidth) 12.dp else 56.dp,
                                vertical = 10.dp,
                            )
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .fillMaxHeight(0.88f)
                            .let { if (ramSaverMode) it else it.shadow(22.dp, shape) }
                    },
                )
                .clip(shape)
                .background(panelBg)
                .border(width = if (isFullscreen) 0.dp else 0.75.dp, color = border, shape = shape)
                .clickable(enabled = false, onClick = {})
                .testTag("dex_app_drawer"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (isCompactWidth) 14.dp else 20.dp, vertical = 10.dp),
            ) {
                // Header: Freeform Pill + Personal / Alat DeX tabs (Reference 2 style) + style toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val pillColor = when {
                        freeformEnabled && freeformReady -> DexBlue
                        freeformEnabled -> Color(0xFFFFA53B)
                        else -> subtle
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (freeformEnabled) pillColor.copy(alpha = 0.20f) else fg.copy(alpha = 0.08f),
                            )
                            .border(
                                0.6.dp,
                                if (freeformEnabled) pillColor.copy(alpha = 0.55f) else fg.copy(alpha = 0.14f),
                                CircleShape,
                            )
                            .clickable(onClick = onToggleFreeform)
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                            .testTag("drawer_freeform_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 3.dp else 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = "Mode Freeform",
                            tint = pillColor,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = when {
                                isCompactWidth && freeformEnabled && freeformReady -> "Freeform"
                                isCompactWidth && freeformEnabled -> "Setup"
                                isCompactWidth -> "Penuh"
                                freeformEnabled && freeformReady -> "Freeform Aktif"
                                freeformEnabled -> "Freeform • Setup"
                                else -> "Layar Penuh"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = pillColor,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = if (isCompactWidth) 9.sp else 9.5.sp,
                            ),
                            maxLines = 1,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 8.dp else 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DrawerTabItem(
                            label = "Personal",
                            selected = selectedTab == 0,
                            fg = fg,
                            subtle = subtle,
                            compact = isCompactWidth,
                            testTag = "drawer_tab_personal",
                            onClick = { onTabChange(0) },
                        )
                        DrawerTabItem(
                            label = "Alat DeX",
                            selected = selectedTab == 1,
                            fg = fg,
                            subtle = subtle,
                            compact = isCompactWidth,
                            testTag = "drawer_tab_work",
                            onClick = { onTabChange(1) },
                        )
                    }

                    IconButton(
                        onClick = onToggleStyle,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("drawer_style_toggle"),
                    ) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            contentDescription = "Ubah Ukuran Laci",
                            tint = subtle,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // App grid
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        isLoading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = DexBlue, strokeWidth = 2.5.dp)
                            }
                        }
                        filteredApps.isEmpty() -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Tidak ada aplikasi cocok dengan \"$searchQuery\"",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = subtle),
                                )
                            }
                        }
                        else -> {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 68.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(filteredApps, key = { it.uniqueKey }) { app ->
                                    DexAppTile(
                                        app = app,
                                        showLabel = true,
                                        iconSize = 36.dp,
                                        labelColor = fg,
                                        labelShadow = false,
                                        ramSaverMode = ramSaverMode,
                                        testTag = "drawer_app_${app.uniqueKey}",
                                        onClick = { onAppClick(app) },
                                        onLongClick = { onAppLongClick(app) },
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Bottom row: Optional Fullscreen quick menu (Reference 3!) + Rounded Search Bar (Reference 2!)
                if (isFullscreen && isCompactWidth) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DrawerActionPill(Icons.Rounded.Speed, "Hemat RAM", ramSaverMode, fg, onRamSaverClick)
                        DrawerActionPill(Icons.Rounded.Lock, "Kunci", false, fg, onLockClick)
                        DrawerActionPill(Icons.AutoMirrored.Rounded.ExitToApp, "Keluar", false, fg, onExitClick)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (isFullscreen && !isCompactWidth) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DrawerActionPill(Icons.Rounded.Speed, "Hemat RAM", ramSaverMode, fg, onRamSaverClick)
                            DrawerActionPill(Icons.Rounded.Lock, "Kunci DeX", false, fg, onLockClick)
                            DrawerActionPill(Icons.AutoMirrored.Rounded.ExitToApp, "Keluar DeX", false, fg, onExitClick)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(fg.copy(alpha = 0.12f))
                            .border(0.5.dp, fg.copy(alpha = 0.18f), CircleShape)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = subtle,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = fg),
                            cursorBrush = SolidColor(DexBlue),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("drawer_search_input"),
                            decorationBox = { inner ->
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Cari aplikasi...",
                                        style = MaterialTheme.typography.bodyMedium.copy(color = subtle),
                                    )
                                }
                                inner()
                            },
                        )
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Bersihkan", tint = subtle, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerTabItem(
    label: String,
    selected: Boolean,
    fg: Color,
    subtle: Color,
    compact: Boolean = false,
    testTag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                color = if (selected) fg else subtle,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = if (compact) 12.5.sp else 14.sp,
            ),
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .width(if (selected) 26.dp else 0.dp)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(if (selected) DexBlue else Color.Transparent),
        )
    }
}

@Composable
private fun DrawerActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    fg: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (active) DexBlue.copy(alpha = 0.25f) else fg.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = if (active) DexBlue else fg, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = fg, fontWeight = FontWeight.Medium))
    }
}
