package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class DexPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadWallpaper(): WallpaperPreset {
        val id = prefs.getString(KEY_WALLPAPER, WallpaperPreset.WARM_SILK.id)
        return WallpaperPreset.entries.firstOrNull { it.id == id } ?: WallpaperPreset.WARM_SILK
    }

    fun saveWallpaper(preset: WallpaperPreset) {
        prefs.edit().putString(KEY_WALLPAPER, preset.id).apply()
    }

    fun loadDarkMode(): Boolean = prefs.getBoolean(KEY_DARK_MODE, true)

    fun saveDarkMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_MODE, enabled).apply()
    }

    fun loadRamSaverMode(): Boolean = prefs.getBoolean(KEY_RAM_SAVER, false)

    fun saveRamSaverMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_RAM_SAVER, enabled).apply()
    }

    fun loadOrientationMode(): OrientationMode {
        val id = prefs.getString(KEY_ORIENTATION, OrientationMode.AUTO.id)
        return OrientationMode.entries.firstOrNull { it.id == id } ?: OrientationMode.AUTO
    }

    fun saveOrientationMode(mode: OrientationMode) {
        prefs.edit().putString(KEY_ORIENTATION, mode.id).apply()
    }

    fun loadDrawerStyle(): DrawerStyle {
        val id = prefs.getString(KEY_DRAWER_STYLE, DrawerStyle.FLOATING.id)
        return DrawerStyle.entries.firstOrNull { it.id == id } ?: DrawerStyle.FLOATING
    }

    fun saveDrawerStyle(style: DrawerStyle) {
        prefs.edit().putString(KEY_DRAWER_STYLE, style.id).apply()
    }

    fun loadShowDock(): Boolean = prefs.getBoolean(KEY_SHOW_DOCK, true)

    fun saveShowDock(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_DOCK, show).apply()
    }

    fun loadShowDesktopLabels(): Boolean = prefs.getBoolean(KEY_SHOW_LABELS, true)

    fun saveShowDesktopLabels(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_LABELS, show).apply()
    }

    fun loadFreeformEnabled(): Boolean = prefs.getBoolean(KEY_FREEFORM_ENABLED, true)

    fun saveFreeformEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FREEFORM_ENABLED, enabled).apply()
    }

    fun loadFreeformPreset(): FreeformWindowPreset {
        val id = prefs.getString(KEY_FREEFORM_PRESET, FreeformWindowPreset.FLOATING_MEDIUM.id)
        return FreeformWindowPreset.entries.firstOrNull { it.id == id }
            ?: FreeformWindowPreset.FLOATING_MEDIUM
    }

    fun saveFreeformPreset(preset: FreeformWindowPreset) {
        prefs.edit().putString(KEY_FREEFORM_PRESET, preset.id).apply()
    }

    fun loadPinnedDesktopKeys(): List<String> {
        val raw = prefs.getString(KEY_PINNED_DESKTOP, null) ?: return BuiltInAppId.entries.map { it.id }
        return decodeStringList(raw).ifEmpty { BuiltInAppId.entries.map { it.id } }
    }

    fun savePinnedDesktopKeys(keys: List<String>) {
        prefs.edit().putString(KEY_PINNED_DESKTOP, encodeStringList(keys)).apply()
    }

    fun loadPinnedDockKeys(): List<String> {
        val defaults = listOf(
            BuiltInAppId.FILES.id,
            BuiltInAppId.NOTES.id,
            BuiltInAppId.BROWSER.id,
            BuiltInAppId.CALCULATOR.id,
            BuiltInAppId.MONITOR.id,
            BuiltInAppId.SETTINGS.id,
        )
        val raw = prefs.getString(KEY_PINNED_DOCK, null) ?: return defaults
        return decodeStringList(raw).ifEmpty { defaults }
    }

    fun savePinnedDockKeys(keys: List<String>) {
        prefs.edit().putString(KEY_PINNED_DOCK, encodeStringList(keys)).apply()
    }

    fun loadNotes(): List<DexNote> {
        val raw = prefs.getString(KEY_NOTES, null)
        if (raw.isNullOrBlank()) {
            return defaultNotes()
        }
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<DexNote>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    DexNote(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        content = obj.getString("content"),
                        updatedAtMillis = obj.optLong("updatedAt", System.currentTimeMillis()),
                    ),
                )
            }
            if (list.isEmpty()) defaultNotes() else list
        } catch (_: Exception) {
            defaultNotes()
        }
    }

    fun saveNotes(notes: List<DexNote>) {
        val array = JSONArray()
        notes.forEach { note ->
            val obj = JSONObject().apply {
                put("id", note.id)
                put("title", note.title)
                put("content", note.content)
                put("updatedAt", note.updatedAtMillis)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_NOTES, array.toString()).apply()
    }

    private fun defaultNotes(): List<DexNote> = listOf(
        DexNote(
            id = "welcome_note",
            title = "Selamat datang di LiteDeX",
            content = "Mode desktop ringan untuk Oppo A3s.\n\n" +
                "• Geser bilah judul jendela untuk memindahkan.\n" +
                "• Tekan ikon berlian untuk transparansi jendela.\n" +
                "• Aktifkan Hemat RAM di Pengaturan Cepat agar tetap mulus di RAM 2GB/3GB.\n" +
                "• Tekan lama ikon aplikasi di laci untuk menyematkan ke Desktop atau Dock.",
            updatedAtMillis = System.currentTimeMillis(),
        ),
        DexNote(
            id = "todo_note",
            title = "Daftar Tugas Harian",
            content = "- Cek penyimpanan & memori HP\n- Rapikan pintasan aplikasi di Dock\n- Coba mode Lanskap DeX",
            updatedAtMillis = System.currentTimeMillis() - 3_600_000L,
        ),
    )

    private fun encodeStringList(items: List<String>): String {
        val arr = JSONArray()
        items.distinct().forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeStringList(raw: String): List<String> {
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    add(arr.getString(i))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private const val PREFS_NAME = "litedex_prefs"
        private const val KEY_WALLPAPER = "wallpaper"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_RAM_SAVER = "ram_saver"
        private const val KEY_ORIENTATION = "orientation_mode_v3"
        private const val KEY_DRAWER_STYLE = "drawer_style"
        private const val KEY_SHOW_DOCK = "show_dock"
        private const val KEY_SHOW_LABELS = "show_labels"
        private const val KEY_FREEFORM_ENABLED = "freeform_enabled"
        private const val KEY_FREEFORM_PRESET = "freeform_preset"
        private const val KEY_PINNED_DESKTOP = "pinned_desktop"
        private const val KEY_PINNED_DOCK = "pinned_dock"
        private const val KEY_NOTES = "dex_notes"
    }
}
