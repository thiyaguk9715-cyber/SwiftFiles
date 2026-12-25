package com.swiftfiles.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.os.Environment
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer

data class MediaBucket(
    val id: String,
    val title: String,
    val subtitle: String,
    val files: List<FileItem>
) {
    val count: Int get() = files.size
    val totalBytes: Long get() = files.sumOf { it.size }
}

object MediaOrganizer {

    fun scanBuckets(
        favoritePaths: Set<String> = emptySet(),
        folderStyles: Map<String, FolderStyle> = emptyMap(),
        maxFilesPerBucket: Int = 250
    ): List<MediaBucket> {
        val ext = Environment.getExternalStorageDirectory() ?: return emptyList()
        val definitions = listOf(
            Triple(
                "screenshots",
                "Screenshots",
                listOf(
                    File(ext, "Pictures/Screenshots"),
                    File(ext, "DCIM/Screenshots")
                )
            ),
            Triple(
                "camera",
                "Camera",
                listOf(File(ext, "DCIM/Camera"))
            ),
            Triple(
                "recordings",
                "Recordings",
                listOf(
                    File(ext, "Movies/ScreenRecordings"),
                    File(ext, "Movies/ScreenRecorder"),
                    File(ext, "DCIM/ScreenRecorder"),
                    File(ext, "Pictures/ScreenRecordings"),
                    File(ext, "Recordings")
                )
            ),
            Triple(
                "whatsapp",
                "WhatsApp",
                listOf(
                    File(ext, "Android/media/com.whatsapp/WhatsApp/Media"),
                    File(ext, "WhatsApp/Media")
                )
            ),
            Triple(
                "telegram",
                "Telegram",
                listOf(
                    File(ext, "Android/media/org.telegram.messenger/Telegram"),
                    File(ext, "Telegram"),
                    File(ext, "Pictures/Telegram"),
                    File(ext, "Download/Telegram")
                )
            ),
            Triple(
                "downloads",
                "Downloads",
                listOf(File(ext, "Download"))
            )
        )

        return definitions.map { (id, title, dirs) ->
            val collected = mutableListOf<File>()
            val seen = mutableSetOf<String>()
            for (dir in dirs) {
                if (!dir.exists() || !dir.isDirectory) continue
                collectFilesShallowOrDeep(
                    root = dir,
                    out = collected,
                    seen = seen,
                    maxDepth = if (id == "whatsapp" || id == "telegram") 3 else 2,
                    limit = maxFilesPerBucket
                )
            }
            val sorted = collected
                .sortedByDescending { it.lastModified() }
                .take(maxFilesPerBucket)
                .map { FileItem.fromFile(it, favoritePaths, folderStyles) }
            val sub = when {
                sorted.isEmpty() -> "No accessible files found"
                else -> "${sorted.size} files • ${Formatters.formatSize(sorted.sumOf { it.size })}"
            }
            MediaBucket(id = id, title = title, subtitle = sub, files = sorted)
        }
    }

    private fun collectFilesShallowOrDeep(
        root: File,
        out: MutableList<File>,
        seen: MutableSet<String>,
        maxDepth: Int,
        limit: Int
    ) {
        val stack = ArrayDeque<Pair<File, Int>>()
        stack.addLast(root to 0)
        while (stack.isNotEmpty() && out.size < limit) {
            val (dir, depth) = stack.removeLast()
            val children = try {
                dir.listFiles()
            } catch (_: SecurityException) {
                null
            } ?: continue
            for (child in children) {
                if (out.size >= limit) break
                val name = child.name
                if (name.startsWith(".") || name == TrashManager.TRASH_DIR_NAME) continue
                if (child.isDirectory) {
                    if (depth < maxDepth && !name.equals("Sent", ignoreCase = false)) {
                        stack.addLast(child to (depth + 1))
                    }
                } else if (child.isFile && child.length() > 0L) {
                    if (seen.add(child.absolutePath)) out.add(child)
                }
            }
        }
    }
}

