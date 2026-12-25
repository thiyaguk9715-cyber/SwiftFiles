package com.swiftfiles.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

data class FolderStyle(
    val colorKey: String = "default",
    val iconKey: String = "folder"
)

data class ExifMetadata(
    val dimensions: String = "",
    val dateTaken: String = "",
    val camera: String = "",
    val aperture: String = "",
    val exposure: String = "",
    val iso: String = "",
    val focalLength: String = "",
    val orientation: String = "",
    val hasGps: Boolean = false
) {
    val isEmpty: Boolean
        get() = dimensions.isEmpty() && dateTaken.isEmpty() && camera.isEmpty() &&
            aperture.isEmpty() && exposure.isEmpty() && iso.isEmpty() && focalLength.isEmpty() && !hasGps
}

enum class ImageOutputFormat(val label: String, val ext: String, val compressFormat: Bitmap.CompressFormat) {
    JPEG("JPG", "jpg", Bitmap.CompressFormat.JPEG),
    PNG("PNG", "png", Bitmap.CompressFormat.PNG),
    WEBP(
        "WEBP",
        "webp",
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY
        else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
    )
}

data class InstalledAppItem(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val sourceApkPath: String,
    val apkSize: Long,
    val isSystemApp: Boolean
)

data class CleanerScanResult(
    val emptyFolders: List<FileItem> = emptyList(),
    val tempFiles: List<FileItem> = emptyList()
) {
    val totalCount: Int get() = emptyFolders.size + tempFiles.size
    val totalBytes: Long get() = tempFiles.sumOf { it.size }
}

object PdfTools {

    fun getPageCount(pdfFile: File): Int {
        return try {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { it.pageCount }
            }
        } catch (_: Exception) {
            0
        }
    }

    /**
     * Converts one or more images into a clean A4-proportioned or fit-to-image PDF.
     */
    @Throws(IOException::class)
    fun imagesToPdf(
        images: List<File>,
        outputPdf: File,
        onProgress: ((String) -> Unit)? = null
    ): File {
        if (images.isEmpty()) throw IOException("No images selected")
        val doc = PdfDocument()
        try {
            images.forEachIndexed { index, file ->
                onProgress?.invoke("Adding ${file.name} (${index + 1}/${images.size})")
                val bmp = decodeScaledBitmap(file, maxDim = 1800)
                    ?: throw IOException("Cannot read image: ${file.name}")
                val pageInfo = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, index + 1).create()
                val page = doc.startPage(pageInfo)
                page.canvas.drawColor(Color.WHITE)
                page.canvas.drawBitmap(bmp, 0f, 0f, null)
                doc.finishPage(page)
                bmp.recycle()
            }
            outputPdf.parentFile?.mkdirs()
            FileOutputStream(outputPdf).use { doc.writeTo(it) }
            return outputPdf
        } finally {
            doc.close()
        }
    }

    /**
     * Merges multiple PDF files by rendering each page into a single new PDF document.
     */
    @Throws(IOException::class)
    fun mergePdfs(
        pdfFiles: List<File>,
        outputPdf: File,
        onProgress: ((String) -> Unit)? = null
    ): File {
        if (pdfFiles.size < 2) throw IOException("Select at least 2 PDF files to merge")
        val outDoc = PdfDocument()
        var outPageNum = 1
        try {
            for (pdf in pdfFiles) {
                ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        for (i in 0 until renderer.pageCount) {
                            onProgress?.invoke("${pdf.name} • page ${i + 1}/${renderer.pageCount}")
                            renderer.openPage(i).use { page ->
                                val scale = 2
                                val w = (page.width * scale).coerceIn(300, 2400)
                                val h = (page.height * scale).coerceIn(300, 3200)
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                val outPage = outDoc.startPage(
                                    PdfDocument.PageInfo.Builder(w, h, outPageNum++).create()
                                )
                                outPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                                outDoc.finishPage(outPage)
                                bmp.recycle()
                            }
                        }
                    }
                }
            }
            outputPdf.parentFile?.mkdirs()
            FileOutputStream(outputPdf).use { outDoc.writeTo(it) }
            return outputPdf
        } finally {
            outDoc.close()
        }
    }

    /**
     * Extracts a 1-indexed inclusive page range (or single page) into a new PDF.
     */
    @Throws(IOException::class)
    fun extractPages(
        pdfFile: File,
        pageNumbers1Based: List<Int>,
        outputPdf: File,
        onProgress: ((String) -> Unit)? = null
    ): File {
        if (pageNumbers1Based.isEmpty()) throw IOException("Specify at least one page")
        val outDoc = PdfDocument()
        var outPageNum = 1
        try {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val validPages = pageNumbers1Based.filter { it in 1..renderer.pageCount }.distinct()
                    if (validPages.isEmpty()) throw IOException("No valid pages in range 1–${renderer.pageCount}")
                    for (pNum in validPages) {
                        onProgress?.invoke("Extracting page $pNum...")
                        renderer.openPage(pNum - 1).use { page ->
                            val scale = 2
                            val w = (page.width * scale).coerceIn(300, 2400)
                            val h = (page.height * scale).coerceIn(300, 3200)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val outPage = outDoc.startPage(
                                PdfDocument.PageInfo.Builder(w, h, outPageNum++).create()
                            )
                            outPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                            outDoc.finishPage(outPage)
                            bmp.recycle()
                        }
                    }
                }
            }
            outputPdf.parentFile?.mkdirs()
            FileOutputStream(outputPdf).use { outDoc.writeTo(it) }
            return outputPdf
        } finally {
            outDoc.close()
        }
    }

    /**
     * Parses page range strings like "1-3, 5, 7-9" into sorted unique 1-based page numbers.
     */
    fun parsePageRanges(input: String): List<Int> {
        val result = mutableSetOf<Int>()
        for (part in input.split(",", " ")) {
            val token = part.trim()
            if (token.isEmpty()) continue
            if (token.contains("-")) {
                val bounds = token.split("-")
                if (bounds.size == 2) {
                    val start = bounds[0].trim().toIntOrNull()
                    val end = bounds[1].trim().toIntOrNull()
                    if (start != null && end != null && start > 0 && end >= start) {
                        for (p in start..minOf(end, start + 500)) result.add(p)
                    }
                }
            } else {
                token.toIntOrNull()?.takeIf { it > 0 }?.let { result.add(it) }
            }
        }
        return result.sorted()
    }

    private fun decodeScaledBitmap(file: File, maxDim: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
                sample *= 2
            }
            val raw = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: return null
            val rotated = ImageTools.applyExifOrientation(file, raw)
            if (maxOf(rotated.width, rotated.height) > maxDim) {
                val ratio = maxDim.toFloat() / maxOf(rotated.width, rotated.height).toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    rotated,
                    (rotated.width * ratio).toInt().coerceAtLeast(1),
                    (rotated.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== rotated) rotated.recycle()
                scaled
            } else {
                rotated
            }
        } catch (_: Throwable) {
            null
        }
    }
}

