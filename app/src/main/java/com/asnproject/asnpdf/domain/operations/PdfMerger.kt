package com.asnproject.asnpdf.domain.operations

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.exifinterface.media.ExifInterface
import com.asnproject.asnpdf.util.MemoryGuard
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream
import java.util.UUID

enum class MergeItemType { PDF, IMAGE }

@Immutable
data class MergeItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val name: String,
    val size: Long,
    val formattedSize: String,
    val type: MergeItemType,
    val pageCount: Int = 1
)

class PdfMerger {

    suspend fun mergeItems(
        context: Context,
        items: List<MergeItem>,
        outputStream: OutputStream,
        onProgress: (Float) -> Unit = {}
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (items.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Minimal 1 berkas diperlukan untuk digabung"))
        }

        val merger = PDFMergerUtility()
        var destination: PDDocument? = null
        var currentName = ""

        try {
            destination = PDDocument(MemoryUsageSetting.setupTempFileOnly())
            val target = destination

            items.forEachIndexed { index, item ->
                ensureActive()
                MemoryGuard.checkMemory("menggabungkan ${item.name}")
                currentName = item.name

                when (item.type) {
                    MergeItemType.PDF -> {
                        val input = context.contentResolver.openInputStream(item.uri)
                            ?: throw IOException("Tidak dapat membuka ${item.name}")
                        input.use {
                            PDDocument.load(it, MemoryUsageSetting.setupTempFileOnly()).use { source ->
                                merger.appendDocument(target, source)
                            }
                        }
                    }
                    MergeItemType.IMAGE -> {
                        val bitmap = loadBitmap(context, item.uri)
                            ?: throw IOException("Tidak dapat memuat gambar ${item.name}")
                        try {
                            addImagePage(target, bitmap)
                        } finally {
                            bitmap.recycle()
                        }
                    }
                }

                onProgress(0.95f * (index + 1) / items.size)
            }

            ensureActive()
            target.save(outputStream)
            outputStream.flush()
            onProgress(1f)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: InvalidPasswordException) {
            Result.failure(IllegalStateException("$currentName dilindungi kata sandi", e))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                destination?.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun loadBitmap(context: Context, uri: Uri): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

            var sampleSize = 1
            while (bounds.outWidth / sampleSize > MAX_IMAGE_DIMENSION ||
                bounds.outHeight / sampleSize > MAX_IMAGE_DIMENSION
            ) {
                sampleSize *= 2
            }

            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return null

            val rotation = readRotation(context, uri)
            if (rotation == 0f) {
                decoded
            } else {
                val matrix = Matrix().apply { postRotate(rotation) }
                val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                if (rotated !== decoded) decoded.recycle()
                rotated
            }
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        }
    }

    private fun readRotation(context: Context, uri: Uri): Float {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (e: Exception) {
            0f
        }
    }

    private fun addImagePage(document: PDDocument, bitmap: Bitmap) {
        val pageRect = if (bitmap.width > bitmap.height) {
            PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
        } else {
            PDRectangle.A4
        }
        val page = PDPage(pageRect)
        document.addPage(page)

        val image = if (bitmap.width.toLong() * bitmap.height > LOSSLESS_PIXEL_LIMIT) {
            JPEGFactory.createFromImage(document, bitmap, 0.9f)
        } else {
            LosslessFactory.createFromImage(document, bitmap)
        }

        val scale = minOf(pageRect.width / bitmap.width, pageRect.height / bitmap.height)
        val width = bitmap.width * scale
        val height = bitmap.height * scale
        val x = (pageRect.width - width) / 2
        val y = (pageRect.height - height) / 2

        PDPageContentStream(document, page).use { it.drawImage(image, x, y, width, height) }
    }

    private companion object {
        const val MAX_IMAGE_DIMENSION = 3072
        const val LOSSLESS_PIXEL_LIMIT = 1024L * 1024L
    }
}
