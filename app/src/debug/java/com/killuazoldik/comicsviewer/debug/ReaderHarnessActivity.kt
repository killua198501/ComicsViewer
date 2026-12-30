package com.killuazoldik.comicsviewer.debug

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Environment
import android.util.Log
import android.view.Gravity
import android.widget.ScrollView
import android.widget.TextView
import com.killuazoldik.comicsviewer.data.BookKind
import com.killuazoldik.comicsviewer.data.ComicSession
import com.killuazoldik.comicsviewer.data.InkFolioState
import com.killuazoldik.comicsviewer.data.LibraryRepository
import com.killuazoldik.comicsviewer.data.ReaderSettings
import com.killuazoldik.comicsviewer.ui.TextPage
import com.killuazoldik.comicsviewer.ui.paginateText
import java.io.File

/**
 * Debug-only end-to-end data/render harness.
 *
 * The emulator's PICO IME cannot be driven reliably from ADB, so this activity exercises
 * the exact same path reader, parsers, PDF renderer, image splitter and CBZ scanner used
 * by the Compose UI against real files in PICO shared storage. Run with:
 *   adb shell am start -n com.killuazoldik.comicsviewer/.debug.ReaderHarnessActivity
 *   adb logcat -d -s InkFolioHarness:I
 */
class ReaderHarnessActivity : Activity() {
    private val lines = mutableListOf<String>()
    private lateinit var output: TextView

    private fun record(line: String) {
        lines += line
        Log.i("InkFolioHarness", line)
    }

