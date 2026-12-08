package com.asnproject.asnpdf.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.runtime.Stable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

@Stable
class PdfSession private constructor(
    private val descriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    val pageCount: Int,
    private val aspects: FloatArray
) {

    private val mutex = Mutex()

    @Volatile
    private var closed = false

    private val cache = object : LruCache<String, Bitmap>(cacheSizeKb()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun aspect(index: Int): Float = aspects.getOrElse(index) { DEFAULT_ASPECT }

    /** Bitmap dari cache bila sudah ada (tanpa suspend), agar thumbnail langsung tampil tanpa kedip. */
    fun cached(index: Int, widthPx: Int): Bitmap? {
        if (index !in 0 until pageCount) return null
        return cache.get(cacheKey(index, widthPx.coerceIn(MIN_WIDTH, MAX_WIDTH)))
    }

    suspend fun render(index: Int, widthPx: Int): Bitmap? {
        if (index !in 0 until pageCount) return null
        val width = widthPx.coerceIn(MIN_WIDTH, MAX_WIDTH)
        val key = cacheKey(index, width)
        cache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            mutex.withLock {
                if (closed) return@withLock null
                cache.get(key)?.let { return@withLock it }
                try {
                    val page = renderer.openPage(index)
                    try {
                        var w = width
                        var h = max(1, (w * page.height.toFloat() / page.width).roundToInt())
                        if (h > MAX_HEIGHT) {
                            h = MAX_HEIGHT
                            w = max(1, (h * page.width.toFloat() / page.height).roundToInt())
                        }
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        cache.put(key, bitmap)
                        bitmap
                    } finally {
                        page.close()
                    }
                } catch (e: OutOfMemoryError) {
                    cache.evictAll()
                    null
                } catch (e: Exception) {
                    null
                }
            }
        }
    }

    private fun cacheKey(index: Int, width: Int) = "$index@$width"

    fun closeAsync() {
        CoroutineScope(Dispatchers.IO).launch {
            mutex.withLock {
                if (closed) return@withLock
                closed = true
                cache.evictAll()
                try {
                    renderer.close()
                } catch (_: Exception) {
                }
                try {
                    descriptor.close()
                } catch (_: Exception) {
                }
            }
        }
    }

    companion object {
        private const val DEFAULT_ASPECT = 1.414f
        private const val MIN_WIDTH = 64
        private const val MAX_WIDTH = 2400
        private const val MAX_HEIGHT = 4096

        private fun cacheSizeKb(): Int = (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()

        suspend fun open(file: File): PdfSession = withContext(Dispatchers.IO) {
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                val renderer = PdfRenderer(descriptor)
                try {
                    val count = renderer.pageCount
                    if (count <= 0) throw IOException("PDF tidak memiliki halaman")
                    val aspects = FloatArray(count)
                    for (i in 0 until count) {
                        val page = renderer.openPage(i)
                        try {
                            aspects[i] = page.height.toFloat() / page.width
                        } finally {
                            page.close()
                        }
                    }
                    PdfSession(descriptor, renderer, count, aspects)
                } catch (t: Throwable) {
                    renderer.close()
                    throw t
                }
            } catch (t: Throwable) {
                try {
                    descriptor.close()
                } catch (_: Exception) {
                }
                throw t
            }
        }
    }
}

sealed interface PdfProbe {
    data class Readable(val pageCount: Int) : PdfProbe
    data object Locked : PdfProbe
    data object Unreadable : PdfProbe
}

object PdfInfo {

    suspend fun probe(context: Context, uri: Uri): PdfProbe = withContext(Dispatchers.IO) {
        try {
            val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                ?: return@withContext PdfProbe.Unreadable
            descriptor.use {
                val renderer = PdfRenderer(it)
                try {
                    PdfProbe.Readable(renderer.pageCount)
                } finally {
                    renderer.close()
                }
            }
        } catch (e: SecurityException) {
            PdfProbe.Locked
        } catch (e: Exception) {
            PdfProbe.Unreadable
        }
    }
}