data class VideoInfo(
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val hasVideo: Boolean = false,
    val hasAudio: Boolean = false
)

object VideoTools {

    fun clampTrimWindow(startMs: Long, endMs: Long, durationMs: Long): Pair<Long, Long> {
        val safeDur = durationMs.coerceAtLeast(0L)
        if (safeDur == 0L) return 0L to 0L
        val safeStart = startMs.coerceIn(0L, safeDur)
        val safeEnd = endMs.coerceIn(safeStart, safeDur)
        return safeStart to safeEnd
    }

    fun readVideoInfo(file: File): VideoInfo {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val hasV = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            val hasA = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            VideoInfo(durationMs = dur, width = w, height = h, hasVideo = hasV, hasAudio = hasA)
        } catch (_: Exception) {
            VideoInfo()
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    @Throws(IOException::class)
    fun trimOrMuteVideo(
        src: File,
        outFile: File,
        startMs: Long,
        endMs: Long,
        muteAudio: Boolean,
        onProgress: ((String) -> Unit)? = null
    ): File {
        val info = readVideoInfo(src)
        val (safeStart, safeEnd) = clampTrimWindow(startMs, endMs, info.durationMs)
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        try {
            extractor.setDataSource(src.absolutePath)
            outFile.parentFile?.mkdirs()
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val trackMap = HashMap<Int, Int>()
            var maxBufferSize = 1024 * 1024
            var rotationDegrees = 0

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(src.absolutePath)
                rotationDegrees = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            } catch (_: Exception) {
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }

            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                val keep = mime.startsWith("video/") || (!muteAudio && mime.startsWith("audio/"))
                if (!keep) continue
                extractor.selectTrack(i)
                val outIdx = muxer.addTrack(format)
                trackMap[i] = outIdx
                if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                    maxBufferSize = maxOf(maxBufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                }
            }

            if (trackMap.isEmpty()) {
                throw IOException("No supported video/audio tracks found in file")
            }

            if (rotationDegrees != 0) muxer.setOrientationHint(rotationDegrees)
            muxer.start()
            started = true

            val startUs = safeStart * 1000L
            val endUs = if (safeEnd > safeStart) safeEnd * 1000L else Long.MAX_VALUE
            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            val buffer = ByteBuffer.allocate(maxBufferSize)
            val bufferInfo = MediaCodec.BufferInfo()
            var sampleCount = 0
            var anchorUs = -1L

            while (true) {
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) break

                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs > endUs) break

