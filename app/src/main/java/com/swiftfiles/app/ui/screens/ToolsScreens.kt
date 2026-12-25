package com.swiftfiles.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.swiftfiles.app.BuildConfig
import com.swiftfiles.app.data.AppThemeMode
import com.swiftfiles.app.data.DuplicateGroup
import com.swiftfiles.app.data.FileCategory
import com.swiftfiles.app.data.FileItem
import com.swiftfiles.app.data.Formatters
import com.swiftfiles.app.data.StorageReport
import com.swiftfiles.app.data.ThumbLoader
import com.swiftfiles.app.data.TrashEntry
import com.swiftfiles.app.ui.components.EmptyStateView
import com.swiftfiles.app.ui.components.FileListRow
import com.swiftfiles.app.ui.components.StorageArcGauge
import com.swiftfiles.app.ui.components.categoryIcon
import com.swiftfiles.app.ui.theme.LocalCategoryColors

@Composable
private fun ToolTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        action?.invoke()
    }
}

@Composable
fun AnalyzerScreen(
    report: StorageReport?,
    isScanning: Boolean,
    thumbLoader: ThumbLoader,
    onBack: () -> Unit,
    onRescan: () -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onFileMore: (FileItem) -> Unit
) {
    val catColors = LocalCategoryColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        ToolTopBar(
            title = "Storage Analyzer",
            subtitle = if (report != null) "${report.totalFiles} files • ${report.totalFolders} folders" else null,
            onBack = onBack,
            action = {
                IconButton(onClick = onRescan, enabled = !isScanning) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Rescan")
                }
            }
        )

        if (isScanning && report == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(14.dp))
                    Text("Analyzing device storage...", style = MaterialTheme.typography.bodyMedium)
                }
            }
            return
        }

        val data = report ?: return
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        StorageArcGauge(
                            usedFraction = data.usedFraction,
                            totalBytes = data.totalBytes,
                            usedBytes = data.usedBytes,
                            segments = data.categoryStats,
                            size = 168.dp,
                            strokeWidth = 16.dp
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatBlock("Used", Formatters.formatSize(data.usedBytes))
                            StatBlock("Free", Formatters.formatSize(data.freeBytes))
                            StatBlock("Scanned", Formatters.formatSize(data.scannedBytes))
                        }
                        if (isScanning) {
                            Spacer(Modifier.height(12.dp))
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            item {
                Text("Breakdown by Category", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
            }

            val denominator = data.scannedBytes.coerceAtLeast(1L)
            items(data.categoryStats.sortedByDescending { it.bytes }) { stat ->
                val tint = catColors.forCategory(stat.category)
                val fraction = (stat.bytes.toDouble() / denominator.toDouble()).toFloat().coerceIn(0f, 1f)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            if (stat.category != FileCategory.OTHER) onOpenCategory(stat.category)
                        }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(tint.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(categoryIcon(stat.category), contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(stat.category.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(
                                "${Formatters.formatSize(stat.bytes)} (${stat.count})",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { fraction },
                            color = tint,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }

            if (data.largestFiles.isNotEmpty()) {
                item {
                    Text("Largest Files", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                }
                items(data.largestFiles.take(15), key = { it.path }) { file ->
                    FileListRow(
                        item = file,
                        thumbLoader = thumbLoader,
                        isSelected = false,
                        selectionMode = false,
                        onClick = { onOpenFile(file) },
                        onLongClick = { onFileMore(file) },
                        onMoreClick = { onFileMore(file) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBlock(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun LargeFilesScreen(
    files: List<FileItem>,
    thresholdMb: Int,
    isScanning: Boolean,
    thumbLoader: ThumbLoader,
    onBack: () -> Unit,
    onChangeThreshold: (Int) -> Unit,
    onRefresh: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onFileMore: (FileItem) -> Unit
) {
    val thresholds = listOf(5, 10, 50, 100, 500)
    Column(modifier = Modifier.fillMaxSize()) {
        ToolTopBar(
            title = "Large Files",
            subtitle = "${files.size} files ≥ $thresholdMb MB",
            onBack = onBack,
            action = {
                IconButton(onClick = onRefresh, enabled = !isScanning) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Rescan")
                }
            }
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(thresholds) { mb ->
                FilterChip(
                    selected = thresholdMb == mb,
                    onClick = { onChangeThreshold(mb) },
                    label = { Text("≥ $mb MB") }
                )
            }
        }
        when {
            isScanning -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            files.isEmpty() -> EmptyStateView(
                icon = Icons.Rounded.CleaningServices,
                title = "No large files found",
                subtitle = "No files larger than $thresholdMb MB were found in internal storage."
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(files, key = { it.path }) { file ->
                    FileListRow(
                        item = file,
                        thumbLoader = thumbLoader,
                        isSelected = false,
                        selectionMode = false,
                        onClick = { onOpenFile(file) },
                        onLongClick = { onFileMore(file) },
                        onMoreClick = { onFileMore(file) }
                    )
                }
            }
        }
    }
}

@Composable
fun DuplicatesScreen(
    groups: List<DuplicateGroup>,
    isScanning: Boolean,
    scanStatus: String,
    selectedDuplicatePaths: Set<String>,
    thumbLoader: ThumbLoader,
    onBack: () -> Unit,
    onRescan: () -> Unit,
    onToggleSelect: (FileItem) -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onDeleteSelected: () -> Unit
) {
    val totalWasted = groups.sumOf { it.wastedBytes }
    Column(modifier = Modifier.fillMaxSize()) {
        ToolTopBar(
            title = "Duplicate Finder",
            subtitle = if (groups.isNotEmpty()) "${groups.size} groups • ${Formatters.formatSize(totalWasted)} extra" else "SHA-256 verified",
            onBack = onBack,
            action = {
                IconButton(onClick = onRescan, enabled = !isScanning) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Rescan")
                }
            }
        )

        if (selectedDuplicatePaths.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${selectedDuplicatePaths.size} marked for Recycle Bin",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onDeleteSelected,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Move to Bin")
                    }
                }
            }
        }

        when {
            isScanning -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(14.dp))
                    Text("Checking duplicates with SHA-256...", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        scanStatus,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            groups.isEmpty() -> EmptyStateView(
                icon = Icons.Rounded.CheckCircle,
                title = "No duplicate files found",
                subtitle = "Your storage looks clean. Tap refresh to scan again.",
                actionLabel = "Scan again",
                onAction = onRescan
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(groups, key = { it.hash }) { group ->
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.FileCopy, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "${group.files.size} identical files",
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "${Formatters.formatSize(group.fileSize)} each",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            group.files.forEachIndexed { idx, file ->
                                val selected = file.path in selectedDuplicatePaths
                                FileListRow(
                                    item = file,
                                    thumbLoader = thumbLoader,
                                    isSelected = selected,
                                    selectionMode = true,
                                    onClick = { onToggleSelect(file) },
                                    onLongClick = { onOpenFile(file) },
                                    onMoreClick = { onOpenFile(file) }
                                )
                                if (idx == 0) {
                                    Text(
                                        "Oldest copy (tap any copy to mark for Recycle Bin)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TrashScreen(
    entries: List<TrashEntry>,
    onBack: () -> Unit,
    onRestore: (TrashEntry) -> Unit,
    onRestoreAll: () -> Unit,
    onDeletePermanent: (TrashEntry) -> Unit,
    onEmptyTrash: () -> Unit
) {
    val totalSize = entries.sumOf { it.size }
    Column(modifier = Modifier.fillMaxSize()) {
        ToolTopBar(
            title = "Recycle Bin",
            subtitle = if (entries.isEmpty()) "Empty" else "${entries.size} items • ${Formatters.formatSize(totalSize)}",
            onBack = onBack
        )
        if (entries.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onRestoreAll, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Restore All")
                }
                Button(
                    onClick = onEmptyTrash,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Empty Bin")
                }
            }
        }

        if (entries.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.DeleteOutline,
                title = "Recycle Bin is empty",
                subtitle = "Deleted items are kept here safely until you restore or permanently remove them."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(entries, key = { it.id }) { entry ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (entry.directory) Icons.Rounded.Folder else Icons.Rounded.InsertDriveFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.originalName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${Formatters.formatSize(entry.size)} • Deleted ${Formatters.formatShortDate(entry.deletedAt)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onRestore(entry) }) {
                                Icon(Icons.Rounded.Restore, contentDescription = "Restore", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { onDeletePermanent(entry) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete permanently", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    themeMode: AppThemeMode,
    useDynamicColors: Boolean,
    showHidden: Boolean,
    foldersFirst: Boolean,
    onBack: () -> Unit,
    onSelectTheme: (AppThemeMode) -> Unit,
    onToggleDynamicColors: () -> Unit,
    onToggleShowHidden: () -> Unit,
    onToggleFoldersFirst: () -> Unit,
    onClearRecentSearches: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        ToolTopBar(title = "Settings", onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text("Appearance", style = MaterialTheme.typography.titleMedium)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AppThemeMode.entries) { mode ->
                                FilterChip(
                                    selected = themeMode == mode,
                                    onClick = { onSelectTheme(mode) },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Material You dynamic colors", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Adapts accents to your wallpaper on Android 12+.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = useDynamicColors, onCheckedChange = { onToggleDynamicColors() })
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Browsing", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Folders first", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = foldersFirst, onCheckedChange = { onToggleFoldersFirst() })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Show hidden files (dotfiles)", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = showHidden, onCheckedChange = { onToggleShowHidden() })
                        }
                        HorizontalDivider()
                        OutlinedButton(onClick = onClearRecentSearches, modifier = Modifier.fillMaxWidth()) {
                            Text("Clear search history")
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text("Privacy & About", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "SwiftFiles v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace)
                        )
                        Text(
                            "100% offline • Zero INTERNET permission • No ads • No subscriptions • No trackers or analytics.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Optimized with true AMOLED dark surfaces, edge-to-edge layout, predictive back, and monochrome themed icon support.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionScreen(
    onGrantAllFiles: () -> Unit,
    onContinueMediaOnly: () -> Unit,
    onConnectSafFolder: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    RoundedCornerShape(28.dp)
                )
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text("SwiftFiles", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Fast, private, on-device file manager. Zero ads, zero tracking, zero network access.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(22.dp))
                Button(
                    onClick = onGrantAllFiles,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Allow All Files Access")
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onContinueMediaOnly,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Allow Media Only (Scoped)")
                }
                Spacer(Modifier.height(10.dp))
                androidx.compose.material3.TextButton(onClick = onConnectSafFolder) {
                    Text("Or pick a folder via Android SAF")
                }
            }
        }
    }
}
