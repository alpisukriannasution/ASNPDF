package com.asnproject.asnpdf.domain.operations

import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream

data class PageSpec(val sourceIndex: Int, val rotation: Int = 0)

object PdfPageEditor {

    suspend fun export(
        source: File,
        pages: List<PageSpec>,
        output: OutputStream,
        onProgress: (Float) -> Unit = {}
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (pages.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Tidak ada halaman untuk disimpan"))
        }
        if (pages.map { it.sourceIndex }.toSet().size != pages.size) {
            return@withContext Result.failure(IllegalArgumentException("Halaman duplikat tidak didukung"))
        }

        var document: PDDocument? = null
        try {
            document = PDDocument.load(source, MemoryUsageSetting.setupTempFileOnly())
            val total = document.numberOfPages
            if (pages.any { it.sourceIndex !in 0 until total }) {
                return@withContext Result.failure(IllegalArgumentException("Nomor halaman tidak valid"))
            }

            val originals = List(total) { document.getPage(it) }
            for (index in total - 1 downTo 0) document.removePage(index)

            pages.forEachIndexed { position, spec ->
                ensureActive()
                val page = originals[spec.sourceIndex]
                page.mediaBox = page.mediaBox
                page.cropBox = page.cropBox
                page.resources?.let { page.resources = it }
                page.rotation = normalizeRotation(page.rotation + spec.rotation)
                document.addPage(page)
                onProgress(0.9f * (position + 1) / pages.size)
            }

            document.save(output)
            output.flush()
            onProgress(1f)
            Result.success(pages.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: InvalidPasswordException) {
            Result.failure(IllegalStateException("PDF dilindungi kata sandi", e))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                document?.close()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun removePassword(source: File, password: String, target: File): Result<Unit> =
        withContext(Dispatchers.IO) {
            var document: PDDocument? = null
            try {
                document = PDDocument.load(source, password, MemoryUsageSetting.setupTempFileOnly())
                document.isAllSecurityToBeRemoved = true
                document.save(target)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                target.delete()
                Result.failure(e)
            } finally {
                try {
                    document?.close()
                } catch (_: Exception) {
                }
            }
        }

    fun normalizeRotation(degrees: Int): Int = ((degrees % 360) + 360) % 360
}
