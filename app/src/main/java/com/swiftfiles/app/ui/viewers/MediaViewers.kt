package com.swiftfiles.app.ui.viewers

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.swiftfiles.app.AppFileProvider
import com.swiftfiles.app.data.ExifMetadata
import com.swiftfiles.app.data.FileItem
import com.swiftfiles.app.data.Formatters
import com.swiftfiles.app.data.ImageTools
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageViewerScreen(
    items: List<FileItem>,
    initialIndex: Int,
    onBack: () -> Unit,
    onShare: (FileItem) -> Unit,
    onDetails: (FileItem) -> Unit,
    onEditImage: (FileItem) -> Unit
) {
    if (items.isEmpty()) return
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, items.lastIndex),
        pageCount = { items.size }
    )
    val current = items[pagerState.currentPage]
    var rotation by remember(pagerState.currentPage) { mutableFloatStateOf(0f) }
    var isZoomed by remember(pagerState.currentPage) { mutableStateOf(false) }
    var showChrome by remember { mutableStateOf(true) }
    var showExifSheet by remember { mutableStateOf(false) }
    var exifData by remember(current.path) { mutableStateOf<ExifMetadata?>(null) }

    LaunchedEffect(showExifSheet, current.path) {
        if (showExifSheet && current.file != null) {
            exifData = withContext(Dispatchers.IO) { ImageTools.readExifMetadata(current.file!!) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !isZoomed,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val pageItem = items[page]
            ZoomableImagePage(
                item = pageItem,
                rotation = if (page == pagerState.currentPage) rotation else 0f,
                onTap = { showChrome = !showChrome },
                onZoomChange = { zoomed ->
                    if (page == pagerState.currentPage) isZoomed = zoomed
                }
            )
        }

        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        current.name,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${pagerState.currentPage + 1} / ${items.size} • ${Formatters.formatSize(current.size)}",
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
                    )
                }
                if (current.file != null) {
                    IconButton(onClick = { onEditImage(current) }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit image", tint = Color.White)
                    }
                    IconButton(onClick = { showExifSheet = true }) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = "EXIF info", tint = Color.White)
                    }
                }
                IconButton(onClick = { rotation = (rotation + 90f) % 360f }) {
                    Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = "Rotate", tint = Color.White)
                }
                IconButton(onClick = { onDetails(current) }) {
                    Icon(Icons.Rounded.Info, contentDescription = "Details", tint = Color.White)
                }
                IconButton(onClick = { onShare(current) }) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share", tint = Color.White)
                }
            }
        }

        AnimatedVisibility(
            visible = showChrome && items.size > 1,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.48f))
                    .navigationBarsPadding()
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Swipe to browse • Pinch or double-tap to zoom",
                    color = Color.White.copy(alpha = 0.76f),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }

    if (showExifSheet) {
        ModalBottomSheet(onDismissRequest = { showExifSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("EXIF Metadata", style = MaterialTheme.typography.titleLarge)
                Text(
                    current.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                val meta = exifData
                when {
                    meta == null -> Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    meta.isEmpty -> Text("No EXIF camera metadata embedded in this image.")
                    else -> {
                        if (meta.dimensions.isNotEmpty()) ExifRow("Resolution", meta.dimensions)
                        if (meta.camera.isNotEmpty()) ExifRow("Camera", meta.camera)
                        if (meta.dateTaken.isNotEmpty()) ExifRow("Captured", meta.dateTaken)
                        if (meta.aperture.isNotEmpty()) ExifRow("Aperture", meta.aperture)
                        if (meta.exposure.isNotEmpty()) ExifRow("Shutter", meta.exposure)
                        if (meta.iso.isNotEmpty()) ExifRow("ISO", meta.iso)
                        if (meta.focalLength.isNotEmpty()) ExifRow("Focal Length", meta.focalLength)
                        ExifRow("GPS Location", if (meta.hasGps) "Embedded in file" else "None")
                    }
                }
            }
        }
    }
}

@Composable
private fun ExifRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace))
    }
}

