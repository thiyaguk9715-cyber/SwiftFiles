package com.swiftfiles.app.data

import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import java.io.File

object StorageVolumes {

    fun listVolumes(context: Context, savedSafUris: List<String> = emptyList()): List<StorageVolumeInfo> {
        val volumes = mutableListOf<StorageVolumeInfo>()
        val seenPaths = mutableSetOf<String>()

        // Primary internal shared storage
        val primaryDir = Environment.getExternalStorageDirectory()
        if (primaryDir != null) {
            val (total, free) = statFs(primaryDir.absolutePath)
            seenPaths.add(canonicalOrRaw(primaryDir))
            volumes.add(
                StorageVolumeInfo(
                    id = "primary",
                    label = "Internal Storage",
                    path = primaryDir.absolutePath,
                    isPrimary = true,
                    isRemovable = false,
                    totalBytes = total,
                    freeBytes = free
                )
            )
        }

        // Removable SD / USB volumes via StorageManager (API 30+ exposes directory directly)
        val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        if (sm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                for (vol in sm.storageVolumes) {
                    val dir = vol.directory ?: continue
                    val canon = canonicalOrRaw(dir)
                    if (!seenPaths.add(canon)) continue
                    val (total, free) = statFs(dir.absolutePath)
                    if (total <= 0L) continue
                    volumes.add(
                        StorageVolumeInfo(
                            id = vol.uuid ?: canon,
                            label = vol.getDescription(context)?.takeIf { it.isNotBlank() }
                                ?: if (vol.isRemovable) "Removable Storage" else "Storage",
                            path = dir.absolutePath,
                            isPrimary = vol.isPrimary,
                            isRemovable = vol.isRemovable,
                            totalBytes = total,
                            freeBytes = free
                        )
                    )
                }
            } catch (_: Exception) {
            }
        }

        // Fallback discovery via getExternalFilesDirs for older Android or hidden mounts
        try {
            val extFilesDirs = context.getExternalFilesDirs(null)
            for (dir in extFilesDirs) {
                if (dir == null) continue
                val marker = "/Android/data/"
                val idx = dir.absolutePath.indexOf(marker)
                if (idx <= 0) continue
                val rootPath = dir.absolutePath.substring(0, idx)
                val rootFile = File(rootPath)
                if (!rootFile.exists()) continue
                val canon = canonicalOrRaw(rootFile)
                if (!seenPaths.add(canon)) continue
                val (total, free) = statFs(rootPath)
                volumes.add(
                    StorageVolumeInfo(
                        id = canon,
                        label = "External Storage (${rootFile.name})",
                        path = rootPath,
                        isPrimary = false,
                        isRemovable = true,
                        totalBytes = total,
                        freeBytes = free
                    )
                )
            }
        } catch (_: Exception) {
        }

        // User-granted SAF folders (e.g. USB OTG or SD Card folders)
        for (uriStr in savedSafUris) {
            try {
                val uri = Uri.parse(uriStr)
                val doc = DocumentFile.fromTreeUri(context, uri)
                if (doc != null && doc.exists() && doc.canRead()) {
                    volumes.add(
                        StorageVolumeInfo(
                            id = uriStr,
                            label = doc.name?.takeIf { it.isNotBlank() } ?: "Connected Folder",
                            path = "",
                            isPrimary = false,
                            isRemovable = true,
                            totalBytes = 0L,
                            freeBytes = 0L,
                            safUri = uriStr
                        )
                    )
                }
            } catch (_: Exception) {
            }
        }

