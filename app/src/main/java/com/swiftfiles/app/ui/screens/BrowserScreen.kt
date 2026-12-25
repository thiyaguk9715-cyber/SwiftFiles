package com.swiftfiles.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import com.swiftfiles.app.ui.components.SkeletonFileList
import com.swiftfiles.app.ui.theme.SwiftMotion
import com.swiftfiles.app.ui.theme.expressiveClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.swiftfiles.app.data.FileCategory
import com.swiftfiles.app.data.FileItem
import com.swiftfiles.app.data.SortField
import com.swiftfiles.app.data.ThumbLoader
import com.swiftfiles.app.ui.components.EmptyStateView
import com.swiftfiles.app.ui.components.FileGridCard
import com.swiftfiles.app.ui.components.FileListRow
import java.io.File

data class BreadcrumbSegment(val label: String, val path: String)

@Composable
fun BrowserScreen(
    title: String,
    subtitle: String?,
    currentPath: String?,
    rootPath: String?,
    isSafMode: Boolean,
    showCategoryChips: Boolean,
    activeCategory: FileCategory,
    items: List<FileItem>,
    isLoading: Boolean,
    errorMessage: String?,
    searchVisible: Boolean,
    searchQuery: String,
    gridMode: Boolean,
    sortField: SortField,
    selectedPaths: Set<String>,
    selectionMode: Boolean,
    clipboardCount: Int,
    clipboardIsMove: Boolean,
    thumbLoader: ThumbLoader,
    onBack: () -> Unit,
    onNavigateBreadcrumb: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (FileCategory) -> Unit,
    onToggleGrid: () -> Unit,
    onOpenSort: () -> Unit,
    onRefresh: () -> Unit,
    onItemClick: (FileItem) -> Unit,
    onItemLongClick: (FileItem) -> Unit,
    onItemMore: (FileItem) -> Unit,
    onClearSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onBatchCopy: () -> Unit,
    onBatchMove: () -> Unit,
    onBatchZip: () -> Unit,
    onBatchShare: () -> Unit,
    onBatchDelete: () -> Unit,
    onPaste: () -> Unit,
    onCancelClipboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        // Header (Normal vs Selection Mode)
        AnimatedContent(
            targetState = selectionMode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "browserHeader"
        ) { selecting ->
            if (selecting) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Rounded.Close, contentDescription = "Exit selection")
                        }
                        Text(
                            text = "${selectedPaths.size} selected",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onSelectAll) {
                            Icon(Icons.Rounded.SelectAll, contentDescription = "Select all")
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrEmpty()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onToggleSearch) {
                        Icon(
                            if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Search"
                        )
                    }
                    IconButton(onClick = onToggleGrid) {
                        Icon(
                            if (gridMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                            contentDescription = "Switch layout"
                        )
                    }
                    IconButton(onClick = onOpenSort) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort")
                    }
                }
            }
        }

        // Inline Search Input
        AnimatedVisibility(
            visible = searchVisible && !selectionMode,
            enter = expandVertically(tween(220, easing = SwiftMotion.EmphasizedDecelerate)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180, easing = SwiftMotion.EmphasizedAccelerate)) + fadeOut(tween(120))
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search files in this view...") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // Breadcrumbs (filesystem browsing)
        if (!currentPath.isNullOrEmpty() && !rootPath.isNullOrEmpty() && !isSafMode) {
            val segments = buildBreadcrumbs(rootPath, currentPath)
            val scrollState = rememberScrollState()
            LaunchedEffect(currentPath) {
                scrollState.animateScrollTo(scrollState.maxValue, tween(280, easing = SwiftMotion.EmphasizedDecelerate))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                segments.forEachIndexed { idx, seg ->
                    val isLast = idx == segments.lastIndex
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isLast) { onNavigateBreadcrumb(seg.path) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (idx == 0) {
                            Icon(
                                Icons.Rounded.Home,
                                contentDescription = "Root",
                                tint = if (isLast) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = seg.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isLast) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!isLast) {
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Filter Chips
        if (showCategoryChips) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(FileCategory.filterChips) { cat ->
                    FilterChip(
                        selected = activeCategory == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        // Meta count row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${items.size} ${if (items.size == 1) "item" else "items"} • ${sortField.label}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRefresh, modifier = Modifier.size(28.dp)) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = "Refresh",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        // Clipboard Paste Bar
        AnimatedVisibility(
            visible = clipboardCount > 0 && !selectionMode && currentPath != null && !isSafMode,
            enter = expandVertically(tween(220, easing = SwiftMotion.EmphasizedDecelerate)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(120))
        ) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "$clipboardCount ready to ${if (clipboardIsMove) "move" else "copy"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onCancelClipboard) { Text("Cancel") }
                    Button(onClick = onPaste) { Text("Paste") }
                }
            }
        }

        // Content Area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                isLoading -> {
                    SkeletonFileList(count = 8, modifier = Modifier.fillMaxSize())
                }
                errorMessage != null -> {
                    EmptyStateView(
                        icon = Icons.Rounded.FolderOff,
                        title = "Unable to open folder",
                        subtitle = errorMessage,
                        actionLabel = "Retry",
                        onAction = onRefresh,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                items.isEmpty() -> {
                    EmptyStateView(
                        icon = Icons.Rounded.FolderOff,
                        title = if (searchQuery.isNotBlank()) "No matches found" else "This folder is empty",
                        subtitle = if (searchQuery.isNotBlank()) "Try a different search term or filter." else "Tap + to create a new folder or file.",
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                else -> {
                    AnimatedContent(
                        targetState = gridMode,
                        transitionSpec = {
                            (fadeIn(tween(220, easing = SwiftMotion.EmphasizedDecelerate)) +
                                scaleIn(tween(240, easing = SwiftMotion.EmphasizedDecelerate), initialScale = 0.95f)) togetherWith
                                (fadeOut(tween(150)) +
                                    scaleOut(tween(150), targetScale = 0.96f))
                        },
                        label = "viewMode"
                    ) { isGrid ->
                        if (isGrid) {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 112.dp),
                                contentPadding = PaddingValues(
                                    start = 14.dp, end = 14.dp, top = 4.dp,
                                    bottom = if (selectionMode) 96.dp else 104.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(items, key = { it.path.ifEmpty { it.safUri.toString() } }) { item ->
                                    val key = item.path.ifEmpty { item.safUri.toString() }
                                    FileGridCard(
                                        item = item,
                                        thumbLoader = thumbLoader,
                                        isSelected = key in selectedPaths,
                                        onClick = { onItemClick(item) },
                                        onLongClick = { onItemLongClick(item) },
                                        modifier = Modifier.animateItem()
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 14.dp, end = 14.dp, top = 4.dp,
                                    bottom = if (selectionMode) 96.dp else 104.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(items, key = { it.path.ifEmpty { it.safUri.toString() } }) { item ->
                                    val key = item.path.ifEmpty { item.safUri.toString() }
                                    FileListRow(
                                        item = item,
                                        thumbLoader = thumbLoader,
                                        isSelected = key in selectedPaths,
                                        selectionMode = selectionMode,
                                        onClick = { onItemClick(item) },
                                        onLongClick = { onItemLongClick(item) },
                                        onMoreClick = { onItemMore(item) },
                                        modifier = Modifier.animateItem()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Selection Mode Bottom Action Bar
            androidx.compose.animation.AnimatedVisibility(
                visible = selectionMode,
                enter = slideInVertically(tween(240, easing = SwiftMotion.EmphasizedDecelerate)) { it } +
                    scaleIn(SwiftMotion.SnappySpring, initialScale = 0.92f) + fadeIn(tween(180)),
                exit = slideOutVertically(tween(180, easing = SwiftMotion.EmphasizedAccelerate)) { it } + fadeOut(tween(120)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    tonalElevation = 6.dp,
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        SelectionBarButton(Icons.Rounded.ContentCopy, "Copy", onBatchCopy)
                        SelectionBarButton(Icons.Rounded.DriveFileMove, "Move", onBatchMove)
                        SelectionBarButton(Icons.Rounded.Archive, "ZIP", onBatchZip)
                        SelectionBarButton(Icons.Rounded.Share, "Share", onBatchShare)
                        SelectionBarButton(Icons.Rounded.Delete, "Delete", onBatchDelete, isDestructive = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionBarButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    isDestructive: Boolean = false
) {
    val tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .expressiveClickable(hapticOnClick = true, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

private fun buildBreadcrumbs(rootPath: String, currentPath: String): List<BreadcrumbSegment> {
    val rootNorm = rootPath.trimEnd(File.separatorChar)
    val curNorm = currentPath.trimEnd(File.separatorChar)
    val segments = mutableListOf(BreadcrumbSegment("Storage", rootNorm))
    if (curNorm.startsWith(rootNorm) && curNorm.length > rootNorm.length) {
        val rel = curNorm.removePrefix(rootNorm).trimStart(File.separatorChar)
        var acc = rootNorm
        for (part in rel.split(File.separatorChar)) {
            if (part.isEmpty()) continue
            acc += File.separator + part
            segments.add(BreadcrumbSegment(part, acc))
        }
    }
    return segments
}
