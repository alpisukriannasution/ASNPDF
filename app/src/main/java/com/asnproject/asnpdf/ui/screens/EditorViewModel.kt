package com.asnproject.asnpdf.ui.screens

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asnproject.asnpdf.R
import com.asnproject.asnpdf.data.FileManager
import com.asnproject.asnpdf.domain.operations.PdfPageEditor
import com.asnproject.asnpdf.util.CacheManager
import com.asnproject.asnpdf.util.OutputWriter
import com.asnproject.asnpdf.util.PdfSession
import com.asnproject.asnpdf.util.Saved
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

sealed interface EditorPhase {
    data object Idle : EditorPhase
    data object Loading : EditorPhase
    data class NeedPassword(val wrong: Boolean) : EditorPhase
    data class Failed(val message: String) : EditorPhase
    data class Ready(val session: PdfSession) : EditorPhase
}

class EditorViewModel : ViewModel() {

    var phase by mutableStateOf<EditorPhase>(EditorPhase.Idle)
        private set
    var fileName by mutableStateOf("")
        private set
    var pages by mutableStateOf<List<EditPage>>(emptyList())
        private set
    var selected by mutableStateOf<Set<Long>>(emptySet())
        private set
    var history by mutableStateOf<List<List<EditPage>>>(emptyList())
        private set
    var readMode by mutableStateOf(false)

    val reader = ReaderState()

    private var baseline: List<EditPage> = emptyList()
    private var workFile: File? = null
    private var moveSnapshot: List<EditPage>? = null
    private var appContext: Context? = null
    private var session: PdfSession? = null

    val isDirty: Boolean get() = pages != baseline

    fun start(context: Context, uri: Uri?) {
        if (phase != EditorPhase.Idle) return
        val app = context.applicationContext
        appContext = app
        if (uri == null) {
            phase = EditorPhase.Failed(app.getString(R.string.editor_session_expired))
            return
        }
        phase = EditorPhase.Loading
        viewModelScope.launch {
            val copied = withContext(Dispatchers.IO) { copyToWorkFile(app, uri) }
            if (copied == null) {
                phase = EditorPhase.Failed(app.getString(R.string.editor_open_failed))
            } else {
                fileName = copied.second
                workFile = copied.first
                openSession(copied.first, passwordAttempted = false)
            }
        }
    }

    fun submitPassword(password: String) {
        val source = workFile ?: return
        val app = appContext ?: return
        phase = EditorPhase.Loading
        viewModelScope.launch {
            val target = File(source.parentFile, "dec_${System.nanoTime()}.pdf")
            val result = PdfPageEditor.removePassword(source, password, target)
            if (result.isSuccess) {
                source.delete()
                workFile = target
                openSession(target, passwordAttempted = false)
            } else if (result.exceptionOrNull() is InvalidPasswordException) {
                phase = EditorPhase.NeedPassword(wrong = true)
            } else {
                phase = EditorPhase.Failed(app.getString(R.string.editor_open_failed))
            }
        }
    }

    private suspend fun openSession(file: File, passwordAttempted: Boolean) {
        val app = appContext ?: return
        try {
            val opened = PdfSession.open(file)
            session = opened
            pages = List(opened.pageCount) { EditPage(id = it.toLong(), source = it) }
            baseline = pages
            phase = EditorPhase.Ready(opened)
        } catch (e: SecurityException) {
            phase = EditorPhase.NeedPassword(wrong = passwordAttempted)
        } catch (e: Exception) {
            phase = EditorPhase.Failed(app.getString(R.string.editor_open_failed))
        }
    }

    private fun copyToWorkFile(context: Context, uri: Uri): Pair<File, String>? {
        val target = File(CacheManager.editorDir(context), "src_${System.nanoTime()}.pdf")
        return try {
            val info = FileManager.getFileInfo(context, uri)
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { source -> target.outputStream().use { source.copyTo(it) } }
            if (target.length() == 0L) {
                target.delete()
                return null
            }
            target to (info?.name ?: "dokumen.pdf")
        } catch (e: IOException) {
            target.delete()
            null
        } catch (e: SecurityException) {
            target.delete()
            null
        }
    }

    fun toggleSelection(id: Long) {
        selected = if (id in selected) selected - id else selected + id
    }

    fun selectAll() {
        selected = pages.map { it.id }.toSet()
    }

    fun clearSelection() {
        selected = emptySet()
    }

    fun rotateSelected() {
        if (selected.isEmpty()) return
        commit(pages.rotate(selected))
    }

    fun deleteSelected(): Boolean {
        if (selected.isEmpty() || selected.size >= pages.size) return false
        commit(pages.remove(selected))
        selected = emptySet()
        return true
    }

    fun undo() {
        val previous = history.lastOrNull() ?: return
        history = history.dropLast(1)
        pages = previous
        selected = selected.intersect(previous.map { it.id }.toSet())
    }

    fun beginMove() {
        moveSnapshot = pages
    }

    fun move(fromId: Long, toId: Long) {
        pages = pages.moveItem(fromId, toId)
    }

    fun endMove() {
        val snapshot = moveSnapshot ?: return
        moveSnapshot = null
        if (snapshot != pages) pushHistory(snapshot)
    }

    fun markSaved() {
        baseline = pages
    }

    suspend fun saveAll(context: Context, uri: Uri, onProgress: (Float) -> Unit): Result<Saved<Int>> =
        save(context, uri, pages, onProgress)

    suspend fun saveSelected(context: Context, uri: Uri, onProgress: (Float) -> Unit): Result<Saved<Int>> =
        save(context, uri, pages.only(selected), onProgress)

    private suspend fun save(
        context: Context,
        uri: Uri,
        list: List<EditPage>,
        onProgress: (Float) -> Unit
    ): Result<Saved<Int>> {
        val source = workFile
            ?: return Result.failure(IllegalStateException(context.getString(R.string.editor_session_expired)))
        return OutputWriter.write(context, uri) { out ->
            PdfPageEditor.export(source, list.toSpecs(), out, onProgress)
        }
    }

    private fun commit(updated: List<EditPage>) {
        pushHistory(pages)
        pages = updated
    }

    private fun pushHistory(snapshot: List<EditPage>) {
        history = (history + listOf(snapshot)).takeLast(MAX_HISTORY)
    }

    override fun onCleared() {
        session?.closeAsync()
        workFile?.delete()
        super.onCleared()
    }

    private companion object {
        const val MAX_HISTORY = 30
    }
}
