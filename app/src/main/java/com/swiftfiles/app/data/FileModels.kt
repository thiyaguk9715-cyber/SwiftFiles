package com.swiftfiles.app.data

import android.net.Uri
import android.webkit.MimeTypeMap
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FileCategory(val label: String) {
    ALL("All"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Documents"),
    DOWNLOADS("Downloads"),
    APKS("APKs"),
    ARCHIVES("Archives"),
    OTHER("Other");

    companion object {
        val dashboardCategories = listOf(
            IMAGES, VIDEOS, AUDIO, DOCUMENTS, DOWNLOADS, APKS, ARCHIVES
        )
        val filterChips = listOf(
            ALL, IMAGES, VIDEOS, AUDIO, DOCUMENTS, ARCHIVES, APKS
        )
    }
}

enum class SortField(val label: String) {
    NAME("Name"),
    DATE("Date"),
    SIZE("Size"),
    TYPE("Type")
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED")
}

data class FileItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val childCount: Int,
    val extension: String,
    val mimeType: String,
    val category: FileCategory,
    val safUri: Uri? = null,
    val isFavorite: Boolean = false,
    val folderStyle: FolderStyle? = null
) {
    val file: File?
        get() = if (safUri == null && path.isNotEmpty()) File(path) else null

    val isSaf: Boolean
        get() = safUri != null

    val isZip: Boolean
        get() = extension == "zip"

    val isArchive: Boolean
        get() = category == FileCategory.ARCHIVES

    val isImage: Boolean
        get() = category == FileCategory.IMAGES && extension != "svg"

    val isVideo: Boolean
        get() = category == FileCategory.VIDEOS

    val isAudio: Boolean
        get() = category == FileCategory.AUDIO

    val isPdf: Boolean
        get() = extension == "pdf"

    val isApk: Boolean
        get() = extension == "apk"

    val isTextPreviewable: Boolean
        get() = FileClassifier.isTextPreviewable(extension, mimeType, isDirectory)

    val badge: String
        get() = when {
            isDirectory -> "DIR"
            extension.isEmpty() -> "FILE"
            extension.length > 4 -> extension.substring(0, 4).uppercase(Locale.ROOT)
            else -> extension.uppercase(Locale.ROOT)
        }

    companion object {
        fun fromFile(
            file: File,
            favoritePaths: Set<String> = emptySet(),
            folderStyles: Map<String, FolderStyle> = emptyMap()
        ): FileItem {
            val isDir = file.isDirectory
            val name = file.name.ifEmpty { file.absolutePath }
            val ext = if (isDir) "" else FileClassifier.extractExtension(name)
            val mime = if (isDir) "inode/directory" else FileClassifier.detectMime(ext)
            val cat = if (isDir) FileCategory.OTHER else FileClassifier.detectCategory(ext, mime)
            val childCount = if (isDir) {
                try {
                    file.list()?.size ?: 0
                } catch (_: SecurityException) {
                    0
                }
            } else 0
            return FileItem(
                name = name,
                path = file.absolutePath,
                isDirectory = isDir,
                size = if (isDir) 0L else file.length(),
                lastModified = file.lastModified(),
                childCount = childCount,
                extension = ext,
                mimeType = mime,
                category = cat,
                isFavorite = favoritePaths.contains(file.absolutePath),
                folderStyle = if (isDir) folderStyles[file.absolutePath] else null
            )
        }
    }
}

