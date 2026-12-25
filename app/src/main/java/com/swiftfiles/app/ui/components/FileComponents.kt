package com.swiftfiles.app.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import com.swiftfiles.app.ui.theme.SwiftMotion
import com.swiftfiles.app.ui.theme.expressiveCombinedClickable
import com.swiftfiles.app.ui.theme.rememberShimmerBrush
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.swiftfiles.app.data.CategoryStat
import com.swiftfiles.app.data.FileCategory
import com.swiftfiles.app.data.FileItem
import com.swiftfiles.app.data.Formatters
import com.swiftfiles.app.data.ThumbLoader
import com.swiftfiles.app.ui.theme.LocalCategoryColors

fun categoryIcon(category: FileCategory): ImageVector = when (category) {
    FileCategory.IMAGES -> Icons.Rounded.Image
    FileCategory.VIDEOS -> Icons.Rounded.Movie
    FileCategory.AUDIO -> Icons.Rounded.AudioFile
    FileCategory.DOCUMENTS -> Icons.Rounded.Description
    FileCategory.DOWNLOADS -> Icons.Rounded.Download
    FileCategory.APKS -> Icons.Rounded.Android
    FileCategory.ARCHIVES -> Icons.Rounded.FolderZip
    else -> Icons.Rounded.InsertDriveFile
}

fun folderColorForKey(key: String, fallback: Color): Color = when (key) {
    "sky" -> Color(0xFF38BDF8)
    "indigo" -> Color(0xFF818CF8)
    "violet" -> Color(0xFFC084FC)
    "rose" -> Color(0xFFFB7185)
    "amber" -> Color(0xFFFBBF24)
    "emerald" -> Color(0xFF34D399)
    "teal" -> Color(0xFF2DD4BF)
    "slate" -> Color(0xFF94A3B8)
    else -> fallback
}

fun folderIconForKey(key: String): ImageVector = when (key) {
    "work" -> Icons.Rounded.Work
    "school" -> Icons.Rounded.School
    "music" -> Icons.Rounded.MusicNote
    "photos" -> Icons.Rounded.Image
    "movies" -> Icons.Rounded.Movie
    "code" -> Icons.Rounded.Code
    "star" -> Icons.Rounded.Star
    "heart" -> Icons.Rounded.Favorite
    "games" -> Icons.Rounded.SportsEsports
    "bills" -> Icons.Rounded.ReceiptLong
    "downloads" -> Icons.Rounded.Download
    else -> Icons.Rounded.Folder
}

val folderColorKeys = listOf("default", "sky", "indigo", "violet", "rose", "amber", "emerald", "teal", "slate")
val folderIconKeys = listOf("folder", "work", "school", "photos", "music", "movies", "code", "bills", "games", "star", "heart", "downloads")

fun fileIcon(item: FileItem): ImageVector = when {
    item.isDirectory -> folderIconForKey(item.folderStyle?.iconKey ?: "folder")
    item.isPdf -> Icons.Rounded.PictureAsPdf
    item.isApk -> Icons.Rounded.Android
    item.isArchive -> Icons.Rounded.FolderZip
    item.isImage -> Icons.Rounded.Image
    item.isVideo -> Icons.Rounded.Movie
    item.isAudio -> Icons.Rounded.AudioFile
    item.category == FileCategory.DOCUMENTS -> Icons.Rounded.Description
    else -> Icons.Rounded.InsertDriveFile
}

@Composable
fun fileTint(item: FileItem): Color {
    val cats = LocalCategoryColors.current
    return when {
        item.isDirectory -> folderColorForKey(item.folderStyle?.colorKey ?: "default", cats.folder)
        item.isPdf -> Color(0xFFEF4444)
        else -> cats.forCategory(item.category)
    }
}

