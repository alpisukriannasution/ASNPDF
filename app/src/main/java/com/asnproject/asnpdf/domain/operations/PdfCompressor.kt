package com.asnproject.asnpdf.domain.operations

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.asnproject.asnpdf.util.CacheManager
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSObject
import com.tom_roush.pdfbox.cos.COSObjectKey
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.security.MessageDigest

enum class CompressionLevel(val dpi: Float, val jpegQuality: Float) {
    LOW(150f, 0.85f),
    MEDIUM(135f, 0.70f),
    HIGH(110f, 0.55f),
    MAXIMUM(85f, 0.40f)
}

enum class CompressionStrategy { IMAGE_OPTIMIZATION, FULL_RERENDER }

data class CompressionResult(
    val originalSize: Long,
    val compressedSize: Long,
    val strategyUsed: CompressionStrategy = CompressionStrategy.IMAGE_OPTIMIZATION
) {
    val savedBytes: Long get() = originalSize - compressedSize
}

data class CompressionProfile(val dpi: Float, val jpegQuality: Float, val scaleFactor: Float)

class PdfCompressor {

    suspend fun compressPdf(
        context: Context,
        inputUri: Uri,
        outputStream: OutputStream,
        level: CompressionLevel = CompressionLevel.MEDIUM,
        qualityPercent: Int? = null,
        onProgress: (Float) -> Unit = {}
    ): Result<CompressionResult> = withContext(Dispatchers.IO) {
        val profile = profileFromSlider(qualityPercent) ?: profileFromLevel(level)
        val aggressive = level == CompressionLevel.HIGH || level == CompressionLevel.MAXIMUM ||
            (qualityPercent ?: 0) > 60

        runCompression(context, inputUri, outputStream, onProgress) { input, originalSize ->
            var best: File? = null
            var strategy = CompressionStrategy.IMAGE_OPTIMIZATION

            val optimized = tryImageOptimization(context, input, profile) { onProgress(0.10f + it * 0.45f) }
            if (optimized != null && optimized.length() < originalSize) best = optimized else optimized?.delete()

            val inefficient = best != null && best.length() > originalSize * 0.85f
            if (best == null || inefficient || aggressive) {
                onProgress(0.55f)
                val rerendered = tryFullRerender(context, input, profile) { onProgress(0.55f + it * 0.40f) }
                if (rerendered != null && rerendered.length() < (best?.length() ?: originalSize)) {
                    best?.delete()
                    best = rerendered
                    strategy = CompressionStrategy.FULL_RERENDER
                } else {
                    rerendered?.delete()
                }
            }
            best to strategy
        }
    }

    suspend fun compressPdfToTargetSize(
        context: Context,
        inputUri: Uri,
        outputStream: OutputStream,
        targetBytes: Long,
        onProgress: (Float) -> Unit = {}
    ): Result<CompressionResult> = withContext(Dispatchers.IO) {
        runCompression(context, inputUri, outputStream, onProgress) { input, originalSize ->
            if (originalSize <= targetBytes) return@runCompression null to CompressionStrategy.IMAGE_OPTIMIZATION
            val profiles = profilesForTarget(targetBytes.toFloat() / originalSize)
            var best: File? = null
            var strategy = CompressionStrategy.IMAGE_OPTIMIZATION

            for ((index, profile) in profiles.withIndex()) {
                currentCoroutineContext().ensureActive()
                val start = 0.10f + 0.85f * index / profiles.size
                val span = 0.85f / profiles.size

                val optimized = tryImageOptimization(context, input, profile) { onProgress(start + it * span * 0.45f) }
                if (optimized != null && optimized.length() < (best?.length() ?: originalSize)) {
                    best?.delete()
                    best = optimized
                    strategy = CompressionStrategy.IMAGE_OPTIMIZATION
                } else {
                    optimized?.delete()
                }

                if ((best?.length() ?: originalSize) > targetBytes) {
                    val rerendered = tryFullRerender(context, input, profile) {
                        onProgress(start + span * (0.45f + it * 0.55f))
                    }
                    if (rerendered != null && rerendered.length() < (best?.length() ?: originalSize)) {
                        best?.delete()
                        best = rerendered
                        strategy = CompressionStrategy.FULL_RERENDER
                    } else {
                        rerendered?.delete()
                    }
                }

                if ((best?.length() ?: originalSize) <= targetBytes) break
            }
            best to strategy
        }
    }

