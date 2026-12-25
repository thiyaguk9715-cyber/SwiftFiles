package com.swiftfiles.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.swiftfiles.app.AppFileProvider
import com.swiftfiles.app.data.DocScanner
import com.swiftfiles.app.data.FileItem
import com.swiftfiles.app.data.Formatters
import com.swiftfiles.app.data.ImageTools
import com.swiftfiles.app.data.MediaBucket
import com.swiftfiles.app.data.ScanFilter
import com.swiftfiles.app.data.ThumbLoader
import com.swiftfiles.app.data.VideoInfo
import com.swiftfiles.app.data.VideoTools
import com.swiftfiles.app.ui.components.EmptyStateView
import com.swiftfiles.app.ui.components.FileListRow
import com.swiftfiles.app.ui.components.FileThumbnail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@Composable
private fun V23TopBar(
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
fun MediaOrganizerScreen(
    buckets: List<MediaBucket>,
    isLoading: Boolean,
    selectedPaths: Set<String>,
    thumbLoader: ThumbLoader,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onToggleSelect: (FileItem) -> Unit,
    onSelectAllInBucket: (MediaBucket) -> Unit,
    onClearSelection: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onFileMore: (FileItem) -> Unit,
    onMoveSelectedToBin: () -> Unit
) {
    var activeBucketId by remember { mutableStateOf("") }
    LaunchedEffect(buckets) {
        if (buckets.isEmpty()) {
            activeBucketId = ""
        } else if (buckets.none { it.id == activeBucketId }) {
            activeBucketId = buckets.firstOrNull { it.files.isNotEmpty() }?.id ?: buckets.first().id
        }
    }
    val activeBucket = buckets.firstOrNull { it.id == activeBucketId }

    Column(modifier = Modifier.fillMaxSize()) {
        V23TopBar(
            title = "Media Organizer",
            subtitle = "Screenshots • WhatsApp • Telegram • Recordings",
            onBack = onBack,
            action = {
                IconButton(onClick = onRefresh, enabled = !isLoading) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Rescan")
                }
            }
        )

        if (isLoading && buckets.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Column
        }

        // Bucket chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(buckets, key = { it.id }) { bucket ->
                FilterChip(
                    selected = bucket.id == activeBucketId,
                    onClick = { activeBucketId = bucket.id },
                    label = { Text("${bucket.title} (${bucket.count})") }
                )
            }
        }

        if (activeBucket != null) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(activeBucket.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            activeBucket.subtitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (activeBucket.files.isNotEmpty()) {
                        if (selectedPaths.isNotEmpty()) {
                            OutlinedButton(onClick = onClearSelection) { Text("Clear") }
                        } else {
                            OutlinedButton(onClick = { onSelectAllInBucket(activeBucket) }) { Text("Select all") }
                        }
                    }
                }
            }

            if (activeBucket.files.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.FolderSpecial,
                    title = "No files in ${activeBucket.title}",
                    subtitle = if (activeBucket.id == "whatsapp" || activeBucket.id == "telegram") {
                        "Either no media is stored there or Android restricts direct access to this app folder."
                    } else {
                        "Nothing found here right now."
                    }
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(activeBucket.files, key = { it.path }) { file ->
                        val selected = file.path in selectedPaths
                        FileListRow(
                            item = file,
                            thumbLoader = thumbLoader,
                            isSelected = selected,
                            selectionMode = selectedPaths.isNotEmpty(),
                            onClick = {
                                if (selectedPaths.isNotEmpty()) onToggleSelect(file)
                                else onOpenFile(file)
                            },
                            onLongClick = { onToggleSelect(file) },
                            onMoreClick = { onFileMore(file) }
                        )
                    }
                }

                if (selectedPaths.isNotEmpty()) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 4.dp) {
                        Button(
                            onClick = onMoveSelectedToBin,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .height(50.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Move ${selectedPaths.size} item(s) to Recycle Bin")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VideoToolsScreen(
    availableVideos: List<FileItem>,
    initialItem: FileItem?,
    thumbLoader: ThumbLoader,
    onBack: () -> Unit,
    onRefreshVideos: () -> Unit,
    onTrimOrMute: (File, Long, Long, Boolean) -> Unit,
    onExtractAudio: (File) -> Unit
) {
    var selectedVideo by remember(initialItem) { mutableStateOf(initialItem ?: availableVideos.firstOrNull()) }
    var videoInfo by remember { mutableStateOf(VideoInfo()) }
    var trimRange by remember { mutableStateOf(0f..1f) }
    var muteAudio by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { if (availableVideos.isEmpty()) onRefreshVideos() }
    LaunchedEffect(availableVideos, initialItem) {
        if (selectedVideo == null) {
            selectedVideo = initialItem ?: availableVideos.firstOrNull()
        }
    }

    LaunchedEffect(selectedVideo?.path) {
        val f = selectedVideo?.file
        videoInfo = if (f != null && f.exists()) {
            withContext(Dispatchers.IO) { VideoTools.readVideoInfo(f) }
        } else VideoInfo()
        trimRange = 0f..1f
    }

    Column(modifier = Modifier.fillMaxSize()) {
        V23TopBar(
            title = "Video Tools",
            subtitle = "Lossless Trim • Mute • Extract Audio (.m4a)",
            onBack = onBack,
            action = {
                IconButton(onClick = onRefreshVideos) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                }
            }
        )

        if (selectedVideo == null) {
            EmptyStateView(
                icon = Icons.Rounded.Movie,
                title = "No videos found",
                subtitle = "Videos on your device will appear here for offline editing.",
                actionLabel = "Refresh",
                onAction = onRefreshVideos
            )
            return@Column
        }

        val current = selectedVideo!!
        val startMs = (trimRange.start * videoInfo.durationMs).toLong()
        val endMs = (trimRange.endInclusive * videoInfo.durationMs).toLong()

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
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FileThumbnail(item = current, thumbLoader = thumbLoader, size = 72.dp, cornerRadius = 16.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(current.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${Formatters.formatSize(current.size)} • ${Formatters.formatDuration(videoInfo.durationMs)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (videoInfo.width > 0 && videoInfo.height > 0) {
                                Text(
                                    "${videoInfo.width}×${videoInfo.height} • Audio: ${if (videoInfo.hasAudio) "Yes" else "None"}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (availableVideos.size > 1) {
                item {
                    Text("Pick video", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(availableVideos.take(25), key = { it.path }) { vid ->
                            val active = vid.path == current.path
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        2.dp,
                                        if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectedVideo = vid }
                            ) {
                                FileThumbnail(item = vid, thumbLoader = thumbLoader, size = 60.dp, cornerRadius = 12.dp)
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
                        Text("Trim Range (lossless keyframe copy)", style = MaterialTheme.typography.titleSmall)
                        RangeSlider(
                            value = trimRange,
                            onValueChange = { if (it.endInclusive - it.start >= 0.02f) trimRange = it },
                            enabled = videoInfo.durationMs > 1000L
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Start: ${Formatters.formatDuration(startMs)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace)
                            )
                            Text(
                                "End: ${Formatters.formatDuration(endMs)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Mute audio track", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Remove audio while keeping original video quality",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = muteAudio, onCheckedChange = { muteAudio = it })
                        }
                    }
                }
            }
        }

        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 4.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { current.file?.let { onTrimOrMute(it, startMs, endMs, muteAudio) } },
                    enabled = current.file != null && videoInfo.hasVideo,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (muteAudio) "Save Trimmed & Muted MP4" else "Save Trimmed MP4")
                }
                OutlinedButton(
                    onClick = { current.file?.let { onExtractAudio(it) } },
                    enabled = current.file != null && videoInfo.hasAudio,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Icon(Icons.Rounded.Audiotrack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Extract Audio (.m4a)")
                }
            }
        }
    }
}

@Composable
fun DocumentScannerScreen(
    onBack: () -> Unit,
    onExportPdf: (List<File>, ScanFilter, String) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pages by remember { mutableStateOf<List<File>>(emptyList()) }
    var filter by remember { mutableStateOf(ScanFilter.ENHANCED_BW) }
    var outputName by remember { mutableStateOf("Scan_Document.pdf") }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null && file.exists() && file.length() > 0L) {
            pages = pages + file
        } else if (file != null && file.exists()) {
            file.delete()
        }
        pendingCameraFile = null
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val scanDir = File(context.cacheDir, "scans").apply { mkdirs() }
            val imported = mutableListOf<File>()
            for (uri in uris) {
                try {
                    val dest = File(scanDir, "import_${System.currentTimeMillis()}_${imported.size}.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(dest).use { out -> input.copyTo(out) }
                    }
                    if (dest.exists() && dest.length() > 0L) imported.add(dest)
                } catch (_: Exception) {
                }
            }
            withContext(Dispatchers.Main) {
                if (imported.isNotEmpty()) pages = pages + imported
                else onError("Could not import selected image(s)")
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        V23TopBar(
            title = "Document Scanner",
            subtitle = "On-device scan → Crisp PDF (Documents/SwiftFiles Scans)",
            onBack = onBack
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    try {
                        val scanDir = File(context.cacheDir, "scans").apply { mkdirs() }
                        val temp = File(scanDir, "page_${System.currentTimeMillis()}.jpg")
                        pendingCameraFile = temp
                        val uri = AppFileProvider.uriForFile(temp)
                        cameraLauncher.launch(uri)
                    } catch (e: Exception) {
                        onError(e.message ?: "Camera unavailable")
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Scan Page")
            }
            OutlinedButton(
                onClick = { galleryLauncher.launch("image/*") },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add Photos")
            }
        }

        // Filter Chips
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ScanFilter.entries.forEach { f ->
                FilterChip(
                    selected = filter == f,
                    onClick = { filter = f },
                    label = { Text(f.label) }
                )
            }
        }

        OutlinedTextField(
            value = outputName,
            onValueChange = { outputName = it },
            label = { Text("PDF filename") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )

        if (pages.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.DocumentScanner,
                title = "No pages scanned yet",
                subtitle = "Tap \"Scan Page\" to photograph receipts, IDs, or notes — or add photos from gallery.",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(pages, key = { _, f -> f.absolutePath }) { idx, pageFile ->
                    ScanPagePreviewCard(
                        file = pageFile,
                        pageNumber = idx + 1,
                        totalPages = pages.size,
                        filter = filter,
                        onMoveLeft = {
                            if (idx > 0) {
                                val next = pages.toMutableList()
                                val item = next.removeAt(idx)
                                next.add(idx - 1, item)
                                pages = next
                            }
                        },
                        onMoveRight = {
                            if (idx < pages.lastIndex) {
                                val next = pages.toMutableList()
                                val item = next.removeAt(idx)
                                next.add(idx + 1, item)
                                pages = next
                            }
                        },
                        onRemove = { pages = pages.filterNot { it.absolutePath == pageFile.absolutePath } }
                    )
                }
            }
        }

        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 4.dp) {
            Button(
                onClick = {
                    val safeName = outputName.trim().ifEmpty { "Scan_Document.pdf" }
                    onExportPdf(pages, filter, safeName)
                },
                enabled = pages.isNotEmpty(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save ${pages.size}-Page PDF")
            }
        }
    }
}

@Composable
private fun ScanPagePreviewCard(
    file: File,
    pageNumber: Int,
    totalPages: Int,
    filter: ScanFilter,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onRemove: () -> Unit
) {
    var bmp by remember(file.absolutePath, filter) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(file.absolutePath, filter) {
        bmp = withContext(Dispatchers.IO) {
            try {
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return@withContext null
                val oriented = ImageTools.applyExifOrientation(file, raw)
                DocScanner.applyFilter(oriented, filter)
            } catch (_: Throwable) {
                null
            }
        }
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.width(210.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.75f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                val loaded = bmp
                if (loaded != null) {
                    Image(
                        bitmap = loaded.asImageBitmap(),
                        contentDescription = "Page $pageNumber",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator()
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(28.dp)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove page", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onMoveLeft, enabled = pageNumber > 1, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Move left")
                }
                Text("Page $pageNumber / $totalPages", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace))
                IconButton(onClick = onMoveRight, enabled = pageNumber < totalPages, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Move right")
                }
            }
        }
    }
}