                val trackIdx = extractor.sampleTrackIndex
                val muxTrack = trackMap[trackIdx]
                if (muxTrack != null) {
                    if (anchorUs < 0L) anchorUs = sampleTimeUs
                    bufferInfo.presentationTimeUs = (sampleTimeUs - anchorUs).coerceAtLeast(0L)
                    bufferInfo.flags = extractor.sampleFlags
                    muxer.writeSampleData(muxTrack, buffer, bufferInfo)
                    sampleCount++
                    if (sampleCount % 80 == 0) {
                        onProgress?.invoke("Processed ${Formatters.formatDuration((sampleTimeUs / 1000L).coerceAtLeast(0L))}")
                    }
                }
                extractor.advance()
            }
            if (sampleCount == 0) {
                throw IOException("Selected trim range produced no video frames")
            }
            return outFile
        } catch (e: Exception) {
            if (outFile.exists()) outFile.delete()
            if (e is IOException) throw e
            throw IOException(e.message ?: "Video processing failed")
        } finally {
            try {
                if (started) muxer?.stop()
                muxer?.release()
            } catch (_: Exception) {
            }
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }
    }

    @Throws(IOException::class)
    fun extractAudio(
        src: File,
        outFile: File,
        onProgress: ((String) -> Unit)? = null
    ): File {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        try {
            extractor.setDataSource(src.absolutePath)
            var audioTrackIndex = -1
            var maxBufferSize = 256 * 1024
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxBufferSize = maxOf(maxBufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                    break
                }
            }
            if (audioTrackIndex < 0) {
                throw IOException("No audio track found in this video")
            }
            extractor.selectTrack(audioTrackIndex)
            outFile.parentFile?.mkdirs()
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxTrack = muxer.addTrack(extractor.getTrackFormat(audioTrackIndex))
            muxer.start()
            started = true

            val buffer = ByteBuffer.allocate(maxBufferSize)
            val info = MediaCodec.BufferInfo()
            var count = 0
            while (true) {
                info.offset = 0
                info.size = extractor.readSampleData(buffer, 0)
                if (info.size < 0) break
                info.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                info.flags = extractor.sampleFlags
                muxer.writeSampleData(muxTrack, buffer, info)
                count++
                if (count % 120 == 0) {
                    onProgress?.invoke("Extracted ${Formatters.formatDuration(info.presentationTimeUs / 1000L)}")
                }
                extractor.advance()
            }
            if (count == 0) throw IOException("Audio track is empty")
            return outFile
        } catch (e: Exception) {
            if (outFile.exists()) outFile.delete()
            if (e is IOException) throw e
            throw IOException(e.message ?: "Audio extraction failed")
        } finally {
            try {
                if (started) muxer?.stop()
                muxer?.release()
            } catch (_: Exception) {
            }
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }
    }
}

enum class ScanFilter(val label: String) {
    ORIGINAL("Original"),
    GRAYSCALE("Grayscale"),
    ENHANCED_BW("Crisp Doc")
}

object DocScanner {

    fun applyFilter(source: Bitmap, filter: ScanFilter): Bitmap {
        if (filter == ScanFilter.ORIGINAL) return source
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val matrix = when (filter) {
            ScanFilter.GRAYSCALE -> ColorMatrix().apply { setSaturation(0f) }
            ScanFilter.ENHANCED_BW -> {
                // High-contrast crisp document enhancement matrix
                val contrast = 1.65f
                val translate = (-0.5f * contrast + 0.5f) * 255f + 16f
                val gray = ColorMatrix().apply { setSaturation(0f) }
                val highContrast = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                ColorMatrix().apply {
                    setConcat(highContrast, gray)
                }
            }
            ScanFilter.ORIGINAL -> ColorMatrix()
        }
        paint.colorFilter = ColorMatrixColorFilter(matrix)
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    @Throws(IOException::class)
    fun exportScanPdf(
        pages: List<File>,
        filter: ScanFilter,
        outputPdf: File,
        onProgress: ((String) -> Unit)? = null
    ): File {
        if (pages.isEmpty()) throw IOException("Scan at least one page first")
        val doc = PdfDocument()
        try {
            pages.forEachIndexed { idx, file ->
                onProgress?.invoke("Enhancing page ${idx + 1}/${pages.size}")
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    throw IOException("Cannot read page: ${file.name}")
                }
                var sample = 1
                while (bounds.outWidth / sample > 2000 || bounds.outHeight / sample > 2000) sample *= 2
                val decoded = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                    ?: throw IOException("Cannot decode page: ${file.name}")
                val oriented = ImageTools.applyExifOrientation(file, decoded)
                val enhanced = applyFilter(oriented, filter)

                val pageInfo = PdfDocument.PageInfo.Builder(enhanced.width, enhanced.height, idx + 1).create()
                val page = doc.startPage(pageInfo)
                page.canvas.drawColor(Color.WHITE)
                page.canvas.drawBitmap(enhanced, 0f, 0f, null)
                doc.finishPage(page)

                if (enhanced !== oriented) enhanced.recycle()
                oriented.recycle()
            }
            outputPdf.parentFile?.mkdirs()
            FileOutputStream(outputPdf).use { doc.writeTo(it) }
            return outputPdf
        } finally {
            doc.close()
        }
    }
}
