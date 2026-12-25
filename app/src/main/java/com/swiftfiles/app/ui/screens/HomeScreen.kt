package com.swiftfiles.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.swiftfiles.app.ui.theme.SwiftMotion
import com.swiftfiles.app.ui.theme.expressiveClickable
import com.swiftfiles.app.ui.theme.staggeredFadeSlide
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.swiftfiles.app.data.CategoryStat
import com.swiftfiles.app.data.FileCategory
import com.swiftfiles.app.data.FileItem
import com.swiftfiles.app.data.Formatters
import com.swiftfiles.app.data.StorageReport
import com.swiftfiles.app.data.StorageVolumeInfo
import com.swiftfiles.app.data.ThumbLoader
import com.swiftfiles.app.ui.components.FileListRow
import com.swiftfiles.app.ui.components.StorageArcGauge
import com.swiftfiles.app.ui.components.categoryIcon
import com.swiftfiles.app.ui.theme.LocalCategoryColors

@Composable
fun HomeScreen(
    volumes: List<StorageVolumeInfo>,
    storageReport: StorageReport?,
    recentFiles: List<FileItem>,
    favorites: List<FileItem>,
    trashCount: Int,
    trashSize: Long,
    isScanning: Boolean,
    hasFullAccess: Boolean,
    thumbLoader: ThumbLoader,
    onOpenSearch: () -> Unit,
    onOpenThemeSheet: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenVolume: (StorageVolumeInfo) -> Unit,
    onConnectSafFolder: () -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenAnalyzer: () -> Unit,
    onOpenLargeFiles: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenPdfTools: () -> Unit,
    onOpenImageTools: () -> Unit,
    onOpenApkExtractor: () -> Unit,
    onOpenMediaOrganizer: () -> Unit,
    onOpenVideoTools: () -> Unit,
    onOpenDocScanner: () -> Unit,
    onOpenCleaner: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenAllRecents: () -> Unit,
    onOpenAllFavorites: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onFileMore: (FileItem) -> Unit,
    onGrantFullAccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryVolume = volumes.firstOrNull { it.isPrimary } ?: volumes.firstOrNull()
    val totalBytes = primaryVolume?.totalBytes ?: storageReport?.totalBytes ?: 0L
    val usedBytes = primaryVolume?.usedBytes ?: storageReport?.usedBytes ?: 0L
    val freeBytes = primaryVolume?.freeBytes ?: storageReport?.freeBytes ?: 0L
    val usedFraction = if (totalBytes > 0) (usedBytes.toDouble() / totalBytes).toFloat() else 0f
    val catColors = LocalCategoryColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Brand Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SwiftFiles",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (hasFullAccess) "On-device • Zero trackers" else "Limited media mode",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onOpenSearch) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search files")
                }
                IconButton(onClick = onOpenThemeSheet) {
                    Icon(Icons.Rounded.Palette, contentDescription = "Theme")
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                }
            }
        }

        // Limited Access Prompt Banner (if user chose scoped media instead of All Files)
        if (!hasFullAccess) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onGrantFullAccess)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Enable full storage access",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                "Browse all folders, ZIP archives, duplicates & Recycle Bin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        // Hero Storage Dashboard Card
        item {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredFadeSlide(index = 0, offsetY = 20f)
                    .clip(RoundedCornerShape(28.dp))
                    .border(
                        1.dp,
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
                            )
                        ),
                        RoundedCornerShape(28.dp)
                    )
                    .expressiveClickable(scaleDown = 0.98f, hapticOnClick = true, onClick = onOpenAnalyzer)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.12f)
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StorageArcGauge(
                            usedFraction = usedFraction,
                            totalBytes = totalBytes,
                            usedBytes = usedBytes,
                            segments = storageReport?.categoryStats.orEmpty(),
                            size = 134.dp,
                            strokeWidth = 14.dp
                        )
                        Spacer(Modifier.width(20.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Storage Overview",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            MetricPill("Free", Formatters.formatSize(freeBytes), MaterialTheme.colorScheme.primary)
                            MetricPill("Total", Formatters.formatSize(totalBytes), MaterialTheme.colorScheme.onSurfaceVariant)
                            AnimatedContent(
                                targetState = when {
                                    storageReport != null && storageReport.totalFiles > 0 ->
                                        "${storageReport.totalFiles} files • ${storageReport.totalFolders} folders"
                                    isScanning -> "Analyzing storage..."
                                    else -> ""
                                },
                                transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(160)) },
                                label = "storageSummary"
                            ) { label ->
                                if (label.isNotEmpty()) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = if (isScanning && storageReport == null) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Open Analyzer",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Storage Volumes Section
        item {
            SectionHeader(
                title = "Storage",
                actionLabel = "Add folder",
                onAction = onConnectSafFolder,
                modifier = Modifier.staggeredFadeSlide(index = 1, offsetY = 16f)
            )
        }
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.staggeredFadeSlide(index = 2, offsetY = 18f)
            ) {
                items(volumes, key = { it.id }) { vol ->
                    VolumeCard(volume = vol, onClick = { onOpenVolume(vol) })
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .width(148.dp)
                            .height(106.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                RoundedCornerShape(22.dp)
                            )
                            .expressiveClickable(hapticOnClick = true, onClick = onConnectSafFolder)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Rounded.CreateNewFolder,
                                contentDescription = "Mount SAF folder",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "USB / SD Folder",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "via SAF",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Categories Grid (2 rows, clean expressive cards)
        item {
            SectionHeader(title = "Categories", modifier = Modifier.staggeredFadeSlide(index = 3, offsetY = 16f))
        }
        item {
            val statsMap = storageReport?.categoryStats?.associateBy { it.category }.orEmpty()
            val cats = FileCategory.dashboardCategories
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.staggeredFadeSlide(index = 4, offsetY = 20f)
            ) {
                cats.chunked(2).forEach { rowCats ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowCats.forEach { cat ->
                            CategoryCard(
                                category = cat,
                                stat = statsMap[cat],
                                tint = catColors.forCategory(cat),
                                onClick = { onOpenCategory(cat) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowCats.size == 1) {
                            ToolQuickCard(
                                icon = Icons.Rounded.DeleteOutline,
                                title = "Recycle Bin",
                                subtitle = if (trashCount > 0) "$trashCount • ${Formatters.formatSize(trashSize)}" else "Empty",
                                tint = MaterialTheme.colorScheme.error,
                                badgeCount = trashCount,
                                onClick = onOpenTrash,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Utilities / Smart Tools
        item {
            SectionHeader(title = "Tools", modifier = Modifier.staggeredFadeSlide(index = 5, offsetY = 16f))
        }
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.staggeredFadeSlide(index = 6, offsetY = 20f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ToolMiniCard(
                        icon = Icons.Rounded.PieChart,
                        title = "Analyzer",
                        subtitle = "Breakdown",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onOpenAnalyzer,
                        modifier = Modifier.weight(1f)
                    )
                    ToolMiniCard(
                        icon = Icons.Rounded.CleaningServices,
                        title = "Large Files",
                        subtitle = "> 10 MB",
                        tint = Color(0xFFF59E0B),
                        onClick = onOpenLargeFiles,
                        modifier = Modifier.weight(1f)
                    )
                    ToolMiniCard(
                        icon = Icons.Rounded.FileCopy,
                        title = "Duplicates",
                        subtitle = "SHA-256",
                        tint = Color(0xFF10B981),
                        onClick = onOpenDuplicates,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ToolMiniCard(
                        icon = Icons.Rounded.PictureAsPdf,
                        title = "PDF Tools",
                        subtitle = "Merge & Split",
                        tint = Color(0xFFEF4444),
                        onClick = onOpenPdfTools,
                        modifier = Modifier.weight(1f)
                    )
                    ToolMiniCard(
                        icon = Icons.Rounded.Image,
                        title = "Image Tools",
                        subtitle = "Compress",
                        tint = Color(0xFF38BDF8),
                        onClick = onOpenImageTools,
                        modifier = Modifier.weight(1f)
                    )
                    ToolMiniCard(
                        icon = Icons.Rounded.Android,
                        title = "APK Backup",
                        subtitle = "Extractor",
                        tint = Color(0xFF4ADE80),
                        onClick = onOpenApkExtractor,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ToolMiniCard(
                        icon = Icons.Rounded.FolderSpecial,
                        title = "Media Hubs",
                        subtitle = "WA / Shots",
                        tint = Color(0xFF2DD4BF),
                        onClick = onOpenMediaOrganizer,
                        modifier = Modifier.weight(1f)
                    )
                    ToolMiniCard(
                        icon = Icons.Rounded.Movie,
                        title = "Video Tools",
                        subtitle = "Trim / Mute",
                        tint = Color(0xFFFB7185),
                        onClick = onOpenVideoTools,
                        modifier = Modifier.weight(1f)
                    )
                    ToolMiniCard(
                        icon = Icons.Rounded.DocumentScanner,
                        title = "Doc Scan",
                        subtitle = "Scan → PDF",
                        tint = Color(0xFF818CF8),
                        onClick = onOpenDocScanner,
                        modifier = Modifier.weight(1f)
                    )
                }
                ToolQuickCard(
                    icon = Icons.Rounded.CleaningServices,
                    title = "Empty Folders & Temp Cleaner",
                    subtitle = "Safely review & move clutter to Recycle Bin",
                    tint = Color(0xFFA78BFA),
                    badgeCount = 0,
                    onClick = onOpenCleaner,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Favorites shelf (only if user has favorites)
        item {
            AnimatedVisibility(visible = favorites.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Favorites", actionLabel = "See all", onAction = onOpenAllFavorites)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(favorites.take(10), key = { it.path }) { fav ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .width(154.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
                                        RoundedCornerShape(18.dp)
                                    )
                                    .expressiveClickable(hapticOnClick = true) { onOpenFile(fav) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFF59E0B),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            fav.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            if (fav.isDirectory) "Folder" else Formatters.formatSize(fav.size),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recents Preview
        if (recentFiles.isNotEmpty()) {
            item {
                SectionHeader(title = "Recent Files", actionLabel = "See all", onAction = onOpenAllRecents)
            }
            items(recentFiles.take(6), key = { "${it.path}_${it.safUri}" }) { file ->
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

@Composable
private fun MetricPill(label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .expressiveClickable(hapticOnClick = true, onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun VolumeCard(volume: StorageVolumeInfo, onClick: () -> Unit) {
    val animatedProgress by animateFloatAsState(
        targetValue = volume.usedFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = SwiftMotion.EmphasizedDecelerate),
        label = "volumeBar"
    )
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .width(216.dp)
            .height(106.dp)
            .clip(RoundedCornerShape(22.dp))
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                RoundedCornerShape(22.dp)
            )
            .expressiveClickable(hapticOnClick = true, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (volume.isRemovable) Icons.Rounded.SdStorage else Icons.Rounded.Smartphone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = volume.label,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (volume.safUri != null) "Connected folder"
                        else if (volume.totalBytes > 0) "${Formatters.formatSize(volume.freeBytes)} free"
                        else "Tap to browse",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            if (volume.totalBytes > 0) {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    strokeCap = StrokeCap.Round
                )
            } else {
                Text(
                    text = "Tap to browse",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun CategoryCard(
    category: FileCategory,
    stat: CategoryStat?,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
                RoundedCornerShape(20.dp)
            )
            .expressiveClickable(hapticOnClick = true, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIcon(category),
                    contentDescription = category.label,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.label,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (stat != null && stat.count > 0) {
                        "${Formatters.formatSize(stat.bytes)} • ${stat.count}"
                    } else {
                        "Browse"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ToolQuickCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
                RoundedCornerShape(20.dp)
            )
            .expressiveClickable(hapticOnClick = true, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (badgeCount > 0) {
                        Spacer(Modifier.width(4.dp))
                        Badge { Text(badgeCount.toString()) }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ToolMiniCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
                RoundedCornerShape(20.dp)
            )
            .expressiveClickable(hapticOnClick = true, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
