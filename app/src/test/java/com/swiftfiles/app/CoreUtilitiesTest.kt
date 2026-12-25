package com.swiftfiles.app

import com.swiftfiles.app.data.DuplicateFinder
import com.swiftfiles.app.data.FileCategory
import com.swiftfiles.app.data.FileClassifier
import com.swiftfiles.app.data.FileOps
import com.swiftfiles.app.data.Formatters
import com.swiftfiles.app.data.ZipUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CoreUtilitiesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun classifierDetectsCategoriesAndExtensions() {
        assertEquals("jpg", FileClassifier.extractExtension("vacation.JPG"))
        assertEquals("", FileClassifier.extractExtension(".hidden"))
        assertEquals(FileCategory.IMAGES, FileClassifier.detectCategory("png", "image/png"))
        assertEquals(FileCategory.VIDEOS, FileClassifier.detectCategory("mkv", "video/x-matroska"))
        assertEquals(FileCategory.AUDIO, FileClassifier.detectCategory("flac", "audio/flac"))
        assertEquals(FileCategory.DOCUMENTS, FileClassifier.detectCategory("pdf", "application/pdf"))
        assertEquals(FileCategory.ARCHIVES, FileClassifier.detectCategory("zip", "application/zip"))
        assertEquals(FileCategory.APKS, FileClassifier.detectCategory("apk", "application/vnd.android.package-archive"))
        assertTrue(FileClassifier.isTextPreviewable("kt", "text/plain", false))
        assertFalse(FileClassifier.isTextPreviewable("kt", "text/plain", true))
    }

    @Test
    fun formattersProduceExpectedUnits() {
        assertEquals("0 B", Formatters.formatSize(0L))
        assertEquals("512 B", Formatters.formatSize(512L))
        assertEquals("1.5 KB", Formatters.formatSize(1536L))
        assertEquals("2.0 MB", Formatters.formatSize(2L * 1024L * 1024L))
        assertEquals("01:05", Formatters.formatDuration(65_000L))
        assertEquals("1:01:01", Formatters.formatDuration(3_661_000L))
    }

    @Test
    fun fileOpsValidationAndUniqueTarget() {
        assertTrue(FileOps.isValidName("notes.txt"))
        assertFalse(FileOps.isValidName(""))
        assertFalse(FileOps.isValidName(".."))
        assertFalse(FileOps.isValidName("dir/file"))
        assertFalse(FileOps.isValidName("a\\b"))

        val root = tempFolder.newFolder("ops")
        val f1 = FileOps.createTextFile(root, "report.txt", "hello")
        assertTrue(f1.exists())
        val unique = FileOps.uniqueTarget(root, "report.txt")
        assertEquals("report (1).txt", unique.name)
    }

    @Test
    fun fileOpsCopyMoveRenameAndGuards() {
        val root = tempFolder.newFolder("cmr")
        val srcDir = FileOps.createFolder(root, "source")
        val file = FileOps.createTextFile(srcDir, "a.txt", "SwiftFiles")
        val destDir = FileOps.createFolder(root, "dest")

        assertTrue(FileOps.isSameOrSubpath(root, srcDir))
        assertFalse(FileOps.isSameOrSubpath(srcDir, destDir))

        val copied = FileOps.copy(file, destDir)
        assertTrue(copied.exists())
        assertEquals("SwiftFiles", copied.readText())
        assertEquals(10L, FileOps.computeSize(srcDir))
        assertEquals(1, FileOps.countFiles(srcDir))

        val renamed = FileOps.rename(copied, "b.txt")
        assertEquals("b.txt", renamed.name)

        val moved = FileOps.move(renamed, srcDir)
        assertTrue(moved.exists())
        assertFalse(renamed.exists())
        assertEquals(2, FileOps.countFiles(srcDir))

        assertTrue(FileOps.deleteRecursive(srcDir))
        assertFalse(srcDir.exists())
    }

    @Test
    fun zipCompressListExtractRoundTrip() {
        val root = tempFolder.newFolder("zip")
        val srcDir = FileOps.createFolder(root, "bundle")
        FileOps.createTextFile(srcDir, "one.txt", "alpha")
        val sub = FileOps.createFolder(srcDir, "sub")
        FileOps.createTextFile(sub, "two.txt", "beta")

        val zipFile = File(root, "bundle.zip")
        ZipUtil.compress(listOf(srcDir), zipFile)
        assertTrue(zipFile.exists() && zipFile.length() > 0L)

        val entries = ZipUtil.listEntries(zipFile)
        assertTrue(entries.any { it.name.endsWith("one.txt") })
        assertTrue(entries.any { it.name.endsWith("two.txt") })

        val outDir = File(root, "extracted")
        ZipUtil.extract(zipFile, outDir)
        assertEquals("alpha", File(outDir, "bundle/one.txt").readText())
        assertEquals("beta", File(outDir, "bundle/sub/two.txt").readText())
    }

    @Test
    fun zipExtractBlocksZipSlipAttack() {
        val root = tempFolder.newFolder("zipslip")
        val maliciousZip = File(root, "evil.zip")
        ZipOutputStream(FileOutputStream(maliciousZip)).use { zos ->
            zos.putNextEntry(ZipEntry("../../outside.txt"))
            zos.write("bad".toByteArray())
            zos.closeEntry()
        }
        val destDir = FileOps.createFolder(root, "safe")
        try {
            ZipUtil.extract(maliciousZip, destDir)
            fail("Expected Zip-Slip IOException")
        } catch (expected: IOException) {
            assertTrue(expected.message.orEmpty().contains("Blocked unsafe zip entry"))
        }
    }

    @Test
    fun duplicateFinderGroupsOnlyIdenticalContent() {
        val root = tempFolder.newFolder("dups")
        FileOps.createTextFile(root, "orig.txt", "identical payload content 12345")
        val sub = FileOps.createFolder(root, "nested")
        FileOps.createTextFile(sub, "copy.txt", "identical payload content 12345")
        FileOps.createTextFile(root, "diff.txt", "different payload content 99999")
        val trash = FileOps.createFolder(root, ".SwiftFilesTrash")
        FileOps.createTextFile(trash, "ignored.txt", "identical payload content 12345")

        val groups = DuplicateFinder.findDuplicates(root, minSizeBytes = 1L)
        assertEquals(1, groups.size)
        assertEquals(2, groups[0].files.size)
        assertEquals("identical payload content 12345".length.toLong(), groups[0].wastedBytes)
    }

    @Test
    fun pdfPageRangeParserHandlesRangesAndDuplicates() {
        assertEquals(listOf(1, 2, 3, 5, 7, 8), com.swiftfiles.app.data.PdfTools.parsePageRanges("1-3, 5, 7-8, 2"))
        assertTrue(com.swiftfiles.app.data.PdfTools.parsePageRanges("abc, -2, 0").isEmpty())
    }

    @Test
    fun videoTrimWindowClampBoundsProperly() {
        assertEquals(2000L to 8000L, com.swiftfiles.app.data.VideoTools.clampTrimWindow(2000L, 8000L, 10_000L))
        assertEquals(0L to 10_000L, com.swiftfiles.app.data.VideoTools.clampTrimWindow(-500L, 15_000L, 10_000L))
        assertEquals(5000L to 5000L, com.swiftfiles.app.data.VideoTools.clampTrimWindow(5000L, 1000L, 10_000L))
        assertEquals(0L to 0L, com.swiftfiles.app.data.VideoTools.clampTrimWindow(100L, 500L, 0L))
    }
}
