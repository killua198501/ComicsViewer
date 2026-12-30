package com.killuazoldik.comicsviewer.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import com.killuazoldik.comicsviewer.data.Book
import com.killuazoldik.comicsviewer.data.INK_TONES
import com.killuazoldik.comicsviewer.data.PAPER_TONES
import com.killuazoldik.comicsviewer.data.ReaderSettings

/** Draws a fully typeset page into a native canvas (used both on screen and for projecting a page). */
fun drawTextPage(
    canvas: Canvas, width: Float, height: Float, page: TextPage, pageIndex: Int, totalPages: Int,
    layout: TextLayout, book: Book, settings: ReaderSettings,
) {
    val paper = PAPER_TONES.getOrElse(settings.paperIndex) { PAPER_TONES[1] }.argb.toInt()
    val ink = INK_TONES.getOrElse(settings.inkIndex) { INK_TONES[0] }.argb.toInt()
    val darkPaper = (paper and 0x00FFFFFF) == 0x001B2028 || (paper and 0x00FFFFFF) == 0x0024202D
    canvas.drawColor(paper)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = layout.typeface; color = ink; textSize = layout.fontSizePx
    }
    val rtl = layout.isRtl

    // Running header: book title, quiet and centered.
    val runningSize = (layout.fontSizePx * 0.46f).coerceAtLeast(17f)
    val headerPaint = Paint(paint).apply {
        textSize = runningSize; alpha = if (darkPaper) 124 else 118; textAlign = Paint.Align.CENTER; letterSpacing = 0.12f
    }
    val header = if (book.title.length > 22) book.title.take(21) + "…" else book.title
    canvas.drawText(header, width / 2f, layout.topPaddingPx * 0.42f, headerPaint)

    // Very soft top/bottom paper rules, like a finely printed edition.
    val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink; alpha = if (darkPaper) 34 else 26; strokeWidth = 1f
    }
    val margin = layout.horizontalPaddingPx
    canvas.drawLine(width / 2f - 13f, layout.topPaddingPx * 0.69f, width / 2f + 13f, layout.topPaddingPx * 0.69f, rule)

    var y = layout.topPaddingPx
    for (line in page.lines) {
        when (line.kind) {
            1 -> {
                paint.typeface = layout.boldTypeface
                paint.textSize = layout.headingSizePx
                val fm = paint.fontMetrics
                val baseline = y + (layout.headingLineHeightPx - (fm.descent - fm.ascent)) / 2f - fm.ascent
                if (rtl) {
                    paint.textAlign = Paint.Align.RIGHT
                    canvas.drawText(line.text, width - margin, baseline, paint)
                } else {
                    paint.textAlign = Paint.Align.LEFT
                    canvas.drawText(line.text, margin, baseline, paint)
                }
                y += layout.headingLineHeightPx
            }
            2 -> {
                val accent = if (darkPaper) 0xFFD7B68B.toInt() else 0xFFB6844F.toInt()
                val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; alpha = 190; strokeWidth = 2.2f }
                val ax = if (rtl) width - margin - 38f else margin
                canvas.drawLine(ax, y + layout.headingGapPx * 0.36f, ax + 38f, y + layout.headingGapPx * 0.36f, accentPaint)
                y += layout.headingGapPx
            }
            else -> {
                paint.typeface = layout.typeface
                paint.textSize = layout.fontSizePx
                val fm = paint.fontMetrics
                val baseline = y + (layout.lineHeightPx - (fm.descent - fm.ascent)) / 2f - fm.ascent
                if (rtl) {
                    paint.textAlign = Paint.Align.RIGHT
                    canvas.drawText(line.text, width - margin, baseline, paint)
                } else {
                    paint.textAlign = Paint.Align.LEFT
                    canvas.drawText(line.text, margin, baseline, paint)
                }
                y += layout.lineHeightPx
            }
        }
    }

    // Folio at the foot of the page.
    val footerY = height - layout.bottomPaddingPx * 0.42f
    canvas.drawLine(width / 2f - 13f, footerY - runningSize * 0.95f, width / 2f + 13f, footerY - runningSize * 0.95f, rule)
    val footerPaint = Paint(paint).apply {
        textSize = runningSize; alpha = if (darkPaper) 150 else 135; textAlign = Paint.Align.CENTER; letterSpacing = 0.12f; typeface = layout.typeface
    }
    canvas.drawText("${pageIndex + 1}  /  $totalPages", width / 2f, footerY, footerPaint)
}
