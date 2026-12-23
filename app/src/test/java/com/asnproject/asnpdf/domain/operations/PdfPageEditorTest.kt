package com.asnproject.asnpdf.domain.operations

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE)
class PdfPageEditorTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = RuntimeEnvironment.getApplication()
        PDFBoxResourceLoader.init(context)
        context.cacheDir.mkdirs()
    }

    private fun createPdf(pages: Int): File {
        val file = File.createTempFile("editor_", ".pdf", context.cacheDir)
        PDDocument().use { document ->
            repeat(pages) { index ->
                document.addPage(PDPage(PDRectangle(100f + index * 10f, 200f)))
            }
            document.save(file)
        }
        return file
    }

    private fun widths(bytes: ByteArray): List<Float> =
        PDDocument.load(bytes).use { document -> document.pages.map { it.mediaBox.width } }

    @Test
    fun reorderDeleteAndRotate() = runBlocking<Unit> {
        val source = createPdf(4)
        val output = ByteArrayOutputStream()

        val result = PdfPageEditor.export(
            source,
            listOf(PageSpec(3, 90), PageSpec(0), PageSpec(1, 270)),
            output
        )

        assertTrue(result.isSuccess)
        assertEquals(listOf(130f, 100f, 110f), widths(output.toByteArray()))
        PDDocument.load(output.toByteArray()).use { document ->
            assertEquals(90, document.getPage(0).rotation)
            assertEquals(0, document.getPage(1).rotation)
            assertEquals(270, document.getPage(2).rotation)
        }
        source.delete()
    }

    @Test
    fun extractSubsetKeepsOnlyRequestedPages() = runBlocking<Unit> {
        val source = createPdf(5)
        val output = ByteArrayOutputStream()

        val result = PdfPageEditor.export(source, listOf(PageSpec(1), PageSpec(2)), output)

        assertTrue(result.isSuccess)
        assertEquals(listOf(110f, 120f), widths(output.toByteArray()))
        source.delete()
    }

    @Test
    fun rejectsEmptyDuplicateAndOutOfRangeSelections() = runBlocking<Unit> {
        val source = createPdf(2)

        assertTrue(PdfPageEditor.export(source, emptyList(), ByteArrayOutputStream()).isFailure)
        assertTrue(PdfPageEditor.export(source, listOf(PageSpec(0), PageSpec(0)), ByteArrayOutputStream()).isFailure)
        assertTrue(PdfPageEditor.export(source, listOf(PageSpec(5)), ByteArrayOutputStream()).isFailure)
        source.delete()
    }

    @Test
    fun normalizeRotationWrapsAround() {
        assertEquals(270, PdfPageEditor.normalizeRotation(-90))
        assertEquals(90, PdfPageEditor.normalizeRotation(450))
        assertEquals(0, PdfPageEditor.normalizeRotation(360))
    }
}