@Composable
private fun ZoomableImagePage(
    item: FileItem,
    rotation: Float,
    onTap: () -> Unit,
    onZoomChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var scale by remember(item.path) { mutableFloatStateOf(1f) }
    var offset by remember(item.path) { mutableStateOf(Offset.Zero) }
    var bitmap by remember(item.path) { mutableStateOf<Bitmap?>(null) }
    var loadError by remember(item.path) { mutableStateOf(false) }

    LaunchedEffect(item.path, item.safUri) {
        loadError = false
        bitmap = withContext(Dispatchers.IO) {
            decodeFullImage(context.contentResolver, item, maxDim = 2048)
        }
        if (bitmap == null) loadError = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.path) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                            onZoomChange(false)
                        } else {
                            scale = 2.5f
                            onZoomChange(true)
                        }
                    }
                )
            }
            .pointerInput(item.path) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextScale = (scale * zoom).coerceIn(1f, 5f)
                    if (nextScale != scale || nextScale > 1.01f) {
                        scale = nextScale
                        offset = if (nextScale > 1.01f) offset + pan else Offset.Zero
                        onZoomChange(nextScale > 1.05f)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        when {
            loaded != null -> Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                        rotationZ = rotation
                    }
            )
            loadError -> Text("Could not decode this image.", color = Color.White.copy(alpha = 0.8f))
            else -> CircularProgressIndicator(color = Color.White)
        }
    }
}

