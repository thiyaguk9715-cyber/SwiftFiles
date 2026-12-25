package com.swiftfiles.app.data

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ZipUtil {
    private const val BUFFER_SIZE = 64 * 1024

    @Throws(IOException::class)
    fun compress(sources: List<File>, outputZip: File, progress: FileOps.Progress? = null) {
        var success = false
        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outputZip))).use { zos ->
                for (src in sources) {
                    if (progress?.isCancelled() == true) {
                        throw IOException("Compression cancelled")
                    }
                    when {
                        src.isDirectory -> addDirectory(zos, src, src.name, progress)
                        src.isFile -> addFile(zos, src, src.name, progress)
                    }
                }
                zos.finish()
                success = true
            }
        } finally {
            if (!success && outputZip.exists()) {
                outputZip.delete()
            }
        }
    }

    @Throws(IOException::class)
    private fun addDirectory(
        zos: ZipOutputStream,
        dir: File,
        entryPrefix: String,
        progress: FileOps.Progress?
    ) {
        if (progress?.isCancelled() == true) {
            throw IOException("Compression cancelled")
        }
        val children = dir.listFiles()
        if (children.isNullOrEmpty()) {
            val emptyDir = ZipEntry(if (entryPrefix.endsWith("/")) entryPrefix else "$entryPrefix/")
            zos.putNextEntry(emptyDir)
            zos.closeEntry()
            return
        }
        for (child in children) {
            val path = "$entryPrefix/${child.name}"
            when {
                child.isDirectory -> addDirectory(zos, child, path, progress)
                child.isFile -> addFile(zos, child, path, progress)
            }
        }
    }

    @Throws(IOException::class)
    private fun addFile(
        zos: ZipOutputStream,
        file: File,
        entryName: String,
        progress: FileOps.Progress?
    ) {
        if (progress?.isCancelled() == true) {
            throw IOException("Compression cancelled")
        }
        progress?.onUpdate(file.name)
        val entry = ZipEntry(entryName).apply {
            time = file.lastModified()
        }
        zos.putNextEntry(entry)
        BufferedInputStream(FileInputStream(file), BUFFER_SIZE).use { bis ->
            val buf = ByteArray(BUFFER_SIZE)
            var n: Int
            while (bis.read(buf).also { n = it } != -1) {
                if (progress?.isCancelled() == true) {
                    throw IOException("Compression cancelled")
                }
                zos.write(buf, 0, n)
            }
        }
        zos.closeEntry()
    }

    @Throws(IOException::class)
    fun listEntries(zipFile: File, limit: Int = 500): List<ZipEntryInfo> {
        val entries = mutableListOf<ZipEntryInfo>()
        ZipInputStream(BufferedInputStream(FileInputStream(zipFile), BUFFER_SIZE)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null && entries.size < limit) {
                entries.add(
                    ZipEntryInfo(
                        name = entry.name,
                        isDirectory = entry.isDirectory,
                        size = entry.size.coerceAtLeast(0L),
                        compressedSize = entry.compressedSize.coerceAtLeast(0L)
                    )
                )
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return entries
    }

    @Throws(IOException::class)
    fun extract(zipFile: File, destDir: File, progress: FileOps.Progress? = null): File {
        if (!destDir.exists() && !destDir.mkdirs()) {
            throw IOException("Cannot create extraction folder")
        }
        val destCanonical = destDir.canonicalPath
        val destPrefix = if (destCanonical.endsWith(File.separator)) destCanonical else destCanonical + File.separator

        ZipInputStream(BufferedInputStream(FileInputStream(zipFile), BUFFER_SIZE)).use { zis ->
            val buf = ByteArray(BUFFER_SIZE)
            var entry = zis.nextEntry
            while (entry != null) {
                if (progress?.isCancelled() == true) {
                    throw IOException("Extraction cancelled")
                }
                val target = File(destDir, entry.name)
                val targetCanonical = target.canonicalPath
                // Zip-Slip path traversal guard
                if (targetCanonical != destCanonical && !targetCanonical.startsWith(destPrefix)) {
                    throw IOException("Blocked unsafe zip entry: ${entry.name}")
                }
                progress?.onUpdate(target.name)
                if (entry.isDirectory) {
                    if (!target.exists() && !target.mkdirs()) {
                        throw IOException("Cannot create directory: ${target.name}")
                    }
                } else {
                    target.parentFile?.let { parent ->
                        if (!parent.exists() && !parent.mkdirs()) {
                            throw IOException("Cannot create directory: ${parent.name}")
                        }
                    }
                    BufferedOutputStream(FileOutputStream(target), BUFFER_SIZE).use { bos ->
                        var n: Int
                        while (zis.read(buf).also { n = it } != -1) {
                            if (progress?.isCancelled() == true) {
                                throw IOException("Extraction cancelled")
                            }
                            bos.write(buf, 0, n)
                        }
                        bos.flush()
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return destDir
    }
}
