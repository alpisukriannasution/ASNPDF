package com.asnproject.asnpdf.util

import android.content.Context
import java.io.File

object CacheManager {

    private const val EDITOR_DIR = "editor"
    private const val WORK_DIR = "work"
    private const val MAX_AGE_MS = 60 * 60 * 1000L

    fun editorDir(context: Context): File = File(context.cacheDir, EDITOR_DIR).apply { mkdirs() }

    fun workDir(context: Context): File = File(context.cacheDir, WORK_DIR).apply { mkdirs() }

    fun clearStale(context: Context) {
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        listOf(EDITOR_DIR, WORK_DIR).forEach { name ->
            File(context.cacheDir, name).listFiles()?.forEach { file ->
                if (file.lastModified() < cutoff) file.delete()
            }
        }
        context.cacheDir.listFiles { file -> file.isFile && file.extension == "tmp" }?.forEach { file ->
            if (file.lastModified() < cutoff) file.delete()
        }
    }
}
