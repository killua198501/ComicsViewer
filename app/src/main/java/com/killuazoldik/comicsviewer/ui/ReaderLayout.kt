package com.killuazoldik.comicsviewer.ui

import com.killuazoldik.comicsviewer.data.LogicalPage
import kotlin.math.roundToInt

/** A source raster fitted with "contain" semantics inside a rectangular reading slot. */
data class FittedPage(val left: Int, val top: Int, val width: Int, val height: Int)

/**
 * Scales a page proportionally so that it is fully visible and centred.
 *
 * Fit is deliberately independent from the page format and from the adjacent page:
 * the same source dimensions inside the same slot must always produce the same box.
 */
fun fitPage(sourceWidth: Int, sourceHeight: Int, containerWidth: Int, containerHeight: Int): FittedPage {
    if (sourceWidth <= 0 || sourceHeight <= 0 || containerWidth <= 0 || containerHeight <= 0) {
        return FittedPage(0, 0, 0, 0)
    }
    val scale = minOf(
        containerWidth.toDouble() / sourceWidth.toDouble(),
        containerHeight.toDouble() / sourceHeight.toDouble(),
    )
    val width = (sourceWidth * scale).roundToInt().coerceIn(1, containerWidth)
    val height = (sourceHeight * scale).roundToInt().coerceIn(1, containerHeight)
    return FittedPage((containerWidth - width) / 2, (containerHeight - height) / 2, width, height)
}

/** Spread grouping for prose and other paginated text. */
fun buildTextSpreads(totalPages: Int, singlePage: Boolean): List<List<Int>> {
    if (totalPages <= 0) return emptyList()
    return if (singlePage) (0 until totalPages).map { listOf(it) }
    else (0 until totalPages).chunked(2)
}

/**
 * Spread grouping for fixed-layout artwork.
 *
 * A wide landscape plate always gets the entire reading frame by itself. A tall page cut
 * into upper/lower logical pages keeps those two halves on consecutive groups, never on
 * the same spread. All remaining pages pair from left to right. In single-page display
 * every group contains exactly one logical page.
 */
fun buildVisualSpreads(
    logical: List<LogicalPage>,
    wideAt: (Int) -> Boolean,
    singlePage: Boolean,
): List<List<Int>> {
    if (logical.isEmpty()) return emptyList()
    if (singlePage) return logical.indices.map { listOf(it) }

    fun needsSoloSpread(index: Int): Boolean {
        if (wideAt(index)) return true
        val page = logical[index]
        if (page.part != 0) return true
        val next = logical.getOrNull(index + 1)
        return next != null && next.part == 1 && next.sourceIndex == page.sourceIndex
    }

    val groups = mutableListOf<List<Int>>()
    var index = 0
    while (index < logical.size) {
        val current = logical[index]
        if (!needsSoloSpread(index)) {
            val next = logical.getOrNull(index + 1)
            if (next != null && next.part == 0 && next.sourceIndex != current.sourceIndex && !needsSoloSpread(index + 1)) {
                groups += listOf(index, index + 1)
                index += 2
                continue
            }
        }
        groups += listOf(index)
        index++
    }
    return groups
}
