package com.killuazoldik.comicsviewer.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class InkFolioState(context: Context) {
    val appContext: Context = context.applicationContext
    val repository = LibraryRepository(appContext)
    private val prefs = appContext.getSharedPreferences("inkfolio", Context.MODE_PRIVATE)
    val books = mutableStateListOf<Book>()
    var settings by mutableStateOf(ReaderSettings())
        private set
    var screen by mutableStateOf("library")
    var activeBookId by mutableStateOf<String?>(null)
    var toast by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)
    var comicRoot by mutableStateOf(prefs.getString("comicRoot", "").orEmpty())
        private set
    var novelRoot by mutableStateOf(prefs.getString("novelRoot", "").orEmpty())
        private set
    var scanningKind by mutableStateOf<BookKind?>(null)
        private set
    val scanning: Boolean get() = scanningKind != null
    private var toastSerial = 0
    private val pendingScans = mutableSetOf<BookKind>()
    private val pendingAnnounce = mutableSetOf<BookKind>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    init {
        load()
        if (comicRoot.isNotBlank()) rescanComicRoot(announce = false)
        if (novelRoot.isNotBlank()) rescanNovelRoot(announce = false)
    }

    private fun load() {
        settings = runCatching { JSONObject(prefs.getString("settings", "{}")!!).toSettings() }.getOrDefault(ReaderSettings())
        // Demo assets are packaged in the APK and extracted on first launch. Re-materialize
        // them here so upgrades that predate the assets are repaired automatically.
        val demoBooks = runCatching { repository.seedDemo() }.getOrElse { emptyList() }
        val saved = prefs.getString("books", null)
        if (saved != null) {
            runCatching {
                val array = JSONArray(saved)
                for (i in 0 until array.length()) array.optJSONObject(i)?.toBook()?.let { b ->
                    if (b.source != BookSource.IMAGES || java.io.File(b.path).exists() || b.kind == BookKind.COMIC)
                        books += b
                }
            }
        }
        if (books.isEmpty()) {
            books.addAll(demoBooks)
            persistBooks()
        } else {
            for (index in books.indices) {
                val book = books[index]
                if (!book.demo) continue
                demoBooks.firstOrNull { it.id == book.id }?.let { fresh ->
                    books[index] = book.copy(path = fresh.path, sizeBytes = fresh.sizeBytes, pageCount = fresh.pageCount)
                }
            }
        }
    }

    fun persistBooks() {
        val array = JSONArray()
        books.forEach { array.put(it.toJson()) }
        // Synchronous commit: reader progress and visual preferences must survive
        // being covered by PICO system windows such as the image viewer.
        prefs.edit().putString("books", array.toString()).commit()
    }

    fun updateSettings(transform: (ReaderSettings) -> ReaderSettings) {
        settings = transform(settings)
        prefs.edit().putString("settings", settings.toJson().toString()).commit()
    }

    fun addBooks(newBooks: List<Book>): Int {
        var count = 0
        for (b in newBooks) {
            val duplicate = books.any { it.path == b.path && it.kind == b.kind && it.format == b.format }
            if (!duplicate) { books.add(0, b); count++ }
        }
        if (count > 0) persistBooks()
        return count
    }

    fun removeBook(book: Book) {
        books.removeAll { it.id == book.id }
        persistBooks()
    }

    /** Set the comic library root and immediately sync every supported comic below it. */
    fun selectComicRoot(path: String) = selectRoot(BookKind.COMIC, path)

    /** Set the novel library root and immediately sync every supported document below it. */
    fun selectNovelRoot(path: String) = selectRoot(BookKind.NOVEL, path)

    private fun rootTag(kind: BookKind, root: String): String =
        if (kind == BookKind.COMIC) root else "novel:$root"

    private fun selectRoot(kind: BookKind, path: String) {
        val normalized = File(path.trim()).absolutePath
        val previous = if (kind == BookKind.COMIC) comicRoot else novelRoot
        if (previous.isNotBlank() && previous != normalized) {
            books.removeAll { it.autoRoot == rootTag(kind, previous) }
            persistBooks()
        }
        if (kind == BookKind.COMIC) {
            comicRoot = normalized
            prefs.edit().putString("comicRoot", normalized).commit()
        } else {
            novelRoot = normalized
            prefs.edit().putString("novelRoot", normalized).commit()
        }
        rescanRoot(kind, announce = true)
    }

    fun clearComicRoot() = clearRoot(BookKind.COMIC)

    fun clearNovelRoot() = clearRoot(BookKind.NOVEL)

    private fun clearRoot(kind: BookKind) {
        val previous = if (kind == BookKind.COMIC) comicRoot else novelRoot
        if (kind == BookKind.COMIC) {
            comicRoot = ""
            prefs.edit().remove("comicRoot").commit()
        } else {
            novelRoot = ""
            prefs.edit().remove("novelRoot").commit()
        }
        if (previous.isNotBlank()) {
            books.removeAll { it.autoRoot == rootTag(kind, previous) }
            persistBooks()
        }
        message(if (kind == BookKind.COMIC) "已清除漫画路径" else "已清除小说路径")
    }

    /** Scan the configured comic root off the main thread, merging results on the main thread. */
    fun rescanComicRoot(announce: Boolean = false) = rescanRoot(BookKind.COMIC, announce)

    /** Scan the configured novel root off the main thread, merging results on the main thread. */
    fun rescanNovelRoot(announce: Boolean = false) = rescanRoot(BookKind.NOVEL, announce)

    private fun rescanRoot(kind: BookKind, announce: Boolean) {
        val root = if (kind == BookKind.COMIC) comicRoot else novelRoot
        if (root.isBlank()) {
            if (announce) message(if (kind == BookKind.COMIC) "请先设置漫画路径" else "请先设置小说路径")
            return
        }
        if (scanning) {
            pendingScans.add(kind)
            if (announce) pendingAnnounce.add(kind)
            return
        }
        scanningKind = kind
        val rootFile = File(root)
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    if (kind == BookKind.COMIC) repository.scanComicRoot(rootFile)
                    else repository.scanNovelRoot(rootFile)
                }
            }
            val scanned = result.getOrNull()
            val currentRoot = if (kind == BookKind.COMIC) comicRoot else novelRoot
            if (root != currentRoot) {
                // The user picked another root while this scan was running; discard the stale pass.
                scanningKind = null
                finishQueuedScan()
                return@launch
            }
            if (scanned == null) {
                scanningKind = null
                if (announce) {
                    message(
                        (if (kind == BookKind.COMIC) "无法读取漫画路径：" else "无法读取小说路径：") +
                            (result.exceptionOrNull()?.message ?: "没有访问权限")
                    )
                }
                finishQueuedScan()
                return@launch
            }
            val tag = rootTag(kind, root)
            val scannedKeys = scanned.map { it.path + "|" + it.source.name + "|" + it.format }.toSet()
            books.removeAll { it.autoRoot == tag && (it.path + "|" + it.source.name + "|" + it.format) !in scannedKeys }
            var added = 0
            for (candidate in scanned) {
                val index = books.indexOfFirst { it.path == candidate.path && it.source == candidate.source && it.format == candidate.format }
                if (index >= 0) {
                    val old = books[index]
                    books[index] = old.copy(
                        title = candidate.title, author = candidate.author, kind = candidate.kind,
                        sizeBytes = candidate.sizeBytes, pageCount = candidate.pageCount,
                        accent = candidate.accent, autoRoot = tag,
                    )
                } else {
                    books.add(0, candidate.copy(autoRoot = tag))
                    added++
                }
            }
            persistBooks()
            scanningKind = null
            if (announce) {
                message(
                    if (scanned.isEmpty()) {
                        if (kind == BookKind.COMIC) "路径下没有找到支持的漫画文件" else "路径下没有找到支持的小说文件"
                    } else {
                        (if (kind == BookKind.COMIC) "已读取 ${scanned.size} 本漫画" else "已读取 ${scanned.size} 本小说") +
                            if (added > 0) " · 新增 $added 本" else ""
                    },
                )
            }
            finishQueuedScan()
        }
    }

    private fun finishQueuedScan() {
        while (pendingScans.isNotEmpty()) {
            val kind = pendingScans.first()
            pendingScans.remove(kind)
            val announce = pendingAnnounce.remove(kind)
            val root = if (kind == BookKind.COMIC) comicRoot else novelRoot
            if (root.isNotBlank()) {
                rescanRoot(kind, announce)
                return
            }
        }
        pendingAnnounce.clear()
    }

    fun updateProgress(bookId: String, value: Int) {
        val index = books.indexOfFirst { it.id == bookId }
        if (index >= 0) { books[index].progress = value; persistBooks() }
    }

    fun openBook(book: Book) { activeBookId = book.id }
    fun closeReader() { activeBookId = null }
    fun activeBook(): Book? = books.firstOrNull { it.id == activeBookId }

    fun message(text: String) {
        toastSerial++
        toast = text
        val serial = toastSerial
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ if (toastSerial == serial) toast = null }, 2600)
    }
}