    private suspend fun runCompression(
        context: Context,
        inputUri: Uri,
        outputStream: OutputStream,
        onProgress: (Float) -> Unit,
        strategy: suspend (input: File, originalSize: Long) -> Pair<File?, CompressionStrategy>
    ): Result<CompressionResult> {
        var input: File? = null
        var best: File? = null
        return try {
            onProgress(0.03f)
            val workFile = File(CacheManager.workDir(context), "in_${System.nanoTime()}.pdf")
            input = workFile
            context.contentResolver.openInputStream(inputUri)?.use { source ->
                workFile.outputStream().use { source.copyTo(it) }
            } ?: throw IOException("Tidak dapat membuka berkas masukan")

            val originalSize = workFile.length()
            if (originalSize < SMALL_FILE_BYTES) {
                workFile.inputStream().use { it.copyTo(outputStream) }
                outputStream.flush()
                onProgress(1f)
                return Result.success(CompressionResult(originalSize, originalSize))
            }

            val (chosen, usedStrategy) = strategy(workFile, originalSize)
            best = chosen
            val finalFile = chosen ?: workFile
            finalFile.inputStream().use { it.copyTo(outputStream) }
            outputStream.flush()
            onProgress(1f)

            Result.success(CompressionResult(originalSize, finalFile.length(), usedStrategy))
        } catch (e: CancellationException) {
            throw e
        } catch (e: OutOfMemoryError) {
            Result.failure(IllegalStateException("Memori tidak cukup. Tutup aplikasi lain atau turunkan tingkat kompresi.", e))
        } catch (e: InvalidPasswordException) {
            Result.failure(IllegalStateException("PDF dilindungi kata sandi", e))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Kompresi gagal. PDF mungkin rusak atau tidak didukung.", e))
        } finally {
            best?.delete()
            input?.delete()
        }
    }

