package com.swiftfiles.app.data

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

object FileOps {
    private const val BUFFER_SIZE = 64 * 1024

    interface Progress {
        fun onUpdate(itemName: String)
        fun isCancelled(): Boolean
    }

    fun uniqueTarget(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate

        var base = name
        var ext = ""
        val dot = name.lastIndexOf('.')
        if (dot > 0) {
            base = name.substring(0, dot)
            ext = name.substring(dot)
        }
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($index)$ext")
            index++
        }
        return candidate
    }

    fun isSameOrSubpath(potentialParent: File, target: File): Boolean {
        return try {
            var p = potentialParent.canonicalPath
            val t = target.canonicalPath
            if (p == t) return true
            if (!p.endsWith(File.separator)) p += File.separator
            t.startsWith(p)
        } catch (_: IOException) {
            false
        }
    }

    @Throws(IOException::class)
    fun copy(src: File, destDir: File, progress: Progress? = null): File {
        if (!destDir.exists() && !destDir.mkdirs()) {
            throw IOException("Cannot create destination folder")
        }
        if (src.isDirectory && isSameOrSubpath(src, destDir)) {
            throw IOException("Cannot copy a folder into itself")
        }
        val target = uniqueTarget(destDir, src.name)
        copyInternal(src, target, progress)
        return target
    }

    @Throws(IOException::class)
    private fun copyInternal(src: File, dest: File, progress: Progress?) {
        if (progress?.isCancelled() == true) {
            throw IOException("Operation cancelled")
        }
        if (src.isDirectory) {
            if (!dest.exists() && !dest.mkdirs()) {
                throw IOException("Cannot create folder: ${dest.name}")
            }
            src.listFiles()?.forEach { child ->
                copyInternal(child, File(dest, child.name), progress)
            }
        } else {
            progress?.onUpdate(src.name)
            copyFileStream(src, dest)
        }
    }

    @Throws(IOException::class)
    fun copyFileStream(src: File, dest: File) {
        dest.parentFile?.let { parent ->
            if (!parent.exists() && !parent.mkdirs()) {
                throw IOException("Cannot create parent folder")
            }
        }
        var ok = false
        try {
            FileInputStream(src).use { input ->
                FileOutputStream(dest).use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                    ok = true
                }
            }
        } finally {
            if (!ok && dest.exists()) {
                dest.delete()
            }
        }
    }

    @Throws(IOException::class)
    fun move(src: File, destDir: File, progress: Progress? = null): File {
        if (!destDir.exists() && !destDir.mkdirs()) {
            throw IOException("Cannot create destination folder")
        }
        if (src.isDirectory && isSameOrSubpath(src, destDir)) {
            throw IOException("Cannot move a folder into itself")
        }
        val target = uniqueTarget(destDir, src.name)
        if (src.renameTo(target)) {
            progress?.onUpdate(src.name)
            return target
        }
        copyInternal(src, target, progress)
        if (!deleteRecursive(src)) {
            throw IOException("Copied but could not remove original: ${src.name}")
        }
        return target
    }

    @Throws(IOException::class)
    fun rename(src: File, newName: String): File {
        val trimmed = newName.trim()
        if (!isValidName(trimmed)) {
            throw IOException("Invalid name")
        }
        val parent = src.parentFile ?: throw IOException("No parent directory")
        val target = File(parent, trimmed)
        if (target.exists()) {
            throw IOException("A file or folder with that name already exists")
        }
        if (!src.renameTo(target)) {
            throw IOException("Rename failed")
        }
        return target
    }

    @Throws(IOException::class)
    fun createFolder(parent: File, name: String): File {
        val trimmed = name.trim()
        if (!isValidName(trimmed)) {
            throw IOException("Invalid folder name")
        }
        val folder = File(parent, trimmed)
        if (folder.exists()) {
            throw IOException("Folder already exists")
        }
        if (!folder.mkdirs()) {
            throw IOException("Could not create folder")
        }
        return folder
    }

    @Throws(IOException::class)
    fun createTextFile(parent: File, name: String, content: String = ""): File {
        val trimmed = name.trim()
        if (!isValidName(trimmed)) {
            throw IOException("Invalid file name")
        }
        val file = File(parent, trimmed)
        if (file.exists()) {
            throw IOException("File already exists")
        }
        if (!file.createNewFile()) {
            throw IOException("Could not create file")
        }
        if (content.isNotEmpty()) {
            file.writeText(content)
        }
        return file
    }

    fun deleteRecursive(file: File?): Boolean {
        if (file == null || !file.exists()) return true
        if (file.isDirectory) {
            val children = try {
                file.listFiles()
            } catch (_: SecurityException) {
                return false
            }
            if (children != null) {
                for (child in children) {
                    if (!deleteRecursive(child)) return false
                }
            }
        }
        return file.delete()
    }

    fun computeSize(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) return file.length()
        var total = 0L
        val stack = ArrayDeque<File>()
        stack.addLast(file)
        while (stack.isNotEmpty()) {
            val cur = stack.removeLast()
            val children = try {
                cur.listFiles()
            } catch (_: SecurityException) {
                null
            } ?: continue
            for (child in children) {
                if (child.isDirectory) {
                    stack.addLast(child)
                } else {
                    total += child.length()
                }
            }
        }
        return total
    }

    fun countFiles(file: File?): Int {
        if (file == null || !file.exists()) return 0
        if (file.isFile) return 1
        var total = 0
        val stack = ArrayDeque<File>()
        stack.addLast(file)
        while (stack.isNotEmpty()) {
            val cur = stack.removeLast()
            val children = try {
                cur.listFiles()
            } catch (_: SecurityException) {
                null
            } ?: continue
            for (child in children) {
                if (child.isDirectory) {
                    stack.addLast(child)
                } else {
                    total++
                }
            }
        }
        return total
    }

    fun isValidName(name: String?): Boolean {
        if (name == null) return false
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed == "." || trimmed == "..") return false
        return !trimmed.contains("/") && !trimmed.contains("\\") && !trimmed.contains('\u0000')
    }
}
