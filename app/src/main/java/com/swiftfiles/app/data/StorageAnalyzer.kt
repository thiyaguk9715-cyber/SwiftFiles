package com.swiftfiles.app.data

import android.os.StatFs
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

object StorageAnalyzer {
    fun analyze(
        root: File,
        cancelled: AtomicBoolean = AtomicBoolean(false),
        onProgress: ((Int, Long) -> Unit)? = null
    ): StorageReport {
        var totalBytes = 0L
        var freeBytes = 0L
        try {
            val stat = StatFs(root.absolutePath)
            totalBytes = stat.totalBytes
            freeBytes = stat.availableBytes
        } catch (_: Exception) {
        }
        val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)

        val buckets = linkedMapOf(
            FileCategory.IMAGES to Pair(0L, 0),
            FileCategory.VIDEOS to Pair(0L, 0),
            FileCategory.AUDIO to Pair(0L, 0),
            FileCategory.DOCUMENTS to Pair(0L, 0),
            FileCategory.DOWNLOADS to Pair(0L, 0),
            FileCategory.APKS to Pair(0L, 0),
            FileCategory.ARCHIVES to Pair(0L, 0),
            FileCategory.OTHER to Pair(0L, 0)
        )

        var totalFiles = 0
        var totalFolders = 0
        var scannedBytes = 0L
        val largeCandidates = mutableListOf<File>()
        val downloadsDir = File(root, "Download")
        val downloadsPrefix = try {
            val p = downloadsDir.canonicalPath
            if (p.endsWith(File.separator)) p else p + File.separator
        } catch (_: Exception) {
            downloadsDir.absolutePath.trimEnd(File.separatorChar) + File.separator
        }
        val stack = ArrayDeque<File>()
        stack.addLast(root)

        while (stack.isNotEmpty() && !cancelled.get()) {
            val current = stack.removeLast()
            val children = try {
                current.listFiles()
            } catch (_: SecurityException) {
                null
            } ?: continue

            for (child in children) {
                if (cancelled.get()) break
                val name = child.name
                if (child.isDirectory) {
                    if (name == TrashManager.TRASH_DIR_NAME) continue
                    totalFolders++
                    stack.addLast(child)
                } else {
                    val len = child.length()
                    totalFiles++
                    scannedBytes += len
                    val ext = FileClassifier.extractExtension(name)
                    val mime = FileClassifier.detectMime(ext)
                    val cat = FileClassifier.detectCategory(ext, mime)
                    val prev = buckets[cat] ?: (0L to 0)
                    buckets[cat] = (prev.first + len) to (prev.second + 1)

                    if (child.absolutePath.startsWith(downloadsPrefix)) {
                        val dlPrev = buckets[FileCategory.DOWNLOADS] ?: (0L to 0)
                        buckets[FileCategory.DOWNLOADS] = (dlPrev.first + len) to (dlPrev.second + 1)
                    }

                    if (len >= 1024L * 1024L) {
                        largeCandidates.add(child)
                    }
                    if (totalFiles % 250 == 0) {
                        onProgress?.invoke(totalFiles, scannedBytes)
                    }
                }
            }
        }

        val stats = buckets.map { (cat, pair) ->
            CategoryStat(cat, pair.first, pair.second)
        }
        val largest = largeCandidates
            .sortedByDescending { it.length() }
            .take(50)
            .map { FileItem.fromFile(it) }

        return StorageReport(
            totalBytes = totalBytes,
            freeBytes = freeBytes,
            usedBytes = usedBytes,
            scannedBytes = scannedBytes,
            totalFiles = totalFiles,
            totalFolders = totalFolders,
            categoryStats = stats,
            largestFiles = largest
        )
    }

    fun findLargeFiles(
        root: File,
        minSizeBytes: Long,
        cancelled: AtomicBoolean = AtomicBoolean(false)
    ): List<FileItem> {
        val matches = mutableListOf<File>()
        val stack = ArrayDeque<File>()
        stack.addLast(root)
        while (stack.isNotEmpty() && !cancelled.get()) {
            val current = stack.removeLast()
            val children = try {
                current.listFiles()
            } catch (_: SecurityException) {
                null
            } ?: continue
            for (child in children) {
                if (cancelled.get()) break
                if (child.isDirectory) {
                    if (child.name == TrashManager.TRASH_DIR_NAME) continue
                    stack.addLast(child)
                } else if (child.length() >= minSizeBytes) {
                    matches.add(child)
                }
            }
        }
        return matches.sortedByDescending { it.length() }.take(200).map { FileItem.fromFile(it) }
    }
}
