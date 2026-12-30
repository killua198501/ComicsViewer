package com.killuazoldik.comicsviewer.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.text.Html
import android.util.Xml
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.ZipFile

fun naturalCompare(a: String, b: String): Int {
    val ca = a.lowercase(); val cb = b.lowercase()
    val ra = Regex("\\d+|\\D+").findAll(ca).map { it.value }.toList()
    val rb = Regex("\\d+|\\D+").findAll(cb).map { it.value }.toList()
    for (i in 0 until minOf(ra.size, rb.size)) {
        val x = ra[i]; val y = rb[i]
        val nx = x.toBigIntegerOrNull(); val ny = y.toBigIntegerOrNull()
        val d = if (nx != null && ny != null) nx.compareTo(ny) else x.compareTo(y)
        if (d != 0) return d
    }
    return ra.size.compareTo(rb.size).let { if (it != 0) it else ca.compareTo(cb) }
}

class LibraryRepository(private val context: Context) {
    private val cr = context.contentResolver
    private val libraryRoot = File(context.filesDir, "library").apply { mkdirs() }
    private val demoRoot = File(context.filesDir, "demo").apply { mkdirs() }
    private val archiveRoot = File(context.filesDir, "imports").apply { mkdirs() }
    private val coverRoot = File(context.cacheDir, "book-covers").apply { mkdirs() }

    private val imageExt = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif", "avif")
    private val textExt = setOf("txt", "md", "markdown", "html", "htm", "xhtml", "epub", "docx", "fb2", "rtf", "pdf")

    fun seedDemo(): List<Book> {
        val assets = context.assets
        val names = assets.list("demo").orEmpty()
        for (name in names) {
            val target = File(demoRoot, name)
            if (name.endsWith(".pdf") || name.endsWith(".txt") || name.endsWith(".zip")) {
                if (!target.exists()) assets.open("demo/$name").use { input -> FileOutputStream(target).use { input.copyTo(it) } }
            } else {
                val dir = File(demoRoot, name)
                val pages = assets.list("demo/$name").orEmpty()
                if (pages.isNotEmpty() && !dir.exists()) {
                    dir.mkdirs()
                    pages.forEach { p ->
                        val out = File(dir, p)
                        if (!out.exists()) assets.open("demo/$name/$p").use { input -> FileOutputStream(out).use { input.copyTo(it) } }
                    }
                }
            }
        }
        val novel = File(demoRoot, "galaxy_train.txt")
        val comic = File(demoRoot, "sea_of_ink")
        return listOf(
            Book("demo-novel", "银河慢车", "林间来信", BookKind.NOVEL, "TXT", BookSource.TEXT,
                novel.absolutePath, novel.length(), demo = true, accent = 0xFF6D86A4.toInt(), addedAt = 1700000002000),
            Book("demo-comic", "墨海拾光", "ComicsViewer 示例画集", BookKind.COMIC, "图片文件夹", BookSource.IMAGES,
                comic.absolutePath, directorySize(comic), demo = true, accent = 0xFFB27757.toInt(), addedAt = 1700000001000),
        )
    }

    private fun directorySize(file: File): Long = file.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun addBook(book: Book) = book

    fun importFromUri(uri: Uri, kindHint: BookKind): Book? {
        val displayName = queryDisplayName(uri) ?: "未命名"
        val mime = cr.getType(uri).orEmpty()
        var ext = displayName.substringAfterLast('.', "").lowercase()
        if (ext.isEmpty()) ext = when {
            mime.contains("pdf") -> "pdf"; mime.startsWith("image/") -> "jpg"; mime.contains("epub") -> "epub"
            mime.contains("plain") -> "txt"; else -> "bin"
        }
        val folderName = "book-${UUID.randomUUID()}"
        val dir = File(libraryRoot, folderName).apply { mkdirs() }
        val stored = File(dir, "source.${ext.ifEmpty { "bin" }}")
        cr.openInputStream(uri)?.use { input -> FileOutputStream(stored).use { input.copyTo(it) } }
            ?: return null
        return makeBookFromFile(stored, displayName.ifBlank { "未命名" }, kindHint, ext, fromImport = true, displayName = displayName)
    }

