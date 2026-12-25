package com.swiftfiles.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class ThumbLoader(context: Context) {
    private val appContext = context.applicationContext

    private val cache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024L) / 8L).toInt().coerceIn(8 * 1024, 32 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun getCached(key: String): Bitmap? = cache.get(key)

    suspend fun loadThumbnail(item: FileItem, targetSizePx: Int = 220): Bitmap? {
        val file = item.file ?: return null
        val key = "${file.absolutePath}:${file.lastModified()}:$targetSizePx"
        cache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            if (!file.exists()) return@withContext null
            val bitmap = when {
                item.isImage -> decodeSampledImage(file, targetSizePx)
                item.isVideo -> decodeVideoFrame(file, targetSizePx)
                item.isApk -> decodeApkIcon(file, targetSizePx)
                item.isPdf -> decodePdfFirstPage(file, targetSizePx)
                else -> null
            }
            if (bitmap != null) {
                cache.put(key, bitmap)
            }
            bitmap
        }
    }

    private fun decodeSampledImage(file: File, targetSize: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > targetSize * 2 || bounds.outHeight / sample > targetSize * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeVideoFrame(file: File, targetSize: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
                ?: return null
            scaleDown(frame, targetSize)
        } catch (_: Throwable) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun decodeApkIcon(file: File, targetSize: Int): Bitmap? {
        return try {
            val pm = appContext.packageManager
            val pkgInfo = pm.getPackageArchiveInfo(file.absolutePath, 0) ?: return null
            val appInfo = pkgInfo.applicationInfo ?: return null
            appInfo.sourceDir = file.absolutePath
            appInfo.publicSourceDir = file.absolutePath
            val drawable = pm.getApplicationIcon(appInfo)
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                scaleDown(drawable.bitmap, targetSize)
            } else {
                val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: targetSize
                val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: targetSize
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                scaleDown(bmp, targetSize)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodePdfFirstPage(file: File, targetSize: Int): Bitmap? {
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return null
                    renderer.openPage(0).use { page ->
                        val ratio = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val w = targetSize
                        val h = (targetSize * ratio).toInt().coerceIn(targetSize / 2, targetSize * 2)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun scaleDown(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, nw, nh, true)
    }

    fun clear() {
        cache.evictAll()
    }
}
