package com.killuazoldik.comicsviewer.ui

import android.content.res.AssetManager
import android.graphics.Paint
import android.graphics.Typeface
import com.killuazoldik.comicsviewer.data.BookDocument
import com.killuazoldik.comicsviewer.data.READER_FONTS
import com.killuazoldik.comicsviewer.data.ReaderSettings
import kotlin.math.max

data class TextLine(val text: String, val kind: Int) // 0 body, 1 chapter heading, 2 ornament gap
data class TextPage(
    val lines: List<TextLine>, val chapterTitle: String, val startsChapter: Boolean,
    // Non-whitespace characters before this page in the document. This anchor is
    // independent of page width, font and margins, so changing the reading style
    // can reopen the page that contains the text the reader is looking at.
    val startOffset: Int = 0,
)

data class TextLayout(
    val pages: List<TextPage>, val typeface: Typeface, val boldTypeface: Typeface,
    val fontSizePx: Float, val lineHeightPx: Float, val headingSizePx: Float, val headingLineHeightPx: Float,
    val horizontalPaddingPx: Float, val topPaddingPx: Float, val bottomPaddingPx: Float,
    val headingGapPx: Float, val isRtl: Boolean,
)

fun loadReaderTypeface(assets: AssetManager, index: Int): Typeface {
    val asset = READER_FONTS.getOrNull(index)?.asset.orEmpty()
    return runCatching { if (asset.isNotBlank()) Typeface.createFromAsset(assets, asset) else Typeface.create("serif", Typeface.NORMAL) }
        .getOrElse { Typeface.create("serif", Typeface.NORMAL) }
}

fun paginateText(
    doc: BookDocument, bookTitle: String, pageWidthPx: Int, pageHeightPx: Int,
    density: Float, fontScale: Float, settings: ReaderSettings, assets: AssetManager,
): TextLayout {
    val typeface = loadReaderTypeface(assets, settings.fontIndex)
    val boldTypeface = runCatching { Typeface.create(typeface, Typeface.BOLD) }.getOrDefault(typeface)
    val size = (settings.fontSize * density * fontScale).coerceAtLeast(12f)
    val lineH = size * settings.lineSpacing
    val heading = size * 1.46f
    val headingH = heading * 1.42f
    val padH = pageWidthPx * 0.085f
    val padTop = max(26f * density, pageHeightPx * 0.075f)
    val padBottom = max(38f * density, pageHeightPx * 0.085f)
    val headingGap = max(10f * density, heading * 0.64f)
    val usableW = (pageWidthPx - padH * 2f).coerceAtLeast(40f)
    val usableH = (pageHeightPx - padTop - padBottom).coerceAtLeast(40f)
    val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.typeface = typeface }
    val head = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = heading; this.typeface = boldTypeface }
    val pages = mutableListOf<TextPage>()
    var current = mutableListOf<TextLine>()
    var used = 0f
    var chapterTitle = ""
    var currentStarts = false
    var streamOffset = 0
    var pageStartOffset = 0
    fun flush() {
        if (current.isNotEmpty()) {
            pages += TextPage(current.toList(), chapterTitle, currentStarts, pageStartOffset)
            pageStartOffset = streamOffset
        }
        current = mutableListOf(); used = 0f
    }
    fun appendLine(text: String, kind: Int) {
        val h = when (kind) { 1 -> headingH; 2 -> headingGap; else -> lineH }
        if (used + h > usableH + 0.5f && current.isNotEmpty()) flush()
        current += TextLine(text, kind)
        used += h
        // Whitespace varies with wrapping (trimmed spaces at line boundaries), while
        // non-whitespace characters are conserved by every pagination layout.
        streamOffset += text.count { !it.isWhitespace() }
    }
    for (chapter in doc.chapters) {
        if (chapter.text.isBlank()) continue
        if (current.isNotEmpty()) flush()
        chapterTitle = chapter.title.trim().ifEmpty { "正文" }
        currentStarts = true
        wrapParagraph(chapterTitle, max(usableW - heading * 0.5f, usableW * 0.7f), head).forEach { appendLine(it, 1) }
        appendLine("", 2)
        for (para in chapter.text.split(Regex("\\n\\s*\\n"))) {
            val joined = joinWrapped(para)
            if (joined.isBlank()) continue
            val first = "\u3000\u3000$joined"
            var rest = first
            var firstPart = true
            while (rest.isNotEmpty()) {
                val (take, remaining) = takeLine(body, rest, usableW)
                if (take.isEmpty()) break
                appendLine(take, 0)
                rest = remaining
                if (firstPart) firstPart = false
            }
        }
        flush()
    }
    if (pages.isEmpty()) pages += TextPage(listOf(TextLine("这本书还没有可显示的正文。", 0)), "正文", true, 0)
    return TextLayout(pages, typeface, boldTypeface, size, lineH, heading, headingH, padH, padTop, padBottom, headingGap, doc.isRtl)
}

private fun joinWrapped(paragraph: String): String {
    val lines = paragraph.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.size <= 1) return paragraph.replace(Regex("[ \\t]+"), " ").trim()
    val sb = StringBuilder()
    for (line in lines) {
        if (sb.isNotEmpty()) {
            val a = sb.last(); val b = line.first()
            if (a.code > 127 && b.code > 127) { /* CJK line wraps are kept seamless. */ }
            else sb.append(' ')
        }
        sb.append(line)
    }
    return sb.toString()
}

private fun wrapParagraph(text: String, maxWidth: Float, paint: Paint): List<String> {
    val result = mutableListOf<String>()
    var rest = text
    while (rest.isNotEmpty()) {
        val (line, remaining) = takeLine(paint, rest, maxWidth)
        if (line.isEmpty()) break
        result += line; rest = remaining
    }
    return result
}

private fun takeLine(paint: Paint, text: String, maxWidth: Float): Pair<String, String> {
    if (text.isEmpty()) return "" to ""
    val count = paint.breakText(text, 0, text.length, true, maxWidth, null).coerceAtLeast(1)
    if (count >= text.length) return text.trimEnd() to ""
    var cut = count
    // Do not sever a Latin word when a nearby space is available.
    if (text[cut - 1].isLetterOrDigit() && text[cut - 1].code < 128) {
        var back = cut - 1
        while (back > 0 && text[back].code < 128 && text[back].isLetterOrDigit()) back--
        if (back > (cut * 0.62f).toInt() && back > 0) cut = back
    }
    var line = text.substring(0, cut).trimEnd()
    var rest = text.substring(cut).trimStart()
    // Keep closing punctuation with the preceding character when possible.
    if (rest.isNotEmpty() && rest[0] in "，。！？；：、）》」』…”’" && line.isNotEmpty()) {
        val last = line.last()
        if (last.code < 128 || last.isLetterOrDigit()) {
            line = line.dropLast(1)
            rest = last + rest
        }
    }
    return line to rest
}
