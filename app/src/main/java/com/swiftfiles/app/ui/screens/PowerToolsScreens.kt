package com.swiftfiles.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.swiftfiles.app.data.CleanerScanResult
import com.swiftfiles.app.data.FileItem
import com.swiftfiles.app.data.Formatters
import com.swiftfiles.app.data.ImageOutputFormat
import com.swiftfiles.app.data.InstalledAppItem
import com.swiftfiles.app.data.PdfTools
import com.swiftfiles.app.data.ThumbLoader
import com.swiftfiles.app.ui.components.EmptyStateView
import com.swiftfiles.app.ui.components.FileThumbnail
import com.swiftfiles.app.ui.theme.expressiveClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
private fun PowerTopBar(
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        action?.invoke()
    }
}

@Composable
fun PdfToolsScreen(
    availableImages: List<FileItem>,
    availablePdfs: List<FileItem>,
    thumbLoader: ThumbLoader,
    onBack: () -> Unit,
    onImagesToPdf: (List<File>, String) -> Unit,
    onMergePdfs: (List<File>, String) -> Unit,
    onSplitPdf: (File, List<Int>, String) -> Unit,
    onRefreshSources: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedImages by remember { mutableStateOf(setOf<String>()) }
    var selectedPdfs by remember { mutableStateOf(setOf<String>()) }
    var splitPdfPath by remember { mutableStateOf<String?>(null) }
    var splitRangeText by remember { mutableStateOf("1") }
    var splitPageCount by remember { mutableIntStateOf(0) }
    var outputName by remember { mutableStateOf("SwiftFiles_Document.pdf") }

    LaunchedEffect(Unit) { onRefreshSources() }

    LaunchedEffect(splitPdfPath) {
        val p = splitPdfPath
        splitPageCount = if (p != null) {
            withContext(Dispatchers.IO) { PdfTools.getPageCount(File(p)) }
        } else 0
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PowerTopBar(
            title = "PDF Tools",
            subtitle = "100% offline • Saved to Documents/SwiftFiles PDFs",
            onBack = onBack,
            action = {
                IconButton(onClick = onRefreshSources) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                }
            }
        )

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0; outputName = "Images_Bundle.pdf" },
                text = { Text("Img → PDF") },
                icon = { Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1; outputName = "Merged.pdf" },
                text = { Text("Merge") },
                icon = { Icon(Icons.Rounded.MergeType, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2; outputName = "Extracted.pdf" },
                text = { Text("Split") },
                icon = { Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
            OutlinedTextField(
                value = outputName,
                onValueChange = { outputName = it },
                label = { Text("Output PDF filename") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )

            when (selectedTab) {
                0 -> {
                    if (availableImages.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Rounded.Image,
                            title = "No images found",
                            subtitle = "Add images to device storage and tap refresh."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(availableImages, key = { it.path }) { img ->
                                val checked = img.path in selectedImages
                                SelectableToolRow(
                                    item = img,
                                    thumbLoader = thumbLoader,
                                    checked = checked,
                                    onToggle = {
                                        selectedImages = if (checked) selectedImages - img.path else selectedImages + img.path
                                    }
                                )
                            }
                        }
                        BottomActionBar(
                            label = "Create PDF (${selectedImages.size} images)",
                            enabled = selectedImages.isNotEmpty(),
                            onClick = {
                                val files = availableImages.filter { it.path in selectedImages }.mapNotNull { it.file }
                                onImagesToPdf(files, outputName.trim().ifEmpty { "Images_Bundle.pdf" })
                            }
                        )
                    }
                }
                1 -> {
                    if (availablePdfs.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Rounded.PictureAsPdf,
                            title = "No PDFs found",
                            subtitle = "PDF files on your device will appear here."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(availablePdfs, key = { it.path }) { pdf ->
                                val checked = pdf.path in selectedPdfs
                                SelectableToolRow(
                                    item = pdf,
                                    thumbLoader = thumbLoader,
                                    checked = checked,
                                    onToggle = {
                                        selectedPdfs = if (checked) selectedPdfs - pdf.path else selectedPdfs + pdf.path
                                    }
                                )
                            }
                        }
                        BottomActionBar(
                            label = "Merge PDFs (${selectedPdfs.size} selected)",
                            enabled = selectedPdfs.size >= 2,
                            onClick = {
                                val files = availablePdfs.filter { it.path in selectedPdfs }.mapNotNull { it.file }
                                onMergePdfs(files, outputName.trim().ifEmpty { "Merged.pdf" })
                            }
                        )
                    }
                }
                2 -> {
                    if (availablePdfs.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Rounded.PictureAsPdf,
                            title = "No PDFs found",
                            subtitle = "Pick a PDF file to extract pages."
                        )
                    } else {
                        OutlinedTextField(
                            value = splitRangeText,
                            onValueChange = { splitRangeText = it },
                            label = {
                                Text(
                                    if (splitPageCount > 0) "Pages (1–$splitPageCount, e.g. 1-3, 5)"
                                    else "Pages (e.g. 1-3, 5)"
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(availablePdfs, key = { it.path }) { pdf ->
                                val checked = pdf.path == splitPdfPath
                                SelectableToolRow(
                                    item = pdf,
                                    thumbLoader = thumbLoader,
                                    checked = checked,
                                    onToggle = { splitPdfPath = pdf.path }
                                )
                            }
                        }
                        val parsed = remember(splitRangeText) { PdfTools.parsePageRanges(splitRangeText) }
                        BottomActionBar(
                            label = "Extract ${parsed.size} page(s)",
                            enabled = splitPdfPath != null && parsed.isNotEmpty(),
                            onClick = {
                                val file = splitPdfPath?.let { File(it) } ?: return@BottomActionBar
                                onSplitPdf(file, parsed, outputName.trim().ifEmpty { "Extracted.pdf" })
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectableToolRow(
    item: FileItem,
    thumbLoader: ThumbLoader,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(
                1.dp,
                if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                RoundedCornerShape(18.dp)
            )
            .expressiveClickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = checked, onCheckedChange = { onToggle() })
            FileThumbnail(item = item, thumbLoader = thumbLoader, size = 40.dp, cornerRadius = 11.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    Formatters.formatSize(item.size),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BottomActionBar(label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 4.dp) {
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .height(50.dp)
        ) {
            Text(label)
        }
    }
}

@Composable
fun ImageToolsScreen(
    availableImages: List<FileItem>,
    initialItem: FileItem?,
    thumbLoader: ThumbLoader,
    onBack: () -> Unit,
    onProcessImage: (File, ImageOutputFormat, Int, Int, Boolean) -> Unit,
    onRefreshImages: () -> Unit
) {
    var selectedItem by remember(initialItem) { mutableStateOf(initialItem ?: availableImages.firstOrNull()) }
    var format by remember { mutableStateOf(ImageOutputFormat.JPEG) }
    var quality by remember { mutableIntStateOf(80) }
    var maxDim by remember { mutableIntStateOf(1920) }
    var cropSquare by remember { mutableStateOf(false) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(Unit) { if (availableImages.isEmpty()) onRefreshImages() }

    LaunchedEffect(selectedItem?.path) {
        val file = selectedItem?.file
        previewBitmap = if (file != null && file.exists()) {
            withContext(Dispatchers.IO) {
                try {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeFile(file.absolutePath, opts)
                } catch (_: Throwable) {
                    null
                }
            }
        } else null
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PowerTopBar(
            title = "Image Tools",
            subtitle = "Compress • Resize • Convert • Square Crop",
            onBack = onBack
        )

        if (selectedItem == null) {
            EmptyStateView(
                icon = Icons.Rounded.Image,
                title = "Select an image",
                subtitle = "No images found on device storage yet.",
                actionLabel = "Refresh",
                onAction = onRefreshImages
            )
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(if (cropSquare) 1f else 1.5f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = previewBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = selectedItem?.name,
                                    contentScale = if (cropSquare) ContentScale.Crop else ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                CircularProgressIndicator()
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            selectedItem!!.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Original: ${Formatters.formatSize(selectedItem!!.size)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (availableImages.size > 1) {
                item {
                    Text("Pick image", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(availableImages.take(30), key = { it.path }) { img ->
                            val active = img.path == selectedItem?.path
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        2.dp,
                                        if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectedItem = img }
                            ) {
                                FileThumbnail(item = img, thumbLoader = thumbLoader, size = 56.dp, cornerRadius = 12.dp)
                            }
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
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Output format", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ImageOutputFormat.entries.forEach { fmt ->
                                FilterChip(
                                    selected = format == fmt,
                                    onClick = { format = fmt },
                                    label = { Text(fmt.label) }
                                )
                            }
                        }

                        if (format != ImageOutputFormat.PNG) {
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Quality", style = MaterialTheme.typography.titleSmall)
                                    Text("$quality%", style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace))
                                }
                                Slider(
                                    value = quality.toFloat(),
                                    onValueChange = { quality = it.toInt() },
                                    valueRange = 20f..100f
                                )
                            }
                        }

                        Text("Max resolution", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val options = listOf(0 to "Original", 1920 to "1920 px", 1280 to "1280 px", 800 to "800 px")
                            items(options) { (px, label) ->
                                FilterChip(
                                    selected = maxDim == px,
                                    onClick = { maxDim = px },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Square crop (1:1)", style = MaterialTheme.typography.bodyLarge)
                                Text("Center-crops image for avatars & posts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = cropSquare, onCheckedChange = { cropSquare = it })
                        }
                    }
                }
            }
        }

        BottomActionBar(
            label = "Save Edited ${format.label} (Pictures/SwiftFiles Edited)",
            enabled = selectedItem?.file != null,
            onClick = {
                selectedItem?.file?.let { file ->
                    onProcessImage(file, format, quality, maxDim, cropSquare)
                }
            }
        )
    }
}

@Composable
fun ApkExtractorScreen(
    apps: List<InstalledAppItem>,
    isLoading: Boolean,
    includeSystem: Boolean,
    onBack: () -> Unit,
    onToggleSystem: () -> Unit,
    onRefresh: () -> Unit,
    onExtract: (InstalledAppItem) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps
        else apps.filter { it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PowerTopBar(
            title = "APK Extractor",
            subtitle = "${filtered.size} apps • Backup to Download/SwiftFiles Backups",
            onBack = onBack,
            action = {
                IconButton(onClick = onRefresh, enabled = !isLoading) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                }
            }
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search apps...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = includeSystem,
                onClick = onToggleSystem,
                label = { Text("System") }
            )
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    val iconBmp by remember(app.packageName) {
                        mutableStateOf(
                            try {
                                val drawable = context.packageManager.getApplicationIcon(app.packageName)
                                (drawable as? BitmapDrawable)?.bitmap
                            } catch (_: Exception) {
                                null
                            }
                        )
                    }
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
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (iconBmp != null) {
                                    Image(
                                        bitmap = iconBmp!!.asImageBitmap(),
                                        contentDescription = app.appName,
                                        modifier = Modifier.size(36.dp)
                                    )
                                } else {
                                    Icon(Icons.Rounded.Android, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.appName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "v${app.versionName} • ${Formatters.formatSize(app.apkSize)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onExtract(app) }) {
                                Icon(Icons.Rounded.Download, contentDescription = "Extract APK", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CleanerScreen(
    result: CleanerScanResult?,
    isScanning: Boolean,
    scanStatus: String,
    selectedPaths: Set<String>,
    onBack: () -> Unit,
    onRescan: () -> Unit,
    onTogglePath: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onMoveSelectedToBin: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        PowerTopBar(
            title = "Cleaner",
            subtitle = if (result != null) "${result.emptyFolders.size} empty folders • ${result.tempFiles.size} temp files" else "Empty folders & temp files",
            onBack = onBack,
            action = {
                IconButton(onClick = onRescan, enabled = !isScanning) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Rescan")
                }
            }
        )

        if (isScanning) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(14.dp))
                    Text("Scanning empty folders & temp files...", style = MaterialTheme.typography.titleSmall)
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
            return@Column
        }

        val data = result ?: return@Column
        if (data.totalCount == 0) {
            EmptyStateView(
                icon = Icons.Rounded.CheckCircle,
                title = "Storage is tidy!",
                subtitle = "No empty folders or temporary files (.tmp, .log, .bak) were found.",
                actionLabel = "Scan again",
                onAction = onRescan
            )
            return@Column
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = onSelectAll, modifier = Modifier.weight(1f)) {
                Text("Select All (${data.totalCount})")
            }
            OutlinedButton(onClick = onClearSelection, modifier = Modifier.weight(1f), enabled = selectedPaths.isNotEmpty()) {
                Text("Clear")
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (data.tempFiles.isNotEmpty()) {
                item {
                    Text(
                        "Temp Files (${Formatters.formatSize(data.totalBytes)})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(data.tempFiles, key = { it.path }) { item ->
                    CleanerRow(
                        item = item,
                        checked = item.path in selectedPaths,
                        onToggle = { onTogglePath(item.path) }
                    )
                }
            }
            if (data.emptyFolders.isNotEmpty()) {
                item {
                    Text(
                        "Empty Folders (${data.emptyFolders.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                items(data.emptyFolders, key = { it.path }) { item ->
                    CleanerRow(
                        item = item,
                        checked = item.path in selectedPaths,
                        onToggle = { onTogglePath(item.path) }
                    )
                }
            }
        }

        BottomActionBar(
            label = "Move ${selectedPaths.size} item(s) to Recycle Bin",
            enabled = selectedPaths.isNotEmpty(),
            onClick = onMoveSelectedToBin
        )
    }
}

@Composable
private fun CleanerRow(
    item: FileItem,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .expressiveClickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = checked, onCheckedChange = { onToggle() })
            Icon(
                imageVector = if (item.isDirectory) Icons.Rounded.Folder else Icons.Rounded.CleaningServices,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (item.isDirectory) item.path else "${Formatters.formatSize(item.size)} • ${item.path}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
