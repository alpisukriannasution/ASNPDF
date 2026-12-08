package com.asnproject.asnpdf.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class EditorModelTest {

    private val pages = List(5) { EditPage(id = it.toLong(), source = it) }

    @Test
    fun moveForwardPlacesItemAtTargetPosition() {
        assertEquals(listOf(1L, 2L, 3L, 0L, 4L), pages.moveItem(0, 3).map { it.id })
    }

    @Test
    fun moveBackwardPlacesItemAtTargetPosition() {
        assertEquals(listOf(0L, 4L, 1L, 2L, 3L), pages.moveItem(4, 1).map { it.id })
    }

    @Test
    fun moveWithUnknownOrSameIdKeepsList() {
        assertSame(pages, pages.moveItem(2, 2))
        assertSame(pages, pages.moveItem(2, 99))
    }

    @Test
    fun rotateOnlyAffectsSelectedPagesAndWraps() {
        val once = pages.rotate(setOf(1L, 3L))
        assertEquals(listOf(0, 90, 0, 90, 0), once.map { it.rotation })
        val fourTimes = (1..3).fold(once) { acc, _ -> acc.rotate(setOf(1L)) }
        assertEquals(0, fourTimes[1].rotation)
        assertEquals(90, fourTimes[3].rotation)
    }

    @Test
    fun removeAndOnlySplitBySelection() {
        val ids = setOf(1L, 2L)
        assertEquals(listOf(0L, 3L, 4L), pages.remove(ids).map { it.id })
        assertEquals(listOf(1L, 2L), pages.only(ids).map { it.id })
    }

    @Test
    fun specsKeepSourceIndexAndRotation() {
        val specs = pages.rotate(setOf(2L)).moveItem(2, 0).toSpecs()
        assertEquals(2, specs.first().sourceIndex)
        assertEquals(90, specs.first().rotation)
    }
}
