package com.asnproject.asnpdf.util

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FilterOutputStream
import java.io.IOException
import java.io.OutputStream

data class Saved<T>(val value: T, val bytes: Long)

object OutputWriter {

    suspend fun <T> write(
        context: Context,
        uri: Uri,
        block: suspend (OutputStream) -> Result<T>
    ): Result<Saved<T>> = withContext(Dispatchers.IO) {
        var counter: CountingOutputStream? = null
        val outcome: Result<T> = try {
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw IOException("Tidak dapat membuat berkas keluaran")
            stream.buffered().use { buffered ->
                val counting = CountingOutputStream(buffered)
                counter = counting
                block(counting)
            }
        } catch (e: CancellationException) {
            discard(context, uri)
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }

        if (outcome.isSuccess) {
            Result.success(Saved(outcome.getOrThrow(), counter?.written ?: 0L))
        } else {
            discard(context, uri)
            Result.failure<Saved<T>>(outcome.exceptionOrNull() ?: IOException("Penyimpanan gagal"))
        }
    }

    private fun discard(context: Context, uri: Uri) {
        try {
            DocumentsContract.deleteDocument(context.contentResolver, uri)
        } catch (_: Exception) {
        }
    }

    private class CountingOutputStream(out: OutputStream) : FilterOutputStream(out) {
        var written = 0L
            private set

        override fun write(b: Int) {
            out.write(b)
            written++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            written += len
        }
    }
}
