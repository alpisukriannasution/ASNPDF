package com.asnproject.asnpdf.domain.operations

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE)
class PdfCompressorTest {

    private lateinit var context: Context
    private lateinit var pdfCompressor: PdfCompressor

    @Before
    fun setup() {
        context = RuntimeEnvironment.getApplication()
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
        pdfCompressor = PdfCompressor()

        context.cacheDir.mkdirs()
    }

    @Test
    fun testCompressPdf_basic() = runBlocking<Unit> {

        val inputFile = File(context.cacheDir, "test_input.pdf")
        createTestPdf(inputFile)

        val outputFile = File(context.cacheDir, "test_output.pdf")
        val outputStream = FileOutputStream(outputFile)

        val result = pdfCompressor.compressPdf(
            context = context,
            inputUri = Uri.fromFile(inputFile),
            outputStream = outputStream,
            level = CompressionLevel.MEDIUM
        )

        outputStream.close()

        assertTrue("Compression should succeed", result.isSuccess)

        assertTrue(outputFile.exists())
        val outputDoc = PDDocument.load(outputFile)
        assertEquals(1, outputDoc.numberOfPages)
        outputDoc.close()
    }

    @Test
    fun testCompressPdf_cancellation() = runBlocking<Unit> {

        val inputFile = File(context.cacheDir, "test_large.pdf")

        createLargeTestPdf(inputFile, pages = 1000)

        val outputFile = File(context.cacheDir, "test_cancelled.pdf")
        val outputStream = FileOutputStream(outputFile)

        val job = async {
            pdfCompressor.compressPdf(
                context = context,
                inputUri = Uri.fromFile(inputFile),
                outputStream = outputStream,
                level = CompressionLevel.HIGH
            )
        }

        kotlinx.coroutines.delay(50)

        job.cancel()

        try {
            val result = job.await()

            val exception = result.exceptionOrNull()
            if (exception is CancellationException) {
                throw AssertionError("CancellationException was caught and wrapped in Result. It should be rethrown.")
            }

            if (result.isSuccess) {

                 throw AssertionError("Compression finished too fast! Increase workload.")
            }

             throw AssertionError("Should have thrown CancellationException but returned $result")
        } catch (e: CancellationException) {

        }

        outputStream.close()
    }

    @Test
    fun testCompressPdf_sharedImages_deduplication() = runBlocking<Unit> {

        val inputFile = File(context.cacheDir, "test_shared.pdf")
        createSharedImagePdf(inputFile, pages = 3)

        val outputFile = File(context.cacheDir, "test_shared_output.pdf")
        val outputStream = FileOutputStream(outputFile)

        val result = pdfCompressor.compressPdf(
            context = context,
            inputUri = Uri.fromFile(inputFile),
            outputStream = outputStream,
            level = CompressionLevel.MEDIUM
        )
        outputStream.close()

        assertTrue(result.isSuccess)

        val outputDoc = PDDocument.load(outputFile)
        val uniqueImages = mutableSetOf<com.tom_roush.pdfbox.cos.COSBase>()

        for (page in outputDoc.pages) {
            val resources = page.resources
            resources.xObjectNames.forEach { name ->
                 val xObject = resources.getXObject(name)
                 if (xObject is com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject) {
                     uniqueImages.add(xObject.cosObject)
                 }
            }
        }

        outputDoc.close()


        assertEquals("Should reuse shared images", 1, uniqueImages.size)
    }

    @Test
    fun testCompressToTarget_alreadySmallerThanTarget_keepsOriginal() = runBlocking<Unit> {
        val inputFile = File(context.cacheDir, "test_target_input.pdf")
        createLargeTestPdf(inputFile, pages = 50)
        val originalSize = inputFile.length()
        assertTrue("Fixture must exceed the small-file threshold", originalSize > 10 * 1024)

        val outputFile = File(context.cacheDir, "test_target_output.pdf")
        val result = FileOutputStream(outputFile).use { out ->
            pdfCompressor.compressPdfToTargetSize(
                context = context,
                inputUri = Uri.fromFile(inputFile),
                outputStream = out,
                targetBytes = originalSize * 2
            )
        }

        assertTrue(result.isSuccess)
        assertEquals(originalSize, result.getOrThrow().compressedSize)
        assertEquals(originalSize, outputFile.length())
    }

    private fun createTestPdf(file: File) {
        val doc = PDDocument()
        val page = PDPage()
        doc.addPage(page)
        PDPageContentStream(doc, page).use { content ->

            content.setNonStrokingColor(0f, 0f, 0f)
            content.addRect(100f, 700f, 100f, 50f)
            content.fill()
        }
        doc.save(file)
        doc.close()
    }

    private fun createLargeTestPdf(file: File, pages: Int) {
        val doc = PDDocument()
        repeat(pages) {
            val page = PDPage()
            doc.addPage(page)
            PDPageContentStream(doc, page).use { content ->
                content.setNonStrokingColor(0f, 0f, 0f)
                content.addRect(100f, 700f, 100f, 50f)
                content.fill()
            }
        }
        doc.save(file)
        doc.close()
    }

    private fun createSharedImagePdf(file: File, pages: Int) {
        val doc = PDDocument()

        val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.RED)

        val pdImage = JPEGFactory.createFromImage(doc, bitmap, 0.8f)

        repeat(pages) {
            val page = PDPage()
            doc.addPage(page)
            PDPageContentStream(doc, page).use { content ->
                content.drawImage(pdImage, 50f, 50f)
            }
        }

        doc.save(file)
        doc.close()
        bitmap.recycle()
    }
}
