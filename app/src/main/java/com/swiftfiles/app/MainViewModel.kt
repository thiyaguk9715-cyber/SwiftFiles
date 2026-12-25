package com.swiftfiles.app

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.swiftfiles.app.data.ApkMetadata
import com.swiftfiles.app.data.AppThemeMode
import com.swiftfiles.app.data.DuplicateFinder
import com.swiftfiles.app.data.ApkExtractor
import com.swiftfiles.app.data.CleanerScanResult
import com.swiftfiles.app.data.DocScanner
import com.swiftfiles.app.data.DuplicateGroup
import com.swiftfiles.app.data.FileCategory
import com.swiftfiles.app.data.FileItem
import com.swiftfiles.app.data.FileOps
import com.swiftfiles.app.data.FolderStyle
import com.swiftfiles.app.data.ImageOutputFormat
import com.swiftfiles.app.data.ImageTools
import com.swiftfiles.app.data.InstalledAppItem
import com.swiftfiles.app.data.JunkCleaner
import com.swiftfiles.app.data.MediaBucket
import com.swiftfiles.app.data.MediaOrganizer
import com.swiftfiles.app.data.PdfTools
import com.swiftfiles.app.data.PrefsStore
import com.swiftfiles.app.data.ScanFilter
import com.swiftfiles.app.data.SortField
import com.swiftfiles.app.data.StorageAnalyzer
import com.swiftfiles.app.data.StorageReport
import com.swiftfiles.app.data.StorageVolumeInfo
import com.swiftfiles.app.data.StorageVolumes
import com.swiftfiles.app.data.ThumbLoader
import com.swiftfiles.app.data.TrashEntry
import com.swiftfiles.app.data.TrashManager
import com.swiftfiles.app.data.VideoTools
import com.swiftfiles.app.data.ZipEntryInfo
import com.swiftfiles.app.data.ZipUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

sealed interface AppRoute {
    data object Home : AppRoute
    data class Files(
        val rootPath: String,
        val currentPath: String,
        val title: String,
        val safUri: String? = null
    ) : AppRoute
    data class CategoryView(val category: FileCategory) : AppRoute
    data object Recents : AppRoute
    data object Favorites : AppRoute
    data object Analyzer : AppRoute
    data object LargeFiles : AppRoute
    data object Duplicates : AppRoute
    data object PdfTools : AppRoute
    data class ImageToolsView(val initialItem: FileItem? = null) : AppRoute
    data object ApkExtractor : AppRoute
    data object MediaOrganizer : AppRoute
    data class VideoToolsView(val initialItem: FileItem? = null) : AppRoute
    data object DocScanner : AppRoute
    data object Cleaner : AppRoute
    data object Trash : AppRoute
    data object Settings : AppRoute
    data class ImageViewer(val items: List<FileItem>, val initialIndex: Int) : AppRoute
    data class PdfViewer(val item: FileItem) : AppRoute
    data class TextViewer(val item: FileItem) : AppRoute
    data class VideoPlayer(val item: FileItem) : AppRoute
}

enum class NavDirection {
    FORWARD,
    BACK,
    TAB
}

data class ProgressState(val title: String, val detail: String)