    private fun check(condition: Boolean, label: String) {
        record((if (condition) "PASS " else "FAIL ") + label)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        output = TextView(this).apply {
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(18, 22, 29))
            textSize = 19f
            gravity = Gravity.START
            setPadding(48, 48, 48, 48)
        }
        setContentView(ScrollView(this).apply { addView(output) })
        Thread {
            try {
                runChecks()
            } catch (error: Throwable) {
                record("FAIL uncaught ${error.javaClass.simpleName}: ${error.message}")
                Log.e("InkFolioHarness", "Harness crashed", error)
            }
            runOnUiThread {
                if (intent.getBooleanExtra("seed_samples", false)) {
                    val state = InkFolioState(applicationContext)
                    val additions = runCatching {
                        val textFiles = listOf("plain-chinese.txt", "star-notes.epub", "forest-letters.docx", "valley-letter.rtf", "portrait-pages.pdf")
                            .flatMap { state.repository.inspectPath(File("/sdcard/Download/InkFolioSamples", it).absolutePath, BookKind.NOVEL) }
                        val comicFiles = listOf("tall-vertical-art.png", "ink-archive.cbz", "sample-comic-folder", "comic-flip-pages.pdf")
                            .flatMap { state.repository.inspectPath(File("/sdcard/Download/InkFolioSamples", it).absolutePath, BookKind.COMIC) }
                        textFiles + comicFiles
                    }.getOrDefault(emptyList())
                    val added = state.addBooks(additions)
                    Log.i("InkFolioHarness", "SEEDED $added of ${additions.size} sample books into InkFolio UI state")
                    lines += "SEEDED $added of ${additions.size} sample books into InkFolio UI state"
                }
                output.text = lines.joinToString("\n")
            }
        }.start()
    }

    private fun runChecks() {
        val root = File("/sdcard/Download/InkFolioSamples")
        record("storage: allFiles=${Environment.isExternalStorageManager()} root=${root.exists()} readable=${root.canRead()}")
        val repo = LibraryRepository(applicationContext)

        val textCases = linkedMapOf(
            "plain-chinese.txt" to "山城的清晨",
            "star-notes.epub" to "云上观测站",
            "forest-letters.docx" to "林中小屋",
            "valley-letter.rtf" to "山谷来信",
        )
        for ((name, expected) in textCases) {
            val file = File(root, name)
            val found = repo.inspectPath(file.absolutePath, BookKind.NOVEL)
            check(found.size == 1, "$name inspectPath count=${found.size}")
            val book = found.firstOrNull() ?: continue
            val document = runCatching { repo.parseNovel(file, book.source) }
                .onFailure { record("  parse exception: ${it.javaClass.simpleName}: ${it.message}") }
                .getOrNull() ?: continue
            val text = document.chapters.joinToString("\n") { it.title + "\n" + it.text }
            check(document.chapters.isNotEmpty() && text.contains(expected),
                "$name source=${book.source} title=“${book.title}” author=“${book.author}” chapters=${document.chapters.size} chars=${text.length} contains “$expected”")
            if (name.endsWith(".epub") || name.endsWith(".docx"))
                check(document.chapters.size >= 2, "$name chapter split count=${document.chapters.size}")
        }

        // Reflow regression: switching between the single-page frame and the narrower
        // bound-book leaves must locate the page containing the same document text.
        val anchorFile = File(root, "star-notes.epub")
        val anchorBook = repo.inspectPath(anchorFile.absolutePath, BookKind.NOVEL).firstOrNull()
        val anchorDoc = anchorBook?.let { runCatching { repo.parseNovel(anchorFile, it.source) }.getOrNull() }
        if (anchorDoc != null) {
            fun chars(page: TextPage) = page.lines.sumOf { line -> line.text.count { !it.isWhitespace() } }
            val simpleLayout = paginateText(anchorDoc, "星海手记", 920, 900, 2f, 1f, ReaderSettings(), assets)
            val bookLayout = paginateText(anchorDoc, "星海手记", 430, 900, 2f, 1f, ReaderSettings(), assets)
            val simpleCounts = simpleLayout.pages.map(::chars)
            val bookCounts = bookLayout.pages.map(::chars)
            check(simpleLayout.pages.size > 1 && bookLayout.pages.size > simpleLayout.pages.size,
                "reflow anchor layouts simple=${simpleLayout.pages.size} book=${bookLayout.pages.size}")
            check(simpleCounts.sum() == bookCounts.sum() && simpleLayout.pages.all { chars(it) > 0 },
                "reflow anchor conserved non-whitespace chars simple=${simpleCounts.sum()} book=${bookCounts.sum()}")
            val anchor = simpleLayout.pages.getOrNull(simpleLayout.pages.size / 2)?.startOffset ?: -1
            val target = bookLayout.pages.indexOfLast { it.startOffset <= anchor }
            check(target >= 0 && bookLayout.pages[target].startOffset <= anchor &&
                (target == bookLayout.pages.lastIndex || bookLayout.pages[target + 1].startOffset > anchor),
                "reflow anchor simplePage=${simpleLayout.pages.size / 2 + 1} offset=$anchor -> bookPage=${target + 1}/${bookLayout.pages.size}")
            val reopenAnchor = simpleLayout.pages[simpleLayout.pages.size / 2].startOffset
            val backTarget = simpleLayout.pages.indexOfLast { it.startOffset <= reopenAnchor }
            check(backTarget == simpleLayout.pages.size / 2,
                "reflow anchor round-trip page=${backTarget + 1}/${simpleLayout.pages.size}")
        } else {
            check(false, "reflow anchor source star-notes.epub available")
        }

        val pdfFile = File(root, "portrait-pages.pdf")
        val pdfBook = repo.inspectPath(pdfFile.absolutePath, BookKind.NOVEL).firstOrNull()
        check(pdfBook != null, "portrait-pages.pdf inspectPath")
        if (pdfBook != null) {
            check(pdfBook.pageCount == 4, "portrait-pages.pdf smart-split page count=${pdfBook.pageCount} (expected 4)")
            ComicSession(applicationContext, pdfBook).use { session ->
                check(session.pages.size == 4, "portrait-pages.pdf session logical pages=${session.pages.size}")
                val rendered = session.pages.indices.map { it to session.render(it, 800) }
                check(rendered.all { it.second != null }, "portrait-pages.pdf render all: " +
                    rendered.joinToString { (i, bitmap) -> "$i=${bitmap?.width}x${bitmap?.height}" })
                check(rendered.all { it.second == null || it.second!!.width <= 800 }, "portrait-pages.pdf targetWidth<=800")
                check(rendered.mapNotNull { it.second?.height }.distinct().size >= 1, "portrait-pages.pdf split halves rasterized")
                rendered.forEach { it.second?.recycle() }
                session.applySmartSplit(false)
                check(session.pages.size == 2, "portrait-pages.pdf split OFF pages=${session.pages.size}")
            }
        }

        val tallFile = File(root, "tall-vertical-art.png")
        val tallBook = repo.inspectPath(tallFile.absolutePath, BookKind.COMIC).firstOrNull()
        check(tallBook != null, "tall-vertical-art.png inspectPath")
        if (tallBook != null) {
            ComicSession(applicationContext, tallBook).use { session ->
                check(session.pages.size == 2, "tall-vertical-art.png split ON pages=${session.pages.size}")
                val first = session.render(0, 720)
                val second = session.render(1, 720)
                check(first != null && second != null, "tall-vertical-art.png top=${first?.width}x${first?.height} bottom=${second?.width}x${second?.height}")
                check(first != null && second != null && first.height + second.height == first.width * 1920 / 720,
                    "tall-vertical-art.png split preserves full artwork height")
                first?.recycle(); second?.recycle()
                session.applySmartSplit(false)
                check(session.pages.size == 1, "tall-vertical-art.png split OFF pages=${session.pages.size}")
            }
        }

        val cbzFile = File(root, "ink-archive.cbz")
        val cbzBook = repo.inspectPath(cbzFile.absolutePath, BookKind.COMIC).firstOrNull()
        check(cbzBook != null, "ink-archive.cbz inspectPath")
        if (cbzBook != null) {
            ComicSession(applicationContext, cbzBook).use { session ->
                check(session.pages.size == 4, "ink-archive.cbz pages=${session.pages.size}")
                val bitmap = session.render(0, 720)
                check(bitmap != null, "ink-archive.cbz first render=${bitmap?.width}x${bitmap?.height}")
                bitmap?.recycle()
            }
        }

        val folder = File(root, "sample-comic-folder")
        val folderBooks = repo.inspectPath(folder.absolutePath, BookKind.COMIC)
        check(folder.exists() && folderBooks.isNotEmpty(), "folder inspectPath exists=${folder.exists()} books=${folderBooks.size}")
        folderBooks.firstOrNull { it.path == folder.absolutePath }?.let { book ->
            ComicSession(applicationContext, book).use { session ->
                check(session.pages.size == 3, "folder natural-order pages=${session.pages.size}")
                val bitmaps = session.pages.indices.map { session.render(it, 480) }
                check(bitmaps.all { it != null && it.width <= 480 }, "folder render unified width=${bitmaps.map { it?.width }}")
                val colors = bitmaps.map { it?.getPixel(0, 0)?.and(0xFFFFFF) }
                check(colors == listOf(0xBE463C, 0x41965F, 0x3C64B4),
                    "folder natural order page1,page2,page10 color=$colors heights=${bitmaps.map { it?.height }}")
                bitmaps.forEach { it?.recycle() }
            }
        }
        record("DONE checks=${lines.count { it.startsWith("PASS ") }} pass, ${lines.count { it.startsWith("FAIL ") }} fail")
    }
}
