package com.swiftfiles.app

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.swiftfiles.app.data.FileClassifier
import com.swiftfiles.app.data.StorageVolumes
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Minimal zero-dependency ContentProvider to share and open local files safely across
 * internal and removable storage volumes without exposing file:// URIs.
 */
class AppFileProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = "com.swiftfiles.app.fileprovider"

        fun uriForFile(file: File): Uri {
            return Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .appendPath("file")
                .appendQueryParameter("path", file.absolutePath)
                .build()
        }
    }

    @Throws(FileNotFoundException::class)
    private fun resolveSafeFile(uri: Uri?): File {
        if (uri == null) throw FileNotFoundException("Null URI")
        val path = uri.getQueryParameter("path") ?: throw FileNotFoundException("Missing path")
        if (path.isEmpty()) throw FileNotFoundException("Missing path")
        val file = File(path)
        return try {
            val canonical = file.canonicalPath
            val ctx = context ?: throw FileNotFoundException("No context")
            val roots = StorageVolumes.getAccessibleRoots(ctx)
            val allowed = roots.any { root ->
                try {
                    val rootCanon = root.canonicalPath
                    val prefix = if (rootCanon.endsWith(File.separator)) rootCanon else rootCanon + File.separator
                    canonical.startsWith(prefix)
                } catch (_: IOException) {
                    false
                }
            }
            if (!allowed) {
                throw FileNotFoundException("Access denied outside allowed storage roots")
            }
            if (!file.exists() || !file.isFile) {
                throw FileNotFoundException("File not found")
            }
            file
        } catch (e: FileNotFoundException) {
            throw e
        } catch (_: IOException) {
            throw FileNotFoundException("Cannot resolve file")
        }
    }

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        return try {
            val file = resolveSafeFile(uri)
            val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
            MatrixCursor(cols, 1).apply {
                val row = arrayOfNulls<Any>(cols.size)
                for (i in cols.indices) {
                    row[i] = when (cols[i]) {
                        OpenableColumns.DISPLAY_NAME -> file.name
                        OpenableColumns.SIZE -> file.length()
                        else -> null
                    }
                }
                addRow(row)
            }
        } catch (_: FileNotFoundException) {
            null
        }
    }

    override fun getType(uri: Uri): String {
        return try {
            val file = resolveSafeFile(uri)
            FileClassifier.detectMime(FileClassifier.extractExtension(file.name))
        } catch (_: FileNotFoundException) {
            "application/octet-stream"
        }
    }

    @Throws(FileNotFoundException::class)
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val file = resolveSafeFile(uri)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("Read-only provider")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Read-only provider")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = throw UnsupportedOperationException("Read-only provider")
}
