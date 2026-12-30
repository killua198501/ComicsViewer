package com.killuazoldik.comicsviewer.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.Closeable
import java.io.File
import java.util.zip.ZipFile

/** A logical reading page. A tall source page becomes two consecutive logical pages. */
data class LogicalPage(val sourceIndex: Int, val part: Int) // part: 0 whole/top, 1 bottom

class ComicSession(context: Context, private val book: Book) : Closeable {
    private sealed class SourceEntry {
        abstract val width: Int
        abstract val height: Int
        abstract val aspect: Float
        data class ImageFile(val file: File, override val width: Int, override val height: Int) : SourceEntry() {
            override val aspect: Float get() = height.toFloat() / width.coerceAtLeast(1)
        }
        data class ZipImage(val archive: File, val name: String, override val width: Int, override val height: Int) : SourceEntry() {
            override val aspect: Float get() = height.toFloat() / width.coerceAtLeast(1)
        }
        data class PdfPage(val file: File, val page: Int, override val width: Int, override val height: Int) : SourceEntry() {
            override val aspect: Float get() = height.toFloat() / width.coerceAtLeast(1)
        }
    }

    private val entries = mutableListOf<SourceEntry>()
    var pages: List<LogicalPage> = emptyList()
        private set
    var smartSplit: Boolean = true
        private set
    val displayName: String = book.title

    init {
        scan()
        rebuildPages(true)
    }

    private fun rebuildPages(splitEnabled: Boolean) {
        smartSplit = splitEnabled
        val result = mutableListOf<LogicalPage>()
        entries.forEachIndexed { index, entry ->
            // PDF pages keep their authored pagination: one PDF page is one reading page.
            // Only unusually tall standalone artwork is optionally split into two halves.
            val canSplit = splitEnabled && shouldSplit(entry)
            result += LogicalPage(index, 0)
            if (canSplit) result += LogicalPage(index, 1)
        }
        pages = result
    }

    private fun shouldSplit(entry: SourceEntry): Boolean {
        if (entry.width <= 0) return false
        if (entry is SourceEntry.PdfPage) return false
        return entry.aspect >= 1.45f
    }

    /** Rebuilds the page map when the user changes tall-page splitting in reader settings. */
    fun applySmartSplit(enabled: Boolean) {
        if (enabled != smartSplit) rebuildPages(enabled)
    }

    private fun scan() {
        val root = File(book.path)
        when {
            book.source == BookSource.ARCHIVE -> scanArchive(root)
            book.source == BookSource.IMAGES && root.isDirectory -> scanFolder(root)
            book.source == BookSource.PDF -> scanPdf(root)
            book.source == BookSource.IMAGES && root.isFile -> scanImageFile(root)
            else -> {
                val ext = root.extension.lowercase()
                if (ext == "pdf") scanPdf(root)
                else if (ext == "zip" || ext == "cbz") scanArchive(root)
                else if (root.isDirectory) scanFolder(root)
                else scanImageFile(root)
            }
        }
    }

    private fun isImage(name: String): Boolean = when (name.substringAfterLast('.', "").lowercase()) {
        "jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif", "avif" -> true
        else -> false
    }