    /** Imports a whole SAF document tree, preserving the provider's ability to stream nested files. */
    fun importTree(treeUri: Uri): Book? {
        val parent = DocumentsContract.getTreeDocumentId(treeUri)
        val files = mutableListOf<Pair<String, String>>()
        fun walk(id: String, prefix: String) {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, id)
            cr.query(children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE),
                null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val docId = c.getString(0); val name = c.getString(1); val mime = c.getString(2)
                    val rel = if (prefix.isEmpty()) name else "$prefix/$name"
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) walk(docId, rel) else files += docId to rel
                }
            }
        }
        runCatching { walk(parent, "") }
        if (files.isEmpty()) return null
        val dir = File(libraryRoot, "tree-${UUID.randomUUID()}").apply { mkdirs() }
        var total = 0L; var copied = 0
        files.sortedWith { a, b -> naturalCompare(a.second, b.second) }.forEach { (docId, rel) ->
            val ext = rel.substringAfterLast('.', "").lowercase()
            if (ext !in imageExt && ext != "pdf") return@forEach
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val target = File(dir, rel.replace('/', '_').replace('\\', '_'))
            runCatching {
                cr.openInputStream(docUri)?.use { input -> FileOutputStream(target).use { input.copyTo(it) } }
                total += target.length(); copied++
            }
        }
        if (copied == 0) return null
        val treeName = runCatching { queryDisplayName(treeUri) }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: runCatching { DocumentsContract.getTreeDocumentId(treeUri).substringAfterLast('/').substringAfterLast(':') }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "文件夹漫画"
        return Book(UUID.randomUUID().toString(), treeName, "文件夹 · $copied 个来源", BookKind.COMIC, "文件夹",
            BookSource.IMAGES, dir.absolutePath, total, accent = 0xFF8A7968.toInt())
    }

    private fun queryDisplayName(uri: Uri): String? =
        runCatching { cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } }.getOrNull()

    fun inspectPath(rawPath: String, kindHint: BookKind): List<Book> {
        val requested = File(rawPath.trim().removePrefix("file://"))
        val file = runCatching { requested.canonicalFile }.getOrDefault(requested)
        if (!file.exists()) return emptyList()
        if (file.isDirectory) {
            return if (kindHint == BookKind.COMIC) {
                scanComicRoot(file).map { it.copy(autoRoot = null) }
            } else {
                scanNovelRoot(file).map { it.copy(autoRoot = null) }
            }
        }
        val ext = file.extension.lowercase()
        return if (ext in textExt || ext in imageExt || ext in setOf("cbz", "zip")) {
            listOf(makeBookFromFile(file, file.name, kindHint, ext, false))
        } else emptyList()
    }

    /**
     * Recursively discovers every supported comic below [root]. Files keep their exact names,
     * image folders with multiple pages become one folder book named after the folder, and a
     * lone image stays a single book named after the image file.
     */
    fun scanComicRoot(root: File): List<Book> {
        validateScanRoot(root)
        val rootPath = root.absolutePath
        val palette = listOf(0xFF6D86A4, 0xFFB27757, 0xFF7B9A83, 0xFF9C7899, 0xFFB1915D, 0xFF5F8E9A)
        val result = mutableListOf<Book>()
        val pending = ArrayDeque<File>()
        pending.add(root)
        while (pending.isNotEmpty()) {
            val dir = pending.removeLast()
            val children = (dir.listFiles() ?: throw SecurityException("无法读取文件夹：${dir.name}"))
                .filter { !it.name.startsWith(".") }
            val images = children
                .filter { it.isFile && it.extension.lowercase() in imageExt }
                .sortedWith { a, b -> naturalCompare(a.name, b.name) }
            if (images.size >= 2) {
                result += Book(
                    UUID.randomUUID().toString(), dir.name, "文件夹漫画", BookKind.COMIC, "文件夹",
                    BookSource.IMAGES, dir.absolutePath, images.sumOf { it.length() }, images.size,
                    accent = palette[(dir.name.hashCode() and 0x7fffffff) % palette.size].toInt(),
                )
            } else if (images.size == 1) {
                val image = images[0]
                result += makeBookFromFile(image, image.name, BookKind.COMIC, image.extension.lowercase(), false)
            }
            val containers = children
                .filter { it.isFile && it.extension.lowercase() in setOf("pdf", "cbz", "zip") }
                .sortedWith { a, b -> naturalCompare(a.name, b.name) }
            for (file in containers) {
                result += makeBookFromFile(file, file.name, BookKind.COMIC, file.extension.lowercase(), false)
            }
            val subdirs = children.filter { it.isDirectory }
                .sortedWith { a, b -> naturalCompare(a.name, b.name) }
            for (i in subdirs.indices.reversed()) pending.add(subdirs[i])
        }
        val base = System.currentTimeMillis()
        return result.mapIndexed { index, book -> book.copy(autoRoot = rootPath, addedAt = base - index) }
    }

    /**
     * Recursively discovers every supported document below [root]. Subfolders are walked in
     * full and each book keeps its exact original file name, including the extension.
     */
    fun scanNovelRoot(root: File): List<Book> {
        validateScanRoot(root)
        val rootPath = root.absolutePath
        val files = mutableListOf<File>()
        val pending = ArrayDeque<File>()
        pending.add(root)
        while (pending.isNotEmpty()) {
            val dir = pending.removeLast()
            val children = (dir.listFiles() ?: throw SecurityException("无法读取文件夹：${dir.name}"))
                .filter { !it.name.startsWith(".") }
                .sortedWith { a, b -> naturalCompare(a.name, b.name) }
            for (child in children) {
                if (child.isDirectory) pending.add(child)
                else if (child.isFile && child.extension.lowercase() in textExt) files += child
            }
        }
        files.sortWith { a, b -> naturalCompare(a.relativeTo(root).path, b.relativeTo(root).path) }
        val base = System.currentTimeMillis()
        return files.mapIndexed { index, file ->
            makeBookFromFile(file, file.name, BookKind.NOVEL, file.extension.lowercase(), false)
                .copy(autoRoot = "novel:$rootPath", addedAt = base - index)
        }
    }

    private fun validateScanRoot(root: File) {
        if (!root.exists()) throw IllegalArgumentException("路径不存在")
        if (!root.isDirectory) throw IllegalArgumentException("这不是文件夹")
        if (root.listFiles() == null) throw SecurityException("没有读取权限，请开启“所有文件访问权限”")
    }

    private fun makeBookFromFile(
        file: File, title: String, kindHint: BookKind, ext: String, fromImport: Boolean,
        displayName: String = file.name,
    ): Book {
        val source = when {
            ext == "pdf" -> BookSource.PDF
            ext in imageExt -> BookSource.IMAGES
            ext in setOf("cbz", "zip") -> BookSource.ARCHIVE
            ext == "epub" -> BookSource.EPUB
            ext == "docx" -> BookSource.DOCX
            ext in setOf("html", "htm", "xhtml") -> BookSource.HTML
            ext in setOf("md", "markdown") -> BookSource.MARKDOWN
            ext == "fb2" -> BookSource.FB2
            ext == "rtf" -> BookSource.RTF
            else -> BookSource.TEXT
        }
        val finalKind = when {
            ext in imageExt || ext in setOf("cbz", "zip") -> BookKind.COMIC
            else -> kindHint
        }
        var author = when (source) {
            BookSource.EPUB, BookSource.DOCX -> "解析元数据中"
            else -> "本地文档"
        }
        if (source == BookSource.EPUB || source == BookSource.DOCX) {
            runCatching { parseNovel(file, source) }.getOrNull()?.let {
                if (it.author.isNotBlank()) author = it.author
            }
        }
        val pages = when (source) {
            BookSource.PDF -> runCatching { countPdfPages(file) }.getOrDefault(0)
            BookSource.IMAGES, BookSource.ARCHIVE -> if (ext == "gif" || source == BookSource.ARCHIVE) 0 else 1
            else -> 0
        }
        val palette = listOf(0xFF6D86A4, 0xFFB27757, 0xFF7B9A83, 0xFF9C7899, 0xFFB1915D, 0xFF5F8E9A)
        return Book(UUID.randomUUID().toString(), title, author, finalKind,
            if (ext == "bin") "FILE" else ext.uppercase(), source, file.absolutePath, file.length(), pages,
            accent = palette[(title.hashCode() and 0x7fffffff) % palette.size].toInt())
    }

    /**
     * Returns a cached cover thumbnail rendered from the first page. Text-only books have no
     * bitmap cover and keep the composable's procedural design.
     */
    fun coverBitmap(book: Book): Bitmap? {
        if (book.source != BookSource.IMAGES && book.source != BookSource.ARCHIVE && book.source != BookSource.PDF) return null
        val key = UUID.nameUUIDFromBytes(
            "${book.path}|${book.source.name}|${book.sizeBytes}|${book.pageCount}".toByteArray()
        ).toString()
        val target = File(coverRoot, "$key.jpg")
        if (target.isFile && target.length() > 0) {
            BitmapFactory.decodeFile(target.absolutePath)?.let { return it }
        }
        val source = runCatching { renderCoverSource(book, 360) }.getOrNull() ?: return null
        return runCatching {
            val scaled = scaleCover(source, 360)
            FileOutputStream(target).use { out -> scaled.compress(Bitmap.CompressFormat.JPEG, 86, out) }
            scaled
        }.getOrElse {
            if (!source.isRecycled) source.recycle()
            null
        }
    }

    private fun renderCoverSource(book: Book, targetWidth: Int): Bitmap? = when (book.source) {
        BookSource.IMAGES -> {
            val root = File(book.path)
            if (root.isDirectory) {
                val first = root.listFiles().orEmpty()
                    .filter { it.isFile && !it.name.startsWith(".") && it.extension.lowercase() in imageExt }
                    .sortedWith { a, b -> naturalCompare(a.name, b.name) }.firstOrNull()
                if (first == null) null else decodeCoverFile(first, targetWidth)
            } else decodeCoverFile(root, targetWidth)
        }
        BookSource.ARCHIVE -> runCatching {
            ZipFile(File(book.path)).use { zip ->
                val name = zip.entries().asSequence()
                    .filter { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in imageExt }
                    .map { it.name }.sortedWith { a, b -> naturalCompare(a, b) }.firstOrNull()
                if (name == null) null else {
                    val bytes = zip.getInputStream(zip.getEntry(name)).use { it.readBytes() }
                    decodeCoverBytes(bytes, targetWidth)
                }
            }
        }.getOrNull()
        BookSource.PDF -> runCatching {
            ParcelFileDescriptor.open(File(book.path), ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount == 0) null else renderer.openPage(0).use { page ->
                        val width = targetWidth
                        val height = (width.toFloat() / page.width.coerceAtLeast(1) * page.height).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        }.getOrNull()
        else -> null
    }

    private fun decodeCoverFile(file: File, targetWidth: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(file.absolutePath, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = coverSampleSize(bounds.outWidth, targetWidth)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return runCatching { BitmapFactory.decodeFile(file.absolutePath, options) }.getOrNull()
    }

    private fun decodeCoverBytes(bytes: ByteArray, targetWidth: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = coverSampleSize(bounds.outWidth, targetWidth)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }.getOrNull()
    }

    private fun coverSampleSize(originalWidth: Int, targetWidth: Int): Int {
        var sample = 1
        while (originalWidth / (sample * 2) >= targetWidth) sample *= 2
        return sample
    }

    private fun scaleCover(source: Bitmap, targetWidth: Int): Bitmap {
        if (source.width <= targetWidth) return source
        val height = (source.height.toFloat() * targetWidth / source.width).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, targetWidth, height, true)
        if (scaled !== source) source.recycle()
        return scaled
    }

    fun countPdfPages(file: File): Int {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            return PdfRenderer(pfd).use { renderer -> renderer.pageCount }
        }
    }

    fun parseNovel(file: File, source: BookSource): BookDocument {
        val document = when (source) {
            BookSource.EPUB -> parseEpub(file)
            BookSource.DOCX -> parseDocx(file)
            BookSource.HTML -> {
                val html = stripHtml(decodeText(file.readBytes()))
                BookDocument(splitPlain(html.joined()), isRtl = html.isRtl)
            }
            BookSource.MARKDOWN -> BookDocument(splitPlain(markdownToText(decodeText(file.readBytes()))))
            BookSource.FB2 -> parseFb2(decodeText(file.readBytes()))
            BookSource.RTF -> BookDocument(splitPlain(rtfToText(decodeText(file.readBytes()))))
            else -> BookDocument(splitPlain(normalizeText(decodeText(file.readBytes()))))
        }
        return if (document.chapters.isEmpty()) BookDocument(listOf(Chapter("正文", "这本书暂无可显示的文本。"))).let {
            document.copy(chapters = it.chapters)
        } else document
    }

    private fun decodeText(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0].toInt() == 0xEF && bytes[1].toInt() == 0xBB && bytes[2].toInt() == 0xBF)
            return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        if (bytes.size >= 2 && bytes[0].toInt() == 0xFF && bytes[1].toInt() == 0xFE)
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
        val utf8 = runCatching {
            StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
        }.getOrNull()
        if (utf8 != null) return utf8
        return runCatching { String(bytes, java.nio.charset.Charset.forName("GB18030")) }.getOrDefault(String(bytes))
    }

    private data class PlainText(val paragraphs: List<String>, val isRtl: Boolean) {
        fun joined(): String = paragraphs.joinToString("\n\n")
    }

    private fun normalizeText(input: String): String =
        input.replace("\r\n", "\n").replace('\r', '\n').replace("\u0000", "")
            .lines().joinToString("\n") { it.trim().replace(Regex("[ \\t\\u00A0]+"), " ") }
            .replace(Regex("\\n{3,}"), "\n\n").trim()

    private fun splitPlain(text: String): List<Chapter> {
        val clean = normalizeText(text)
        if (clean.isBlank()) return emptyList()
        val heading = Regex("^(第[0-9零一二三四五六七八九十百千万两]+[章卷回节部篇集].{0,32}|Chapter\\s+\\d+.{0,40}|序章.{0,24}|楔子.{0,24}|尾声.{0,24}|后记.{0,24})$",
            RegexOption.IGNORE_CASE)
        val lines = clean.lines()
        val chapters = mutableListOf<Chapter>()
        var title = "序"
        val body = StringBuilder()
        fun flush() {
            if (body.isNotBlank()) chapters += Chapter(title, body.toString().trim())
            body.clear()
        }
        for (line in lines) {
            val t = line.trim()
            if (t.length <= 54 && heading.matches(t)) {
                if (body.isNotBlank()) flush()
                title = t
            } else {
                body.append(line).append('\n')
            }
        }
        flush()
        return if (chapters.size > 1 && chapters.first().title == "序" && chapters.first().text.length < 120)
            chapters.drop(1) else chapters.ifEmpty { listOf(Chapter("正文", clean)) }
    }

    private fun stripHtml(raw: String): PlainText {
        val without = raw.replace(Regex("(?is)<(script|style|head)[^>]*>.*?</\\1>"), "")
            .replace(Regex("(?is)<br\\s*/?>"), "\n")
            .replace(Regex("(?is)</(p|div|h[1-6]|li|tr|blockquote|section|article)>"), "\n")
        val plain = runCatching { Html.fromHtml(without, Html.FROM_HTML_MODE_LEGACY).toString() }
            .getOrDefault(without.replace(Regex("(?s)<[^>]+>"), " "))
        val rtl = Regex("dir\\s*=\\s*[\"']rtl|direction\\s*:\\s*rtl", RegexOption.IGNORE_CASE).containsMatchIn(raw)
        val paragraphs = normalizeText(plain).split(Regex("\\n{2,}")).map { it.replace('\n', ' ').trim() }.filter { it.isNotBlank() }
        return PlainText(paragraphs, rtl)
    }

    private fun markdownToText(raw: String): String = raw.lines().joinToString("\n") { line ->
        val t = line.replace(Regex("^#{1,6}\\s*"), "").replace(Regex("!\\[([^]]*)]\\([^)]*\\)"), "$1")
            .replace(Regex("\\[([^]]+)]\\([^)]*\\)"), "$1").replace(Regex("[*_`~]{1,3}"), "")
        if (t.matches(Regex("^\\s*[-:| ]+\\s*$"))) "" else t
    }.trim()

    private fun rtfToText(raw: String): String {
        val codePage = Regex("\\\\ansicpg(\\d+)").find(raw)?.groupValues?.get(1)?.toIntOrNull()
        val charset = when (codePage) {
            936 -> "GB18030"
            950 -> "Big5"
            932 -> "Shift_JIS"
            949 -> "EUC-KR"
            65001 -> "UTF-8"
            else -> "windows-1252"
        }
        // A whole run of hex escapes is one encoded string. Decoding byte-by-byte would
        // corrupt double-byte text such as Chinese RTF written with ansicpg936.
        var s = Regex("(?:\\\\'[0-9a-fA-F]{2})+").replace(raw) { m ->
            val bytes = Regex("\\\\'([0-9a-fA-F]{2})").findAll(m.value)
                .map { it.groupValues[1].toInt(16).toByte() }.toList().toByteArray()
            runCatching { String(bytes, java.nio.charset.Charset.forName(charset)) }.getOrDefault(" ")
        }
        s = s.replace("\\par", "\n").replace("\\line", "\n").replace("\\tab", " ")
            .replace(Regex("\\\\u(-?\\d+)\\??")) { m ->
                val value = m.groupValues[1].toIntOrNull() ?: return@replace ""
                val unsigned = if (value < 0) value + 65536 else value
                if (unsigned in 0..0xFFFF) unsigned.toChar().toString() else ""
            }
            .replace(Regex("\\\\[a-zA-Z]+-?\\d* ?"), "").replace("{", "").replace("}", "")
        return normalizeText(s)
    }

    private fun parseFb2(raw: String): BookDocument {
        val title = Regex("(?is)<book-title>(.*?)</book-title>").find(raw)?.groupValues?.get(1)?.let { stripHtml(it).joined() }.orEmpty()
        val author = Regex("(?is)<author>(.*?)</author>").find(raw)?.groupValues?.get(1)
            ?.let { stripHtml(it.replace(Regex("(?is)</?(first-name|middle-name|last-name|nickname|author)[^>]*>"), " ")).joined() }.orEmpty()
        val bodyMatch = Regex("(?is)<body[^>]*>(.*?)</body>").find(raw)
        val body = bodyMatch?.groupValues?.get(1) ?: raw
        val cleaned = body.replace(Regex("(?is)<binary[^>]*>.*?</binary>"), "")
            .replace(Regex("(?is)</(p|section|title|subtitle|v|epigraph|poem|stanza)>"), "\n")
        val sections = Regex("(?is)<section[^>]*>(.*?)</section>").findAll(cleaned).map { it.groupValues[1] }.toList()
        val chunks = if (sections.size > 1) sections else listOf(cleaned)
        val chapters = chunks.mapIndexed { i, chunk ->
            val heading = Regex("(?is)<title[^>]*>(.*?)</title>").find(chunk)?.groupValues?.get(1)?.let { stripHtml(it).joined() }
            Chapter(heading?.takeIf { it.isNotBlank() } ?: "章节 ${i + 1}", stripHtml(chunk).joined())
        }.filter { it.text.isNotBlank() }
        return BookDocument(chapters.ifEmpty { splitPlain(stripHtml(cleaned).joined()) }, title = title, author = author)
    }

    private fun parseEpub(file: File): BookDocument {
        ZipFile(file).use { zip ->
            val container = zip.getEntry("META-INF/container.xml")
            val containerXml = container?.let { zip.getInputStream(it).use { input -> decodeText(input.readBytes()) } }.orEmpty()
            val opfPath = Regex("(?i)full-path\\s*=\\s*[\"']([^\"']+)[\"']").find(containerXml)?.groupValues?.get(1)
                ?: zip.entries().asSequence().firstOrNull { it.name.lowercase().endsWith(".opf") }?.name ?: return BookDocument(emptyList())
            val opf = zip.entries().asSequence().firstOrNull { it.name.equals(opfPath, true) }
                ?: zip.entries().asSequence().firstOrNull { it.name.equals(opfPath.replace('\\', '/'), true) }
                ?: return BookDocument(emptyList())
            val opfXml = zip.getInputStream(opf).use { decodeText(it.readBytes()) }
            val parser = Xml.newPullParser()
            parser.setFeature(org.xmlpull.v1.XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(opfXml.reader())
            val manifest = linkedMapOf<String, Pair<String, String>>()
            val spine = mutableListOf<String>()
            var title = ""; var author = ""
            var event = parser.eventType
            while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                if (event == org.xmlpull.v1.XmlPullParser.START_TAG) {
                    val tag = parser.name.substringAfter(':')
                    when (tag) {
                        "item" -> {
                            val id = parser.getAttributeValue(null, "id"); val href = parser.getAttributeValue(null, "href")
                            val media = parser.getAttributeValue(null, "media-type")
                            if (!id.isNullOrBlank() && href != null) manifest[id] = href to media.orEmpty()
                        }
                        "itemref" -> parser.getAttributeValue(null, "idref")?.let { spine += it }
                        "title" -> if (title.isBlank()) title = runCatching { parser.nextText().trim() }.getOrDefault("")
                        "creator" -> if (author.isBlank()) author = runCatching { parser.nextText().trim() }.getOrDefault("")
                    }
                }
                event = parser.next()
            }
            val opfDir = opfPath.substringBeforeLast('/', "")
            var isRtl = false
            fun chapterFor(href: String): Chapter? {
                val decoded = runCatching { java.net.URLDecoder.decode(href.substringBefore('#'), "UTF-8") }.getOrDefault(href.substringBefore('#'))
                val wanted = if (opfDir.isBlank()) decoded else "$opfDir/$decoded"
                val normalized = wanted.replace(Regex("/+"), "/").removePrefix("/")
                val entry = zip.entries().asSequence().firstOrNull { it.name == normalized }
                    ?: zip.entries().asSequence().firstOrNull { it.name.equals(normalized, true) } ?: return null
                val raw = zip.getInputStream(entry).use { decodeText(it.readBytes()) }
                if (Regex("dir\\s*=\\s*[\"']rtl|direction\\s*:\\s*rtl", RegexOption.IGNORE_CASE).containsMatchIn(raw)) isRtl = true
                val plain = stripHtml(raw)
                if (plain.joined().isBlank()) return null
                val heading = Regex("(?is)<h[1-3][^>]*>(.*?)</h[1-3]>").find(raw)?.groupValues?.get(1)
                    ?.let { stripHtml(it).joined() }?.takeIf { it.isNotBlank() && it.length < 120 }
                val full = plain.joined()
                // The chapter label is already painted as the book's drop heading. Do not
                // repeat the source <h1> as the first body paragraph as well.
                val body = if (heading != null) {
                    val lines = full.lines()
                    val first = lines.indexOfFirst { it.isNotBlank() }
                    if (first >= 0 && lines[first].trim() == heading)
                        lines.drop(first + 1).joinToString("\n").trim()
                    else full
                } else full
                return Chapter(
                    heading ?: "章节 ${manifest.keys.indexOfFirst { k -> manifest[k]?.first == href } + 1}",
                    body.ifBlank { full }
                )
            }
            val chapters = mutableListOf<Chapter>()
            for (id in spine) {
                val item = manifest[id] ?: continue
                if (item.second.startsWith("image/") || item.second == "application/x-dtbncx+xml") continue
                chapterFor(item.first)?.let { chapters += it }
            }
            if (chapters.isEmpty()) {
                manifest.values.filter { it.second.contains("html") || it.first.endsWith(".xhtml") }
                    .forEach { (href, _) -> chapterFor(href)?.let { chapters += it } }
            }
            return BookDocument(chapters, title = title, author = author, isRtl = isRtl)
        }
    }

    private fun parseDocx(file: File): BookDocument {
        ZipFile(file).use { zip ->
            val entry = zip.getEntry("word/document.xml") ?: return BookDocument(emptyList())
            var xml = zip.getInputStream(entry).use { decodeText(it.readBytes()) }
                .replace(Regex("(?i)</w:p\\s*>"), "\n").replace(Regex("(?i)<w:tab\\s*/>"), "\t")
                .replace(Regex("(?i)<w:br\\s*/?>"), "\n").replace(Regex("(?i)</w:tc>"), "  ")
            val styleHeadings = Regex("(?is)<w:p\\b[^>]*>.*?</w:p>").findAll(xml).map { it.value }
                .filter { it.contains("w:pStyle", true) && Regex("(?i)w:val=\"Heading[1-2]|\\bTitle\\b").containsMatchIn(it) }
                .map { stripHtml(it).joined() }.filter { it.isNotBlank() }.toSet()
            val plain = stripHtml(xml).joined()
            val core = zip.getEntry("docProps/core.xml")?.let { e -> zip.getInputStream(e).use { decodeText(it.readBytes()) } }.orEmpty()
            val title = Regex("(?is)<dc:title[^>]*>(.*?)</dc:title>").find(core)?.groupValues?.get(1)?.trim().orEmpty()
            val author = Regex("(?is)<dc:creator[^>]*>(.*?)</dc:creator>").find(core)?.groupValues?.get(1)?.trim().orEmpty()
            var chapters = splitPlain(plain)
            if (styleHeadings.isNotEmpty()) {
                val result = mutableListOf<Chapter>(); var title0 = "序"; val body = StringBuilder()
                for (line in plain.lines()) {
                    if (line.trim() in styleHeadings) {
                        if (body.isNotBlank()) result += Chapter(title0, body.toString().trim())
                        title0 = line.trim(); body.clear()
                    } else body.append(line).append('\n')
                }
                if (body.isNotBlank()) result += Chapter(title0, body.toString().trim())
                if (result.isNotEmpty()) chapters = result
            }
            return BookDocument(chapters, title = title, author = author)
        }
    }
}