private fun decodeFullImage(
    resolver: android.content.ContentResolver,
    item: FileItem,
    maxDim: Int
): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val file = item.file
        if (file != null) {
            BitmapFactory.decodeFile(file.absolutePath, bounds)
        } else if (item.safUri != null) {
            resolver.openInputStream(item.safUri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = if (file != null) {
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } else if (item.safUri != null) {
            resolver.openInputStream(item.safUri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } else null
        if (raw != null && file != null) ImageTools.applyExifOrientation(file, raw) else raw
    } catch (_: Throwable) {
        null
    }
}

/**
 * Persistent background audio playback controller + floating mini pill bar + expandable sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloatingAudioPlayerHost(
    playlist: List<FileItem>,
    initialIndex: Int,
    onShare: (FileItem) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (playlist.isEmpty() || initialIndex < 0) return
    val context = LocalContext.current
    var trackIndex by remember(playlist, initialIndex) {
        mutableStateOf(initialIndex.coerceIn(0, playlist.lastIndex))
    }
    val current = playlist.getOrNull(trackIndex) ?: return
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(1L) }
    var speed by remember { mutableFloatStateOf(1.0f) }
    var expanded by remember { mutableStateOf(false) }
    var errorMsg by remember(trackIndex) { mutableStateOf<String?>(null) }

    val player = remember(playlist, trackIndex) {
        MediaPlayer().apply {
            try {
                val uri: Uri = current.file?.let { Uri.fromFile(it) } ?: current.safUri ?: return@apply
                setDataSource(context, uri)
                prepareAsync()
                setOnPreparedListener { mp ->
                    durationMs = mp.duration.toLong().coerceAtLeast(1L)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && speed != 1.0f) {
                        try {
                            mp.playbackParams = PlaybackParams().setSpeed(speed)
                        } catch (_: Exception) {
                        }
                    }
                    mp.start()
                    isPlaying = true
                }
                setOnCompletionListener {
                    isPlaying = false
                    if (trackIndex < playlist.lastIndex) trackIndex++
                }
                setOnErrorListener { _, _, _ ->
                    errorMsg = "Cannot play this audio format."
                    isPlaying = false
                    true
                }
            } catch (e: Exception) {
                errorMsg = e.message ?: "Playback error"
            }
        }
    }

    DisposableEffect(player) {
        onDispose {
            try {
                if (player.isPlaying) player.stop()
                player.release()
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(player, isPlaying) {
        while (isPlaying) {
            try {
                positionMs = player.currentPosition.toLong().coerceAtLeast(0L)
            } catch (_: Exception) {
                break
            }
            delay(250L)
        }
    }

    AnimatedVisibility(
        visible = true,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                    RoundedCornerShape(22.dp)
                )
                .clip(RoundedCornerShape(22.dp))
                .clickable { expanded = true }
        ) {
            Column {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.AudioFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            current.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            errorMsg ?: "${Formatters.formatDuration(positionMs)} / ${Formatters.formatDuration(durationMs)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = if (errorMsg != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = {
                            try {
                                if (player.isPlaying) {
                                    player.pause()
                                    isPlaying = false
                                } else {
                                    player.start()
                                    isPlaying = true
                                }
                            } catch (_: Exception) {
                            }
                        }
                    ) {
                        Icon(
                            if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close player", modifier = Modifier.size(20.dp))
                    }
                }
                LinearProgressIndicator(
                    progress = { (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(2.5.dp)
                )
            }
        }
    }

    if (expanded) {
        ModalBottomSheet(onDismissRequest = { expanded = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.AudioFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(current.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, textAlign = TextAlign.Center)
                Text(
                    "${Formatters.formatSize(current.size)} • Track ${trackIndex + 1}/${playlist.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error)
                } else {
                    Slider(
                        value = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                        onValueChange = { frac ->
                            val target = (frac * durationMs).toInt()
                            positionMs = target.toLong()
                            try {
                                player.seekTo(target)
                            } catch (_: Exception) {
                            }
                        }
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(Formatters.formatDuration(positionMs), style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace))
                        Text(Formatters.formatDuration(durationMs), style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = { if (trackIndex > 0) trackIndex-- }, enabled = trackIndex > 0) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous")
                        }
                        IconButton(onClick = {
                            try { player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0)) } catch (_: Exception) {}
                        }) {
                            Icon(Icons.Rounded.Replay10, contentDescription = "Rewind 10s")
                        }
                        FilledIconButton(
                            onClick = {
                                try {
                                    if (player.isPlaying) {
                                        player.pause()
                                        isPlaying = false
                                    } else {
                                        player.start()
                                        isPlaying = true
                                    }
                                } catch (_: Exception) {
                                }
                            },
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause")
                        }
                        IconButton(onClick = {
                            try { player.seekTo((player.currentPosition + 10_000).coerceAtMost(durationMs.toInt())) } catch (_: Exception) {}
                        }) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s")
                        }
                        IconButton(onClick = { if (trackIndex < playlist.lastIndex) trackIndex++ }, enabled = trackIndex < playlist.lastIndex) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = speed != 1.0f,
                            onClick = {
                                speed = when (speed) {
                                    1.0f -> 1.25f
                                    1.25f -> 1.5f
                                    1.5f -> 2.0f
                                    else -> 1.0f
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                    try {
                                        player.playbackParams = PlaybackParams().setSpeed(speed)
                                        if (!isPlaying) player.pause()
                                    } catch (_: Exception) {
                                    }
                                }
                            },
                            label = { Text("Speed ${speed}x") }
                        )
                        TextButton(onClick = { onShare(current) }) { Text("Share") }
                        TextButton(onClick = { expanded = false; onClose() }) { Text("Stop") }
                    }
                }
            }
        }
    }
}

@Composable
fun VideoPlayerScreen(
    item: FileItem,
    onBack: () -> Unit,
    onShare: (FileItem) -> Unit,
    onOpenExternal: (FileItem) -> Unit
) {
    var showControls by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(1L) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    LaunchedEffect(videoViewRef, isPlaying) {
        while (true) {
            val vv = videoViewRef
            if (vv != null && vv.duration > 0) {
                durationMs = vv.duration.toLong()
                positionMs = vv.currentPosition.toLong()
            }
            delay(250L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { showControls = !showControls }
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    videoViewRef = this
                    val uri = item.file?.let { AppFileProvider.uriForFile(it) } ?: item.safUri
                    if (uri != null) setVideoURI(uri)
                    setOnPreparedListener { mp ->
                        durationMs = mp.duration.toLong().coerceAtLeast(1L)
                        start()
                        isPlaying = true
                    }
                    setOnCompletionListener { isPlaying = false }
                    setOnErrorListener { _, _, _ ->
                        errorMsg = "Could not play this video inline. Try opening with an external player."
                        isPlaying = false
                        true
                    }
                }
            },
            modifier = Modifier.fillMaxSize().align(Alignment.Center)
        )

        if (errorMsg != null) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(errorMsg!!, color = Color.White, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { onOpenExternal(item) }) {
                    Text("Open with external player", color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text(
                    item.name,
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onOpenExternal(item) }) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = "External player", tint = Color.White)
                }
                IconButton(onClick = { onShare(item) }) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share", tint = Color.White)
                }
            }
        }

        AnimatedVisibility(
            visible = showControls && errorMsg == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Slider(
                    value = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                    onValueChange = { frac ->
                        val target = (frac * durationMs).toInt()
                        positionMs = target.toLong()
                        videoViewRef?.seekTo(target)
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(Formatters.formatDuration(positionMs), color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { videoViewRef?.let { it.seekTo((it.currentPosition - 10_000).coerceAtLeast(0)) } }) {
                            Icon(Icons.Rounded.Replay10, contentDescription = "Rewind 10s", tint = Color.White)
                        }
                        IconButton(
                            onClick = {
                                videoViewRef?.let { vv ->
                                    if (vv.isPlaying) {
                                        vv.pause()
                                        isPlaying = false
                                    } else {
                                        vv.start()
                                        isPlaying = true
                                    }
                                }
                            },
                            modifier = Modifier.size(48.dp).background(Color.White.copy(alpha = 0.18f), CircleShape)
                        ) {
                            Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause", tint = Color.White)
                        }
                        IconButton(onClick = { videoViewRef?.let { it.seekTo((it.currentPosition + 10_000).coerceAtMost(durationMs.toInt())) } }) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s", tint = Color.White)
                        }
                    }
                    Text(Formatters.formatDuration(durationMs), color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace))
                }
            }
        }
    }
}