    private fun scanImageFile(file: File): Boolean {
        if (!file.isFile) return false
        val opt = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(file.absolutePath, opt) }
        if (opt.outWidth <= 0 || opt.outHeight <= 0) return false
        entries += SourceEntry.ImageFile(file, opt.outWidth, opt.outHeight)
        return true
    }

    private fun scanPdf(file: File) {
        if (!file.isFile) return
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            entries += SourceEntry.PdfPage(file, i, page.width, page.height)
                        }
                    }
                }
            }
        }
    }

    private fun scanArchive(file: File) {
        if (!file.isFile) return
        runCatching {
            ZipFile(file).use { zip ->
                val names = zip.entries().asSequence().filter { !it.isDirectory && isImage(it.name) }
                    .map { it.name }.sortedWith { a, b -> naturalCompare(a, b) }.toList()
                for (name in names) {
                    val opt = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    runCatching { zip.getInputStream(zip.getEntry(name)).use { BitmapFactory.decodeStream(it, null, opt) } }
                    if (opt.outWidth > 0 && opt.outHeight > 0)
                        entries += SourceEntry.ZipImage(file, name, opt.outWidth, opt.outHeight)
                }
            }
        }
    }

    private fun scanFolder(dir: File) {
        // A folder book owns only the files directly inside it. Nested folders are separate
        // books discovered by the comic-root scanner, so walking recursively here would
        // duplicate their pages in the parent book.
        val list = dir.listFiles().orEmpty()
            .filter { it.isFile && !it.name.startsWith(".") }
            .sortedWith { a, b -> naturalCompare(a.name, b.name) }
        for (file in list) {
            when {
                isImage(file.name) -> scanImageFile(file)
                file.extension.lowercase() == "pdf" -> scanPdf(file)
            }
        }
    }

    private fun decodeEntry(index: Int, targetWidth: Int = 1600): Bitmap? {
        if (index !in entries.indices) return null
        return when (val entry = entries[index]) {
            is SourceEntry.ImageFile -> runCatching {
                val opt = BitmapFactory.Options().apply { inSampleSize = sampleSize(entry.width, targetWidth) }
                BitmapFactory.decodeFile(entry.file.absolutePath, opt)
            }.getOrNull()
            is SourceEntry.ZipImage -> runCatching {
                val bytes = ZipFile(entry.archive).use { zip -> zip.getInputStream(zip.getEntry(entry.name)).use { it.readBytes() } }
                val opt = BitmapFactory.Options().apply { inSampleSize = sampleSize(entry.width, targetWidth) }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opt)
            }.getOrNull()
            is SourceEntry.PdfPage -> runCatching {
                val width = if (entry.width > targetWidth) targetWidth else entry.width
                val height = (width.toFloat() / entry.width * entry.height).toInt().coerceAtLeast(1)
                ParcelFileDescriptor.open(entry.file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        renderer.openPage(entry.page).use { page ->
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmap
                        }
                    }
                }
            }.getOrNull()
        }
    }

    private fun sampleSize(originalWidth: Int, targetWidth: Int): Int {
        var sample = 1
        while (originalWidth / (sample * 2) >= targetWidth) sample *= 2
        return sample
    }

    /**
     * A landscape image that sits alone on a spread (for example a wraparound cover,
     * a scanned double-page plate, or the final odd page of a collection) reads far
     * better across the whole open book than squeezed into one narrow leaf.
     */
    fun isWideSpread(logicalIndex: Int): Boolean {
        val logical = pages.getOrNull(logicalIndex) ?: return false
        val entry = entries.getOrNull(logical.sourceIndex) ?: return false
        return entry.width > entry.height * 1.35f
    }

    /**
     * Renders one logical page, downsampling very large sources and splitting tall pages
     * at the midpoint. Returns an owned bitmap the caller may recycle.
     */
    fun render(logicalIndex: Int, targetWidth: Int = 1600): Bitmap? {
        val logical = pages.getOrNull(logicalIndex) ?: return null
        val entry = entries[logical.sourceIndex]
        var base = decodeEntry(logical.sourceIndex, targetWidth) ?: return null
        if (base.width > targetWidth) {
            val ratio = targetWidth.toFloat() / base.width
            val scaled = Bitmap.createScaledBitmap(base, targetWidth, (base.height * ratio).toInt().coerceAtLeast(1), true)
            if (scaled !== base) { base.recycle(); base = scaled }
        }
        val split = smartSplit && shouldSplit(entry)
        if (!split) return base
        val fullHeight = base.height
        val start = if (logical.part == 0) 0 else fullHeight / 2
        val height = if (logical.part == 0) fullHeight - fullHeight / 2 else fullHeight - start
        if (start + height > fullHeight) return base
        return runCatching { Bitmap.createBitmap(base, 0, start, base.width, height) }.onSuccess { base.recycle() }.getOrNull()
    }

    override fun close() = Unit
}
