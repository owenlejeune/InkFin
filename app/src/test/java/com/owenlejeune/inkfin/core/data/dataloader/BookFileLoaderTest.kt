package com.owenlejeune.inkfin.core.data.dataloader

import com.owenlejeune.inkfin.core.client.DownloadedFileInfo
import com.owenlejeune.inkfin.core.client.JellyfinApiService
import com.owenlejeune.inkfin.core.data.model.BookContent
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookFileLoaderTest {

    @Test
    fun naturalSort_ordersNumericPagesCorrectly() {
        val raw = listOf("page_10.jpg", "page_2.jpg", "page_1.jpg", "page_20.jpg")
        val sorted = raw.sortedWith(BookFileLoader.NATURAL_SORT_COMPARATOR)
        assertEquals(listOf("page_1.jpg", "page_2.jpg", "page_10.jpg", "page_20.jpg"), sorted)
    }

    @Test
    fun getOrDownloadBookFile_reusesCachedFileWhenEtagMatches_andRedownloadsWhenEtagChanges() = runBlocking {
        val tempDir = Files.createTempDirectory("inkfin_loader_cache").toFile()
        try {
            val loader = BookFileLoader(tempDir)
            var downloadCount = 0

            val firstFile = loader.getOrDownloadBookFile(
                bookId = "book-123",
                etag = "etag-v1",
                extensionHint = "cbz"
            ) { dest ->
                downloadCount++
                writeSampleCbz(dest, listOf("01.jpg", "02.jpg"))
                DownloadedFileInfo(file = dest, suggestedFileName = "issue1.cbz")
            }
            assertEquals(1, downloadCount)
            assertTrue(firstFile.exists())

            val cachedFile = loader.getOrDownloadBookFile(
                bookId = "book-123",
                etag = "etag-v1",
                extensionHint = "cbz"
            ) { dest ->
                downloadCount++
                DownloadedFileInfo(file = dest)
            }
            assertEquals(1, downloadCount)
            assertEquals(firstFile.absolutePath, cachedFile.absolutePath)

            val redownloadedFile = loader.getOrDownloadBookFile(
                bookId = "book-123",
                etag = "etag-v2",
                extensionHint = "cbz"
            ) { dest ->
                downloadCount++
                writeSampleCbz(dest, listOf("01.jpg", "02.jpg", "03.jpg"))
                DownloadedFileInfo(file = dest)
            }
            assertEquals(2, downloadCount)
            assertTrue(redownloadedFile.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun writeSampleCbz(destination: File, imageNames: List<String>) {
        ZipOutputStream(destination.outputStream().buffered()).use { zip ->
            for (name in imageNames) {
                zip.putNextEntry(ZipEntry(name))
                zip.write("fake-image-bytes".toByteArray())
                zip.closeEntry()
            }
        }
    }
}
