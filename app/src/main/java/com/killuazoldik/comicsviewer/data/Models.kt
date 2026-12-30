package com.killuazoldik.comicsviewer.data

import org.json.JSONObject

enum class BookKind(val label: String) { NOVEL("小说"), COMIC("漫画") }

enum class BookSource { TEXT, PDF, IMAGES, ARCHIVE, EPUB, DOCX, HTML, MARKDOWN, FB2, RTF }

data class Book(
    val id: String,
    val title: String,
    val author: String,
    val kind: BookKind,
    val format: String,
    val source: BookSource,
    val path: String,
    val sizeBytes: Long = 0L,
    val pageCount: Int = 0,
    var progress: Int = 0,
    val demo: Boolean = false,
    val accent: Int = 0xFF6677AA.toInt(),
    val addedAt: Long = System.currentTimeMillis(),
    /** Set for books discovered by the configured comic-path scan; null for manual imports. */
    val autoRoot: String? = null,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("title", title); put("author", author); put("kind", kind.name)
        put("format", format); put("source", source.name); put("path", path)
        put("sizeBytes", sizeBytes); put("pageCount", pageCount); put("progress", progress)
        put("demo", demo); put("accent", accent); put("addedAt", addedAt)
        put("autoRoot", autoRoot ?: JSONObject.NULL)
    }
}

fun JSONObject.toBook(): Book? = runCatching {
    Book(
        id = getString("id"), title = getString("title"), author = optString("author", "未知作者"),
        kind = BookKind.valueOf(getString("kind")), format = getString("format"),
        source = BookSource.valueOf(getString("source")), path = getString("path"),
        sizeBytes = optLong("sizeBytes"), pageCount = optInt("pageCount"), progress = optInt("progress"),
        demo = optBoolean("demo"), accent = optInt("accent", 0xFF6677AA.toInt()),
        addedAt = optLong("addedAt"),
        autoRoot = optString("autoRoot", "").takeIf { it.isNotBlank() },
    )
}.getOrNull()

data class Chapter(val title: String, val text: String)
data class BookDocument(
    val chapters: List<Chapter>, val isRtl: Boolean = false,
    val title: String = "", val author: String = "",
)

data class PaperTone(val name: String, val argb: Long)
data class InkTone(val name: String, val argb: Long)
data class ReaderFont(val name: String, val asset: String)

val PAPER_TONES = listOf(
    PaperTone("月白", 0xFFFAF7F0), PaperTone("宣纸", 0xFFF2E8D2), PaperTone("青笺", 0xFFDDE9DF),
    PaperTone("夜读", 0xFF1B2028), PaperTone("黛紫", 0xFF24202D),
)
val INK_TONES = listOf(
    InkTone("墨黑", 0xFF25272B), InkTone("胡桃", 0xFF4D3B30), InkTone("靛青", 0xFF273E59),
    InkTone("月白", 0xFFEDE8DC), InkTone("鎏金", 0xFFB9A16E),
)
val READER_FONTS = listOf(
    ReaderFont("霞鹜文楷", "fonts/wenkai.ttf"), ReaderFont("思源宋体", "fonts/serif.ttf"),
    ReaderFont("思源黑体", "fonts/sans.ttf"), ReaderFont("系统字体", ""),
)

data class ReaderSettings(
    /** false = two pages side by side; true = one page filling the normal reading frame. */
    val singlePage: Boolean = false,
    val paperIndex: Int = 1,
    val inkIndex: Int = 0,
    val fontIndex: Int = 1,
    val fontSize: Float = 21f,
    val lineSpacing: Float = 1.72f,
    val pageAnimation: Boolean = true,
    val animationMs: Int = 520,
    val autoPage: Boolean = false,
    val autoSeconds: Int = 8,
    val smartSplit: Boolean = true,
    val comicDirectionRtl: Boolean = true,
    val readingDirectionRtl: Boolean = false,
    val showPageNumber: Boolean = true,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("singlePage", singlePage)
        put("paperIndex", paperIndex); put("inkIndex", inkIndex); put("fontIndex", fontIndex)
        put("fontSize", fontSize.toDouble()); put("lineSpacing", lineSpacing.toDouble())
        put("pageAnimation", pageAnimation); put("animationMs", animationMs)
        put("autoPage", autoPage); put("autoSeconds", autoSeconds); put("smartSplit", smartSplit)
        put("comicDirectionRtl", comicDirectionRtl); put("readingDirectionRtl", readingDirectionRtl)
        put("showPageNumber", showPageNumber)
    }
}

fun JSONObject.toSettings(): ReaderSettings {
    // Development builds before 1.0 stored an appearance choice (0 = double, 1 = single).
    // Keep that choice as the normal page-display preference for existing installations.
    val singlePage = if (has("singlePage")) optBoolean("singlePage", false)
    else optInt("readerStyleIndex", 0) == 1
    return ReaderSettings(
        singlePage,
        optInt("paperIndex", 1), optInt("inkIndex", 0), optInt("fontIndex", 1),
        optDouble("fontSize", 21.0).toFloat(), optDouble("lineSpacing", 1.72).toFloat(),
        optBoolean("pageAnimation", true), optInt("animationMs", 520), optBoolean("autoPage", false),
        optInt("autoSeconds", 8), optBoolean("smartSplit", true), optBoolean("comicDirectionRtl", true),
        optBoolean("readingDirectionRtl", false), optBoolean("showPageNumber", true),
    )
}
