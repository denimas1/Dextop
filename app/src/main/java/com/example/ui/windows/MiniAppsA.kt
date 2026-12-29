package com.example.ui.windows

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DeviceIntegration
import com.example.data.DexNote
import com.example.data.SystemStatus
import com.example.ui.theme.DexBlue
import com.example.ui.theme.DexEmerald
import com.example.ui.theme.IconFiles
import com.example.ui.theme.JetBrainsMono
import java.util.Locale

// ---- 1. SAMSUNG NOTES DeX STYLE (Reference 1 center window!) ----

@Composable
fun NotesWindowContent(
    notes: List<DexNote>,
    selectedNoteId: String?,
    onSelectNote: (String) -> Unit,
    onCreateNote: () -> Unit,
    onUpdateNote: (String, String, String) -> Unit,
    onDeleteNote: (String) -> Unit,
) {
    val activeNote = notes.firstOrNull { it.id == selectedNoteId } ?: notes.firstOrNull()
    var isBold by remember { mutableStateOf(false) }
    var isItalic by remember { mutableStateOf(false) }
    var isUnderline by remember { mutableStateOf(false) }
    var alignMode by remember { mutableStateOf(0) } // 0 = left, 1 = center, 2 = right
    val undoStack = remember(activeNote?.id) { mutableStateListOf<String>() }
    val redoStack = remember(activeNote?.id) { mutableStateListOf<String>() }

    val fg = MaterialTheme.colorScheme.onSurface
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isNarrow = maxWidth < 430.dp

        @Composable
        fun EditorPane(modifier: Modifier) {
            if (activeNote == null) {
                Box(
                    modifier = modifier,
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Belum ada catatan.\nTekan + untuk mulai menulis.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = subtle),
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Column(modifier = modifier) {
                    // Header row (title + saved indicator + delete) matching Reference 1
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            BasicTextField(
                                value = activeNote.title,
                                onValueChange = { onUpdateNote(activeNote.id, it, activeNote.content) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.titleSmall.copy(
                                    color = fg,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                ),
                                cursorBrush = SolidColor(DexBlue),
                                modifier = Modifier.testTag("notes_title_input"),
                                decorationBox = { inner ->
                                    if (activeNote.title.isEmpty()) {
                                        Text("Judul dokumen...", color = subtle, style = MaterialTheme.typography.titleSmall)
                                    }
                                    inner()
                                },
                            )
                            Text(
                                text = "Perubahan disimpan otomatis",
                                style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 8.5.sp),
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(DexBlue.copy(alpha = 0.12f))
                                .clickable(onClick = onCreateNote)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = DexBlue, modifier = Modifier.size(12.dp))
                            Text("Baru", style = MaterialTheme.typography.labelSmall.copy(color = DexBlue, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .clickable { onDeleteNote(activeNote.id) }
                                .testTag("notes_delete_btn"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Hapus",
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }

                    // Exact Samsung DeX Docs Pill Toolbar (↩ ↪ | B I U | ≡ | • ) from Reference 1
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp)
                            .clip(CircleShape)
                            .background(fg.copy(alpha = 0.065f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        ToolbarIconBtn(Icons.AutoMirrored.Rounded.Undo, "Urungkan", fg.copy(alpha = if (undoStack.isNotEmpty()) 0.85f else 0.3f)) {
                            if (undoStack.isNotEmpty()) {
                                redoStack.add(activeNote.content)
                                onUpdateNote(activeNote.id, activeNote.title, undoStack.removeAt(undoStack.lastIndex))
                            }
                        }
                        ToolbarIconBtn(Icons.AutoMirrored.Rounded.Redo, "Ulangi", fg.copy(alpha = if (redoStack.isNotEmpty()) 0.85f else 0.3f)) {
                            if (redoStack.isNotEmpty()) {
                                undoStack.add(activeNote.content)
                                onUpdateNote(activeNote.id, activeNote.title, redoStack.removeAt(redoStack.lastIndex))
                            }
                        }
                        ToolbarDivider(fg)
                        FormatPillBtn("B", isBold, fg, fontWeight = FontWeight.Bold) { isBold = !isBold }
                        FormatPillBtn("I", isItalic, fg, fontStyle = FontStyle.Italic) { isItalic = !isItalic }
                        FormatPillBtn("U", isUnderline, fg, textDecoration = TextDecoration.Underline) { isUnderline = !isUnderline }
                        ToolbarDivider(fg)
                        val alignIcon = when (alignMode) {
                            1 -> Icons.Rounded.FormatAlignCenter
                            2 -> Icons.AutoMirrored.Rounded.FormatAlignRight
                            else -> Icons.AutoMirrored.Rounded.FormatAlignLeft
                        }
                        ToolbarIconBtn(alignIcon, "Perataan", fg.copy(alpha = 0.8f)) {
                            alignMode = (alignMode + 1) % 3
                        }
                        ToolbarIconBtn(Icons.AutoMirrored.Rounded.FormatListBulleted, "Poin", fg.copy(alpha = 0.8f)) {
                            undoStack.add(activeNote.content)
                            redoStack.clear()
                            val suffix = if (activeNote.content.endsWith("\n") || activeNote.content.isEmpty()) "• " else "\n• "
                            onUpdateNote(activeNote.id, activeNote.title, activeNote.content + suffix)
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "${activeNote.content.length} kar.",
                            style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 9.sp, fontFamily = JetBrainsMono),
                            maxLines = 1,
                            modifier = Modifier.padding(end = 6.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    BasicTextField(
                        value = activeNote.content,
                        onValueChange = { newText ->
                            if (undoStack.lastOrNull() != activeNote.content && undoStack.size < 25) {
                                undoStack.add(activeNote.content)
                            }
                            redoStack.clear()
                            onUpdateNote(activeNote.id, activeNote.title, newText)
                        },
                        textStyle = TextStyle(
                            color = fg.copy(alpha = 0.92f),
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = if (isUnderline) TextDecoration.Underline else TextDecoration.None,
                            textAlign = when (alignMode) {
                                1 -> TextAlign.Center
                                2 -> TextAlign.End
                                else -> TextAlign.Start
                            },
                            fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
                        ),
                        cursorBrush = SolidColor(DexBlue),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .testTag("notes_body_input"),
                        decorationBox = { inner ->
                            if (activeNote.content.isEmpty()) {
                                Text("Mulai mengetik dokumen...", color = subtle, style = MaterialTheme.typography.bodyMedium)
                            }
                            inner()
                        },
                    )
                }
            }
        }

        if (isNarrow) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(fg.copy(alpha = 0.035f))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(DexBlue.copy(alpha = 0.14f))
                            .clickable(onClick = onCreateNote)
                            .testTag("notes_add_btn"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Tambah Catatan",
                            tint = DexBlue,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(notes, key = { it.id }) { note ->
                            val isSelected = note.id == activeNote?.id
                            Text(
                                text = note.title.ifBlank { "Tanpa Judul" },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) DexBlue else fg,
                                    fontSize = 10.sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isSelected) DexBlue.copy(alpha = 0.16f) else fg.copy(alpha = 0.06f))
                                    .clickable { onSelectNote(note.id) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.6.dp, color = fg.copy(alpha = 0.1f))
                EditorPane(modifier = Modifier.weight(1f).fillMaxWidth())
            }
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left One UI Notes List Sidebar
                Column(
                    modifier = Modifier
                        .width(126.dp)
                        .fillMaxHeight()
                        .background(fg.copy(alpha = 0.035f))
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Semua catatan",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = fg.copy(alpha = 0.85f),
                                fontSize = 10.sp,
                            ),
                        )
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(DexBlue.copy(alpha = 0.14f))
                                .clickable(onClick = onCreateNote)
                                .testTag("notes_add_btn"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Tambah Catatan",
                                tint = DexBlue,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        items(notes, key = { it.id }) { note ->
                            val isSelected = note.id == activeNote?.id
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) DexBlue.copy(alpha = 0.14f) else Color.Transparent)
                                    .clickable { onSelectNote(note.id) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = note.title.ifBlank { "Tanpa Judul" },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) DexBlue else fg,
                                        fontSize = 10.sp,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = note.content.ifBlank { "Kosong" },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = subtle,
                                        fontSize = 8.5.sp,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .width(0.6.dp)
                        .fillMaxHeight()
                        .background(fg.copy(alpha = 0.1f)),
                )

                EditorPane(modifier = Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun ToolbarDivider(fg: Color) {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(0.8.dp)
            .height(14.dp)
            .background(fg.copy(alpha = 0.16f)),
    )
}

@Composable
private fun ToolbarIconBtn(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun FormatPillBtn(
    label: String,
    active: Boolean,
    fg: Color,
    fontWeight: FontWeight = FontWeight.Medium,
    fontStyle: FontStyle = FontStyle.Normal,
    textDecoration: TextDecoration = TextDecoration.None,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 24.dp, height = 22.dp)
            .clip(CircleShape)
            .background(if (active) DexBlue.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (active) DexBlue else fg.copy(alpha = 0.85f),
                fontWeight = fontWeight,
                fontStyle = fontStyle,
                textDecoration = textDecoration,
                fontSize = 11.sp,
            ),
        )
    }
}

