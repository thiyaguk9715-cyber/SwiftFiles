package com.swiftfiles.app.ui.viewers

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swiftfiles.app.data.FileItem
import com.swiftfiles.app.data.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.nio.charset.StandardCharsets

@Composable
fun PdfViewerScreen(
    item: FileItem,
    onBack: () -> Unit,
    onShare: (FileItem) -> Unit,
    onOpenExternal: (FileItem) -> Unit
) {
    val context = LocalContext.current
    var pageCount by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var rendererHolder by remember { mutableStateOf<Pair<ParcelFileDescriptor, PdfRenderer>?>(null) }

    LaunchedEffect(item.path, item.safUri) {
        withContext(Dispatchers.IO) {
            try {
                val pfd = item.file?.let { ParcelFileDescriptor.open(it, ParcelFileDescriptor.MODE_READ_ONLY) }
                    ?: item.safUri?.let { context.contentResolver.openFileDescriptor(it, "r") }
                    ?: throw IllegalStateException("File unavailable")
                val renderer = PdfRenderer(pfd)
                rendererHolder = pfd to renderer
                pageCount = renderer.pageCount
            } catch (e: Exception) {
                errorMsg = e.message ?: "Could not open PDF"
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                rendererHolder?.second?.close()
                rendererHolder?.first?.close()
            } catch (_: Exception) {
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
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
                Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (pageCount > 0) "$pageCount pages • ${Formatters.formatSize(item.size)}" else Formatters.formatSize(item.size),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { onOpenExternal(item) }) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = "Open externally")
            }
            IconButton(onClick = { onShare(item) }) {
                Icon(Icons.Rounded.Share, contentDescription = "Share")
            }
        }

        when {
            errorMsg != null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(errorMsg!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(24.dp))
            }
            rendererHolder == null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            else -> {
                val renderer = rendererHolder!!.second
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(pageCount) { pageIndex ->
                        PdfPageCard(renderer = renderer, pageIndex = pageIndex, totalPages = pageCount)
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageCard(renderer: PdfRenderer, pageIndex: Int, totalPages: Int) {
    var bitmap by remember(pageIndex) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(renderer, pageIndex) {
        bitmap = withContext(Dispatchers.IO) {
            synchronized(renderer) {
                try {
                    renderer.openPage(pageIndex).use { page ->
                        val targetWidth = 1080
                        val ratio = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val targetHeight = (targetWidth * ratio).toInt().coerceIn(200, 2600)
                        val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Page ${pageIndex + 1}",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.75f)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            Text(
                text = "Page ${pageIndex + 1} / $totalPages",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 6.dp)
            )
        }
    }
}

@Composable
fun TextViewerScreen(
    item: FileItem,
    onBack: () -> Unit,
    onShare: (FileItem) -> Unit,
    onCopySuccess: () -> Unit
) {
    val context = LocalContext.current
    var content by remember { mutableStateOf<String?>(null) }
    var truncated by remember { mutableStateOf(false) }
    var showLineNumbers by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(item.path, item.safUri) {
        withContext(Dispatchers.IO) {
            try {
                val maxBytes = 512 * 1024
                val bytes = if (item.file != null) {
                    val file = item.file!!
                    truncated = file.length() > maxBytes
                    FileInputStream(file).use { input ->
                        val buf = ByteArray(minOf(file.length(), maxBytes.toLong()).toInt())
                        val read = input.read(buf)
                        if (read > 0) buf.copyOf(read) else ByteArray(0)
                    }
                } else if (item.safUri != null) {
                    context.contentResolver.openInputStream(item.safUri)?.use { input ->
                        val raw = input.readBytes()
                        if (raw.size > maxBytes) {
                            truncated = true
                            raw.copyOf(maxBytes)
                        } else raw
                    } ?: ByteArray(0)
                } else ByteArray(0)
                content = String(bytes, StandardCharsets.UTF_8)
            } catch (e: Exception) {
                errorMsg = e.message ?: "Could not read file"
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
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
                Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    buildString {
                        append(Formatters.formatSize(item.size))
                        if (truncated) append(" • Showing first 512 KB")
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { showLineNumbers = !showLineNumbers }) {
                Icon(Icons.Rounded.FormatListNumbered, contentDescription = "Toggle line numbers")
            }
            IconButton(
                onClick = {
                    val text = content ?: return@IconButton
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText(item.name, text))
                    onCopySuccess()
                }
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy text")
            }
            IconButton(onClick = { onShare(item) }) {
                Icon(Icons.Rounded.Share, contentDescription = "Share")
            }
        }

        when {
            errorMsg != null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(errorMsg!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(24.dp))
            }
            content == null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            else -> {
                val display = remember(content, showLineNumbers) {
                    val raw = content.orEmpty()
                    if (!showLineNumbers) raw
                    else raw.lines().mapIndexed { i, line -> "${(i + 1).toString().padStart(4)}  $line" }.joinToString("\n")
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = display,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.5.sp,
                                lineHeight = 19.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp)
                        )
                    }
                }
            }
        }
    }
}
