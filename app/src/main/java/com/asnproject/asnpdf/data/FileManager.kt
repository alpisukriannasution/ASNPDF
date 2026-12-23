package com.asnproject.asnpdf.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

data class FileInfo(val uri: Uri, val name: String, val size: Long) {
    val formattedSize: String get() = FileManager.formatFileSize(size)
}

object FileManager {

    private const val DEFAULT_NAME = "Tanpa_nama.pdf"

    fun getFileInfo(context: Context, uri: Uri): FileInfo? {
        return try {
            var name: String? = null
            var size = 0L

            if (uri.scheme == "file") {
                val file = uri.path?.let { File(it) }
                name = file?.name
                size = file?.length() ?: 0L
            } else {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIndex >= 0) name = cursor.getString(nameIndex)
                        if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
                    }
                }
                if (size <= 0) {
                    size = context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L
                }
            }

            FileInfo(uri, name?.takeIf { it.isNotBlank() } ?: DEFAULT_NAME, size.coerceAtLeast(0L))
        } catch (e: Exception) {
            null
        }
    }

    fun baseName(fileName: String): String = fileName.substringBeforeLast('.', fileName).ifBlank { "dokumen" }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"

        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val index = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.size - 1)
        val value = bytes / 1024.0.pow(index.toDouble())

        return when {
            index == 0 -> "$bytes ${units[index]}"
            index < 2 -> {
                val text = String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
                "$text ${units[index]}"
            }
            else -> String.format(Locale.US, "%.2f %s", value, units[index])
        }
    }
}
