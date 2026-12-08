package com.asnproject.asnpdf.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReorderLogicTest {

    private fun column(vararg heights: Float, gap: Float = 8f): List<Slot> {
        var y = 0f
        return heights.mapIndexed { i, h ->
            Slot(key = "k$i", index = i, x = 0f, y = y, width = 0f, height = h).also { y += h + gap }
        }
    }

    @Test
    fun listNoSwapWhileEdgeHasNotPassedNeighbourMidpoint() {
        val slots = column(60f, 60f, 60f)
        // item 0 diseret ke bawah: tepi bawahnya (top + 60) masih sebelum titik tengah item 1 (98)
        assertNull(listSwapTarget(slots, "k0", top = 30f))
    }

    @Test
    fun listSwapsDownOncePastNeighbourMidpoint() {
        val slots = column(60f, 60f, 60f)
        assertEquals("k1", listSwapTarget(slots, "k0", top = 40f)?.key)
    }

    @Test
    fun listSwapsUpOncePastNeighbourMidpoint() {
        val slots = column(60f, 60f, 60f)
        // item 1 (y=68) diseret ke atas hingga top < titik tengah item 0 (30)
        assertEquals("k0", listSwapTarget(slots, "k1", top = 20f)?.key)
    }

    @Test
    fun listFastDragPicksFarthestPassedNeighbour() {
        val slots = column(60f, 60f, 60f, 60f)
        assertEquals("k3", listSwapTarget(slots, "k0", top = 200f)?.key)
    }

    @Test
    fun listDoesNotPingPongAfterSwapWithTallerItem() {
        // Item 0 (tinggi 120) baru saja bertukar melewati item 1 (tinggi 40) dan kini berada di indeks 1.
        // Posisi jari tidak berubah: tidak boleh langsung bertukar balik.
        val before = listOf(
            Slot("a", 0, 0f, 0f, 0f, 120f),
            Slot("b", 1, 0f, 128f, 0f, 40f)
        )
        val top = 30f
        assertEquals("b", listSwapTarget(before, "a", top)?.key)
        val after = listOf(
            Slot("b", 0, 0f, 0f, 0f, 40f),
            Slot("a", 1, 0f, 48f, 0f, 120f)
        )
        assertNull(listSwapTarget(after, "a", top))
    }

    @Test
    fun listUnknownDraggedKeyYieldsNoTarget() {
        assertNull(listSwapTarget(column(60f, 60f), "zzz", top = 0f))
    }

    @Test
    fun gridPicksCellContainingCenter() {
        val slots = listOf(
            Slot(1L, 0, 0f, 0f, 100f, 140f),
            Slot(2L, 1, 112f, 0f, 100f, 140f),
            Slot(3L, 2, 0f, 152f, 100f, 140f)
        )
        assertEquals(2L, gridSwapTarget(slots, 1L, left = 100f, top = 10f)?.key)
        assertEquals(3L, gridSwapTarget(slots, 1L, left = 5f, top = 150f)?.key)
    }

    @Test
    fun gridIgnoresGapsAndOwnCell() {
        val slots = listOf(
            Slot(1L, 0, 0f, 0f, 100f, 140f),
            Slot(2L, 1, 112f, 0f, 100f, 140f)
        )
        assertNull(gridSwapTarget(slots, 1L, left = 0f, top = 0f))
        // titik tengah (106, 70) jatuh di celah 100..112
        assertNull(gridSwapTarget(slots, 1L, left = 56f, top = 0f))
    }

    @Test
    fun autoScrollIsZeroInTheMiddleAndSignedAtEdges() {
        assertEquals(0f, autoScrollDelta(300f, 400f, 0f, 1000f, 0.016f), 0f)
        assertTrue(autoScrollDelta(0f, 100f, 0f, 1000f, 0.016f) < 0f)
        assertTrue(autoScrollDelta(900f, 1000f, 0f, 1000f, 0.016f) > 0f)
    }

    @Test
    fun autoScrollSpeedGrowsWithDepthAndIsCapped() {
        val shallow = autoScrollDelta(120f, 220f, 0f, 1000f, 0.016f)
        val deep = autoScrollDelta(20f, 120f, 0f, 1000f, 0.016f)
        assertTrue(deep < shallow) // lebih negatif = lebih cepat ke atas
        val beyond = autoScrollDelta(-500f, -400f, 0f, 1000f, 0.016f)
        assertEquals(-AUTO_SCROLL_MAX_SPEED * 0.016f, beyond, 1e-3f)
    }

    @Test
    fun autoScrollIsFrameRateIndependentAndClampsLongFrames() {
        val oneFrame = autoScrollDelta(0f, 100f, 0f, 1000f, 0.016f)
        val twoHalfFrames = 2 * autoScrollDelta(0f, 100f, 0f, 1000f, 0.008f)
        assertEquals(oneFrame, twoHalfFrames, 1e-3f)
        assertEquals(
            autoScrollDelta(0f, 100f, 0f, 1000f, MAX_FRAME_SECONDS),
            autoScrollDelta(0f, 100f, 0f, 1000f, 5f),
            0f
        )
        assertEquals(0f, autoScrollDelta(0f, 100f, 0f, 1000f, 0f), 0f)
    }
}
