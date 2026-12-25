package com.swiftfiles.app.data

import android.content.Context
import android.os.Environment
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.UUID

/**
 * Safe Recycle Bin compatible with original .SwiftFilesTrash folder & trash_index.json format.
 */
class TrashManager(private val context: Context) {

    companion object {
        const val TRASH_DIR_NAME = ".SwiftFilesTrash"
        private const val INDEX_FILE = "trash_index.json"
    }

    private val appContext = context.applicationContext

    private fun getTrashDir(source: File?): File {
        val extRoot = Environment.getExternalStorageDirectory()
        if (extRoot != null && source != null && FileOps.isSameOrSubpath(extRoot, source)) {
            val extTrash = File(extRoot, TRASH_DIR_NAME)
            if (extTrash.exists() || extTrash.mkdirs()) {
                createNoMedia(extTrash)
                return extTrash
            }
        }
        val fallback = File(appContext.filesDir, "trash")
        if (!fallback.exists()) fallback.mkdirs()
        return fallback
    }

    private fun createNoMedia(dir: File) {
        val noMedia = File(dir, ".nomedia")
        if (!noMedia.exists()) {
            try {
                noMedia.createNewFile()
            } catch (_: IOException) {
            }
        }
    }

    private fun getIndexFile(): File = File(appContext.filesDir, INDEX_FILE)

    @Synchronized
    fun listEntries(): List<TrashEntry> {
        val index = getIndexFile()
        if (!index.exists()) return emptyList()
        val result = mutableListOf<TrashEntry>()
        var changed = false
        try {
            val raw = index.readText(StandardCharsets.UTF_8)
            if (raw.isBlank()) return emptyList()
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val trashPath = o.optString("trashPath", "")
                if (trashPath.isEmpty() || !File(trashPath).exists()) {
                    changed = true
                    continue
                }
                result.add(
                    TrashEntry(
                        id = o.optString("id"),
                        originalName = o.optString("originalName"),
                        originalPath = o.optString("originalPath"),
                        trashPath = trashPath,
                        directory = o.optBoolean("directory"),
                        size = o.optLong("size"),
                        deletedAt = o.optLong("deletedAt")
                    )
                )
            }
        } catch (_: Exception) {
            return emptyList()
        }
        if (changed) saveEntries(result)
        return result.sortedByDescending { it.deletedAt }
    }

    @Synchronized
    private fun saveEntries(list: List<TrashEntry>) {
        try {
            val arr = JSONArray()
            for (e in list) {
                val o = JSONObject().apply {
                    put("id", e.id)
                    put("originalName", e.originalName)
                    put("originalPath", e.originalPath)
                    put("trashPath", e.trashPath)
                    put("directory", e.directory)
                    put("size", e.size)
                    put("deletedAt", e.deletedAt)
                }
                arr.put(o)
            }
            getIndexFile().writeText(arr.toString(), StandardCharsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    @Synchronized
    @Throws(IOException::class)
    fun moveToTrash(source: File): TrashEntry? {
        if (!source.exists()) {
            throw IOException("File not found")
        }
        val extRoot = Environment.getExternalStorageDirectory()
        if (extRoot != null && FileOps.isSameOrSubpath(File(extRoot, TRASH_DIR_NAME), source)) {
            if (!FileOps.deleteRecursive(source)) {
                throw IOException("Cannot delete item from trash")
            }
            return null
        }

        val trashDir = getTrashDir(source)
        val id = UUID.randomUUID().toString()
        val isDir = source.isDirectory
        val size = FileOps.computeSize(source)
        var target = File(trashDir, "${id}_${source.name}")

        if (!source.renameTo(target)) {
            val copied = FileOps.copy(source, trashDir)
            if (!copied.renameTo(target)) {
                target = copied
            }
            if (!FileOps.deleteRecursive(source)) {
                throw IOException("Could not remove original after moving to Recycle Bin")
            }
        }

        val entry = TrashEntry(
            id = id,
            originalName = source.name,
            originalPath = source.absolutePath,
            trashPath = target.absolutePath,
            directory = isDir,
            size = size,
            deletedAt = System.currentTimeMillis()
        )
        val all = listEntries().toMutableList()
        all.add(0, entry)
        saveEntries(all)
        return entry
    }

    @Synchronized
    @Throws(IOException::class)
    fun restore(entry: TrashEntry): File {
        val trashFile = File(entry.trashPath)
        if (!trashFile.exists()) {
            removeEntryById(entry.id)
            throw IOException("Trash file no longer exists")
        }
        val originalFile = File(entry.originalPath)
        val parentDir = originalFile.parentFile ?: Environment.getExternalStorageDirectory()
        if (!parentDir.exists() && !parentDir.mkdirs()) {
            throw IOException("Cannot recreate original folder")
        }
        val dest = FileOps.uniqueTarget(parentDir, entry.originalName)
        if (!trashFile.renameTo(dest)) {
            val copied = FileOps.copy(trashFile, parentDir)
            FileOps.deleteRecursive(trashFile)
            removeEntryById(entry.id)
            return copied
        }
        removeEntryById(entry.id)
        return dest
    }

    @Synchronized
    fun restoreAll(): Int {
        var count = 0
        for (entry in listEntries()) {
            try {
                restore(entry)
                count++
            } catch (_: Exception) {
            }
        }
        return count
    }

    @Synchronized
    fun deletePermanently(entry: TrashEntry): Boolean {
        val deleted = FileOps.deleteRecursive(File(entry.trashPath))
        removeEntryById(entry.id)
        return deleted
    }

    @Synchronized
    fun emptyTrash(): Int {
        var count = 0
        for (entry in listEntries()) {
            if (FileOps.deleteRecursive(File(entry.trashPath))) {
                count++
            }
        }
        saveEntries(emptyList())
        return count
    }

    @Synchronized
    fun totalSize(): Long = listEntries().sumOf { it.size }

    @Synchronized
    fun count(): Int = listEntries().size

    private fun removeEntryById(id: String) {
        saveEntries(listEntries().filterNot { it.id == id })
    }
}