object FileClassifier {
    private val imageExts = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif", "dng", "svg")
    private val videoExts = setOf("mp4", "mkv", "avi", "mov", "wmv", "webm", "3gp", "m4v", "ts", "flv")
    private val audioExts = setOf("mp3", "wav", "flac", "m4a", "ogg", "aac", "opus", "wma", "mid", "amr")
    private val docExts = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
        "txt", "csv", "md", "json", "xml", "html", "htm", "log", "rtf",
        "epub", "odt", "ods", "odp", "tex"
    )
    private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz", "zst")
    private val apkExts = setOf("apk", "xapk", "apks", "apkm")
    private val textExts = setOf(
        "txt", "md", "log", "json", "xml", "html", "htm", "css", "js", "mjs", "ts", "tsx", "jsx",
        "java", "kt", "kts", "py", "c", "cpp", "cc", "h", "hpp", "sh", "bash", "zsh", "csv",
        "ini", "cfg", "conf", "yaml", "yml", "gradle", "properties", "sql", "toml", "env",
        "gitignore", "pro", "rs", "go", "dart", "swift", "rb", "php", "bat", "ps1", "svg"
    )

    private val customMimeMap = mapOf(
        "md" to "text/plain",
        "log" to "text/plain",
        "ini" to "text/plain",
        "cfg" to "text/plain",
        "conf" to "text/plain",
        "gradle" to "text/plain",
        "properties" to "text/plain",
        "kt" to "text/plain",
        "kts" to "text/plain",
        "java" to "text/plain",
        "py" to "text/plain",
        "js" to "text/plain",
        "ts" to "text/plain",
        "c" to "text/plain",
        "cpp" to "text/plain",
        "h" to "text/plain",
        "sh" to "text/plain",
        "yaml" to "text/plain",
        "yml" to "text/plain",
        "toml" to "text/plain",
        "csv" to "text/csv",
        "json" to "application/json",
        "pdf" to "application/pdf",
        "apk" to "application/vnd.android.package-archive",
        "zip" to "application/zip",
        "7z" to "application/x-7z-compressed",
        "rar" to "application/vnd.rar",
        "tar" to "application/x-tar",
        "gz" to "application/gzip",
        "mp3" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "flac" to "audio/flac",
        "wav" to "audio/wav",
        "ogg" to "audio/ogg",
        "opus" to "audio/opus",
        "mp4" to "video/mp4",
        "mkv" to "video/x-matroska",
        "webm" to "video/webm",
        "mov" to "video/quicktime",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
        "gif" to "image/gif",
        "heic" to "image/heic",
        "avif" to "image/avif"
    )

    fun extractExtension(name: String): String {
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.length - 1) return ""
        return name.substring(dot + 1).lowercase(Locale.ROOT)
    }

    fun detectMime(ext: String): String {
        val lower = ext.lowercase(Locale.ROOT)
        if (lower.isEmpty()) return "application/octet-stream"
        customMimeMap[lower]?.let { return it }
        return try {
            MimeTypeMap.getSingleton()?.getMimeTypeFromExtension(lower) ?: "application/octet-stream"
        } catch (_: Throwable) {
            "application/octet-stream"
        }
    }

    fun detectCategory(ext: String, mime: String): FileCategory {
        val lower = ext.lowercase(Locale.ROOT)
        return when {
            lower in imageExts || mime.startsWith("image/") -> FileCategory.IMAGES
            lower in videoExts || mime.startsWith("video/") -> FileCategory.VIDEOS
            lower in audioExts || mime.startsWith("audio/") -> FileCategory.AUDIO
            lower in docExts || mime.startsWith("text/") -> FileCategory.DOCUMENTS
            lower in archiveExts -> FileCategory.ARCHIVES
            lower in apkExts -> FileCategory.APKS
            else -> FileCategory.OTHER
        }
    }

    fun isTextPreviewable(ext: String, mime: String, isDirectory: Boolean): Boolean {
        if (isDirectory) return false
        if (mime.startsWith("text/") || mime == "application/json" || mime == "application/xml") return true
        return ext.lowercase(Locale.ROOT) in textExts
    }
}

data class StorageVolumeInfo(
    val id: String,
    val label: String,
    val path: String,
    val isPrimary: Boolean,
    val isRemovable: Boolean,
    val totalBytes: Long,
    val freeBytes: Long,
    val safUri: String? = null
) {
    val usedBytes: Long
        get() = (totalBytes - freeBytes).coerceAtLeast(0L)

    val usedFraction: Float
        get() = if (totalBytes > 0) (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
}

data class CategoryStat(
    val category: FileCategory,
    val bytes: Long = 0L,
    val count: Int = 0
)

data class StorageReport(
    val totalBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val scannedBytes: Long = 0L,
    val totalFiles: Int = 0,
    val totalFolders: Int = 0,
    val categoryStats: List<CategoryStat> = emptyList(),
    val largestFiles: List<FileItem> = emptyList(),
    val scannedAt: Long = System.currentTimeMillis()
) {
    val usedFraction: Float
        get() = if (totalBytes > 0) (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
}

data class DuplicateGroup(
    val hash: String,
    val fileSize: Long,
    val files: List<FileItem>
) {
    val wastedBytes: Long
        get() = if (files.size > 1) fileSize * (files.size - 1) else 0L
}

data class TrashEntry(
    val id: String,
    val originalName: String,
    val originalPath: String,
    val trashPath: String,
    val directory: Boolean,
    val size: Long,
    val deletedAt: Long
)

data class ZipEntryInfo(
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val compressedSize: Long
)

data class ApkMetadata(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int
)

object Formatters {
    fun formatSize(bytes: Long): String {
        if (bytes < 0) return "0 B"
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "Unknown"
        return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.ROOT).format(Date(millis))
    }

    fun formatShortDate(millis: Long): String {
        if (millis <= 0L) return ""
        return SimpleDateFormat("dd MMM", Locale.ROOT).format(Date(millis))
    }

    fun formatDuration(millis: Long): String {
        val totalSec = (millis / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600
        val minutes = (totalSec % 3600) / 60
        val seconds = totalSec % 60
        return if (hours > 0) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
        }
    }
}