// ---- 2. SAMSUNG MY FILES DeX STYLE (Two-Pane PC File Explorer!) ----

private data class ExplorerFolder(
    val name: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
)

@Composable
fun FilesWindowContent(
    systemStatus: SystemStatus,
    installedAppsCount: Int,
) {
    val context = LocalContext.current
    var selectedSection by remember { mutableStateOf("Penyimpanan Internal") }
    val fg = MaterialTheme.colorScheme.onSurface
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant
    val usedPct = if (systemStatus.totalStorageGb > 0f) {
        (systemStatus.usedStorageGb / systemStatus.totalStorageGb).coerceIn(0f, 1f)
    } else {
        0f
    }

    val sidebarItems = listOf(
        "Terbaru" to Icons.Rounded.History,
        "Penyimpanan Internal" to Icons.Rounded.SdStorage,
        "Gambar" to Icons.Rounded.Image,
        "Video" to Icons.Rounded.VideoLibrary,
        "Audio" to Icons.Rounded.MusicNote,
        "Dokumen" to Icons.Rounded.Description,
        "Unduhan" to Icons.Rounded.Download,
    )

    val folders = listOf(
        ExplorerFolder("DCIM", "Kamera & foto", Icons.Rounded.PhotoCamera, Color(0xFFFFB53B)),
        ExplorerFolder("Documents", "Dokumen & catatan", Icons.Rounded.Description, Color(0xFF4CA3FF)),
        ExplorerFolder("Download", "File unduhan", Icons.Rounded.Download, Color(0xFF43C47D)),
        ExplorerFolder("Pictures", "Galeri gambar", Icons.Rounded.Image, Color(0xFFE83E8C)),
        ExplorerFolder("Music", "Audio & lagu", Icons.Rounded.MusicNote, Color(0xFFFF7849)),
        ExplorerFolder("Android", "$installedAppsCount aplikasi", Icons.Rounded.Android, Color(0xFF00B8A9)),
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isNarrow = maxWidth < 430.dp

        @Composable
        fun ExplorerPane(modifier: Modifier) {
            Column(modifier = modifier) {
                // Breadcrumb toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(fg.copy(alpha = 0.025f))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.SdStorage, contentDescription = null, tint = IconFiles, modifier = Modifier.size(14.dp))
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = subtle, modifier = Modifier.size(14.dp))
                    Text(
                        text = selectedSection,
                        style = MaterialTheme.typography.labelMedium.copy(color = fg, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(DexBlue.copy(alpha = 0.14f))
                            .clickable { DeviceIntegration.openSystemFileManager(context) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("files_open_system_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = DexBlue, modifier = Modifier.size(13.dp))
                        Text("Buka File", style = MaterialTheme.typography.labelSmall.copy(color = DexBlue, fontWeight = FontWeight.SemiBold, fontSize = 9.5.sp))
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = fg.copy(alpha = 0.1f))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Storage banner bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(fg.copy(alpha = 0.05f))
                            .border(0.5.dp, fg.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.SdStorage, contentDescription = null, tint = IconFiles, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Penyimpanan Perangkat",
                                    style = MaterialTheme.typography.labelSmall.copy(color = fg, fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1f / %.1f GB (%d%%)", systemStatus.usedStorageGb, systemStatus.totalStorageGb, (usedPct * 100).toInt()),
                                    style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontFamily = JetBrainsMono, fontSize = 9.sp),
                                    maxLines = 1,
                                )
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            LinearProgressIndicator(
                                progress = { usedPct },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape),
                                color = IconFiles,
                                trackColor = fg.copy(alpha = 0.12f),
                            )
                        }
                    }

                    // Classic DeX folder grid
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 86.dp),
                        contentPadding = PaddingValues(2.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        items(folders) { folder ->
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(fg.copy(alpha = 0.04f))
                                    .clickable { DeviceIntegration.openSystemFileManager(context) }
                                    .padding(horizontal = 6.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = folder.name,
                                    tint = folder.tint,
                                    modifier = Modifier.size(30.dp),
                                )
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.labelSmall.copy(color = fg, fontWeight = FontWeight.Medium, fontSize = 10.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = folder.subtitle,
                                    style = MaterialTheme.typography.labelSmall.copy(color = subtle, fontSize = 8.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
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
                    items(sidebarItems) { (label, icon) ->
                        val active = selectedSection == label
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) DexBlue.copy(alpha = 0.16f) else fg.copy(alpha = 0.06f))
                                .clickable { selectedSection = label }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (active) DexBlue else fg.copy(alpha = 0.65f),
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (active) DexBlue else fg.copy(alpha = 0.85f),
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 9.5.sp,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.6.dp, color = fg.copy(alpha = 0.1f))
                ExplorerPane(modifier = Modifier.weight(1f).fillMaxWidth())
            }
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left Explorer Navigation Rail
                Column(
                    modifier = Modifier
                        .width(142.dp)
                        .fillMaxHeight()
                        .background(fg.copy(alpha = 0.035f))
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "File Saya",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = subtle,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                    sidebarItems.forEach { (label, icon) ->
                        val active = selectedSection == label
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) DexBlue.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable {
                                    selectedSection = label
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (active) DexBlue else fg.copy(alpha = 0.65f),
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (active) DexBlue else fg.copy(alpha = 0.85f),
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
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

                ExplorerPane(modifier = Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

// ---- 3. SAMSUNG ONE UI CALCULATOR DeX STYLE ----

@Composable
fun CalculatorWindowContent() {
    var display by remember { mutableStateOf("0") }
    var previousValue by remember { mutableStateOf<Double?>(null) }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var resetOnNextDigit by remember { mutableStateOf(false) }

    val fg = MaterialTheme.colorScheme.onSurface
    val subtle = MaterialTheme.colorScheme.onSurfaceVariant

    fun formatResult(value: Double): String {
        return if (value % 1.0 == 0.0 && kotlin.math.abs(value) < 1e12) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
        }
    }

    fun calculate(a: Double, b: Double, op: String): Double = when (op) {
        "+" -> a + b
        "−" -> a - b
        "×" -> a * b
        "÷" -> if (b != 0.0) a / b else 0.0
        else -> b
    }

    fun onKey(key: String) {
        when (key) {
            "C" -> {
                display = "0"
                previousValue = null
                pendingOp = null
                resetOnNextDigit = false
            }
            "DEL" -> {
                display = if (display.length <= 1 || resetOnNextDigit) "0" else display.dropLast(1)
            }
            "%" -> {
                val cur = display.toDoubleOrNull() ?: 0.0
                display = formatResult(cur / 100.0)
            }
            "+", "−", "×", "÷" -> {
                val cur = display.toDoubleOrNull() ?: 0.0
                if (previousValue != null && pendingOp != null && !resetOnNextDigit) {
                    val res = calculate(previousValue!!, cur, pendingOp!!)
                    display = formatResult(res)
                    previousValue = res
                } else {
                    previousValue = cur
                }
                pendingOp = key
                resetOnNextDigit = true
            }
            "=" -> {
                val cur = display.toDoubleOrNull() ?: 0.0
                if (previousValue != null && pendingOp != null) {
                    val res = calculate(previousValue!!, cur, pendingOp!!)
                    display = formatResult(res)
                    previousValue = null
                    pendingOp = null
                    resetOnNextDigit = true
                }
            }
            "." -> {
                if (resetOnNextDigit) {
                    display = "0."
                    resetOnNextDigit = false
                } else if (!display.contains(".")) {
                    display += "."
                }
            }
            else -> {
                display = if (display == "0" || resetOnNextDigit) {
                    resetOnNextDigit = false
                    key
                } else {
                    (display + key).take(14)
                }
            }
        }
    }

    val rows = listOf(
        listOf("C", "DEL", "%", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "−"),
        listOf("1", "2", "3", "+"),
        listOf("0", ".", "="),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                text = if (previousValue != null && pendingOp != null) {
                    "${formatResult(previousValue!!)} $pendingOp"
                } else {
                    " "
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    color = DexBlue,
                    fontFamily = JetBrainsMono,
                ),
            )
            Text(
                text = display,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = JetBrainsMono,
                    fontSize = 28.sp,
                    color = fg,
                    fontWeight = FontWeight.Light,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("calc_display"),
            )
        }

        HorizontalDivider(thickness = 0.6.dp, color = fg.copy(alpha = 0.12f))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    row.forEach { key ->
                        val isOp = key in listOf("+", "−", "×", "÷")
                        val isEq = key == "="
                        val isClear = key == "C"
                        val isAction = key in listOf("DEL", "%")
                        val btnBg = when {
                            isEq -> DexEmerald
                            isOp || isAction || isClear -> fg.copy(alpha = 0.08f)
                            else -> fg.copy(alpha = 0.045f)
                        }
                        val btnFg = when {
                            isEq -> Color.White
                            isClear -> Color(0xFFE05353)
                            isOp -> DexEmerald
                            isAction -> subtle
                            else -> fg
                        }
                        Box(
                            modifier = Modifier
                                .weight(if (key == "0") 2f else 1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(btnBg)
                                .clickable { onKey(key) }
                                .testTag("calc_key_$key"),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (key == "DEL") {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                    contentDescription = "Hapus",
                                    tint = DexEmerald,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMono,
                                        color = btnFg,
                                        fontSize = if (isOp || isEq) 17.sp else 15.sp,
                                        fontWeight = if (isOp || isEq || isClear) FontWeight.SemiBold else FontWeight.Normal,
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