        return volumes
    }

    fun getAccessibleRoots(context: Context): List<File> {
        val roots = mutableListOf<File>()
        Environment.getExternalStorageDirectory()?.let { roots.add(it) }
        val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        if (sm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                sm.storageVolumes.mapNotNull { it.directory }.forEach { roots.add(it) }
            } catch (_: Exception) {
            }
        }
        try {
            context.getExternalFilesDirs(null).filterNotNull().forEach { dir ->
                val idx = dir.absolutePath.indexOf("/Android/data/")
                if (idx > 0) roots.add(File(dir.absolutePath.substring(0, idx)))
            }
        } catch (_: Exception) {
        }
        roots.add(context.filesDir)
        roots.add(context.cacheDir)
        context.getExternalFilesDir(null)?.let { roots.add(it) }
        return roots.distinctBy { canonicalOrRaw(it) }
    }

    private fun statFs(path: String): Pair<Long, Long> {
        return try {
            val stat = StatFs(path)
            stat.totalBytes to stat.availableBytes
        } catch (_: Exception) {
            0L to 0L
        }
    }

    private fun canonicalOrRaw(file: File): String = try {
        file.canonicalPath
    } catch (_: Exception) {
        file.absolutePath
    }

    fun listSafChildren(context: Context, treeOrDirUri: Uri): List<FileItem> {
        val doc = DocumentFile.fromTreeUri(context, treeOrDirUri)
            ?: DocumentFile.fromSingleUri(context, treeOrDirUri)
            ?: return emptyList()
        return try {
            doc.listFiles().mapNotNull { child ->
                val name = child.name ?: return@mapNotNull null
                val isDir = child.isDirectory
                val ext = if (isDir) "" else FileClassifier.extractExtension(name)
                val mime = child.type ?: if (isDir) "inode/directory" else FileClassifier.detectMime(ext)
                FileItem(
                    name = name,
                    path = "",
                    isDirectory = isDir,
                    size = if (isDir) 0L else child.length(),
                    lastModified = child.lastModified(),
                    childCount = 0,
                    extension = ext,
                    mimeType = mime,
                    category = if (isDir) FileCategory.OTHER else FileClassifier.detectCategory(ext, mime),
                    safUri = child.uri
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun queryCategoryViaMediaStore(
        context: Context,
        category: FileCategory,
        favorites: Set<String> = emptySet(),
        limit: Int = 300
    ): List<FileItem> {
        if (category == FileCategory.DOWNLOADS) {
            val dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (dlDir != null && dlDir.exists() && dlDir.canRead()) {
                val files = dlDir.listFiles()
                    ?.filter { !it.name.startsWith(".") }
                    ?.sortedByDescending { it.lastModified() }
                    ?.take(limit)
                    ?.map { FileItem.fromFile(it, favorites) }
                if (!files.isNullOrEmpty()) return files
            }
        }

        val items = mutableListOf<FileItem>()
        val uri: Uri = when (category) {
            FileCategory.IMAGES -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            FileCategory.VIDEOS -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            FileCategory.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            else -> MediaStore.Files.getContentUri("external")
        }

        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.MIME_TYPE
        )
        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"

        try {
            context.contentResolver.query(uri, projection, null, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val modCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)

                while (cursor.moveToNext() && items.size < limit) {
                    val path = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                    val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                    if (name.isEmpty()) continue
                    if (path.contains("/${TrashManager.TRASH_DIR_NAME}/")) continue
                    val ext = FileClassifier.extractExtension(name)
                    val mime = (if (mimeCol >= 0) cursor.getString(mimeCol) else null)
                        ?: FileClassifier.detectMime(ext)
                    val detected = FileClassifier.detectCategory(ext, mime)

                    val matches = when (category) {
                        FileCategory.ALL -> true
                        FileCategory.DOWNLOADS -> path.contains("/Download/", ignoreCase = true)
                        else -> detected == category
                    }
                    if (!matches) continue

                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val modified = (if (modCol >= 0) cursor.getLong(modCol) else 0L) * 1000L
                    val fileExists = path.isNotEmpty() && File(path).exists()
                    val contentUri = if (!fileExists && idCol >= 0) {
                        ContentUris.withAppendedId(uri, cursor.getLong(idCol))
                    } else null

                    items.add(
                        FileItem(
                            name = name,
                            path = if (fileExists) path else "",
                            isDirectory = false,
                            size = size,
                            lastModified = modified,
                            childCount = 0,
                            extension = ext,
                            mimeType = mime,
                            category = detected,
                            safUri = contentUri,
                            isFavorite = favorites.contains(path)
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return items
    }

    fun queryRecentFiles(
        context: Context,
        favorites: Set<String> = emptySet(),
        limit: Int = 60
    ): List<FileItem> {
        val items = mutableListOf<FileItem>()
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.MIME_TYPE
        )
        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        try {
            context.contentResolver.query(uri, projection, null, null, sortOrder)?.use { cursor ->
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val modCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)

                while (cursor.moveToNext() && items.size < limit) {
                    val path = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                    val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                    if (name.isEmpty() || name.startsWith(".")) continue
                    if (path.contains("/${TrashManager.TRASH_DIR_NAME}/")) continue
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    if (size <= 0L) continue
                    val f = if (path.isNotEmpty()) File(path) else null
                    if (f != null && f.isDirectory) continue
                    val ext = FileClassifier.extractExtension(name)
                    val mime = (if (mimeCol >= 0) cursor.getString(mimeCol) else null)
                        ?: FileClassifier.detectMime(ext)
                    val mod = (if (modCol >= 0) cursor.getLong(modCol) else 0L) * 1000L
                    items.add(
                        FileItem(
                            name = name,
                            path = path,
                            isDirectory = false,
                            size = size,
                            lastModified = mod,
                            childCount = 0,
                            extension = ext,
                            mimeType = mime,
                            category = FileClassifier.detectCategory(ext, mime),
                            isFavorite = favorites.contains(path)
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return items
    }

    fun inspectApk(context: Context, file: File): ApkMetadata? {
        return try {
            val pm = context.packageManager
            @Suppress("DEPRECATION")
            val info = pm.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_META_DATA)
                ?: return null
            val appInfo = info.applicationInfo
            appInfo?.sourceDir = file.absolutePath
            appInfo?.publicSourceDir = file.absolutePath
            val label = appInfo?.let { pm.getApplicationLabel(it).toString() } ?: file.nameWithoutExtension
            val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            ApkMetadata(
                appName = label,
                packageName = info.packageName ?: "unknown",
                versionName = info.versionName ?: "—",
                versionCode = vCode,
                minSdk = appInfo?.minSdkVersion ?: 0,
                targetSdk = appInfo?.targetSdkVersion ?: 0
            )
        } catch (_: Exception) {
            null
        }
    }
}
