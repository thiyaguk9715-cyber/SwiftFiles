package com.swiftfiles.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.swiftfiles.app.ui.theme.SwiftMotion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.swiftfiles.app.data.AppThemeMode
import com.swiftfiles.app.data.FileItem
import com.swiftfiles.app.data.TrashEntry
import com.swiftfiles.app.ui.components.ConfirmActionDialog
import com.swiftfiles.app.ui.components.FileActionsSheet
import com.swiftfiles.app.ui.components.FileDetailsDialog
import com.swiftfiles.app.ui.components.ProgressOperationDialog
import com.swiftfiles.app.ui.components.SortOptionsSheet
import com.swiftfiles.app.data.FolderStyle
import com.swiftfiles.app.ui.components.FolderStylePickerDialog
import com.swiftfiles.app.ui.components.TextInputDialog
import com.swiftfiles.app.ui.components.ZipPreviewDialog
import com.swiftfiles.app.ui.screens.AnalyzerScreen
import com.swiftfiles.app.ui.screens.ApkExtractorScreen
import com.swiftfiles.app.ui.screens.BrowserScreen
import com.swiftfiles.app.ui.screens.CleanerScreen
import com.swiftfiles.app.ui.screens.DocumentScannerScreen
import com.swiftfiles.app.ui.screens.DuplicatesScreen
import com.swiftfiles.app.ui.screens.HomeScreen
import com.swiftfiles.app.ui.screens.ImageToolsScreen
import com.swiftfiles.app.ui.screens.LargeFilesScreen
import com.swiftfiles.app.ui.screens.MediaOrganizerScreen
import com.swiftfiles.app.ui.screens.PdfToolsScreen
import com.swiftfiles.app.ui.screens.PermissionScreen
import com.swiftfiles.app.ui.screens.SettingsScreen
import com.swiftfiles.app.ui.screens.TrashScreen
import com.swiftfiles.app.ui.screens.VideoToolsScreen
import com.swiftfiles.app.ui.theme.SwiftFilesTheme
import com.swiftfiles.app.ui.viewers.FloatingAudioPlayerHost
import com.swiftfiles.app.ui.viewers.ImageViewerScreen
import com.swiftfiles.app.ui.viewers.PdfViewerScreen
import com.swiftfiles.app.ui.viewers.TextViewerScreen
import com.swiftfiles.app.ui.viewers.VideoPlayerScreen
import java.io.File

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.handleShortcut(intent?.getStringExtra(StorageWidgetProvider.EXTRA_SHORTCUT_ACTION))
        setContent {
            val state by viewModel.state.collectAsState()
            SwiftFilesTheme(
                themeMode = state.themeMode,
                useDynamicColors = state.useDynamicColors
            ) {
                SwiftFilesApp(
                    viewModel = viewModel,
                    onRequestAllFiles = { requestAllFilesAccess() },
                    onOpenExternal = { openFileExternally(it) },
                    onShareSingle = { shareItems(listOf(it)) },
                    onShareMultiple = { shareItems(it) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleShortcut(intent.getStringExtra(StorageWidgetProvider.EXTRA_SHORTCUT_ACTION))
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissionsAndData()
    }

    private fun requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            } catch (_: Exception) {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                } catch (_: Exception) {
                }
            }
        } else {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }
    }

    private fun openFileExternally(item: FileItem) {
        try {
            val uri = item.file?.let { AppFileProvider.uriForFile(it) } ?: item.safUri ?: run {
                viewModel.showMessage("Cannot open this item externally")
                return
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, item.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Open with"))
        } catch (_: Exception) {
            viewModel.showMessage("No app found to open this file")
        }
    }

    private fun shareItems(items: List<FileItem>) {
        val uris = ArrayList<Uri>()
        var commonMime = "*/*"
        for (item in items) {
            if (item.isDirectory) continue
            val uri = item.file?.let { AppFileProvider.uriForFile(it) } ?: item.safUri ?: continue
            uris.add(uri)
            if (items.size == 1) commonMime = item.mimeType
        }
        if (uris.isEmpty()) {
            viewModel.showMessage("Select at least one file to share")
            return
        }
        try {
            val intent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = commonMime
                    putExtra(Intent.EXTRA_STREAM, uris[0])
                }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "*/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                }
            }
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(intent, "Share via"))
        } catch (_: Exception) {
            viewModel.showMessage("Unable to share selected file(s)")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwiftFilesApp(
    viewModel: MainViewModel,
    onRequestAllFiles: () -> Unit,
    onOpenExternal: (FileItem) -> Unit,
    onShareSingle: (FileItem) -> Unit,
    onShareMultiple: (List<FileItem>) -> Unit
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Dialog / sheet local UI states
    var showSortSheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<FileItem?>(null) }
    var styleTarget by remember { mutableStateOf<FileItem?>(null) }
    var renameTarget by remember { mutableStateOf<FileItem?>(null) }
    var zipTargetFiles by remember { mutableStateOf<List<File>?>(null) }
    var pendingTrashItems by remember { mutableStateOf<List<FileItem>?>(null) }
    var pendingPermanentEntry by remember { mutableStateOf<TrashEntry?>(null) }
    var pendingEmptyTrash by remember { mutableStateOf(false) }
    var pendingDeleteDuplicates by remember { mutableStateOf(false) }
    var pendingDeleteCleaner by remember { mutableStateOf(false) }
    var pendingDeleteMedia by remember { mutableStateOf(false) }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionsAndData()
    }

    val safLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            viewModel.onSafFolderGranted(uri)
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    BackHandler(enabled = state.route != AppRoute.Home || state.selectedPaths.isNotEmpty() || state.searchVisible) {
        if (fabExpanded) {
            fabExpanded = false
        } else {
            viewModel.navigateBack()
        }
    }

    if (!state.hasAnyAccess) {
        PermissionScreen(
            onGrantAllFiles = onRequestAllFiles,
            onContinueMediaOnly = {
                val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    arrayOf(
                        Manifest.permission.READ_MEDIA_IMAGES,
                        Manifest.permission.READ_MEDIA_VIDEO,
                        Manifest.permission.READ_MEDIA_AUDIO
                    )
                } else {
                    arrayOf(
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    )
                }
                mediaPermissionLauncher.launch(perms)
            },
            onConnectSafFolder = { safLauncher.launch(null) }
        )
        return
    }

    val isFullScreenViewer = state.route is AppRoute.ImageViewer || state.route is AppRoute.VideoPlayer
    val showBottomBar = state.route is AppRoute.Home ||
        state.route is AppRoute.Files ||
        state.route is AppRoute.Recents ||
        state.route is AppRoute.Trash
    val showCreateFab = state.route is AppRoute.Files &&
        (state.route as AppRoute.Files).safUri == null &&
        state.selectedPaths.isEmpty()

    val haptic = LocalHapticFeedback.current

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (state.audioPlaylist.isNotEmpty() && state.audioInitialIndex >= 0 && !isFullScreenViewer) {
                    FloatingAudioPlayerHost(
                        playlist = state.audioPlaylist,
                        initialIndex = state.audioInitialIndex,
                        onShare = onShareSingle,
                        onClose = { viewModel.dismissAudioPlayer() }
                    )
                }
                AnimatedVisibility(
                    visible = showBottomBar && !isFullScreenViewer && state.selectedPaths.isEmpty(),
                    enter = slideInVertically(
                        animationSpec = tween(SwiftMotion.DurationMedium, easing = SwiftMotion.EmphasizedDecelerate),
                        initialOffsetY = { it }
                    ) + fadeIn(tween(SwiftMotion.DurationShort)),
                    exit = slideOutVertically(
                        animationSpec = tween(SwiftMotion.DurationShort, easing = SwiftMotion.EmphasizedAccelerate),
                        targetOffsetY = { it }
                    ) + fadeOut(tween(120))
                ) {
                    NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = state.route is AppRoute.Home,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.navigateTo(AppRoute.Home, clearStack = true)
                        },
                        icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
                        label = { Text("Home") }
                    )
                    NavigationBarItem(
                        selected = state.route is AppRoute.Files,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (state.hasFullAccess) {
                                val root = Environment.getExternalStorageDirectory().absolutePath
                                viewModel.navigateTo(AppRoute.Files(root, root, "Internal Storage"), clearStack = true)
                            } else {
                                val safVol = state.volumes.firstOrNull { it.safUri != null }
                                if (safVol != null) {
                                    viewModel.navigateTo(
                                        AppRoute.Files("", "", safVol.label, safUri = safVol.safUri),
                                        clearStack = true
                                    )
                                } else {
                                    val root = Environment.getExternalStorageDirectory().absolutePath
                                    viewModel.navigateTo(AppRoute.Files(root, root, "Internal Storage"), clearStack = true)
                                }
                            }
                        },
                        icon = { Icon(Icons.Rounded.Folder, contentDescription = "Files") },
                        label = { Text("Files") }
                    )
                    NavigationBarItem(
                        selected = state.route is AppRoute.Recents,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.navigateTo(AppRoute.Recents, clearStack = true)
                        },
                        icon = { Icon(Icons.Rounded.History, contentDescription = "Recents") },
                        label = { Text("Recents") }
                    )
                    NavigationBarItem(
                        selected = state.route is AppRoute.Trash,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.navigateTo(AppRoute.Trash, clearStack = true)
                        },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (state.trashEntries.isNotEmpty()) {
                                        Badge { Text(state.trashEntries.size.toString()) }
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Trash")
                            }
                        },
                        label = { Text("Bin") }
                    )
                    }
                }
            }
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = showCreateFab,
                enter = scaleIn(SwiftMotion.BouncySpring, initialScale = 0.6f) + fadeIn(tween(SwiftMotion.DurationShort)),
                exit = scaleOut(tween(150), targetScale = 0.6f) + fadeOut(tween(120))
            ) {
                val fabRotation by animateFloatAsState(
                    targetValue = if (fabExpanded) 45f else 0f,
                    animationSpec = SwiftMotion.BouncySpring,
                    label = "fabRotate"
                )
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AnimatedVisibility(
                        visible = fabExpanded,
                        enter = slideInVertically(tween(220, easing = SwiftMotion.EmphasizedDecelerate)) { it / 2 } +
                            scaleIn(SwiftMotion.SnappySpring, initialScale = 0.85f) + fadeIn(tween(180)),
                        exit = slideOutVertically(tween(140)) { it / 2 } +
                            scaleOut(tween(120), targetScale = 0.85f) + fadeOut(tween(100))
                    ) {
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SmallFloatingActionButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    fabExpanded = false
                                    showNewFileDialog = true
                                },
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.NoteAdd, contentDescription = "New file", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("New file", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            SmallFloatingActionButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    fabExpanded = false
                                    showNewFolderDialog = true
                                },
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = "New folder", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("New folder", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                    FloatingActionButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            fabExpanded = !fabExpanded
                        },
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = if (fabExpanded) "Close" else "Create",
                            modifier = Modifier.graphicsLayer { rotationZ = fabRotation }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = if (isFullScreenViewer) Modifier.fillMaxSize() else Modifier.padding(innerPadding)

        AnimatedContent(
            targetState = state.route,
            transitionSpec = {
                val targetIsViewer = targetState is AppRoute.ImageViewer || targetState is AppRoute.VideoPlayer
                val initialIsViewer = initialState is AppRoute.ImageViewer || initialState is AppRoute.VideoPlayer
                when {
                    targetIsViewer && !initialIsViewer -> {
                        (scaleIn(
                            animationSpec = tween(SwiftMotion.DurationNav, easing = SwiftMotion.EmphasizedDecelerate),
                            initialScale = 0.92f
                        ) + fadeIn(tween(SwiftMotion.DurationMedium))) togetherWith
                            fadeOut(tween(SwiftMotion.DurationShort))
                    }
                    !targetIsViewer && initialIsViewer -> {
                        fadeIn(tween(SwiftMotion.DurationMedium)) togetherWith
                            (scaleOut(
                                animationSpec = tween(SwiftMotion.DurationShort, easing = SwiftMotion.EmphasizedAccelerate),
                                targetScale = 0.92f
                            ) + fadeOut(tween(SwiftMotion.DurationShort)))
                    }
                    state.navDirection == NavDirection.FORWARD -> {
                        (slideInHorizontally(
                            animationSpec = tween(SwiftMotion.DurationNav, easing = SwiftMotion.EmphasizedDecelerate),
                            initialOffsetX = { (it * 0.28f).toInt() }
                        ) + fadeIn(tween(240, easing = SwiftMotion.EmphasizedDecelerate))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = tween(SwiftMotion.DurationMedium, easing = SwiftMotion.EmphasizedAccelerate),
                                targetOffsetX = { -(it * 0.12f).toInt() }
                            ) + fadeOut(tween(170)))
                    }
                    state.navDirection == NavDirection.BACK -> {
                        (slideInHorizontally(
                            animationSpec = tween(SwiftMotion.DurationNav, easing = SwiftMotion.EmphasizedDecelerate),
                            initialOffsetX = { -(it * 0.14f).toInt() }
                        ) + fadeIn(tween(220, easing = SwiftMotion.EmphasizedDecelerate))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = tween(SwiftMotion.DurationMedium, easing = SwiftMotion.EmphasizedAccelerate),
                                targetOffsetX = { (it * 0.28f).toInt() }
                            ) + fadeOut(tween(170)))
                    }
                    else -> {
                        (fadeIn(tween(240, easing = SwiftMotion.EmphasizedDecelerate)) +
                            scaleIn(tween(260, easing = SwiftMotion.EmphasizedDecelerate), initialScale = 0.97f)) togetherWith
                            fadeOut(tween(140))
                    }
                }
            },
            label = "routeTransition",
            modifier = contentModifier
        ) { route ->
            when (route) {
                AppRoute.Home -> HomeScreen(
                    volumes = state.volumes,
                    storageReport = state.storageReport,
                    recentFiles = state.recentFiles,
                    favorites = state.favoriteItems,
                    trashCount = state.trashEntries.size,
                    trashSize = state.trashEntries.sumOf { it.size },
                    isScanning = state.isScanningStorage,
                    hasFullAccess = state.hasFullAccess,
                    thumbLoader = viewModel.thumbLoader,
                    onOpenSearch = {
                        val root = Environment.getExternalStorageDirectory().absolutePath
                        viewModel.navigateTo(AppRoute.Files(root, root, "Internal Storage"))
                        viewModel.toggleSearch()
                    },
                    onOpenThemeSheet = { showThemeSheet = true },
                    onOpenSettings = { viewModel.navigateTo(AppRoute.Settings) },
                    onOpenVolume = { vol ->
                        if (vol.safUri != null) {
                            viewModel.navigateTo(AppRoute.Files("", "", vol.label, safUri = vol.safUri))
                        } else {
                            viewModel.navigateTo(AppRoute.Files(vol.path, vol.path, vol.label))
                        }
                    },
                    onConnectSafFolder = { safLauncher.launch(null) },
                    onOpenCategory = { viewModel.navigateTo(AppRoute.CategoryView(it)) },
                    onOpenAnalyzer = { viewModel.navigateTo(AppRoute.Analyzer) },
                    onOpenLargeFiles = { viewModel.navigateTo(AppRoute.LargeFiles) },
                    onOpenDuplicates = { viewModel.navigateTo(AppRoute.Duplicates) },
                    onOpenPdfTools = { viewModel.navigateTo(AppRoute.PdfTools) },
                    onOpenImageTools = { viewModel.navigateTo(AppRoute.ImageToolsView(null)) },
                    onOpenApkExtractor = { viewModel.navigateTo(AppRoute.ApkExtractor) },
                    onOpenMediaOrganizer = { viewModel.navigateTo(AppRoute.MediaOrganizer) },
                    onOpenVideoTools = { viewModel.navigateTo(AppRoute.VideoToolsView(null)) },
                    onOpenDocScanner = { viewModel.navigateTo(AppRoute.DocScanner) },
                    onOpenCleaner = { viewModel.navigateTo(AppRoute.Cleaner) },
                    onOpenTrash = { viewModel.navigateTo(AppRoute.Trash) },
                    onOpenAllRecents = { viewModel.navigateTo(AppRoute.Recents) },
                    onOpenAllFavorites = { viewModel.navigateTo(AppRoute.Favorites) },
                    onOpenFile = { viewModel.openItem(it, onOpenExternal) },
                    onFileMore = { actionTarget = it },
                    onGrantFullAccess = onRequestAllFiles
                )

                is AppRoute.Files -> BrowserScreen(
                    title = route.title,
                    subtitle = if (route.safUri != null) "Connected folder (SAF)" else route.currentPath,
                    currentPath = route.currentPath.ifEmpty { null },
                    rootPath = route.rootPath.ifEmpty { null },
                    isSafMode = route.safUri != null,
                    showCategoryChips = true,
                    activeCategory = state.activeCategoryFilter,
                    items = state.browserItems,
                    isLoading = state.browserLoading,
                    errorMessage = state.browserError,
                    searchVisible = state.searchVisible,
                    searchQuery = state.searchQuery,
                    gridMode = state.gridMode,
                    sortField = state.sortField,
                    selectedPaths = state.selectedPaths,
                    selectionMode = state.selectedPaths.isNotEmpty(),
                    clipboardCount = state.clipboardFiles.size,
                    clipboardIsMove = state.clipboardMove,
                    thumbLoader = viewModel.thumbLoader,
                    onBack = { viewModel.navigateBack() },
                    onNavigateBreadcrumb = { viewModel.navigateBreadcrumb(it) },
                    onToggleSearch = { viewModel.toggleSearch() },
                    onSearchChange = { viewModel.setSearchQuery(it) },
                    onSelectCategory = { viewModel.setCategoryFilter(it) },
                    onToggleGrid = { viewModel.toggleGridMode() },
                    onOpenSort = { showSortSheet = true },
                    onRefresh = { viewModel.refreshCurrentRoute() },
                    onItemClick = { item ->
                        if (state.selectedPaths.isNotEmpty()) viewModel.toggleSelection(item)
                        else viewModel.openItem(item, onOpenExternal)
                    },
                    onItemLongClick = { viewModel.toggleSelection(it) },
                    onItemMore = { actionTarget = it },
                    onClearSelection = { viewModel.clearSelection() },
                    onSelectAll = { viewModel.selectAllVisible() },
                    onBatchCopy = {
                        viewModel.setClipboard(viewModel.getSelectedItems().mapNotNull { it.file }, move = false)
                    },
                    onBatchMove = {
                        viewModel.setClipboard(viewModel.getSelectedItems().mapNotNull { it.file }, move = true)
                    },
                    onBatchZip = {
                        val files = viewModel.getSelectedItems().mapNotNull { it.file }
                        if (files.isNotEmpty()) zipTargetFiles = files
                    },
                    onBatchShare = {
                        onShareMultiple(viewModel.getSelectedItems())
                    },
                    onBatchDelete = {
                        pendingTrashItems = viewModel.getSelectedItems()
                    },
                    onPaste = { viewModel.pasteIntoCurrentDir() },
                    onCancelClipboard = { viewModel.clearClipboard() }
                )

                is AppRoute.CategoryView -> BrowserScreen(
                    title = route.category.label,
                    subtitle = "Across device storage",
                    currentPath = null,
                    rootPath = null,
                    isSafMode = false,
                    showCategoryChips = false,
                    activeCategory = state.activeCategoryFilter,
                    items = state.browserItems,
                    isLoading = state.browserLoading,
                    errorMessage = state.browserError,
                    searchVisible = state.searchVisible,
                    searchQuery = state.searchQuery,
                    gridMode = state.gridMode,
                    sortField = state.sortField,
                    selectedPaths = state.selectedPaths,
                    selectionMode = state.selectedPaths.isNotEmpty(),
                    clipboardCount = 0,
                    clipboardIsMove = false,
                    thumbLoader = viewModel.thumbLoader,
                    onBack = { viewModel.navigateBack() },
                    onNavigateBreadcrumb = {},
                    onToggleSearch = { viewModel.toggleSearch() },
                    onSearchChange = { viewModel.setSearchQuery(it) },
                    onSelectCategory = {},
                    onToggleGrid = { viewModel.toggleGridMode() },
                    onOpenSort = { showSortSheet = true },
                    onRefresh = { viewModel.refreshCurrentRoute() },
                    onItemClick = { item ->
                        if (state.selectedPaths.isNotEmpty()) viewModel.toggleSelection(item)
                        else viewModel.openItem(item, onOpenExternal)
                    },
                    onItemLongClick = { viewModel.toggleSelection(it) },
                    onItemMore = { actionTarget = it },
                    onClearSelection = { viewModel.clearSelection() },
                    onSelectAll = { viewModel.selectAllVisible() },
                    onBatchCopy = { viewModel.setClipboard(viewModel.getSelectedItems().mapNotNull { it.file }, move = false) },
                    onBatchMove = { viewModel.setClipboard(viewModel.getSelectedItems().mapNotNull { it.file }, move = true) },
                    onBatchZip = {
                        val files = viewModel.getSelectedItems().mapNotNull { it.file }
                        if (files.isNotEmpty()) zipTargetFiles = files
                    },
                    onBatchShare = { onShareMultiple(viewModel.getSelectedItems()) },
                    onBatchDelete = { pendingTrashItems = viewModel.getSelectedItems() },
                    onPaste = {},
                    onCancelClipboard = {}
                )

                AppRoute.Recents -> BrowserScreen(
                    title = "Recents",
                    subtitle = "Recently opened & modified",
                    currentPath = null,
                    rootPath = null,
                    isSafMode = false,
                    showCategoryChips = true,
                    activeCategory = state.activeCategoryFilter,
                    items = state.browserItems,
                    isLoading = state.browserLoading,
                    errorMessage = null,
                    searchVisible = state.searchVisible,
                    searchQuery = state.searchQuery,
                    gridMode = state.gridMode,
                    sortField = state.sortField,
                    selectedPaths = state.selectedPaths,
                    selectionMode = state.selectedPaths.isNotEmpty(),
                    clipboardCount = 0,
                    clipboardIsMove = false,
                    thumbLoader = viewModel.thumbLoader,
                    onBack = { viewModel.navigateBack() },
                    onNavigateBreadcrumb = {},
                    onToggleSearch = { viewModel.toggleSearch() },
                    onSearchChange = { viewModel.setSearchQuery(it) },
                    onSelectCategory = { viewModel.setCategoryFilter(it) },
                    onToggleGrid = { viewModel.toggleGridMode() },
                    onOpenSort = { showSortSheet = true },
                    onRefresh = { viewModel.refreshCurrentRoute() },
                    onItemClick = { item ->
                        if (state.selectedPaths.isNotEmpty()) viewModel.toggleSelection(item)
                        else viewModel.openItem(item, onOpenExternal)
                    },
                    onItemLongClick = { viewModel.toggleSelection(it) },
                    onItemMore = { actionTarget = it },
                    onClearSelection = { viewModel.clearSelection() },
                    onSelectAll = { viewModel.selectAllVisible() },
                    onBatchCopy = { viewModel.setClipboard(viewModel.getSelectedItems().mapNotNull { it.file }, move = false) },
                    onBatchMove = { viewModel.setClipboard(viewModel.getSelectedItems().mapNotNull { it.file }, move = true) },
                    onBatchZip = {
                        val files = viewModel.getSelectedItems().mapNotNull { it.file }
                        if (files.isNotEmpty()) zipTargetFiles = files
                    },
                    onBatchShare = { onShareMultiple(viewModel.getSelectedItems()) },
                    onBatchDelete = { pendingTrashItems = viewModel.getSelectedItems() },
                    onPaste = {},
                    onCancelClipboard = {}
                )

                AppRoute.Favorites -> BrowserScreen(
                    title = "Favorites",
                    subtitle = "Starred files & folders",
                    currentPath = null,
                    rootPath = null,
                    isSafMode = false,
                    showCategoryChips = false,
                    activeCategory = state.activeCategoryFilter,
                    items = state.browserItems,
                    isLoading = state.browserLoading,
                    errorMessage = null,
                    searchVisible = state.searchVisible,
                    searchQuery = state.searchQuery,
                    gridMode = state.gridMode,
                    sortField = state.sortField,
                    selectedPaths = state.selectedPaths,
                    selectionMode = state.selectedPaths.isNotEmpty(),
                    clipboardCount = 0,
                    clipboardIsMove = false,
                    thumbLoader = viewModel.thumbLoader,
                    onBack = { viewModel.navigateBack() },
                    onNavigateBreadcrumb = {},
                    onToggleSearch = { viewModel.toggleSearch() },
                    onSearchChange = { viewModel.setSearchQuery(it) },
                    onSelectCategory = {},
                    onToggleGrid = { viewModel.toggleGridMode() },
                    onOpenSort = { showSortSheet = true },
                    onRefresh = { viewModel.refreshCurrentRoute() },
                    onItemClick = { item ->
                        if (state.selectedPaths.isNotEmpty()) viewModel.toggleSelection(item)
                        else viewModel.openItem(item, onOpenExternal)
                    },
                    onItemLongClick = { viewModel.toggleSelection(it) },
                    onItemMore = { actionTarget = it },
                    onClearSelection = { viewModel.clearSelection() },
                    onSelectAll = { viewModel.selectAllVisible() },
                    onBatchCopy = { viewModel.setClipboard(viewModel.getSelectedItems().mapNotNull { it.file }, move = false) },
                    onBatchMove = { viewModel.setClipboard(viewModel.getSelectedItems().mapNotNull { it.file }, move = true) },
                    onBatchZip = {
                        val files = viewModel.getSelectedItems().mapNotNull { it.file }
                        if (files.isNotEmpty()) zipTargetFiles = files
                    },
                    onBatchShare = { onShareMultiple(viewModel.getSelectedItems()) },
                    onBatchDelete = { pendingTrashItems = viewModel.getSelectedItems() },
                    onPaste = {},
                    onCancelClipboard = {}
                )

                AppRoute.Analyzer -> AnalyzerScreen(
                    report = state.storageReport,
                    isScanning = state.isScanningStorage,
                    thumbLoader = viewModel.thumbLoader,
                    onBack = { viewModel.navigateBack() },
                    onRescan = { viewModel.runStorageAnalysis() },
                    onOpenCategory = { viewModel.navigateTo(AppRoute.CategoryView(it)) },
                    onOpenFile = { viewModel.openItem(it, onOpenExternal) },
                    onFileMore = { actionTarget = it }
                )

                AppRoute.LargeFiles -> LargeFilesScreen(
                    files = state.largeFiles,
                    thresholdMb = state.largeThresholdMb,
                    isScanning = state.isScanningLarge,
                    thumbLoader = viewModel.thumbLoader,
                    onBack = { viewModel.navigateBack() },
                    onChangeThreshold = { viewModel.scanLargeFiles(it) },
                    onRefresh = { viewModel.scanLargeFiles(state.largeThresholdMb) },
                    onOpenFile = { viewModel.openItem(it, onOpenExternal) },
                    onFileMore = { actionTarget = it }
                )

                AppRoute.Duplicates -> DuplicatesScreen(
                    groups = state.duplicateGroups,
                    isScanning = state.isScanningDuplicates,
                    scanStatus = state.duplicateStatus,
                    selectedDuplicatePaths = state.selectedDuplicatePaths,
                    thumbLoader = viewModel.thumbLoader,
                    onBack = { viewModel.navigateBack() },
                    onRescan = { viewModel.scanDuplicates() },
                    onToggleSelect = { viewModel.toggleDuplicateSelection(it) },
                    onOpenFile = { viewModel.openItem(it, onOpenExternal) },
                    onDeleteSelected = { pendingDeleteDuplicates = true }
                )

                AppRoute.PdfTools -> PdfToolsScreen(
                    availableImages = state.toolImages,
                    availablePdfs = state.toolPdfs,
                    thumbLoader = viewModel.thumbLoader,
                    onBack = { viewModel.navigateBack() },
                    onImagesToPdf = { imgs, name -> viewModel.createPdfFromImages(imgs, name) },
                    onMergePdfs = { pdfs, name -> viewModel.mergePdfs(pdfs, name) },
                    onSplitPdf = { pdf, pages, name -> viewModel.splitPdf(pdf, pages, name) },
                    onRefreshSources = { viewModel.loadToolSources() }
                )

                is AppRoute.ImageToolsView -> ImageToolsScreen(
                    availableImages = state.toolImages,
                    initialItem = route.initialItem,
                    thumbLoader = viewModel.thumbLoader,
                    onBack = { viewModel.navigateBack() },
                    onProcessImage = { file, fmt, qual, dim, sq -> viewModel.processImage(file, fmt, qual, dim, sq) },
                    onRefreshImages = { viewModel.loadToolSources() }
                )

                AppRoute.ApkExtractor -> ApkExtractorScreen(
                    apps = state.installedApps,
                    isLoading = state.loadingApps,
                    includeSystem = state.includeSystemApps,
                    onBack = { viewModel.navigateBack() },
                    onToggleSystem = { viewModel.toggleIncludeSystemApps() },
                    onRefresh = { viewModel.loadInstalledApps() },
                    onExtract = { viewModel.extractApk(it) }
                )

                AppRoute.MediaOrganizer -> MediaOrganizerScreen(
                    buckets = state.mediaBuckets,
                    isLoading = state.isScanningMedia,
                    selectedPaths = state.selectedMediaPaths,
                    thumbLoader = viewModel.thumbLoader,
                    onBack = { viewModel.navigateBack() },
                    onRefresh = { viewModel.scanMediaOrganizer() },
                    onToggleSelect = { viewModel.toggleMediaPath(it.path) },
                    onSelectAllInBucket = { viewModel.selectAllInMediaBucket(it) },
                    onClearSelection = { viewModel.clearMediaSelection() },
                    onOpenFile = { viewModel.openItem(it, onOpenExternal) },
                    onFileMore = { actionTarget = it },
                    onMoveSelectedToBin = { pendingDeleteMedia = true }
                )

                is AppRoute.VideoToolsView -> VideoToolsScreen(
                    availableVideos = state.toolVideos,
                    initialItem = route.initialItem,
                    thumbLoader = viewModel.thumbLoader,
                    onBack = { viewModel.navigateBack() },
                    onRefreshVideos = { viewModel.loadVideoSources() },
                    onTrimOrMute = { file, start, end, mute -> viewModel.trimOrMuteVideo(file, start, end, mute) },
                    onExtractAudio = { viewModel.extractAudioFromVideo(it) }
                )

                AppRoute.DocScanner -> DocumentScannerScreen(
                    onBack = { viewModel.navigateBack() },
                    onExportPdf = { pages, filter, name -> viewModel.exportScanPdf(pages, filter, name) },
                    onError = { viewModel.showMessage(it) }
                )

                AppRoute.Cleaner -> CleanerScreen(
                    result = state.cleanerResult,
                    isScanning = state.isScanningCleaner,
                    scanStatus = state.cleanerStatus,
                    selectedPaths = state.selectedCleanerPaths,
                    onBack = { viewModel.navigateBack() },
                    onRescan = { viewModel.scanCleaner() },
                    onTogglePath = { viewModel.toggleCleanerPath(it) },
                    onSelectAll = { viewModel.selectAllCleanerPaths() },
                    onClearSelection = { viewModel.clearCleanerSelection() },
                    onMoveSelectedToBin = { pendingDeleteCleaner = true }
                )

                AppRoute.Trash -> TrashScreen(
                    entries = state.trashEntries,
                    onBack = { viewModel.navigateBack() },
                    onRestore = { viewModel.restoreTrashEntry(it) },
                    onRestoreAll = { viewModel.restoreAllTrash() },
                    onDeletePermanent = { pendingPermanentEntry = it },
                    onEmptyTrash = { pendingEmptyTrash = true }
                )

                AppRoute.Settings -> SettingsScreen(
                    themeMode = state.themeMode,
                    useDynamicColors = state.useDynamicColors,
                    showHidden = state.showHidden,
                    foldersFirst = state.foldersFirst,
                    onBack = { viewModel.navigateBack() },
                    onSelectTheme = { viewModel.setThemeMode(it) },
                    onToggleDynamicColors = { viewModel.toggleDynamicColors() },
                    onToggleShowHidden = { viewModel.toggleShowHidden() },
                    onToggleFoldersFirst = { viewModel.toggleFoldersFirst() },
                    onClearRecentSearches = { viewModel.clearRecentSearches() }
                )

                is AppRoute.ImageViewer -> ImageViewerScreen(
                    items = route.items,
                    initialIndex = route.initialIndex,
                    onBack = { viewModel.navigateBack() },
                    onShare = onShareSingle,
                    onDetails = { viewModel.openDetails(it) },
                    onEditImage = { viewModel.navigateTo(AppRoute.ImageToolsView(it)) }
                )

                is AppRoute.PdfViewer -> PdfViewerScreen(
                    item = route.item,
                    onBack = { viewModel.navigateBack() },
                    onShare = onShareSingle,
                    onOpenExternal = onOpenExternal
                )

                is AppRoute.TextViewer -> TextViewerScreen(
                    item = route.item,
                    onBack = { viewModel.navigateBack() },
                    onShare = onShareSingle,
                    onCopySuccess = { viewModel.showMessage("Copied text to clipboard") }
                )

                is AppRoute.VideoPlayer -> VideoPlayerScreen(
                    item = route.item,
                    onBack = { viewModel.navigateBack() },
                    onShare = onShareSingle,
                    onOpenExternal = onOpenExternal
                )
            }
        }
    }

    // Overlays, Dialogs & Bottom Sheets
    if (showSortSheet) {
        SortOptionsSheet(
            sortField = state.sortField,
            sortAsc = state.sortAsc,
            foldersFirst = state.foldersFirst,
            showHidden = state.showHidden,
            onSelectSort = { f, asc -> viewModel.setSort(f, asc) },
            onToggleFoldersFirst = { viewModel.toggleFoldersFirst() },
            onToggleHidden = { viewModel.toggleShowHidden() },
            onDismiss = { showSortSheet = false }
        )
    }

    if (showThemeSheet) {
        ModalBottomSheet(onDismissRequest = { showThemeSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Theme", style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Material You dynamic colors", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Follow wallpaper palette on Android 12+",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = state.useDynamicColors, onCheckedChange = { viewModel.toggleDynamicColors() })
                }
            }
        }
    }

    if (showNewFolderDialog) {
        TextInputDialog(
            title = "New Folder",
            label = "Folder name",
            initialValue = "",
            confirmLabel = "Create",
            onConfirm = {
                viewModel.createFolder(it)
                showNewFolderDialog = false
            },
            onDismiss = { showNewFolderDialog = false }
        )
    }

    if (showNewFileDialog) {
        TextInputDialog(
            title = "New Text File",
            label = "File name (e.g. notes.txt)",
            initialValue = "notes.txt",
            confirmLabel = "Create",
            onConfirm = {
                viewModel.createTextFile(it)
                showNewFileDialog = false
            },
            onDismiss = { showNewFileDialog = false }
        )
    }

    actionTarget?.let { target ->
        FileActionsSheet(
            item = target,
            onOpen = {
                actionTarget = null
                viewModel.openItem(target, onOpenExternal)
            },
            onOpenExternal = {
                actionTarget = null
                onOpenExternal(target)
            },
            onToggleFavorite = {
                actionTarget = null
                viewModel.toggleFavorite(target)
            },
            onCustomizeFolder = {
                actionTarget = null
                styleTarget = target
            },
            onEditImage = {
                actionTarget = null
                viewModel.navigateTo(AppRoute.ImageToolsView(target))
            },
            onEditVideo = {
                actionTarget = null
                viewModel.navigateTo(AppRoute.VideoToolsView(target))
            },
            onCopy = {
                actionTarget = null
                target.file?.let { viewModel.setClipboard(listOf(it), move = false) }
            },
            onMove = {
                actionTarget = null
                target.file?.let { viewModel.setClipboard(listOf(it), move = true) }
            },
            onRename = {
                actionTarget = null
                renameTarget = target
            },
            onCompress = {
                actionTarget = null
                target.file?.let { zipTargetFiles = listOf(it) }
            },
            onExtract = {
                actionTarget = null
                target.file?.let { viewModel.extractZip(it) }
            },
            onInspectZip = {
                actionTarget = null
                target.file?.let { viewModel.inspectZip(it) }
            },
            onShare = {
                actionTarget = null
                onShareSingle(target)
            },
            onDetails = {
                actionTarget = null
                viewModel.openDetails(target)
            },
            onDelete = {
                actionTarget = null
                pendingTrashItems = listOf(target)
            },
            onDismiss = { actionTarget = null }
        )
    }

    renameTarget?.let { target ->
        TextInputDialog(
            title = "Rename",
            label = "New name",
            initialValue = target.name,
            confirmLabel = "Rename",
            onConfirm = {
                viewModel.renameItem(target, it)
                renameTarget = null
            },
            onDismiss = { renameTarget = null }
        )
    }

    zipTargetFiles?.let { files ->
        val defaultName = if (files.size == 1) files.first().nameWithoutExtension.ifEmpty { "archive" } else "archive"
        TextInputDialog(
            title = "Create ZIP Archive",
            label = "Archive name",
            initialValue = "$defaultName.zip",
            confirmLabel = "Compress",
            onConfirm = {
                viewModel.compressToZip(files, it)
                zipTargetFiles = null
            },
            onDismiss = { zipTargetFiles = null }
        )
    }

    pendingTrashItems?.takeIf { it.isNotEmpty() }?.let { items ->
        val msg = if (items.size == 1) {
            "Move \"${items.first().name}\" to the Recycle Bin? You can restore it anytime."
        } else {
            "Move ${items.size} selected items to the Recycle Bin? You can restore them anytime."
        }
        ConfirmActionDialog(
            title = "Move to Recycle Bin",
            message = msg,
            confirmLabel = "Move to Bin",
            destructive = true,
            onConfirm = {
                viewModel.moveItemsToTrash(items)
                pendingTrashItems = null
            },
            onDismiss = { pendingTrashItems = null }
        )
    }

    if (pendingDeleteDuplicates && state.selectedDuplicatePaths.isNotEmpty()) {
        ConfirmActionDialog(
            title = "Move duplicates to Recycle Bin",
            message = "Move ${state.selectedDuplicatePaths.size} selected duplicate file(s) to the Recycle Bin? Nothing is permanently deleted.",
            confirmLabel = "Move to Bin",
            destructive = true,
            onConfirm = {
                viewModel.deleteSelectedDuplicates()
                pendingDeleteDuplicates = false
            },
            onDismiss = { pendingDeleteDuplicates = false }
        )
    }

    pendingPermanentEntry?.let { entry ->
        ConfirmActionDialog(
            title = "Delete permanently?",
            message = "\"${entry.originalName}\" will be permanently deleted and cannot be recovered.",
            confirmLabel = "Delete Forever",
            destructive = true,
            onConfirm = {
                viewModel.deleteTrashPermanent(entry)
                pendingPermanentEntry = null
            },
            onDismiss = { pendingPermanentEntry = null }
        )
    }

    if (pendingEmptyTrash) {
        ConfirmActionDialog(
            title = "Empty Recycle Bin?",
            message = "Permanently delete all ${state.trashEntries.size} items in the Recycle Bin? This cannot be undone.",
            confirmLabel = "Empty Bin",
            destructive = true,
            onConfirm = {
                viewModel.emptyTrash()
                pendingEmptyTrash = false
            },
            onDismiss = { pendingEmptyTrash = false }
        )
    }

    state.detailsItem?.let { item ->
        FileDetailsDialog(
            item = item,
            computedSize = state.detailsComputedSize,
            apkMetadata = state.detailsApkInfo,
            onDismiss = { viewModel.dismissDetails() },
            onOpenExternal = if (!item.isDirectory) ({
                viewModel.dismissDetails()
                onOpenExternal(item)
            }) else null
        )
    }

    state.zipPreviewName?.let { name ->
        ZipPreviewDialog(
            fileName = name,
            entries = state.zipPreviewEntries,
            onExtract = { state.zipPreviewFile?.let { viewModel.extractZip(it) } },
            onDismiss = { viewModel.dismissZipPreview() }
        )
    }

    styleTarget?.let { target ->
        FolderStylePickerDialog(
            folderName = target.name,
            initialStyle = target.folderStyle ?: FolderStyle(),
            onApply = { style ->
                viewModel.setFolderStyle(target, style)
                styleTarget = null
            },
            onDismiss = { styleTarget = null }
        )
    }

    if (pendingDeleteCleaner && state.selectedCleanerPaths.isNotEmpty()) {
        ConfirmActionDialog(
            title = "Move clutter to Recycle Bin?",
            message = "Move ${state.selectedCleanerPaths.size} selected empty folder(s) / temp file(s) to the Recycle Bin? You can restore them anytime.",
            confirmLabel = "Move to Bin",
            destructive = true,
            onConfirm = {
                viewModel.moveSelectedCleanerToTrash()
                pendingDeleteCleaner = false
            },
            onDismiss = { pendingDeleteCleaner = false }
        )
    }

    if (pendingDeleteMedia && state.selectedMediaPaths.isNotEmpty()) {
        ConfirmActionDialog(
            title = "Move media to Recycle Bin?",
            message = "Move ${state.selectedMediaPaths.size} selected media file(s) to the Recycle Bin? You can restore them anytime.",
            confirmLabel = "Move to Bin",
            destructive = true,
            onConfirm = {
                viewModel.moveSelectedMediaToTrash()
                pendingDeleteMedia = false
            },
            onDismiss = { pendingDeleteMedia = false }
        )
    }

    state.progress?.let { prog ->
        ProgressOperationDialog(
            title = prog.title,
            currentItem = prog.detail,
            onCancel = { viewModel.cancelCurrentJob() }
        )
    }
}