data class UiState(
    val hasFullAccess: Boolean = false,
    val hasMediaAccess: Boolean = false,
    val hasSafAccess: Boolean = false,
    val route: AppRoute = AppRoute.Home,
    val navDirection: NavDirection = NavDirection.TAB,
    val themeMode: AppThemeMode = AppThemeMode.AMOLED,
    val useDynamicColors: Boolean = true,
    val gridMode: Boolean = false,
    val showHidden: Boolean = false,
    val foldersFirst: Boolean = true,
    val sortField: SortField = SortField.NAME,
    val sortAsc: Boolean = true,
    val volumes: List<StorageVolumeInfo> = emptyList(),
    val storageReport: StorageReport? = null,
    val isScanningStorage: Boolean = false,
    val browserItems: List<FileItem> = emptyList(),
    val browserLoading: Boolean = false,
    val browserError: String? = null,
    val activeCategoryFilter: FileCategory = FileCategory.ALL,
    val searchVisible: Boolean = false,
    val searchQuery: String = "",
    val selectedPaths: Set<String> = emptySet(),
    val clipboardFiles: List<File> = emptyList(),
    val clipboardMove: Boolean = false,
    val recentFiles: List<FileItem> = emptyList(),
    val favoriteItems: List<FileItem> = emptyList(),
    val trashEntries: List<TrashEntry> = emptyList(),
    val largeFiles: List<FileItem> = emptyList(),
    val largeThresholdMb: Int = 10,
    val isScanningLarge: Boolean = false,
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val isScanningDuplicates: Boolean = false,
    val duplicateStatus: String = "",
    val selectedDuplicatePaths: Set<String> = emptySet(),
    val toolImages: List<FileItem> = emptyList(),
    val toolPdfs: List<FileItem> = emptyList(),
    val toolVideos: List<FileItem> = emptyList(),
    val installedApps: List<InstalledAppItem> = emptyList(),
    val loadingApps: Boolean = false,
    val includeSystemApps: Boolean = false,
    val mediaBuckets: List<MediaBucket> = emptyList(),
    val isScanningMedia: Boolean = false,
    val selectedMediaPaths: Set<String> = emptySet(),
    val cleanerResult: CleanerScanResult? = null,
    val isScanningCleaner: Boolean = false,
    val cleanerStatus: String = "",
    val selectedCleanerPaths: Set<String> = emptySet(),
    val folderStyles: Map<String, FolderStyle> = emptyMap(),
    val progress: ProgressState? = null,
    val snackbarMessage: String? = null,
    val detailsItem: FileItem? = null,
    val detailsComputedSize: Long? = null,
    val detailsApkInfo: ApkMetadata? = null,
    val zipPreviewName: String? = null,
    val zipPreviewFile: File? = null,
    val zipPreviewEntries: List<ZipEntryInfo> = emptyList(),
    val audioPlaylist: List<FileItem> = emptyList(),
    val audioInitialIndex: Int = -1
) {
    val hasAnyAccess: Boolean get() = hasFullAccess || hasMediaAccess || hasSafAccess
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val appCtx = application.applicationContext
    val prefs = PrefsStore(appCtx)
    val trashManager = TrashManager(appCtx)
    val thumbLoader = ThumbLoader(appCtx)

    private val backStack = ArrayDeque<AppRoute>()
    private var rawBrowserItems: List<FileItem> = emptyList()
    private var opCancelFlag = AtomicBoolean(false)
    private var analyzerCancelFlag = AtomicBoolean(false)
    private var dupCancelFlag = AtomicBoolean(false)

    private val _state = MutableStateFlow(
        UiState(
            themeMode = prefs.themeMode,
            useDynamicColors = prefs.useDynamicColors,
            gridMode = prefs.gridMode,
            showHidden = prefs.showHidden,
            foldersFirst = prefs.foldersFirst,
            sortField = prefs.sortField,
            sortAsc = prefs.sortAsc
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        refreshPermissionsAndData()
    }

    private var lastRefreshAtMs = 0L

    fun refreshPermissionsAndData() {
        val full = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(appCtx, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(appCtx, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
        val media = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(appCtx, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(appCtx, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(appCtx, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(appCtx, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
        val safUris = prefs.getSafTreeUris()
        val prev = _state.value
        val permsChanged = prev.hasFullAccess != full || prev.hasMediaAccess != media || prev.hasSafAccess != safUris.isNotEmpty()
        val now = System.currentTimeMillis()
        if (!permsChanged && now - lastRefreshAtMs < 2000L) {
            return
        }
        lastRefreshAtMs = now

        _state.update {
            it.copy(
                hasFullAccess = full,
                hasMediaAccess = media,
                hasSafAccess = safUris.isNotEmpty()
            )
        }
        refreshVolumes()
        refreshTrash()
        refreshFavorites()
        if (full || media) {
            refreshRecents()
        }
        if (full && _state.value.storageReport == null && !_state.value.isScanningStorage) {
            runStorageAnalysis()
        }
    }

    fun refreshVolumes() {
        viewModelScope.launch(Dispatchers.IO) {
            val vols = StorageVolumes.listVolumes(appCtx, prefs.getSafTreeUris())
            _state.update { it.copy(volumes = vols, hasSafAccess = prefs.getSafTreeUris().isNotEmpty()) }
        }
    }

    fun onSafFolderGranted(uri: Uri) {
        prefs.addSafTreeUri(uri.toString())
        _state.update { it.copy(hasSafAccess = true) }
        refreshVolumes()
        navigateTo(AppRoute.Files(rootPath = "", currentPath = "", title = "Connected Folder", safUri = uri.toString()))
        showMessage("Folder connected")
    }

    fun refreshTrash() {
        viewModelScope.launch(Dispatchers.IO) {
            val entries = trashManager.listEntries()
            _state.update { it.copy(trashEntries = entries) }
        }
    }

    fun refreshFavorites() {
        viewModelScope.launch(Dispatchers.IO) {
            val favPaths = prefs.getFavorites()
            val items = favPaths.mapNotNull { path ->
                val f = File(path)
                if (f.exists()) FileItem.fromFile(f, favPaths) else null
            }
            _state.update { it.copy(favoriteItems = items) }
        }
    }

    fun refreshRecents() {
        viewModelScope.launch(Dispatchers.IO) {
            val favs = prefs.getFavorites()
            val openedPaths = prefs.getRecentOpened()
            val openedItems = openedPaths.mapNotNull { p ->
                val f = File(p)
                if (f.exists() && f.isFile) FileItem.fromFile(f, favs) else null
            }
            val mediaRecents = StorageVolumes.queryRecentFiles(appCtx, favs, limit = 60)
            val seen = mutableSetOf<String>()
            val merged = (openedItems + mediaRecents).filter {
                val key = it.path.ifEmpty { it.safUri.toString() }
                seen.add(key)
            }.take(80)
            _state.update { it.copy(recentFiles = merged) }
        }
    }

    fun navigateTo(route: AppRoute, clearStack: Boolean = false) {
        val current = _state.value.route
        val direction = when {
            clearStack -> {
                backStack.clear()
                NavDirection.TAB
            }
            current != route -> {
                backStack.addLast(current)
                NavDirection.FORWARD
            }
            else -> _state.value.navDirection
        }
        _state.update {
            it.copy(
                route = route,
                navDirection = direction,
                selectedPaths = emptySet(),
                searchVisible = false,
                searchQuery = "",
                activeCategoryFilter = FileCategory.ALL,
                browserError = null
            )
        }
        loadRouteContent(route)
    }

    fun navigateBack(): Boolean {
        val st = _state.value
        if (st.selectedPaths.isNotEmpty()) {
            _state.update { it.copy(selectedPaths = emptySet()) }
            return true
        }
        if (st.searchVisible) {
            _state.update { it.copy(searchVisible = false, searchQuery = "") }
            applyBrowserFilters()
            return true
        }
        val cur = st.route
        if (cur is AppRoute.Files && cur.safUri == null) {
            val root = File(cur.rootPath).canonicalOrRaw()
            val curr = File(cur.currentPath).canonicalOrRaw()
            if (curr != root) {
                val parent = File(cur.currentPath).parentFile
                if (parent != null && FileOps.isSameOrSubpath(File(cur.rootPath), parent)) {
                    val next = cur.copy(currentPath = parent.absolutePath, title = parent.name.ifEmpty { "Storage" })
                    _state.update { it.copy(route = next, navDirection = NavDirection.BACK, selectedPaths = emptySet()) }
                    loadRouteContent(next)
                    return true
                }
            }
        }
        val prev = backStack.removeLastOrNull() ?: return false
        _state.update {
            it.copy(
                route = prev,
                navDirection = NavDirection.BACK,
                selectedPaths = emptySet(),
                searchVisible = false,
                searchQuery = ""
            )
        }
        loadRouteContent(prev)
        return true
    }

    fun navigateBreadcrumb(path: String) {
        val cur = _state.value.route as? AppRoute.Files ?: return
        val dir = File(path)
        val title = if (dir.canonicalOrRaw() == File(cur.rootPath).canonicalOrRaw()) "Internal Storage" else dir.name
        val next = cur.copy(currentPath = path, title = title)
        _state.update { it.copy(route = next, navDirection = NavDirection.BACK, selectedPaths = emptySet()) }
        loadRouteContent(next)
    }

    fun refreshCurrentRoute() {
        refreshVolumes()
        refreshTrash()
        refreshFavorites()
        loadRouteContent(_state.value.route)
    }

    private fun loadRouteContent(route: AppRoute) {
        when (route) {
            is AppRoute.Files -> loadDirectory(route)
            is AppRoute.CategoryView -> loadCategory(route.category)
            AppRoute.Recents -> {
                _state.update { it.copy(browserLoading = true, browserError = null) }
                viewModelScope.launch(Dispatchers.IO) {
                    refreshRecents()
                    rawBrowserItems = _state.value.recentFiles
                    withContext(Dispatchers.Main) {
                        _state.update { it.copy(browserLoading = false) }
                        applyBrowserFilters()
                    }
                }
            }
            AppRoute.Favorites -> {
                _state.update { it.copy(browserLoading = true, browserError = null) }
                viewModelScope.launch(Dispatchers.IO) {
                    val favs = prefs.getFavorites()
                    val items = favs.mapNotNull { path ->
                        val f = File(path)
                        if (f.exists()) FileItem.fromFile(f, favs, prefs.getFolderStyles()) else null
                    }
                    rawBrowserItems = items
                    withContext(Dispatchers.Main) {
                        _state.update { it.copy(browserLoading = false, favoriteItems = items, folderStyles = prefs.getFolderStyles()) }
                        applyBrowserFilters()
                    }
                }
            }
            AppRoute.Analyzer -> if (_state.value.storageReport == null && !_state.value.isScanningStorage) runStorageAnalysis()
            AppRoute.LargeFiles -> if (_state.value.largeFiles.isEmpty() && !_state.value.isScanningLarge) scanLargeFiles(_state.value.largeThresholdMb)
            AppRoute.Duplicates -> if (_state.value.duplicateGroups.isEmpty() && !_state.value.isScanningDuplicates) scanDuplicates()
            AppRoute.PdfTools -> loadToolSources()
            is AppRoute.ImageToolsView -> loadToolSources()
            AppRoute.ApkExtractor -> if (_state.value.installedApps.isEmpty() && !_state.value.loadingApps) loadInstalledApps()
            AppRoute.MediaOrganizer -> if (_state.value.mediaBuckets.isEmpty() && !_state.value.isScanningMedia) scanMediaOrganizer()
            is AppRoute.VideoToolsView -> loadVideoSources()
            AppRoute.Cleaner -> if (_state.value.cleanerResult == null && !_state.value.isScanningCleaner) scanCleaner()
            AppRoute.Trash -> refreshTrash()
            AppRoute.Home -> {
                if (_state.value.hasFullAccess || _state.value.hasMediaAccess) refreshRecents()
            }
            else -> Unit
        }
    }

    private fun loadDirectory(route: AppRoute.Files) {
        _state.update { it.copy(browserLoading = true, browserError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val favs = prefs.getFavorites()
                val styles = prefs.getFolderStyles()
                val loaded = if (route.safUri != null) {
                    StorageVolumes.listSafChildren(appCtx, Uri.parse(route.safUri))
                } else {
                    val dir = File(route.currentPath)
                    if (!dir.exists()) {
                        throw IllegalStateException("Folder does not exist.")
                    }
                    val children = dir.listFiles()
                        ?: throw IllegalStateException("Android restricts access to this folder. Try connecting a parent folder via SAF or enabling All Files Access.")
                    children.map { FileItem.fromFile(it, favs, styles) }
                }
                rawBrowserItems = loaded
                withContext(Dispatchers.Main) {
                    _state.update { it.copy(browserLoading = false, browserError = null, folderStyles = styles) }
                    applyBrowserFilters()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    rawBrowserItems = emptyList()
                    _state.update {
                        it.copy(
                            browserLoading = false,
                            browserItems = emptyList(),
                            browserError = e.message ?: "Unable to read folder."
                        )
                    }
                }
            }
        }
    }

    private fun loadCategory(category: FileCategory) {
        _state.update { it.copy(browserLoading = true, browserError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val favs = prefs.getFavorites()
            val items = StorageVolumes.queryCategoryViaMediaStore(appCtx, category, favs, limit = 400)
            rawBrowserItems = items
            withContext(Dispatchers.Main) {
                _state.update { it.copy(browserLoading = false) }
                applyBrowserFilters()
            }
        }
    }

    private fun applyBrowserFilters() {
        val st = _state.value
        val q = st.searchQuery.trim().lowercase(Locale.ROOT)
        val filtered = rawBrowserItems.filter { item ->
            val hiddenOk = st.showHidden || !item.name.startsWith(".")
            val catOk = st.activeCategoryFilter == FileCategory.ALL ||
                item.isDirectory || item.category == st.activeCategoryFilter
            val searchOk = q.isEmpty() || item.name.lowercase(Locale.ROOT).contains(q)
            hiddenOk && catOk && searchOk
        }

        val comparator = Comparator<FileItem> { a, b ->
            if (st.foldersFirst && a.isDirectory != b.isDirectory) {
                return@Comparator if (a.isDirectory) -1 else 1
            }
            val cmp = when (st.sortField) {
                SortField.NAME -> a.name.compareTo(b.name, ignoreCase = true)
                SortField.DATE -> a.lastModified.compareTo(b.lastModified)
                SortField.SIZE -> a.size.compareTo(b.size)
                SortField.TYPE -> a.extension.compareTo(b.extension, ignoreCase = true)
                    .takeIf { it != 0 } ?: a.name.compareTo(b.name, ignoreCase = true)
            }
            if (st.sortAsc) cmp else -cmp
        }

        _state.update { it.copy(browserItems = filtered.sortedWith(comparator)) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.themeMode = mode
        _state.update { it.copy(themeMode = mode) }
    }

    fun toggleDynamicColors() {
        val next = !_state.value.useDynamicColors
        prefs.useDynamicColors = next
        _state.update { it.copy(useDynamicColors = next) }
    }

    fun toggleGridMode() {
        val next = !_state.value.gridMode
        prefs.gridMode = next
        _state.update { it.copy(gridMode = next) }
    }

    fun toggleFoldersFirst() {
        val next = !_state.value.foldersFirst
        prefs.foldersFirst = next
        _state.update { it.copy(foldersFirst = next) }
        applyBrowserFilters()
    }

    fun toggleShowHidden() {
        val next = !_state.value.showHidden
        prefs.showHidden = next
        _state.update { it.copy(showHidden = next) }
        applyBrowserFilters()
    }

    fun setSort(field: SortField, asc: Boolean) {
        prefs.sortField = field
        prefs.sortAsc = asc
        _state.update { it.copy(sortField = field, sortAsc = asc) }
        applyBrowserFilters()
    }

    fun toggleSearch() {
        val next = !_state.value.searchVisible
        _state.update { it.copy(searchVisible = next, searchQuery = if (!next) "" else it.searchQuery) }
        if (!next) applyBrowserFilters()
    }

    fun setSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
        if (query.trim().length >= 3) prefs.recordSearch(query)
        applyBrowserFilters()
    }

    fun clearRecentSearches() {
        prefs.clearRecentSearches()
        showMessage("Search history cleared")
    }

    fun setCategoryFilter(category: FileCategory) {
        _state.update { it.copy(activeCategoryFilter = category) }
        applyBrowserFilters()
    }

    fun toggleSelection(item: FileItem) {
        val key = item.path.ifEmpty { item.safUri.toString() }
        _state.update {
            val next = it.selectedPaths.toMutableSet()
            if (!next.add(key)) next.remove(key)
            it.copy(selectedPaths = next)
        }
    }

    fun selectAllVisible() {
        val all = _state.value.browserItems.map { it.path.ifEmpty { it.safUri.toString() } }.toSet()
        _state.update { it.copy(selectedPaths = all) }
    }

    fun clearSelection() {
        _state.update { it.copy(selectedPaths = emptySet()) }
    }

    fun getSelectedItems(): List<FileItem> {
        val selected = _state.value.selectedPaths
        return _state.value.browserItems.filter { it.path.ifEmpty { it.safUri.toString() } in selected }
    }

    fun toggleFavorite(item: FileItem) {
        if (item.path.isEmpty()) return
        val updated = prefs.toggleFavorite(item.path)
        rawBrowserItems = rawBrowserItems.map {
            if (it.path == item.path) it.copy(isFavorite = updated.contains(it.path)) else it
        }
        applyBrowserFilters()
        refreshFavorites()
        showMessage(if (updated.contains(item.path)) "Added to Favorites" else "Removed from Favorites")
    }

    fun openItem(item: FileItem, openExternal: (FileItem) -> Unit) {
        if (item.isDirectory) {
            if (item.isSaf && item.safUri != null) {
                navigateTo(AppRoute.Files(rootPath = "", currentPath = "", title = item.name, safUri = item.safUri.toString()))
            } else {
                val curRoute = _state.value.route as? AppRoute.Files
                val root = curRoute?.rootPath?.takeIf { it.isNotEmpty() }
                    ?: Environment.getExternalStorageDirectory().absolutePath
                navigateTo(AppRoute.Files(rootPath = root, currentPath = item.path, title = item.name))
            }
            return
        }

        if (item.path.isNotEmpty()) prefs.recordOpened(item.path)
        when {
            item.isImage -> {
                val images = _state.value.browserItems.filter { it.isImage }.ifEmpty { listOf(item) }
                val idx = images.indexOfFirst { it.path == item.path && it.safUri == item.safUri }.coerceAtLeast(0)
                navigateTo(AppRoute.ImageViewer(images, idx))
            }
            item.isPdf -> navigateTo(AppRoute.PdfViewer(item))
            item.isVideo -> navigateTo(AppRoute.VideoPlayer(item))
            item.isAudio -> {
                val tracks = _state.value.browserItems.filter { it.isAudio }.ifEmpty { listOf(item) }
                val idx = tracks.indexOfFirst { it.path == item.path && it.safUri == item.safUri }.coerceAtLeast(0)
                _state.update { it.copy(audioPlaylist = tracks, audioInitialIndex = idx) }
            }
            item.isTextPreviewable -> navigateTo(AppRoute.TextViewer(item))
            item.isZip && item.file != null -> inspectZip(item.file!!)
            else -> openExternal(item)
        }
    }

    fun dismissAudioPlayer() {
        _state.update { it.copy(audioPlaylist = emptyList(), audioInitialIndex = -1) }
    }

    fun setClipboard(files: List<File>, move: Boolean) {
        if (files.isEmpty()) return
        _state.update { it.copy(clipboardFiles = files, clipboardMove = move, selectedPaths = emptySet()) }
        showMessage("${files.size} ready to ${if (move) "move" else "copy"}. Navigate to destination and tap Paste.")
    }

    fun clearClipboard() {
        _state.update { it.copy(clipboardFiles = emptyList(), clipboardMove = false) }
    }

    fun pasteIntoCurrentDir() {
        val route = _state.value.route as? AppRoute.Files ?: return
        if (route.safUri != null || route.currentPath.isEmpty()) {
            showMessage("Cannot paste directly into a SAF folder.")
            return
        }
        val destDir = File(route.currentPath)
        val sources = _state.value.clipboardFiles
        val isMove = _state.value.clipboardMove
        if (sources.isEmpty()) return

        runFileJob(if (isMove) "Moving files..." else "Copying files...") { progress ->
            var ok = 0
            for (src in sources) {
                if (isMove) FileOps.move(src, destDir, progress) else FileOps.copy(src, destDir, progress)
                ok++
            }
            withContext(Dispatchers.Main) {
                clearClipboard()
                refreshCurrentRoute()
                showMessage("${if (isMove) "Moved" else "Copied"} $ok item(s)")
            }
        }
    }

    fun createFolder(name: String) {
        val route = _state.value.route as? AppRoute.Files ?: return
        if (route.safUri != null || route.currentPath.isEmpty()) {
            showMessage("Open a device storage folder first.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                FileOps.createFolder(File(route.currentPath), name)
                withContext(Dispatchers.Main) {
                    refreshCurrentRoute()
                    showMessage("Created folder \"$name\"")
                }
            } catch (e: Exception) {
                showMessage(e.message ?: "Could not create folder")
            }
        }
    }

    fun createTextFile(name: String) {
        val route = _state.value.route as? AppRoute.Files ?: return
        if (route.safUri != null || route.currentPath.isEmpty()) {
            showMessage("Open a device storage folder first.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                FileOps.createTextFile(File(route.currentPath), name)
                withContext(Dispatchers.Main) {
                    refreshCurrentRoute()
                    showMessage("Created \"$name\"")
                }
            } catch (e: Exception) {
                showMessage(e.message ?: "Could not create file")
            }
        }
    }

    fun renameItem(item: FileItem, newName: String) {
        val file = item.file ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val renamed = FileOps.rename(file, newName)
                prefs.renameFavorite(file.absolutePath, renamed.absolutePath)
                prefs.renameFolderStyle(file.absolutePath, renamed.absolutePath)
                withContext(Dispatchers.Main) {
                    refreshCurrentRoute()
                    showMessage("Renamed to \"${renamed.name}\"")
                }
            } catch (e: Exception) {
                showMessage(e.message ?: "Rename failed")
            }
        }
    }

    fun moveItemsToTrash(items: List<FileItem>) {
        val files = items.mapNotNull { it.file }
        if (files.isEmpty()) return
        runFileJob("Moving to Recycle Bin...") { progress ->
            var count = 0
            for (f in files) {
                if (progress.isCancelled()) break
                progress.onUpdate(f.name)
                trashManager.moveToTrash(f)
                prefs.removeFavorite(f.absolutePath)
                count++
            }
            withContext(Dispatchers.Main) {
                _state.update { it.copy(selectedPaths = emptySet(), selectedDuplicatePaths = emptySet()) }
                refreshTrash()
                refreshFavorites()
                loadRouteContent(_state.value.route)
                if (_state.value.route is AppRoute.Duplicates) scanDuplicates()
                showMessage("Moved $count item(s) to Recycle Bin")
            }
        }
    }

    fun restoreTrashEntry(entry: TrashEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                trashManager.restore(entry)
                refreshTrash()
                showMessage("Restored \"${entry.originalName}\"")
            } catch (e: Exception) {
                showMessage(e.message ?: "Restore failed")
            }
        }
    }

    fun restoreAllTrash() {
        viewModelScope.launch(Dispatchers.IO) {
            val count = trashManager.restoreAll()
            refreshTrash()
            showMessage("Restored $count item(s)")
        }
    }

    fun deleteTrashPermanent(entry: TrashEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            trashManager.deletePermanently(entry)
            refreshTrash()
            showMessage("Permanently deleted \"${entry.originalName}\"")
        }
    }

    fun emptyTrash() {
        viewModelScope.launch(Dispatchers.IO) {
            val count = trashManager.emptyTrash()
            refreshTrash()
            showMessage("Emptied Recycle Bin ($count item(s))")
        }
    }

    fun compressToZip(sources: List<File>, archiveName: String) {
        if (sources.isEmpty()) return
        val parent = ( _state.value.route as? AppRoute.Files )?.currentPath?.let { File(it) }
            ?: sources.first().parentFile
            ?: return
        val safeName = if (archiveName.endsWith(".zip", ignoreCase = true)) archiveName else "$archiveName.zip"
        val target = FileOps.uniqueTarget(parent, safeName)
        runFileJob("Compressing ZIP...") { progress ->
            ZipUtil.compress(sources, target, progress)
            withContext(Dispatchers.Main) {
                _state.update { it.copy(selectedPaths = emptySet()) }
                refreshCurrentRoute()
                showMessage("Created \"${target.name}\"")
            }
        }
    }

    fun extractZip(zipFile: File) {
        val parent = zipFile.parentFile ?: return
        val folderName = zipFile.nameWithoutExtension.ifEmpty { "extracted" }
        val destDir = FileOps.uniqueTarget(parent, folderName)
        runFileJob("Extracting archive...") { progress ->
            ZipUtil.extract(zipFile, destDir, progress)
            withContext(Dispatchers.Main) {
                _state.update { it.copy(zipPreviewFile = null, zipPreviewEntries = emptyList(), zipPreviewName = null) }
                refreshCurrentRoute()
                showMessage("Extracted to \"${destDir.name}\"")
            }
        }
    }

    fun inspectZip(zipFile: File) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val entries = ZipUtil.listEntries(zipFile)
                _state.update {
                    it.copy(zipPreviewName = zipFile.name, zipPreviewFile = zipFile, zipPreviewEntries = entries)
                }
            } catch (e: Exception) {
                showMessage("Cannot inspect archive: ${e.message ?: "error"}")
            }
        }
    }

    fun dismissZipPreview() {
        _state.update { it.copy(zipPreviewName = null, zipPreviewFile = null, zipPreviewEntries = emptyList()) }
    }

    fun openDetails(item: FileItem) {
        _state.update { it.copy(detailsItem = item, detailsComputedSize = if (item.isDirectory) null else item.size, detailsApkInfo = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val file = item.file ?: return@launch
            if (item.isDirectory) {
                val size = FileOps.computeSize(file)
                _state.update { if (it.detailsItem?.path == item.path) it.copy(detailsComputedSize = size) else it }
            }
            if (item.isApk) {
                val meta = StorageVolumes.inspectApk(appCtx, file)
                _state.update { if (it.detailsItem?.path == item.path) it.copy(detailsApkInfo = meta) else it }
            }
        }
    }

    fun dismissDetails() {
        _state.update { it.copy(detailsItem = null, detailsComputedSize = null, detailsApkInfo = null) }
    }

    fun runStorageAnalysis() {
        analyzerCancelFlag.set(true)
        val flag = AtomicBoolean(false)
        analyzerCancelFlag = flag
        _state.update { it.copy(isScanningStorage = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val root = Environment.getExternalStorageDirectory() ?: return@launch
            val report = StorageAnalyzer.analyze(root, flag)
            if (!flag.get()) {
                _state.update { it.copy(storageReport = report, isScanningStorage = false) }
            }
        }
    }

    fun scanLargeFiles(thresholdMb: Int) {
        _state.update { it.copy(largeThresholdMb = thresholdMb, isScanningLarge = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val root = Environment.getExternalStorageDirectory() ?: return@launch
            val list = StorageAnalyzer.findLargeFiles(root, thresholdMb.toLong() * 1024L * 1024L)
            _state.update { it.copy(largeFiles = list, isScanningLarge = false) }
        }
    }

    fun scanDuplicates() {
        dupCancelFlag.set(true)
        val flag = AtomicBoolean(false)
        dupCancelFlag = flag
        _state.update { it.copy(isScanningDuplicates = true, duplicateStatus = "Preparing scan...", selectedDuplicatePaths = emptySet()) }
        viewModelScope.launch(Dispatchers.IO) {
            val root = Environment.getExternalStorageDirectory() ?: return@launch
            val groups = DuplicateFinder.findDuplicates(root, minSizeBytes = 1024L, cancelled = flag) { name ->
                _state.update { it.copy(duplicateStatus = name) }
            }
            if (!flag.get()) {
                _state.update { it.copy(duplicateGroups = groups, isScanningDuplicates = false, duplicateStatus = "") }
            }
        }
    }

    fun toggleDuplicateSelection(item: FileItem) {
        if (item.path.isEmpty()) return
        _state.update {
            val next = it.selectedDuplicatePaths.toMutableSet()
            if (!next.add(item.path)) next.remove(item.path)
            it.copy(selectedDuplicatePaths = next)
        }
    }

    fun deleteSelectedDuplicates() {
        val paths = _state.value.selectedDuplicatePaths
        val items = _state.value.duplicateGroups.flatMap { it.files }.filter { it.path in paths }
        moveItemsToTrash(items)
    }

    // --- v2.2.0 Power Tools, Folder Styles & App Shortcuts ---

    fun handleShortcut(action: String?) {
        if (action.isNullOrEmpty()) return
        when (action) {
            StorageWidgetProvider.ACTION_DOWNLOADS -> {
                val dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val root = Environment.getExternalStorageDirectory().absolutePath
                if (dl != null && dl.exists()) {
                    navigateTo(AppRoute.Files(root, dl.absolutePath, "Downloads"), clearStack = true)
                } else {
                    navigateTo(AppRoute.CategoryView(FileCategory.DOWNLOADS), clearStack = true)
                }
            }
            StorageWidgetProvider.ACTION_SEARCH -> {
                val root = Environment.getExternalStorageDirectory().absolutePath
                navigateTo(AppRoute.Files(root, root, "Internal Storage"), clearStack = true)
                if (!_state.value.searchVisible) toggleSearch()
            }
            StorageWidgetProvider.ACTION_ANALYZER -> navigateTo(AppRoute.Analyzer, clearStack = true)
            StorageWidgetProvider.ACTION_TRASH -> navigateTo(AppRoute.Trash, clearStack = true)
        }
    }

    fun setFolderStyle(item: FileItem, style: FolderStyle) {
        if (!item.isDirectory || item.path.isEmpty()) return
        val updated = prefs.setFolderStyle(item.path, style)
        rawBrowserItems = rawBrowserItems.map {
            if (it.path == item.path) it.copy(folderStyle = updated[it.path]) else it
        }
        _state.update { it.copy(folderStyles = updated) }
        applyBrowserFilters()
        showMessage("Updated style for \"${item.name}\"")
    }

    fun loadToolSources() {
        viewModelScope.launch(Dispatchers.IO) {
            val favs = prefs.getFavorites()
            val images = StorageVolumes.queryCategoryViaMediaStore(appCtx, FileCategory.IMAGES, favs, limit = 120)
                .filter { it.file != null }
            val pdfs = StorageVolumes.queryCategoryViaMediaStore(appCtx, FileCategory.DOCUMENTS, favs, limit = 200)
                .filter { it.isPdf && it.file != null }
            _state.update { it.copy(toolImages = images, toolPdfs = pdfs) }
        }
    }

    fun createPdfFromImages(images: List<File>, outputName: String) {
        val docsDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "SwiftFiles PDFs")
        val safeName = if (outputName.endsWith(".pdf", ignoreCase = true)) outputName else "$outputName.pdf"
        val outFile = FileOps.uniqueTarget(docsDir, safeName)
        runFileJob("Creating PDF...") { progress ->
            PdfTools.imagesToPdf(images, outFile) { progress.onUpdate(it) }
            showMessage("Saved ${outFile.name} in Documents/SwiftFiles PDFs")
            loadToolSources()
        }
    }

    fun mergePdfs(pdfs: List<File>, outputName: String) {
        val docsDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "SwiftFiles PDFs")
        val safeName = if (outputName.endsWith(".pdf", ignoreCase = true)) outputName else "$outputName.pdf"
        val outFile = FileOps.uniqueTarget(docsDir, safeName)
        runFileJob("Merging PDFs...") { progress ->
            PdfTools.mergePdfs(pdfs, outFile) { progress.onUpdate(it) }
            showMessage("Saved ${outFile.name} in Documents/SwiftFiles PDFs")
            loadToolSources()
        }
    }

    fun splitPdf(pdf: File, pages: List<Int>, outputName: String) {
        val docsDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "SwiftFiles PDFs")
        val safeName = if (outputName.endsWith(".pdf", ignoreCase = true)) outputName else "$outputName.pdf"
        val outFile = FileOps.uniqueTarget(docsDir, safeName)
        runFileJob("Extracting PDF pages...") { progress ->
            PdfTools.extractPages(pdf, pages, outFile) { progress.onUpdate(it) }
            showMessage("Saved ${outFile.name} in Documents/SwiftFiles PDFs")
            loadToolSources()
        }
    }

    fun processImage(src: File, format: ImageOutputFormat, quality: Int, maxDim: Int, cropSquare: Boolean) {
        val outDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "SwiftFiles Edited")
        runFileJob("Processing image...") { progress ->
            progress.onUpdate(src.name)
            val saved = ImageTools.processImage(src, outDir, format, quality, maxDim, cropSquare)
            showMessage("Saved ${saved.name} (${com.swiftfiles.app.data.Formatters.formatSize(saved.length())}) in Pictures/SwiftFiles Edited")
            loadToolSources()
        }
    }

    fun loadInstalledApps(includeSystem: Boolean = _state.value.includeSystemApps) {
        _state.update { it.copy(loadingApps = true, includeSystemApps = includeSystem) }
        viewModelScope.launch(Dispatchers.IO) {
            val apps = ApkExtractor.listInstalledApps(appCtx, includeSystem)
            _state.update { it.copy(installedApps = apps, loadingApps = false) }
        }
    }

    fun toggleIncludeSystemApps() {
        loadInstalledApps(!_state.value.includeSystemApps)
    }

    fun extractApk(app: InstalledAppItem) {
        val backupDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "SwiftFiles Backups")
        runFileJob("Extracting APK...") { progress ->
            progress.onUpdate(app.appName)
            val out = ApkExtractor.extractApk(app, backupDir)
            showMessage("Saved ${out.name} in Download/SwiftFiles Backups")
        }
    }

    private var cleanerCancelFlag = AtomicBoolean(false)

    fun scanCleaner() {
        cleanerCancelFlag.set(true)
        val flag = AtomicBoolean(false)
        cleanerCancelFlag = flag
        _state.update { it.copy(isScanningCleaner = true, cleanerStatus = "Scanning...", selectedCleanerPaths = emptySet()) }
        viewModelScope.launch(Dispatchers.IO) {
            val root = Environment.getExternalStorageDirectory() ?: return@launch
            val result = JunkCleaner.scan(root, flag) { name ->
                _state.update { it.copy(cleanerStatus = name) }
            }
            if (!flag.get()) {
                _state.update { it.copy(cleanerResult = result, isScanningCleaner = false, cleanerStatus = "") }
            }
        }
    }

    fun toggleCleanerPath(path: String) {
        _state.update {
            val next = it.selectedCleanerPaths.toMutableSet()
            if (!next.add(path)) next.remove(path)
            it.copy(selectedCleanerPaths = next)
        }
    }

    fun selectAllCleanerPaths() {
        val res = _state.value.cleanerResult ?: return
        val all = (res.emptyFolders + res.tempFiles).map { it.path }.toSet()
        _state.update { it.copy(selectedCleanerPaths = all) }
    }

    fun clearCleanerSelection() {
        _state.update { it.copy(selectedCleanerPaths = emptySet()) }
    }

    fun moveSelectedCleanerToTrash() {
        val res = _state.value.cleanerResult ?: return
        val selected = _state.value.selectedCleanerPaths
        val items = (res.tempFiles + res.emptyFolders).filter { it.path in selected }
        if (items.isEmpty()) return
        runFileJob("Moving clutter to Recycle Bin...") { progress ->
            var moved = 0
            for (item in items) {
                val f = item.file ?: continue
                if (!f.exists()) continue
                progress.onUpdate(f.name)
                try {
                    trashManager.moveToTrash(f)
                    moved++
                } catch (_: Exception) {
                }
            }
            withContext(Dispatchers.Main) {
                _state.update { it.copy(selectedCleanerPaths = emptySet()) }
                refreshTrash()
                scanCleaner()
                showMessage("Moved $moved item(s) to Recycle Bin")
            }
        }
    }

    // --- v2.3.0 Media Organizer, Video Tools & Document Scanner ---

    fun scanMediaOrganizer() {
        _state.update { it.copy(isScanningMedia = true, selectedMediaPaths = emptySet()) }
        viewModelScope.launch(Dispatchers.IO) {
            val buckets = MediaOrganizer.scanBuckets(prefs.getFavorites(), prefs.getFolderStyles())
            _state.update { it.copy(mediaBuckets = buckets, isScanningMedia = false) }
        }
    }

    fun toggleMediaPath(path: String) {
        _state.update {
            val next = it.selectedMediaPaths.toMutableSet()
            if (!next.add(path)) next.remove(path)
            it.copy(selectedMediaPaths = next)
        }
    }

    fun selectAllInMediaBucket(bucket: MediaBucket) {
        _state.update { it.copy(selectedMediaPaths = bucket.files.map { f -> f.path }.toSet()) }
    }

    fun clearMediaSelection() {
        _state.update { it.copy(selectedMediaPaths = emptySet()) }
    }

    fun moveSelectedMediaToTrash() {
        val selected = _state.value.selectedMediaPaths
        val items = _state.value.mediaBuckets.flatMap { it.files }.distinctBy { it.path }.filter { it.path in selected }
        if (items.isEmpty()) return
        runFileJob("Moving media to Recycle Bin...") { progress ->
            var moved = 0
            for (item in items) {
                val f = item.file ?: continue
                if (!f.exists()) continue
                progress.onUpdate(f.name)
                try {
                    trashManager.moveToTrash(f)
                    prefs.removeFavorite(f.absolutePath)
                    moved++
                } catch (_: Exception) {
                }
            }
            withContext(Dispatchers.Main) {
                _state.update { it.copy(selectedMediaPaths = emptySet()) }
                refreshTrash()
                scanMediaOrganizer()
                showMessage("Moved $moved item(s) to Recycle Bin")
            }
        }
    }

    fun loadVideoSources() {
        viewModelScope.launch(Dispatchers.IO) {
            val favs = prefs.getFavorites()
            val videos = StorageVolumes.queryCategoryViaMediaStore(appCtx, FileCategory.VIDEOS, favs, limit = 80)
                .filter { it.file != null }
            _state.update { it.copy(toolVideos = videos) }
        }
    }

    fun trimOrMuteVideo(src: File, startMs: Long, endMs: Long, muteAudio: Boolean) {
        val outDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "SwiftFiles Edited")
        val suffix = if (muteAudio) "_muted" else "_trimmed"
        val outFile = FileOps.uniqueTarget(outDir, "${src.nameWithoutExtension}$suffix.mp4")
        runFileJob(if (muteAudio) "Saving muted video..." else "Trimming video...") { progress ->
            VideoTools.trimOrMuteVideo(src, outFile, startMs, endMs, muteAudio) { progress.onUpdate(it) }
            showMessage("Saved ${outFile.name} in Movies/SwiftFiles Edited")
            loadVideoSources()
        }
    }

    fun extractAudioFromVideo(src: File) {
        val outDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "SwiftFiles Extracted")
        val outFile = FileOps.uniqueTarget(outDir, "${src.nameWithoutExtension}.m4a")
        runFileJob("Extracting audio...") { progress ->
            VideoTools.extractAudio(src, outFile) { progress.onUpdate(it) }
            showMessage("Saved ${outFile.name} in Music/SwiftFiles Extracted")
        }
    }

    fun exportScanPdf(pages: List<File>, filter: ScanFilter, outputName: String) {
        val scansDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "SwiftFiles Scans")
        val safeName = if (outputName.endsWith(".pdf", ignoreCase = true)) outputName else "$outputName.pdf"
        val outFile = FileOps.uniqueTarget(scansDir, safeName)
        runFileJob("Saving scanned PDF...") { progress ->
            DocScanner.exportScanPdf(pages, filter, outFile) { progress.onUpdate(it) }
            showMessage("Saved ${outFile.name} in Documents/SwiftFiles Scans")
            loadToolSources()
        }
    }

    fun cancelCurrentJob() {
        opCancelFlag.set(true)
    }

    fun clearSnackbar() {
        _state.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _state.update { it.copy(snackbarMessage = msg) }
    }

    private fun runFileJob(title: String, block: suspend (FileOps.Progress) -> Unit) {
        val cancel = AtomicBoolean(false)
        opCancelFlag = cancel
        _state.update { it.copy(progress = ProgressState(title, "Starting...")) }
        val progress = object : FileOps.Progress {
            override fun onUpdate(itemName: String) {
                _state.update { it.copy(progress = ProgressState(title, itemName)) }
            }
            override fun isCancelled(): Boolean = cancel.get()
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                block(progress)
            } catch (e: Exception) {
                showMessage(e.message ?: "Operation failed")
            } finally {
                _state.update { it.copy(progress = null) }
            }
        }
    }

    private fun File.canonicalOrRaw(): String = try {
        canonicalPath
    } catch (_: Exception) {
        absolutePath
    }

    override fun onCleared() {
        super.onCleared()
        analyzerCancelFlag.set(true)
        dupCancelFlag.set(true)
        opCancelFlag.set(true)
        thumbLoader.clear()
    }
}
