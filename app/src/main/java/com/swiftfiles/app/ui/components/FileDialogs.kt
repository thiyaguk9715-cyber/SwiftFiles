package com.swiftfiles.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.ui.graphics.Color
import com.swiftfiles.app.data.FolderStyle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.swiftfiles.app.data.ApkMetadata
import com.swiftfiles.app.data.FileItem
import com.swiftfiles.app.data.Formatters
import com.swiftfiles.app.data.SortField
import com.swiftfiles.app.data.ZipEntryInfo

@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initialValue: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (value.trim().isNotEmpty()) onConfirm(value.trim()) },
                enabled = value.trim().isNotEmpty()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    destructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (destructive) ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ) else ButtonDefaults.buttonColors()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ProgressOperationDialog(
    title: String,
    currentItem: String,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    text = currentItem.ifEmpty { "Working..." },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortOptionsSheet(
    sortField: SortField,
    sortAsc: Boolean,
    foldersFirst: Boolean,
    showHidden: Boolean,
    onSelectSort: (SortField, Boolean) -> Unit,
    onToggleFoldersFirst: () -> Unit,
    onToggleHidden: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("Sort & Display", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            SortField.entries.forEach { field ->
                val active = field == sortField
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (active) onSelectSort(field, !sortAsc)
                            else onSelectSort(field, field == SortField.NAME || field == SortField.TYPE)
                        }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = field.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (active) {
                        Icon(
                            imageVector = if (sortAsc) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                            contentDescription = if (sortAsc) "Ascending" else "Descending",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Folders first", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = foldersFirst, onCheckedChange = { onToggleFoldersFirst() })
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Show hidden files", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = showHidden, onCheckedChange = { onToggleHidden() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileActionsSheet(
    item: FileItem,
    onOpen: () -> Unit,
    onOpenExternal: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCustomizeFolder: (() -> Unit)? = null,
    onEditImage: (() -> Unit)? = null,
    onEditVideo: (() -> Unit)? = null,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onRename: () -> Unit,
    onCompress: () -> Unit,
    onExtract: () -> Unit,
    onInspectZip: () -> Unit,
    onShare: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (item.isDirectory) "${item.childCount} items"
                else "${Formatters.formatSize(item.size)} • ${Formatters.formatDate(item.lastModified)}",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            SheetActionItem(Icons.Rounded.OpenInNew, if (item.isDirectory) "Open folder" else "Open", onOpen)
            if (!item.isDirectory && !item.isSaf) {
                SheetActionItem(Icons.Rounded.OpenInNew, "Open with another app", onOpenExternal)
            }
            if (item.isImage && !item.isSaf && onEditImage != null) {
                SheetActionItem(Icons.Rounded.Edit, "Compress / resize / crop image", onEditImage)
            }
            if (item.isVideo && !item.isSaf && onEditVideo != null) {
                SheetActionItem(Icons.Rounded.Edit, "Trim / mute / extract audio", onEditVideo)
            }
            if (item.isDirectory && !item.isSaf && onCustomizeFolder != null) {
                SheetActionItem(Icons.Rounded.Palette, "Folder color & icon", onCustomizeFolder)
            }
            if (!item.isSaf) {
                SheetActionItem(
                    icon = if (item.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    label = if (item.isFavorite) "Remove from favorites" else "Add to favorites",
                    onClick = onToggleFavorite
                )
                SheetActionItem(Icons.Rounded.ContentCopy, "Copy", onCopy)
                SheetActionItem(Icons.Rounded.DriveFileMove, "Move", onMove)
                SheetActionItem(Icons.Rounded.DriveFileRenameOutline, "Rename", onRename)
                if (item.isZip) {
                    SheetActionItem(Icons.Rounded.Archive, "Preview archive contents", onInspectZip)
                    SheetActionItem(Icons.Rounded.Unarchive, "Extract here", onExtract)
                } else {
                    SheetActionItem(Icons.Rounded.Archive, "Compress to ZIP", onCompress)
                }
            }
            if (!item.isDirectory) {
                SheetActionItem(Icons.Rounded.Share, "Share", onShare)
            }
            SheetActionItem(Icons.Rounded.Info, "Details & properties", onDetails)
            if (!item.isSaf) {
                SheetActionItem(
                    icon = Icons.Rounded.Delete,
                    label = "Move to Recycle Bin",
                    isDestructive = true,
                    onClick = onDelete
                )
            }
        }
    }
}

@Composable
private fun SheetActionItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    isDestructive: Boolean = false
) {
    val tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@Composable
fun FileDetailsDialog(
    item: FileItem,
    computedSize: Long?,
    apkMetadata: ApkMetadata?,
    onDismiss: () -> Unit,
    onOpenExternal: (() -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Details") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailRow("Name", item.name)
                DetailRow("Type", if (item.isDirectory) "Folder" else item.mimeType)
                DetailRow(
                    "Size",
                    when {
                        computedSize != null -> Formatters.formatSize(computedSize)
                        item.isDirectory -> "Calculating..."
                        else -> "${Formatters.formatSize(item.size)} (${item.size} bytes)"
                    }
                )
                DetailRow("Modified", Formatters.formatDate(item.lastModified))
                DetailRow("Location", item.path.ifEmpty { item.safUri?.toString() ?: "Unknown" })
                if (apkMetadata != null) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("APK Package Info", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    DetailRow("App Name", apkMetadata.appName)
                    DetailRow("Package", apkMetadata.packageName)
                    DetailRow("Version", "${apkMetadata.versionName} (${apkMetadata.versionCode})")
                    DetailRow("SDK", "min ${apkMetadata.minSdk} • target ${apkMetadata.targetSdk}")
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
        },
        dismissButton = {
            if (onOpenExternal != null && !item.isDirectory) {
                OutlinedButton(onClick = onOpenExternal) { Text("Open with...") }
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun ZipPreviewDialog(
    fileName: String,
    entries: List<ZipEntryInfo>,
    onExtract: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(fileName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${entries.size} entries shown",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            if (entries.isEmpty()) {
                Text("Archive is empty or could not be read.")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(entries) { entry ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.InsertDriveFile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (!entry.isDirectory && entry.size > 0) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = Formatters.formatSize(entry.size),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onExtract) { Text("Extract") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun FolderStylePickerDialog(
    folderName: String,
    initialStyle: FolderStyle,
    onApply: (FolderStyle) -> Unit,
    onDismiss: () -> Unit
) {
    var colorKey by remember(initialStyle) { mutableStateOf(initialStyle.colorKey) }
    var iconKey by remember(initialStyle) { mutableStateOf(initialStyle.iconKey) }
    val previewColor = folderColorForKey(colorKey, MaterialTheme.colorScheme.primary)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(previewColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(folderIconForKey(iconKey), contentDescription = null, tint = previewColor)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Folder Style", style = MaterialTheme.typography.titleMedium)
                    Text(folderName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Color", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(folderColorKeys) { key ->
                        val swatch = folderColorForKey(key, MaterialTheme.colorScheme.primary)
                        val selected = key == colorKey
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorKey = key },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Text("Icon", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(folderIconKeys) { key ->
                        val selected = key == iconKey
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) previewColor.copy(alpha = 0.2f)
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 0.dp,
                                    color = if (selected) previewColor else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { iconKey = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                folderIconForKey(key),
                                contentDescription = key,
                                tint = if (selected) previewColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onApply(FolderStyle(colorKey = colorKey, iconKey = iconKey)) }) {
                Text("Apply")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onApply(FolderStyle()) }) { Text("Reset") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