object ImageTools {

    fun readExifMetadata(file: File): ExifMetadata {
        return try {
            val exif = ExifInterface(file.absolutePath)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val w = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, bounds.outWidth).takeIf { it > 0 } ?: bounds.outWidth
            val h = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, bounds.outHeight).takeIf { it > 0 } ?: bounds.outHeight
            val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
            val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
            val camera = listOf(make, model).filter { it.isNotEmpty() }.joinToString(" ")
            val fNum = exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { "ƒ/$it" }.orEmpty()
            val exp = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.toDoubleOrNull()?.let { sec ->
                if (sec < 1.0 && sec > 0.0) "1/${(1.0 / sec).toInt()}s" else "${sec}s"
            }.orEmpty()
            val iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)?.let { "ISO $it" }.orEmpty()
            val focal = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0).takeIf { it > 0 }?.let {
                String.format(Locale.ROOT, "%.1f mm", it)
            }.orEmpty()
            val date = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                ?: ""
            val hasGps = exif.latLong != null

            ExifMetadata(
                dimensions = if (w > 0 && h > 0) "${w} × ${h} px" else "",
                dateTaken = date,
                camera = camera,
                aperture = fNum,
                exposure = exp,
                iso = iso,
                focalLength = focal,
                hasGps = hasGps
            )
        } catch (_: Exception) {
            ExifMetadata()
        }
    }

    fun applyExifOrientation(file: File, src: Bitmap): Bitmap {
        return try {
            val exif = ExifInterface(file.absolutePath)
            val orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
                else -> return src
            }
            val transformed = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
            if (transformed !== src) src.recycle()
            transformed
        } catch (_: Exception) {
            src
        }
    }

    @Throws(IOException::class)
    fun processImage(
        srcFile: File,
        outputDir: File,
        format: ImageOutputFormat,
        quality: Int,
        maxDimensionPx: Int,
        cropSquare: Boolean
    ): File {
        val raw = BitmapFactory.decodeFile(srcFile.absolutePath)
            ?: throw IOException("Could not decode image")
        var working = applyExifOrientation(srcFile, raw)

        if (cropSquare && working.width != working.height) {
            val side = minOf(working.width, working.height)
            val x = (working.width - side) / 2
            val y = (working.height - side) / 2
            val cropped = Bitmap.createBitmap(working, x, y, side, side)
            if (cropped !== working) working.recycle()
            working = cropped
        }

        if (maxDimensionPx > 0 && maxOf(working.width, working.height) > maxDimensionPx) {
            val ratio = maxDimensionPx.toFloat() / maxOf(working.width, working.height).toFloat()
            val nw = (working.width * ratio).toInt().coerceAtLeast(1)
            val nh = (working.height * ratio).toInt().coerceAtLeast(1)
            val resized = Bitmap.createScaledBitmap(working, nw, nh, true)
            if (resized !== working) working.recycle()
            working = resized
        }

        if (!outputDir.exists()) outputDir.mkdirs()
        val baseName = srcFile.nameWithoutExtension.ifEmpty { "image" }
        val suffix = buildString {
            if (cropSquare) append("_sq")
            append("_swift")
        }
        val target = FileOps.uniqueTarget(outputDir, "$baseName$suffix.${format.ext}")
        try {
            FileOutputStream(target).use { out ->
                val ok = working.compress(format.compressFormat, quality.coerceIn(10, 100), out)
                if (!ok) throw IOException("Compression failed")
                out.flush()
            }
            return target
        } finally {
            working.recycle()
        }
    }
}

