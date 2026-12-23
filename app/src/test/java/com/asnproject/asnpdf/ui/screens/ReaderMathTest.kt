package com.asnproject.asnpdf.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderMathTest {

    private val width = 1000f

    @Test
    fun clampZoomStaysWithinLimits() {
        assertEquals(READER_MIN_ZOOM, clampZoom(0.4f), 0f)
        assertEquals(READER_MAX_ZOOM, clampZoom(9f), 0f)
        assertEquals(2f, clampZoom(2f), 0f)
    }

    @Test
    fun translationNeverExposesPageEdges() {
        assertEquals(0f, clampTranslationX(300f, width, 2f), 0f)
        assertEquals(-1000f, clampTranslationX(-5000f, width, 2f), 0f)
        assertEquals(-250f, clampTranslationX(-250f, width, 2f), 0f)
        assertEquals(0f, clampTranslationX(-80f, width, 1f), 0f)
    }

    @Test
    fun zoomKeepsHorizontalFocalPointStable() {
        val focalX = 400f
        val step = zoomAbout(1f, 0f, width, focalX, 300f, 2f)
        assertEquals(2f, step.scale, 0f)
        // Titik konten di bawah jari sebelum dan sesudah zoom harus sama.
        val before = (focalX - 0f) / 1f
        val after = (focalX - step.translationX) / step.scale
        assertEquals(before, after, 0.001f)
    }

    @Test
    fun zoomKeepsVerticalFocalPointStableViaScrollDelta() {
        val focalY = 300f
        val step = zoomAbout(1f, 0f, width, 500f, focalY, 2f)
        // scroll + fokus/skala harus tetap: 0 + 300/1 == delta + 300/2
        assertEquals(focalY / 1f, step.scrollDelta + focalY / step.scale, 0.001f)
    }

    @Test
    fun zoomBeyondMaxIsIgnored() {
        val step = zoomAbout(READER_MAX_ZOOM, -500f, width, 500f, 500f, 2f)
        assertEquals(READER_MAX_ZOOM, step.scale, 0f)
        assertEquals(0f, step.scrollDelta, 0f)
        assertEquals(-500f, step.translationX, 0f)
    }

    @Test
    fun zoomOutToMinResetsTranslation() {
        val step = zoomAbout(2f, -600f, width, 500f, 500f, 0.1f)
        assertEquals(READER_MIN_ZOOM, step.scale, 0f)
        assertEquals(0f, step.translationX, 0f)
    }

    @Test
    fun renderBucketRoundsUpToFixedSteps() {
        assertEquals(1f, renderBucket(1f), 0f)
        assertEquals(1.5f, renderBucket(1.2f), 0f)
        assertEquals(2f, renderBucket(1.9f), 0f)
        assertEquals(READER_MAX_ZOOM, renderBucket(2.4f), 0f)
    }

    @Test
    fun doubleTapTogglesBetweenFitAndTwoTimes() {
        assertEquals(READER_DOUBLE_TAP_ZOOM, doubleTapTarget(1f), 0f)
        assertEquals(READER_MIN_ZOOM, doubleTapTarget(2f), 0f)
        assertEquals(READER_MIN_ZOOM, doubleTapTarget(1.3f), 0f)
    }
}
