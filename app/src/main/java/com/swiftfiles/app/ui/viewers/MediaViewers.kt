package com.swiftfiles.app.ui.viewers

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.swiftfiles.app.data.FileItem
import com.swiftfiles.app.data.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun ImageViewerScreen(
    items: List<FileItem>,
    initialIndex: Int,
    onBack: () -> Unit,
    onShare: (FileItem) -> Unit,
    onDetails: (FileItem) -> Unit
) {
    var index by remember(initialIndex) { mutableIntStateOf(initialIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))) }
    val current = items.getOrNull(index) ?: return
    var rotation by remember(index) { mutableFloatStateOf(0f) }
    var scale by remember(index) { mutableFloatStateOf(1f) }
    var offset by remember(index) { mutableStateOf(Offset.Zero) }
    var showChrome by remember { mutableStateOf(true) }
    var bitmap by remember(current.path) { mutableStateOf<Bitmap?>(null) }
    var loadError by remember(current.path) { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(current.path, current.safUri) {
        loadError = false
        bitmap = withContext(Dispatchers.IO) {
            decodeFullImage(context.contentResolver, current, maxDim = 2048)
        }
        if (bitmap == null) loadError = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(index) {
                    detectTapGestures(
                        onTap = { showChrome = !showChrome },
                        onDoubleTap = {
                            if (scale > 1.05f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        }
                    )
                }
                .pointerInput(index) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = nextScale
                        offset = if (nextScale > 1f) offset + pan else Offset.Zero
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val loaded = bitmap
            when {
                loaded != null -> {
                    Image(
                        bitmap = loaded.asImageBitmap(),
                        contentDescription = current.name,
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
                }
                loadError -> Text("Could not decode this image.", color = Color.White.copy(alpha = 0.8f))
                else -> CircularProgressIndicator(color = Color.White)
            }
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
                    .background(Color.Black.copy(alpha = 0.6f))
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
                        "${index + 1} / ${items.size} • ${Formatters.formatSize(current.size)}",
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
                    )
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

        if (items.size > 1 && showChrome) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { if (index > 0) index-- },
                    enabled = index > 0
                ) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous", tint = if (index > 0) Color.White else Color.Gray, modifier = Modifier.size(32.dp))
                }
                Text("Double-tap or pinch to zoom", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                IconButton(
                    onClick = { if (index < items.lastIndex) index++ },
                    enabled = index < items.lastIndex
                ) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Next", tint = if (index < items.lastIndex) Color.White else Color.Gray, modifier = Modifier.size(32.dp))
                }
            }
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
        if (file != null) {
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } else if (item.safUri != null) {
            resolver.openInputStream(item.safUri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } else null
    } catch (_: Throwable) {
        null
    }
}

@Composable
fun AudioPlayerDialog(
    playlist: List<FileItem>,
    initialIndex: Int,
    onShare: (FileItem) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var trackIndex by remember(initialIndex) { mutableIntStateOf(initialIndex.coerceIn(0, (playlist.size - 1).coerceAtLeast(0))) }
    val current = playlist.getOrNull(trackIndex) ?: return
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(1L) }
    var speed by remember { mutableFloatStateOf(1.0f) }
    var errorMsg by remember(trackIndex) { mutableStateOf<String?>(null) }

    val player = remember(trackIndex) {
        MediaPlayer().apply {
            try {
                val uri: Uri = current.file?.let { Uri.fromFile(it) } ?: current.safUri!!
                setDataSource(context, uri)
                prepareAsync()
                setOnPreparedListener { mp ->
                    durationMs = mp.duration.toLong().coerceAtLeast(1L)
                    mp.start()
                    isPlaying = true
                }
                setOnCompletionListener {
                    isPlaying = false
                    if (trackIndex < playlist.lastIndex) {
                        trackIndex++
                    }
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(current.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${Formatters.formatSize(current.size)} • Track ${trackIndex + 1}/${playlist.size}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(onClick = { if (trackIndex > 0) trackIndex-- }, enabled = trackIndex > 0) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track")
                        }
                        IconButton(onClick = {
                            try {
                                player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0))
                            } catch (_: Exception) {
                            }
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
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(
                                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play"
                            )
                        }
                        IconButton(onClick = {
                            try {
                                player.seekTo((player.currentPosition + 10_000).coerceAtMost(durationMs.toInt()))
                            } catch (_: Exception) {
                            }
                        }) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s")
                        }
                        IconButton(onClick = { if (trackIndex < playlist.lastIndex) trackIndex++ }, enabled = trackIndex < playlist.lastIndex) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next track")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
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
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = { TextButton(onClick = { onShare(current) }) { Text("Share") } }
    )
}

@Composable
fun VideoPlayerScreen(
    item: FileItem,
    onBack: () -> Unit,
    onShare: (FileItem) -> Unit,
    onOpenExternal: (FileItem) -> Unit
) {
    val context = LocalContext.current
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
                    if (uri != null) {
                        setVideoURI(uri)
                    }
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
            modifier = Modifier
                .fillMaxSize()
                .align(Alignment.Center)
        )

        if (errorMsg != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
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
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color.White.copy(alpha = 0.18f), CircleShape)
                        ) {
                            Icon(
                                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White
                            )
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
