package com.swiftfiles.app.data

import android.content.Context
import org.json.JSONArray

class PrefsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "swiftfiles_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_GRID_MODE = "grid_mode"
        private const val KEY_SHOW_HIDDEN = "show_hidden"
        private const val KEY_FOLDERS_FIRST = "folders_first"
        private const val KEY_SORT_FIELD = "sort_field"
        private const val KEY_SORT_ASC = "sort_asc"
        private const val KEY_FAVORITES = "favorites_json"
        private const val KEY_RECENTS = "recent_opened_json"
        private const val KEY_SEARCHES = "recent_searches_json"
        private const val KEY_SAF_URIS = "saf_tree_uris_json"
        private const val KEY_FOLDER_STYLES = "folder_styles_json"
        private const val KEY_LEGACY_DARK = "dark_mode"
    }

    var themeMode: AppThemeMode
        get() {
            val saved = prefs.getString(KEY_THEME_MODE, null)
            if (saved != null) {
                return AppThemeMode.entries.firstOrNull { it.name == saved } ?: AppThemeMode.AMOLED
            }
            // Respect legacy dark_mode boolean from v1.0
            return if (prefs.contains(KEY_LEGACY_DARK)) {
                if (prefs.getBoolean(KEY_LEGACY_DARK, true)) AppThemeMode.DARK else AppThemeMode.LIGHT
            } else {
                AppThemeMode.AMOLED
            }
        }
        set(value) {
            prefs.edit().putString(KEY_THEME_MODE, value.name).apply()
        }

    var useDynamicColors: Boolean
        get() = prefs.getBoolean(KEY_DYNAMIC_COLOR, true)
        set(value) = prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, value).apply()

    var gridMode: Boolean
        get() = prefs.getBoolean(KEY_GRID_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_GRID_MODE, value).apply()

    var showHidden: Boolean
        get() = prefs.getBoolean(KEY_SHOW_HIDDEN, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_HIDDEN, value).apply()

    var foldersFirst: Boolean
        get() = prefs.getBoolean(KEY_FOLDERS_FIRST, true)
        set(value) = prefs.edit().putBoolean(KEY_FOLDERS_FIRST, value).apply()

    var sortField: SortField
        get() {
            val idx = prefs.getInt(KEY_SORT_FIELD, 0)
            return SortField.entries.getOrElse(idx) { SortField.NAME }
        }
        set(value) = prefs.edit().putInt(KEY_SORT_FIELD, value.ordinal).apply()

    var sortAsc: Boolean
        get() = prefs.getBoolean(KEY_SORT_ASC, true)
        set(value) = prefs.edit().putBoolean(KEY_SORT_ASC, value).apply()

    fun getFavorites(): Set<String> = readStringList(KEY_FAVORITES).toSet()

    fun toggleFavorite(path: String): Set<String> {
        val list = readStringList(KEY_FAVORITES).toMutableList()
        if (list.contains(path)) {
            list.remove(path)
        } else {
            list.add(0, path)
        }
        writeStringList(KEY_FAVORITES, list)
        return list.toSet()
    }

    fun renameFavorite(oldPath: String, newPath: String) {
        val list = readStringList(KEY_FAVORITES).map { if (it == oldPath) newPath else it }
        writeStringList(KEY_FAVORITES, list)
    }

    fun removeFavorite(path: String) {
        val list = readStringList(KEY_FAVORITES).filterNot { it == path }
        writeStringList(KEY_FAVORITES, list)
    }

    fun getRecentOpened(): List<String> = readStringList(KEY_RECENTS)

    fun recordOpened(path: String) {
        val list = readStringList(KEY_RECENTS).toMutableList()
        list.remove(path)
        list.add(0, path)
        writeStringList(KEY_RECENTS, list.take(40))
    }

    fun getRecentSearches(): List<String> = readStringList(KEY_SEARCHES)

    fun recordSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        val list = readStringList(KEY_SEARCHES).toMutableList()
        list.removeAll { it.equals(trimmed, ignoreCase = true) }
        list.add(0, trimmed)
        writeStringList(KEY_SEARCHES, list.take(10))
    }

    fun clearRecentSearches() {
        prefs.edit().remove(KEY_SEARCHES).apply()
    }

    fun getSafTreeUris(): List<String> = readStringList(KEY_SAF_URIS)

    fun addSafTreeUri(uriString: String) {
        val list = readStringList(KEY_SAF_URIS).toMutableList()
        if (!list.contains(uriString)) {
            list.add(uriString)
            writeStringList(KEY_SAF_URIS, list)
        }
    }

    fun removeSafTreeUri(uriString: String) {
        val list = readStringList(KEY_SAF_URIS).filterNot { it == uriString }
        writeStringList(KEY_SAF_URIS, list)
    }

    fun getFolderStyles(): Map<String, FolderStyle> {
        val raw = prefs.getString(KEY_FOLDER_STYLES, null) ?: return emptyMap()
        return try {
            val root = org.json.JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val path = keys.next()
                    val obj = root.optJSONObject(path) ?: continue
                    put(
                        path,
                        FolderStyle(
                            colorKey = obj.optString("color", "default"),
                            iconKey = obj.optString("icon", "folder")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun setFolderStyle(path: String, style: FolderStyle): Map<String, FolderStyle> {
        val map = getFolderStyles().toMutableMap()
        if (style.colorKey == "default" && style.iconKey == "folder") {
            map.remove(path)
        } else {
            map[path] = style
        }
        saveFolderStyles(map)
        return map
    }

    fun renameFolderStyle(oldPath: String, newPath: String) {
        val map = getFolderStyles().toMutableMap()
        val existing = map.remove(oldPath) ?: return
        map[newPath] = existing
        saveFolderStyles(map)
    }

    fun removeFolderStyle(path: String) {
        val map = getFolderStyles().toMutableMap()
        if (map.remove(path) != null) saveFolderStyles(map)
    }

    private fun saveFolderStyles(map: Map<String, FolderStyle>) {
        val root = org.json.JSONObject()
        map.forEach { (path, style) ->
            root.put(
                path,
                org.json.JSONObject().apply {
                    put("color", style.colorKey)
                    put("icon", style.iconKey)
                }
            )
        }
        prefs.edit().putString(KEY_FOLDER_STYLES, root.toString()).apply()
    }

    private fun readStringList(key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i, "")
                    if (s.isNotEmpty()) add(s)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeStringList(key: String, list: List<String>) {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        prefs.edit().putString(key, arr.toString()).apply()
    }
}
