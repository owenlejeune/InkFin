package com.owenlejeune.inkfin.core.data.loader

import com.owenlejeune.inkfin.core.domain.model.BookContent
import com.owenlejeune.inkfin.core.network.DownloadedFileInfo
import com.owenlejeune.inkfin.core.network.JellyfinApiService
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

            loader.getOrDownloadBookFile(
                bookId = "book-123",
                etag = "etag-v2",
                extensionHint = "cbz"
            ) { dest ->
                downloadCount++
                writeSampleCbz(dest, listOf("01.jpg", "02.jpg", "03.jpg"))
                DownloadedFileInfo(file = dest, suggestedFileName = "issue1.cbz")
            }
            assertEquals(2, downloadCount)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun loadBookContent_extractsCbzImagesInNaturalOrderIgnoringMetadata() = runBlocking {
        val tempDir = Files.createTempDirectory("inkfin_cbz_test").toFile()
        try {
            val loader = BookFileLoader(tempDir)
            val cbzFile = File(tempDir, "comic.cbz")
            ZipOutputStream(cbzFile.outputStream()).use { zos ->
                addEntry(zos, "ComicInfo.xml", "<ComicInfo><Title>Test</Title></ComicInfo>".toByteArray())
                addEntry(zos, "__MACOSX/.01.jpg", byteArrayOf(1, 2, 3))
                addEntry(zos, "ch1/page_10.jpg", byteArrayOf(10, 20, 30))
                addEntry(zos, "ch1/page_2.jpg", byteArrayOf(2, 4, 6))
            }

            val content = loader.loadBookContent("comic-1", cbzFile, "cbz")
            assertTrue(content is BookContent.ImagePages)
            val pages = (content as BookContent.ImagePages).pages
            assertEquals(2, pages.size)
            assertEquals(0, pages[0].pageIndex)
            assertEquals(1, pages[1].pageIndex)
            // First extracted file should correspond to page_2.jpg (bytes [2, 4, 6])
            val firstPageBytes = File(java.net.URI(pages[0].imageUrl)).readBytes()
            assertEquals(listOf<Byte>(2, 4, 6), firstPageBytes.toList())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun loadBookContent_extractsReflowableEpubChaptersInSpineOrder() = runBlocking {
        val tempDir = Files.createTempDirectory("inkfin_epub_test").toFile()
        try {
            val loader = BookFileLoader(tempDir)
            val epubFile = File(tempDir, "novel.epub")
            val longBody1 = "It was a bright cold day in April, and the clocks were striking thirteen. ".repeat(6)
            val longBody2 = "Winston Smith, his chin nuzzled into his breast in an effort to escape the vile wind. ".repeat(6)

            ZipOutputStream(epubFile.outputStream()).use { zos ->
                addEntry(
                    zos,
                    "META-INF/container.xml",
                    """
                    <?xml version="1.0"?>
                    <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                      <rootfiles>
                        <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
                      </rootfiles>
                    </container>
                    """.trimIndent().toByteArray()
                )
                addEntry(
                    zos,
                    "OEBPS/content.opf",
                    """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <package xmlns="http://www.idpf.org/2007/opf" version="3.0">
                      <manifest>
                        <item id="c2" href="text/ch2.xhtml" media-type="application/xhtml+xml"/>
                        <item id="c1" href="text/ch1.xhtml" media-type="application/xhtml+xml"/>
                      </manifest>
                      <spine>
                        <itemref idref="c1"/>
                        <itemref idref="c2"/>
                      </spine>
                    </package>
                    """.trimIndent().toByteArray()
                )
                addEntry(
                    zos,
                    "OEBPS/text/ch1.xhtml",
                    "<html><body><h1>Part One</h1><p>$longBody1</p></body></html>".toByteArray()
                )
                addEntry(
                    zos,
                    "OEBPS/text/ch2.xhtml",
                    "<html><body><h1>Part Two</h1><p>$longBody2</p></body></html>".toByteArray()
                )
            }

            val content = loader.loadBookContent("novel-1", epubFile, "epub")
            assertTrue(content is BookContent.ReflowableEpub)
            val chapters = (content as BookContent.ReflowableEpub).chapters
            assertEquals(2, chapters.size)
            assertEquals("Part One", chapters[0].title)
            assertEquals("Part Two", chapters[1].title)
            assertTrue(chapters[0].body.contains("striking thirteen"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun loadBookContent_extractsMangaEpubImagesInSpineOrder() = runBlocking {
        val tempDir = Files.createTempDirectory("inkfin_manga_epub_test").toFile()
        try {
            val loader = BookFileLoader(tempDir)
            val epubFile = File(tempDir, "manga.epub")

            ZipOutputStream(epubFile.outputStream()).use { zos ->
                addEntry(
                    zos,
                    "META-INF/container.xml",
                    """
                    <?xml version="1.0"?>
                    <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                      <rootfiles>
                        <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
                      </rootfiles>
                    </container>
                    """.trimIndent().toByteArray()
                )
                addEntry(
                    zos,
                    "OEBPS/content.opf",
                    """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <package xmlns="http://www.idpf.org/2007/opf" version="3.0">
                      <manifest>
                        <item id="p1" href="xhtml/p1.xhtml" media-type="application/xhtml+xml"/>
                        <item id="p2" href="xhtml/p2.xhtml" media-type="application/xhtml+xml"/>
                        <item id="i1" href="images/img_b.jpg" media-type="image/jpeg"/>
                        <item id="i2" href="images/img_a.jpg" media-type="image/jpeg"/>
                      </manifest>
                      <spine>
                        <itemref idref="p1"/>
                        <itemref idref="p2"/>
                      </spine>
                    </package>
                    """.trimIndent().toByteArray()
                )
                addEntry(
                    zos,
                    "OEBPS/xhtml/p1.xhtml",
                    """<html><body><img src="../images/img_b.jpg"/></body></html>""".toByteArray()
                )
                addEntry(
                    zos,
                    "OEBPS/xhtml/p2.xhtml",
                    """<html><body><img src="../images/img_a.jpg"/></body></html>""".toByteArray()
                )
                addEntry(zos, "OEBPS/images/img_b.jpg", byteArrayOf(9, 9, 9))
                addEntry(zos, "OEBPS/images/img_a.jpg", byteArrayOf(1, 1, 1))
            }

            val content = loader.loadBookContent("manga-1", epubFile, "epub")
            assertTrue(content is BookContent.ImagePages)
            val pages = (content as BookContent.ImagePages).pages
            assertEquals(2, pages.size)
            // Spine order has p1 (img_b.jpg = [9,9,9]) before p2 (img_a.jpg = [1,1,1])
            val firstBytes = File(java.net.URI(pages[0].imageUrl)).readBytes()
            assertEquals(listOf<Byte>(9, 9, 9), firstBytes.toList())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun parseContentDisposition_extractsQuotedAndUtf8Filenames() {
        assertEquals(
            "Watchmen #1.cbz",
            JellyfinApiService.parseFileNameFromContentDisposition("""attachment; filename="Watchmen #1.cbz"""")
        )
        assertEquals(
            "Dune Messiah.epub",
            JellyfinApiService.parseFileNameFromContentDisposition("""attachment; filename*=UTF-8''Dune%20Messiah.epub""")
        )
    }

    private fun writeSampleCbz(dest: File, names: List<String>) {
        ZipOutputStream(dest.outputStream()).use { zos ->
            names.forEachIndexed { idx, name ->
                addEntry(zos, name, byteArrayOf(idx.toByte(), 1, 2))
            }
        }
    }

    private fun addEntry(zos: ZipOutputStream, name: String, data: ByteArray) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(data)
        zos.closeEntry()
    }
}