@Composable
fun FileThumbnail(
    item: FileItem,
    thumbLoader: ThumbLoader,
    size: Dp = 46.dp,
    cornerRadius: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    val tint = fileTint(item)
    val supportsThumb = !item.isDirectory && !item.isSaf && (item.isImage || item.isVideo || item.isApk || item.isPdf)
    val cacheKey = if (supportsThumb) "${item.path}:${item.lastModified}:220" else ""
    var bitmap by remember(cacheKey) {
        mutableStateOf(if (supportsThumb) thumbLoader.getCached(cacheKey) else null)
    }

    LaunchedEffect(cacheKey, supportsThumb) {
        if (supportsThumb && bitmap == null) {
            bitmap = thumbLoader.loadThumbnail(item, targetSizePx = 220)
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null) {
            val imgAlpha by animateFloatAsState(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = SwiftMotion.EmphasizedDecelerate),
                label = "thumbFade"
            )
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = item.name,
                contentScale = if (item.isApk) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = imgAlpha }
                    .padding(if (item.isApk) 4.dp else 0.dp)
            )
            if (item.isVideo) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        } else {
            Icon(
                imageVector = fileIcon(item),
                contentDescription = item.category.label,
                tint = tint,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}

@Composable
fun FileListRow(
    item: FileItem,
    thumbLoader: ThumbLoader,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = tween(SwiftMotion.DurationShort),
        label = "rowBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
        animationSpec = tween(SwiftMotion.DurationShort),
        label = "rowBorder"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .expressiveCombinedClickable(onClick = onClick, onLongClick = onLongClick),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                FileThumbnail(item = item, thumbLoader = thumbLoader, size = 46.dp, cornerRadius = 14.dp)
                androidx.compose.animation.AnimatedVisibility(
                    visible = isSelected,
                    enter = scaleIn(SwiftMotion.BouncySpring, initialScale = 0.5f) + fadeIn(tween(120)),
                    exit = scaleOut(tween(120), targetScale = 0.5f) + fadeOut(tween(100)),
                    modifier = Modifier.matchParentSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.isFavorite) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Favorite",
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                val metaText = if (item.isDirectory) {
                    val count = item.childCount
                    val itemsLabel = if (count == 1) "1 item" else "$count items"
                    val date = Formatters.formatShortDate(item.lastModified)
                    if (date.isNotEmpty()) "$itemsLabel • $date" else itemsLabel
                } else {
                    val size = Formatters.formatSize(item.size)
                    val date = Formatters.formatShortDate(item.lastModified)
                    if (date.isNotEmpty()) "$size • $date" else size
                }
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AnimatedVisibility(visible = !selectionMode, enter = fadeIn(), exit = fadeOut()) {
                IconButton(onClick = onMoreClick, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FileGridCard(
    item: FileItem,
    thumbLoader: ThumbLoader,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedScale by animateFloatAsState(
        targetValue = if (isSelected) 0.955f else 1f,
        animationSpec = SwiftMotion.SnappySpring,
        label = "gridScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = tween(SwiftMotion.DurationShort),
        label = "gridBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f),
        animationSpec = tween(SwiftMotion.DurationShort),
        label = "gridBorder"
    )

    Surface(
        modifier = modifier
            .scale(selectedScale)
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .expressiveCombinedClickable(scaleDown = 0.95f, onClick = onClick, onLongClick = onLongClick),
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.15f),
                contentAlignment = Alignment.Center
            ) {
                FileThumbnail(
                    item = item,
                    thumbLoader = thumbLoader,
                    size = 96.dp,
                    cornerRadius = 16.dp,
                    modifier = Modifier.fillMaxSize()
                )
                if (item.isFavorite) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Favorite",
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(16.dp)
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = isSelected,
                    enter = scaleIn(SwiftMotion.BouncySpring, initialScale = 0.4f) + fadeIn(tween(120)),
                    exit = scaleOut(tween(120), targetScale = 0.4f) + fadeOut(tween(100)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(22.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.name,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (item.isDirectory) "${item.childCount} items" else Formatters.formatSize(item.size),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun StorageArcGauge(
    usedFraction: Float,
    totalBytes: Long,
    usedBytes: Long,
    segments: List<CategoryStat> = emptyList(),
    size: Dp = 128.dp,
    strokeWidth: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    val catColors = LocalCategoryColors.current
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
    val primaryColor = MaterialTheme.colorScheme.primary
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(usedFraction) {
        if (usedFraction > 0f) revealed = true
    }
    val targetFraction = if (revealed) usedFraction.coerceIn(0f, 1f) else 0f
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 720, easing = SwiftMotion.EmphasizedDecelerate),
        label = "arcProgress"
    )
    val animatedPercent by animateIntAsState(
        targetValue = (targetFraction * 100).toInt(),
        animationSpec = tween(durationMillis = 680, easing = SwiftMotion.EmphasizedDecelerate),
        label = "arcPercent"
    )

    Box(
        modifier = modifier
            .size(size)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.14f),
                        Color.Transparent
                    )
                ),
                CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)
            val startAngle = 135f
            val fullSweep = 270f

            // Background track
            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = fullSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            val nonDownloadSegments = segments.filter {
                it.category != FileCategory.DOWNLOADS && it.bytes > 0
            }
            if (nonDownloadSegments.isNotEmpty() && totalBytes > 0L) {
                var currentStart = startAngle
                val maxSweep = fullSweep * animatedFraction
                val segTotal = nonDownloadSegments.sumOf { it.bytes }.coerceAtLeast(1L)
                nonDownloadSegments.forEach { seg ->
                    val segSweep = (seg.bytes.toFloat() / segTotal.toFloat()) * maxSweep
                    if (segSweep > 1.5f) {
                        drawArc(
                            color = catColors.forCategory(seg.category),
                            startAngle = currentStart,
                            sweepAngle = (segSweep - 1.2f).coerceAtLeast(1f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        currentStart += segSweep
                    }
                }
            } else {
                val sweep = fullSweep * animatedFraction
                if (sweep > 0.5f) {
                    drawArc(
                        color = primaryColor,
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$animatedPercent%",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "used",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (usedBytes > 0) {
                Text(
                    text = Formatters.formatSize(usedBytes),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun SkeletonFileList(count: Int = 7, modifier: Modifier = Modifier) {
    val brush = rememberShimmerBrush()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(count) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(brush)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (it % 2 == 0) 0.62f else 0.48f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(brush)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.32f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(brush)
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            androidx.compose.material3.FilledTonalButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
