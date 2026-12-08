package com.asnproject.asnpdf.domain.operations

import android.content.Context
import android.net.Uri
import com.asnproject.asnpdf.data.FileManager
import com.asnproject.asnpdf.util.MemoryGuard
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class PdfMetadata(
    val title: String?,
    val author: String?,
    val subject: String?,
    val keywords: String?,
    val creator: String?,
    val producer: String?,
    val creationDate: String?,
    val modificationDate: String?,
    val pageCount: Int,
    val fileSize: Long,
    val pdfVersion: String
)

data class EditableMetadata(
    val title: String = "",
    val author: String = "",
    val subject: String = "",
    val keywords: String = "",
    val creator: String = "",
    val producer: String = ""
) {
    val isEmpty: Boolean
        get() = title.isBlank() && author.isBlank() && subject.isBlank() &&
            keywords.isBlank() && creator.isBlank() && producer.isBlank()
}

class PdfMetadataManager {

    suspend fun readMetadata(context: Context, uri: Uri): Result<PdfMetadata> = withContext(Dispatchers.IO) {
        var document: PDDocument? = null
        try {
            MemoryGuard.checkMemory("membaca metadata")
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Tidak dapat membuka berkas masukan")
            document = input.use { PDDocument.load(it, MemoryUsageSetting.setupTempFileOnly()) }
            val info = document.documentInformation
            val formatter = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.forLanguageTag("id-ID"))

            Result.success(
                PdfMetadata(
                    title = info.title.clean(),
                    author = info.author.clean(),
                    subject = info.subject.clean(),
                    keywords = info.keywords.clean(),
                    creator = info.creator.clean(),
                    producer = info.producer.clean(),
                    creationDate = info.creationDate?.let { formatter.format(it.time) },
                    modificationDate = info.modificationDate?.let { formatter.format(it.time) },
                    pageCount = document.numberOfPages,
                    fileSize = FileManager.getFileInfo(context, uri)?.size ?: 0L,
                    pdfVersion = document.version.toString()
                )
            )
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

    suspend fun updateMetadata(
        context: Context,
        inputUri: Uri,
        outputStream: OutputStream,
        metadata: EditableMetadata,
        onProgress: (Float) -> Unit = {}
    ): Result<Unit> = rewrite(context, inputUri, outputStream, onProgress) { document ->
        if (metadata.isEmpty) {
            document.documentInformation = PDDocumentInformation()
        } else {
            val info = document.documentInformation
            info.title = metadata.title.orNull()
            info.author = metadata.author.orNull()
            info.subject = metadata.subject.orNull()
            info.keywords = metadata.keywords.orNull()
            info.creator = metadata.creator.orNull()
            info.producer = metadata.producer.orNull()
            info.modificationDate = Calendar.getInstance()
        }
        document.dropHiddenMetadata()
    }

    private suspend fun rewrite(
        context: Context,
        inputUri: Uri,
        outputStream: OutputStream,
        onProgress: (Float) -> Unit,
        transform: (PDDocument) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        var document: PDDocument? = null
        try {
            MemoryGuard.checkMemory("memperbarui metadata")
            onProgress(0.2f)
            val input = context.contentResolver.openInputStream(inputUri)
                ?: throw IOException("Tidak dapat membuka berkas masukan")
            document = input.use { PDDocument.load(it, MemoryUsageSetting.setupTempFileOnly()) }
            onProgress(0.5f)
            transform(document)
            document.save(outputStream)
            outputStream.flush()
            onProgress(1f)
            Result.success(Unit)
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

    private fun String?.clean(): String? = this?.takeIf { it.isNotBlank() }

    private fun String.orNull(): String? = takeIf { it.isNotBlank() }
}