    private suspend fun tryImageOptimization(
        context: Context,
        inputFile: File,
        profile: CompressionProfile,
        onProgress: (Float) -> Unit
    ): File? {
        var document: PDDocument? = null
        val outputFile = File(CacheManager.workDir(context), "opt_${System.nanoTime()}.pdf")
        return try {
            document = PDDocument.load(inputFile, MemoryUsageSetting.setupTempFileOnly())
            val totalPages = document.numberOfPages
            if (totalPages == 0) return null

            document.dropHiddenMetadata()

            val byObject = mutableMapOf<COSObjectKey, PDImageXObject>()
            val byContent = mutableMapOf<String, PDImageXObject>()

            for (pageIndex in 0 until totalPages) {
                currentCoroutineContext().ensureActive()
                val resources = document.getPage(pageIndex).resources
                if (resources != null) optimizePageImages(document, resources, profile, byObject, byContent)
                onProgress((pageIndex + 1).toFloat() / totalPages)
            }

            document.save(outputFile)
            outputFile
        } catch (e: CancellationException) {
            outputFile.delete()
            throw e
        } catch (e: InvalidPasswordException) {
            outputFile.delete()
            throw e
        } catch (e: Exception) {
            outputFile.delete()
            null
        } finally {
            try {
                document?.close()
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun optimizePageImages(
        document: PDDocument,
        resources: PDResources,
        profile: CompressionProfile,
        byObject: MutableMap<COSObjectKey, PDImageXObject>,
        byContent: MutableMap<String, PDImageXObject>
    ) {
        val names = resources.xObjectNames?.toList() ?: return
        val xObjects = resources.cosObject.getDictionaryObject(COSName.XOBJECT) as? COSDictionary

        for (name in names) {
            currentCoroutineContext().ensureActive()
            try {
                val reference = xObjects?.getItem(name) as? COSObject
                val objectKey = reference?.let { COSObjectKey(it.objectNumber, it.generationNumber) }

                val known = objectKey?.let { byObject[it] }
                if (known != null) {
                    resources.put(name, known)
                    continue
                }

                val xObject = resources.getXObject(name) as? PDImageXObject ?: continue

                val contentKey = contentKey(xObject)
                val shared = contentKey?.let { byContent[it] }
                if (shared != null) {
                    resources.put(name, shared)
                    if (objectKey != null) byObject[objectKey] = shared
                    continue
                }

                val optimized = optimizeImage(document, xObject, profile) ?: continue
                resources.put(name, optimized)
                if (objectKey != null) byObject[objectKey] = optimized
                if (contentKey != null) byContent[contentKey] = optimized
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                continue
            }
        }
    }

    private fun contentKey(image: PDImageXObject): String? {
        return try {
            val digest = MessageDigest.getInstance("MD5")
            image.cosObject.createRawInputStream().use { input ->
                val buffer = ByteArray(8192)
                var read = input.read(buffer)
                while (read != -1) {
                    digest.update(buffer, 0, read)
                    read = input.read(buffer)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            null
        }
    }

    private fun optimizeImage(document: PDDocument, image: PDImageXObject, profile: CompressionProfile): PDImageXObject? {
        return try {
            if (image.bitsPerComponent == 1) return null

            val hasMask = image.cosObject.containsKey(COSName.SMASK) || image.cosObject.containsKey(COSName.MASK)
            val originalLength = image.cosObject.length
            val source = image.image ?: return null
            if (source.width < MIN_IMAGE_SIDE || source.height < MIN_IMAGE_SIDE) return null

            val scaled = if (profile.scaleFactor < 1f) {
                Bitmap.createScaledBitmap(
                    source,
                    (source.width * profile.scaleFactor).toInt().coerceAtLeast(32),
                    (source.height * profile.scaleFactor).toInt().coerceAtLeast(32),
                    true
                )
            } else {
                source
            }

            try {
                val result = if (hasMask || scaled.hasAlpha()) {
                    val flat = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
                    try {
                        Canvas(flat).apply {
                            drawColor(Color.WHITE)
                            drawBitmap(scaled, 0f, 0f, null)
                        }
                        JPEGFactory.createFromImage(document, flat, profile.jpegQuality)
                    } finally {
                        flat.recycle()
                    }
                } else {
                    JPEGFactory.createFromImage(document, scaled, profile.jpegQuality)
                }
                val newLength = result.cosObject.length
                if (newLength in 1 until originalLength) result else null
            } finally {
                if (scaled !== source) scaled.recycle()
            }
        } catch (e: OutOfMemoryError) {
            null
        } catch (e: Exception) {
            null
        }
    }

    private suspend fun tryFullRerender(
        context: Context,
        inputFile: File,
        profile: CompressionProfile,
        onProgress: (Float) -> Unit
    ): File? {
        var output: PDDocument? = null
        var renderer: PdfRenderer? = null
        var descriptor: ParcelFileDescriptor? = null
        val outputFile = File(CacheManager.workDir(context), "rerender_${System.nanoTime()}.pdf")

        return try {
            descriptor = ParcelFileDescriptor.open(inputFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(descriptor)
            val totalPages = renderer.pageCount
            if (totalPages == 0) return null

            output = PDDocument(MemoryUsageSetting.setupTempFileOnly())
            val scale = profile.dpi / 72f

            for (pageIndex in 0 until totalPages) {
                currentCoroutineContext().ensureActive()
                val page = renderer.openPage(pageIndex)
                var bitmap: Bitmap? = null
                try {
                    var width = (page.width * scale).toInt()
                    var height = (page.height * scale).toInt()
                    val longest = maxOf(width, height)
                    if (longest > MAX_RENDER_SIDE) {
                        val ratio = MAX_RENDER_SIDE.toFloat() / longest
                        width = (width * ratio).toInt()
                        height = (height * ratio).toInt()
                    }
                    bitmap = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                    val rect = PDRectangle(page.width.toFloat(), page.height.toFloat())
                    val newPage = PDPage(rect)
                    output.addPage(newPage)
                    val image = JPEGFactory.createFromImage(output, bitmap, profile.jpegQuality)
                    PDPageContentStream(output, newPage).use { it.drawImage(image, 0f, 0f, rect.width, rect.height) }
                } finally {
                    page.close()
                    bitmap?.recycle()
                }
                onProgress((pageIndex + 1).toFloat() / totalPages)
            }

            output.save(outputFile)
            outputFile
        } catch (e: CancellationException) {
            outputFile.delete()
            throw e
        } catch (t: Throwable) {
            outputFile.delete()
            null
        } finally {
            try {
                output?.close()
            } catch (_: Exception) {
            }
            try {
                renderer?.close()
            } catch (_: Exception) {
            }
            try {
                descriptor?.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun profileFromLevel(level: CompressionLevel): CompressionProfile {
        val scale = when (level) {
            CompressionLevel.LOW -> 1.0f
            CompressionLevel.MEDIUM -> 0.85f
            CompressionLevel.HIGH -> 0.70f
            CompressionLevel.MAXIMUM -> 0.55f
        }
        return CompressionProfile(level.dpi, level.jpegQuality, scale)
    }

    private fun profileFromSlider(qualityPercent: Int?): CompressionProfile? {
        if (qualityPercent == null) return null
        val ratio = qualityPercent.coerceIn(0, 100) / 100f
        return CompressionProfile(
            dpi = (150f - 65f * ratio).coerceIn(85f, 150f),
            jpegQuality = (0.9f - 0.52f * ratio).coerceIn(0.35f, 0.92f),
            scaleFactor = (1f - 0.45f * ratio).coerceIn(0.55f, 1f)
        )
    }

    private fun profilesForTarget(targetRatio: Float): List<CompressionProfile> {
        val aggression = 1f - targetRatio.coerceIn(0.1f, 1f)
        val initial = CompressionProfile(
            dpi = (150f - 65f * aggression).coerceIn(85f, 150f),
            jpegQuality = (0.85f - 0.45f * aggression).coerceIn(0.40f, 0.85f),
            scaleFactor = (1f - 0.45f * aggression).coerceIn(0.55f, 1f)
        )
        return listOf(
            initial,
            CompressionProfile(85f, 0.40f, 0.55f),
            CompressionProfile(65f, 0.28f, 0.42f),
            CompressionProfile(45f, 0.18f, 0.30f)
        ).distinct()
    }

    private companion object {
        const val SMALL_FILE_BYTES = 10 * 1024
        const val MIN_IMAGE_SIDE = 128
        const val MAX_RENDER_SIDE = 2048
    }
}
