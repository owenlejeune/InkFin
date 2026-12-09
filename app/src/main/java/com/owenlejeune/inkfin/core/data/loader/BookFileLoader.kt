package com.owenlejeune.inkfin.core.data.loader

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.owenlejeune.inkfin.core.domain.model.BookContent
import com.owenlejeune.inkfin.core.domain.model.ComicPage
import com.owenlejeune.inkfin.core.domain.model.EpubChapter
import com.owenlejeune.inkfin.core.network.DownloadedFileInfo
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import org.xml.sax.InputSource

class BookFileLoader(
    private val cacheRootDir: File
) {
    companion object {
        val IMAGE_EXTENSIONS = setOf(
            "jpg", "jpeg", "jpe", "jif", "jfif", "jfi",
            "png", "webp", "gif", "bmp", "dib", "avif"
        )

        private const val ETAG_FILE_NAME = ".etag"
        private const val SOURCE_PREFIX = "source"
        private const val PAGES_DIR_NAME = "pages"
        private const val PDF_MAX_DIMENSION = 1600

        /**
         * Natural alphanumeric comparator so `page_2.jpg` sorts before `page_10.jpg`.
         */
        val NATURAL_SORT_COMPARATOR = Comparator<String> { a, b ->
            compareNatural(a, b)
        }

        internal fun compareNatural(a: String, b: String): Int {
            var ia = 0
            var ib = 0
            val na = a.length
            val nb = b.length

            while (ia < na && ib < nb) {
                val ca = a[ia]
                val cb = b[ib]

                if (ca.isDigit() && cb.isDigit()) {
                    var za = ia
                    while (za < na && a[za] == '0') za++
                    var zb = ib
                    while (zb < nb && b[zb] == '0') zb++

                    var ea = za
                    while (ea < na && a[ea].isDigit()) ea++
                    var eb = zb
                    while (eb < nb && b[eb].isDigit()) eb++

                    val lenA = ea - za
                    val lenB = eb - zb
                    if (lenA != lenB) return lenA.compareTo(lenB)

                    for (k in 0 until lenA) {
                        val diff = a[za + k].compareTo(b[zb + k])
                        if (diff != 0) return diff
                    }

                    val rawLenA = ea - ia
                    val rawLenB = eb - ib
                    if (rawLenA != rawLenB) return rawLenA.compareTo(rawLenB)

                    ia = ea
                    ib = eb
                } else {
                    val lca = ca.lowercaseChar()
                    val lcb = cb.lowercaseChar()
                    if (lca != lcb) return lca.compareTo(lcb)
                    ia++
                    ib++
                }
            }
            return (na - ia).compareTo(nb - ib)
        }
    }

    suspend fun getOrDownloadBookFile(
        bookId: String,
        etag: String?,
        extensionHint: String?,
        downloadBlock: suspend (destination: File) -> DownloadedFileInfo
    ): File = withContext(Dispatchers.IO) {
        val safeBookDir = File(cacheRootDir, sanitizeSegment(bookId)).apply { mkdirs() }
        val etagFile = File(safeBookDir, ETAG_FILE_NAME)
        val cachedEtag = if (etagFile.exists()) etagFile.readText().trim() else null

        val existingSource = safeBookDir.listFiles()?.firstOrNull { file ->
            file.isFile && file.name.startsWith("$SOURCE_PREFIX.") && !file.name.endsWith(".part") && file.length() > 0L
        }

        val isCacheValid = existingSource != null && (etag.isNullOrBlank() || cachedEtag == etag)
        if (isCacheValid) {
            return@withContext existingSource
        }

        // Clean stale extracted pages and old source files before downloading new version
        File(safeBookDir, PAGES_DIR_NAME).deleteRecursively()
        safeBookDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("$SOURCE_PREFIX.")) file.delete()
        }

        val tempTarget = File(safeBookDir, "$SOURCE_PREFIX.bin")
        val downloadedInfo = downloadBlock(tempTarget)

        val resolvedExt = resolveExtension(
            file = downloadedInfo.file,
            extensionHint = extensionHint,
            suggestedFileName = downloadedInfo.suggestedFileName,
            contentType = downloadedInfo.contentType
        )
        val finalFile = File(safeBookDir, "$SOURCE_PREFIX.$resolvedExt")
        if (downloadedInfo.file.absolutePath != finalFile.absolutePath) {
            if (finalFile.exists()) finalFile.delete()
            if (!downloadedInfo.file.renameTo(finalFile)) {
                downloadedInfo.file.copyTo(finalFile, overwrite = true)
                downloadedInfo.file.delete()
            }
        }
        if (!etag.isNullOrBlank()) {
            etagFile.writeText(etag)
        }
        finalFile
    }

    suspend fun loadBookContent(
        bookId: String,
        bookFile: File,
        extensionHint: String? = null
    ): BookContent = withContext(Dispatchers.IO) {
        if (!bookFile.exists() || bookFile.length() == 0L) {
            throw IOException("Downloaded book file is empty or missing")
        }

        val safeBookDir = File(cacheRootDir, sanitizeSegment(bookId)).apply { mkdirs() }
        val pagesDir = File(safeBookDir, PAGES_DIR_NAME).apply { mkdirs() }

        val magic = readMagicHeader(bookFile)
        val ext = extensionHint?.trim()?.trimStart('.')?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotEmpty() }
            ?: bookFile.extension.lowercase(Locale.ROOT)

        when {
            isPdfHeader(magic) || ext == "pdf" -> extractPdfPages(bookFile, pagesDir)
            isRarHeader(magic) -> {
                throw UnsupportedOperationException(
                    "Native RAR/CBR archive cannot be extracted directly on Android. Convert the archive to CBZ/ZIP or PDF on your Jellyfin server."
                )
            }
            isZipHeader(magic) || ext in setOf("cbz", "zip", "epub", "cbr") -> {
                ZipFile(bookFile).use { zip ->
                    val isEpub = ext == "epub" || zip.getEntry("META-INF/container.xml") != null
                    if (isEpub) {
                        extractEpubContent(zip, pagesDir)
                    } else {
                        extractZipComicPages(zip, pagesDir)
                    }
                }
            }
            else -> {
                throw UnsupportedOperationException("Unsupported book file format: .$ext")
            }
        }
    }

    internal fun extractZipComicPages(zip: ZipFile, pagesDir: File): BookContent.ImagePages {
        val canonicalPagesRoot = pagesDir.canonicalPath + File.separator

        val imageEntries = zip.entries().asSequence()
            .filter { entry ->
                !entry.isDirectory &&
                    !entry.name.startsWith("__MACOSX/") &&
                    !entry.name.substringAfterLast('/').startsWith(".") &&
                    entry.name.substringAfterLast('.', "").lowercase(Locale.ROOT) in IMAGE_EXTENSIONS
            }
            .sortedWith { a, b -> NATURAL_SORT_COMPARATOR.compare(a.name, b.name) }
            .toList()

        if (imageEntries.isEmpty()) {
            throw IOException("No image pages found inside archive")
        }

        val pages = imageEntries.mapIndexed { index, entry ->
            val ext = entry.name.substringAfterLast('.', "jpg").lowercase(Locale.ROOT)
            val outFile = File(pagesDir, String.format(Locale.US, "page_%05d.%s", index, ext))
            if (!outFile.canonicalPath.startsWith(canonicalPagesRoot)) {
                throw SecurityException("Blocked unsafe archive entry path: ${entry.name}")
            }
            if (!outFile.exists() || outFile.length() == 0L) {
                zip.getInputStream(entry).use { input ->
                    outFile.outputStream().buffered().use { output ->
                        input.copyTo(output)
                    }
                }
            }
            ComicPage(
                pageIndex = index,
                imageUrl = outFile.toURI().toString()
            )
        }
        return BookContent.ImagePages(pages)
    }

    private fun extractPdfPages(pdfFile: File, pagesDir: File): BookContent.ImagePages {
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val pageCount = renderer.pageCount
                if (pageCount <= 0) {
                    throw IOException("PDF document contains no pages")
                }

                val pages = (0 until pageCount).map { index ->
                    val outFile = File(pagesDir, String.format(Locale.US, "page_%05d.jpg", index))
                    if (!outFile.exists() || outFile.length() == 0L) {
                        renderer.openPage(index).use { page ->
                            val maxSide = maxOf(page.width, page.height).coerceAtLeast(1)
                            val scale = (PDF_MAX_DIMENSION.toFloat() / maxSide.toFloat()).coerceIn(1f, 2.5f)
                            val targetWidth = (page.width * scale).toInt().coerceAtLeast(1)
                            val targetHeight = (page.height * scale).toInt().coerceAtLeast(1)

                            val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                            try {
                                val canvas = Canvas(bitmap)
                                canvas.drawColor(Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                outFile.outputStream().buffered().use { out ->
                                    bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                                }
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                    ComicPage(
                        pageIndex = index,
                        imageUrl = outFile.toURI().toString()
                    )
                }
                return BookContent.ImagePages(pages)
            }
        }
    }

    internal fun extractEpubContent(zip: ZipFile, pagesDir: File): BookContent {
        val opfPath = findEpubOpfPath(zip)
        if (opfPath == null) {
            // Fallback: if archive has images, treat as image archive
            return extractZipComicPages(zip, pagesDir)
        }

        val opfEntry = zip.getEntry(opfPath) ?: return extractZipComicPages(zip, pagesDir)
        val opfDir = if (opfPath.contains('/')) opfPath.substringBeforeLast('/') + "/" else ""
        val opfDoc = parseXmlSafe(zip.getInputStream(opfEntry).bufferedReader(Charsets.UTF_8).readText())
            ?: return extractZipComicPages(zip, pagesDir)

        data class ManifestItem(val id: String, val href: String, val mediaType: String)

        val manifestMap = mutableMapOf<String, ManifestItem>()
        val itemNodes = opfDoc.getElementsByTagNameNS("*", "item")
            .takeIf { it.length > 0 } ?: opfDoc.getElementsByTagName("item")
        for (i in 0 until itemNodes.length) {
            val el = itemNodes.item(i) as? Element ?: continue
            val id = el.getAttribute("id")
            val href = el.getAttribute("href")
            val mediaType = el.getAttribute("media-type")
            if (id.isNotBlank() && href.isNotBlank()) {
                manifestMap[id] = ManifestItem(
                    id = id,
                    href = resolveZipRelativePath(opfDir, decodeUrlPath(href.substringBefore('#'))),
                    mediaType = mediaType
                )
            }
        }

        val spineEntries = mutableListOf<ManifestItem>()
        val itemRefNodes = opfDoc.getElementsByTagNameNS("*", "itemref")
            .takeIf { it.length > 0 } ?: opfDoc.getElementsByTagName("itemref")
        for (i in 0 until itemRefNodes.length) {
            val el = itemRefNodes.item(i) as? Element ?: continue
            val idref = el.getAttribute("idref")
            val item = manifestMap[idref]
            if (item != null) {
                spineEntries += item
            }
        }

        if (spineEntries.isEmpty()) {
            return extractZipComicPages(zip, pagesDir)
        }

        // Inspect spine XHTML documents for embedded images vs prose chapters
        val spineImages = mutableListOf<ZipEntry>()
        val extractedChapters = mutableListOf<EpubChapter>()
        var totalTextChars = 0

        for (spineItem in spineEntries) {
            if (spineItem.mediaType.startsWith("image/")) {
                zip.getEntry(spineItem.href)?.let { spineImages += it }
                continue
            }
            val xhtmlEntry = zip.getEntry(spineItem.href) ?: continue
            val rawHtml = zip.getInputStream(xhtmlEntry).bufferedReader(Charsets.UTF_8).readText()
            val itemDir = if (spineItem.href.contains('/')) spineItem.href.substringBeforeLast('/') + "/" else ""

            // Find referenced images (<img src="..."> or SVG <image xlink:href="..." / href="...">)
            val imgRefs = extractImageRefsFromHtml(rawHtml)
            for (imgRef in imgRefs) {
                val resolvedImgPath = resolveZipRelativePath(itemDir, decodeUrlPath(imgRef.substringBefore('#')))
                val imgEntry = zip.getEntry(resolvedImgPath)
                if (imgEntry != null && !imgEntry.isDirectory) {
                    spineImages += imgEntry
                }
            }

            val parsedTitle = extractHtmlHeading(rawHtml)
            val plainBody = htmlToReadableText(rawHtml)
            totalTextChars += plainBody.length
            if (plainBody.isNotBlank()) {
                extractedChapters += EpubChapter(
                    index = extractedChapters.size,
                    title = parsedTitle ?: "Chapter ${extractedChapters.size + 1}",
                    body = plainBody
                )
            }
        }

        val avgCharsPerSpine = totalTextChars / spineEntries.size.coerceAtLeast(1)
        val isMangaOrImageEpub = spineImages.isNotEmpty() && (extractedChapters.isEmpty() || avgCharsPerSpine < 140)

        if (isMangaOrImageEpub) {
            val canonicalPagesRoot = pagesDir.canonicalPath + File.separator
            val distinctImages = spineImages.distinctBy { it.name }
            val pages = distinctImages.mapIndexed { index, entry ->
                val ext = entry.name.substringAfterLast('.', "jpg").lowercase(Locale.ROOT)
                val outFile = File(pagesDir, String.format(Locale.US, "page_%05d.%s", index, ext))
                if (!outFile.canonicalPath.startsWith(canonicalPagesRoot)) {
                    throw SecurityException("Blocked unsafe EPUB image path: ${entry.name}")
                }
                if (!outFile.exists() || outFile.length() == 0L) {
                    zip.getInputStream(entry).use { input ->
                        outFile.outputStream().buffered().use { output ->
                            input.copyTo(output)
                        }
                    }
                }
                ComicPage(
                    pageIndex = index,
                    imageUrl = outFile.toURI().toString()
                )
            }
            if (pages.isNotEmpty()) {
                return BookContent.ImagePages(pages)
            }
        }

        if (extractedChapters.isNotEmpty()) {
            return BookContent.ReflowableEpub(extractedChapters)
        }

        return extractZipComicPages(zip, pagesDir)
    }

    private fun findEpubOpfPath(zip: ZipFile): String? {
        val containerEntry = zip.getEntry("META-INF/container.xml")
        if (containerEntry != null) {
            val xmlText = zip.getInputStream(containerEntry).bufferedReader(Charsets.UTF_8).readText()
            val doc = parseXmlSafe(xmlText)
            if (doc != null) {
                val rootfiles = doc.getElementsByTagNameNS("*", "rootfile")
                    .takeIf { it.length > 0 } ?: doc.getElementsByTagName("rootfile")
                if (rootfiles.length > 0) {
                    val el = rootfiles.item(0) as? Element
                    val fullPath = el?.getAttribute("full-path")
                    if (!fullPath.isNullOrBlank()) return fullPath
                }
            }
        }
        return zip.entries().asSequence()
            .firstOrNull { !it.isDirectory && it.name.endsWith(".opf", ignoreCase = true) }
            ?.name
    }

    private fun parseXmlSafe(xmlContent: String) = runCatching {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            trySetFeature("http://apache.org/xml/features/disallow-doctype-decl", false)
            trySetFeature("http://xml.org/sax/features/external-general-entities", false)
            trySetFeature("http://xml.org/sax/features/external-parameter-entities", false)
            trySetFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
        }
        factory.newDocumentBuilder().parse(InputSource(xmlContent.reader()))
    }.getOrNull()

    private fun DocumentBuilderFactory.trySetFeature(name: String, value: Boolean) {
        try {
            setFeature(name, value)
        } catch (_: Exception) {
        }
    }

    private fun extractImageRefsFromHtml(html: String): List<String> {
        val results = mutableListOf<String>()
        val imgRegex = Regex("""<img\b[^>]*?\bsrc\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val svgImageRegex = Regex("""<image\b[^>]*?\b(?:xlink:)?href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        imgRegex.findAll(html).forEach { results += it.groupValues[1] }
        svgImageRegex.findAll(html).forEach { results += it.groupValues[1] }
        return results
    }

    private fun extractHtmlHeading(html: String): String? {
        val headingRegex = Regex("""<(?:h1|h2|h3|title)\b[^>]*>(.*?)</(?:h1|h2|h3|title)>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        for (match in headingRegex.findAll(html)) {
            val clean = decodeHtmlEntities(match.groupValues[1].replace(Regex("<[^>]+>"), " "))
                .replace(Regex("\\s+"), " ")
                .trim()
            if (clean.isNotBlank() && !clean.equals("unknown", ignoreCase = true)) {
                return clean
            }
        }
        return null
    }

    internal fun htmlToReadableText(html: String): String {
        val withoutHeadAndScripts = html
            .replace(Regex("""<head\b[^>]*>.*?</head>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("""<script\b[^>]*>.*?</script>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("""<style\b[^>]*>.*?</style>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")

        val withLineBreaks = withoutHeadAndScripts
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</(?:p|div|h1|h2|h3|h4|h5|h6|li|blockquote|section|article|tr)>""", RegexOption.IGNORE_CASE), "\n\n")

        val stripped = withLineBreaks.replace(Regex("""<[^>]+>"""), "")
        return decodeHtmlEntities(stripped)
            .lines()
            .joinToString("\n") { it.replace(Regex("""[ \t]+"""), " ").trim() }
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
    }

    private fun decodeHtmlEntities(text: String): String {
        return text
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
            .replace("&ldquo;", "“")
            .replace("&rdquo;", "”")
            .replace("&lsquo;", "‘")
            .replace("&rsquo;", "’")
            .replace(Regex("""&#(\d+);""")) { m ->
                m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
            }
            .replace(Regex("""&#x([0-9a-fA-F]+);""")) { m ->
                m.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: m.value
            }
    }

    internal fun resolveZipRelativePath(baseDir: String, relativeHref: String): String {
        val combined = if (relativeHref.startsWith("/")) {
            relativeHref.trimStart('/')
        } else {
            baseDir + relativeHref
        }
        val normalized = ArrayDeque<String>()
        for (part in combined.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (normalized.isNotEmpty()) normalized.removeLast()
                else -> normalized.addLast(part)
            }
        }
        return normalized.joinToString("/")
    }

    private fun decodeUrlPath(raw: String): String {
        return runCatching { java.net.URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
    }

    private fun resolveExtension(
        file: File,
        extensionHint: String?,
        suggestedFileName: String?,
        contentType: String?
    ): String {
        val hint = extensionHint?.trim()?.trimStart('.')?.lowercase(Locale.ROOT)
        if (!hint.isNullOrEmpty()) return hint

        val fromSuggested = suggestedFileName?.substringAfterLast('.', "")?.lowercase(Locale.ROOT)
        if (!fromSuggested.isNullOrEmpty()) return fromSuggested

        val magic = readMagicHeader(file)
        if (isPdfHeader(magic)) return "pdf"
        if (isRarHeader(magic)) return "cbr"
        if (isZipHeader(magic)) {
            val isEpub = runCatching {
                ZipFile(file).use { it.getEntry("META-INF/container.xml") != null }
            }.getOrDefault(false)
            return if (isEpub) "epub" else "cbz"
        }

        val ct = contentType?.lowercase(Locale.ROOT) ?: ""
        return when {
            "pdf" in ct -> "pdf"
            "epub" in ct -> "epub"
            "zip" in ct || "cbz" in ct -> "cbz"
            "rar" in ct || "cbr" in ct -> "cbr"
            else -> "bin"
        }
    }

    private fun readMagicHeader(file: File): ByteArray {
        val header = ByteArray(8)
        val count = file.inputStream().use { it.read(header) }
        return if (count > 0) header.copyOf(count) else ByteArray(0)
    }

    private fun isPdfHeader(bytes: ByteArray): Boolean {
        return bytes.size >= 5 &&
            bytes[0] == '%'.code.toByte() &&
            bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'D'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[4] == '-'.code.toByte()
    }

    private fun isZipHeader(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
            bytes[0] == 'P'.code.toByte() &&
            bytes[1] == 'K'.code.toByte() &&
            bytes[2] == 0x03.toByte() &&
            bytes[3] == 0x04.toByte()
    }

    private fun isRarHeader(bytes: ByteArray): Boolean {
        return bytes.size >= 6 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'a'.code.toByte() &&
            bytes[2] == 'r'.code.toByte() &&
            bytes[3] == '!'.code.toByte() &&
            bytes[4] == 0x1A.toByte() &&
            bytes[5] == 0x07.toByte()
    }

    private fun sanitizeSegment(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    }
}