object ApkExtractor {

    fun listInstalledApps(context: Context, includeSystem: Boolean = false): List<InstalledAppItem> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val packages = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
                    .mapNotNull { it.activityInfo?.applicationInfo }
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0).mapNotNull { it.activityInfo?.applicationInfo }
            }
        } catch (_: Exception) {
            emptyList()
        }

        return packages
            .distinctBy { it.packageName }
            .filter { info ->
                val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                includeSystem || !isSys
            }
            .mapNotNull { info ->
                val src = info.sourceDir ?: return@mapNotNull null
                val f = File(src)
                val pkgInfo = try {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(info.packageName, 0)
                } catch (_: Exception) {
                    null
                }
                val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                InstalledAppItem(
                    appName = pm.getApplicationLabel(info).toString().ifEmpty { info.packageName },
                    packageName = info.packageName,
                    versionName = pkgInfo?.versionName ?: "—",
                    sourceApkPath = src,
                    apkSize = if (f.exists()) f.length() else 0L,
                    isSystemApp = isSys
                )
            }
            .sortedBy { it.appName.lowercase(Locale.ROOT) }
    }

    @Throws(IOException::class)
    fun extractApk(app: InstalledAppItem, destDir: File): File {
        val src = File(app.sourceApkPath)
        if (!src.exists()) throw IOException("Source APK unavailable")
        if (!destDir.exists() && !destDir.mkdirs()) throw IOException("Cannot create backup folder")
        val safeName = app.appName.replace(Regex("[^a-zA-Z0-9._-]+"), "_").trim('_').ifEmpty { app.packageName }
        val fileName = "${safeName}_v${app.versionName}.apk"
        val target = FileOps.uniqueTarget(destDir, fileName)
        FileOps.copyFileStream(src, target)
        return target
    }
}

object JunkCleaner {
    private val tempExts = setOf("tmp", "temp", "log", "bak", "old", "chk", "dmp")

    fun scan(
        root: File,
        cancelled: AtomicBoolean = AtomicBoolean(false),
        onProgress: ((String) -> Unit)? = null
    ): CleanerScanResult {
        val emptyFolders = mutableListOf<File>()
        val tempFiles = mutableListOf<File>()
        val skipDirNames = setOf(TrashManager.TRASH_DIR_NAME, "Android", ".thumbnails")
        val stack = ArrayDeque<File>()
        stack.addLast(root)

        while (stack.isNotEmpty() && !cancelled.get()) {
            val dir = stack.removeLast()
            val children = try {
                dir.listFiles()
            } catch (_: SecurityException) {
                null
            } ?: continue

            if (dir != root && children.isEmpty()) {
                emptyFolders.add(dir)
                continue
            }

            for (child in children) {
                if (cancelled.get()) break
                val name = child.name
                if (child.isDirectory) {
                    if (name in skipDirNames) continue
                    onProgress?.invoke(name)
                    stack.addLast(child)
                } else {
                    val ext = FileClassifier.extractExtension(name)
                    if (ext in tempExts || name.endsWith(".tmp", ignoreCase = true) || name.startsWith("~$")) {
                        tempFiles.add(child)
                    }
                }
            }
        }

        return CleanerScanResult(
            emptyFolders = emptyFolders.sortedBy { it.name.lowercase(Locale.ROOT) }.map { FileItem.fromFile(it) },
            tempFiles = tempFiles.sortedByDescending { it.length() }.map { FileItem.fromFile(it) }
        )
    }
}
