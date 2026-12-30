package com.killuazoldik.comicsviewer.ui

import com.killuazoldik.comicsviewer.data.LogicalPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Pure geometry/layout regressions; these do not need a headset or device. */
class ReaderLayoutTest {
    @Test
    fun portraitRasterIsContainedAndCenteredWithoutDistortion() {
        val fit = fitPage(720, 1011, 900, 800)
        assertEquals(570, fit.width)
        assertEquals(800, fit.height)
        assertEquals(165, fit.left)
        assertEquals(0, fit.top)
        assertTrue(fit.width <= 900 && fit.height <= 800)
        assertTrue(abs(fit.width.toDouble() / fit.height - 720.0 / 1011.0) < 0.002)
    }

    @Test
    fun wideRasterNeverExceedsEitherSlotEdge() {
        val fit = fitPage(1800, 900, 900, 800)
        assertEquals(900, fit.width)
        assertEquals(450, fit.height)
        assertEquals(0, fit.left)
        assertEquals(175, fit.top)
        assertTrue(abs(fit.width.toDouble() / fit.height - 2.0) < 0.001)
    }

    @Test
    fun sameSourceAndSlotAlwaysProduceSameFit() {
        val a = fitPage(1400, 1800, 777, 911)
        val b = fitPage(1400, 1800, 777, 911)
        assertEquals(a, b)
        assertTrue(a.left >= 0 && a.top >= 0)
        assertTrue(a.left + a.width <= 777 && a.top + a.height <= 911)
    }

    @Test
    fun invalidDimensionsDoNotProduceNegativeSizesOrCrash() {
        assertEquals(FittedPage(0, 0, 0, 0), fitPage(0, 900, 500, 500))
        assertEquals(FittedPage(0, 0, 0, 0), fitPage(500, 900, -1, 500))
        assertEquals(FittedPage(0, 0, 0, 0), fitPage(500, 500, 500, 0))
    }

    @Test
    fun textPagesPairNormallyOrStaySingleByPreference() {
        assertEquals(listOf(listOf(0, 1), listOf(2, 3), listOf(4)), buildTextSpreads(5, false))
        assertEquals(listOf(listOf(0), listOf(1), listOf(2)), buildTextSpreads(3, true))
        assertEquals(emptyList<List<Int>>(), buildTextSpreads(0, false))
    }

    @Test
    fun regularArtworkPairsFromLeftToRightWithAnOddTail() {
        val pages = (0 until 5).map { LogicalPage(it, 0) }
        assertEquals(
            listOf(listOf(0, 1), listOf(2, 3), listOf(4)),
            buildVisualSpreads(pages, wideAt = { false }, singlePage = false),
        )
    }

    @Test
    fun everyWidePageGetsTheFullSpreadEvenBesideAnotherWidePage() {
        val pages = (0 until 3).map { LogicalPage(it, 0) }
        assertEquals(
            listOf(listOf(0), listOf(1), listOf(2)),
            buildVisualSpreads(pages, wideAt = { true }, singlePage = false),
        )
    }

    @Test
    fun widePlateSkipsItsNeighborWithoutBreakingFollowingPairs() {
        val pages = (0 until 7).map { LogicalPage(it, 0) }
        assertEquals(
            listOf(listOf(0), listOf(1), listOf(2, 3), listOf(4, 5), listOf(6)),
            buildVisualSpreads(pages, wideAt = { it == 1 }, singlePage = false),
        )
    }

    @Test
    fun splitHalvesNeverOccupyOneSpread() {
        val pages = listOf(
            LogicalPage(0, 0), LogicalPage(0, 1),
            LogicalPage(1, 0), LogicalPage(2, 0), LogicalPage(3, 0),
        )
        assertEquals(
            listOf(listOf(0), listOf(1), listOf(2, 3), listOf(4)),
            buildVisualSpreads(pages, wideAt = { false }, singlePage = false),
        )
    }

    @Test
    fun singlePageModeIgnoresPairingAndWideGrouping() {
        val pages = (0 until 4).map { LogicalPage(it, 0) }
        assertEquals(
            listOf(listOf(0), listOf(1), listOf(2), listOf(3)),
            buildVisualSpreads(pages, wideAt = { it == 1 }, singlePage = true),
        )
    }
}
