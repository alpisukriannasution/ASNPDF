package com.asnproject.asnpdf.ui.screens

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asnproject.asnpdf.data.FileManager
import com.asnproject.asnpdf.domain.operations.MergeItem
import com.asnproject.asnpdf.domain.operations.MergeItemType
import com.asnproject.asnpdf.util.PdfInfo
import com.asnproject.asnpdf.util.PdfProbe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MergeViewModel : ViewModel() {

    var items by mutableStateOf<List<MergeItem>>(emptyList())
        private set
    var skipped by mutableStateOf<List<String>>(emptyList())
        private set
    var isAdding by mutableStateOf(false)
        private set

    fun addFiles(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val app = context.applicationContext
        isAdding = true
        viewModelScope.launch {
            val added = mutableListOf<MergeItem>()
            val rejected = mutableListOf<String>()
            withContext(Dispatchers.IO) {
                for (uri in uris) {
                    val info = FileManager.getFileInfo(app, uri)
                    val name = info?.name ?: uri.lastPathSegment ?: "Berkas"
                    val mime = try {
                        app.contentResolver.getType(uri).orEmpty()
                    } catch (e: Exception) {
                        rejected += name
                        continue
                    }
                    val isImage = mime.startsWith("image/")
                    val isPdf = mime == "application/pdf" || name.endsWith(".pdf", ignoreCase = true)
                    val size = info?.size ?: 0L

                    if (isImage) {
                        added += MergeItem(
                            uri = uri,
                            name = name,
                            size = size,
                            formattedSize = FileManager.formatFileSize(size),
                            type = MergeItemType.IMAGE
                        )
                    } else if (isPdf) {
                        when (val probe = PdfInfo.probe(app, uri)) {
                            is PdfProbe.Readable -> added += MergeItem(
                                uri = uri,
                                name = name,
                                size = size,
                                formattedSize = FileManager.formatFileSize(size),
                                type = MergeItemType.PDF,
                                pageCount = probe.pageCount
                            )
                            else -> rejected += name
                        }
                    } else {
                        rejected += name
                    }
                }
            }
            items = items + added
            skipped = rejected
            isAdding = false
        }
    }

    fun dismissSkipped() {
        skipped = emptyList()
    }

    fun remove(id: String) {
        items = items.filterNot { it.id == id }
    }

    fun move(fromId: String, toId: String) {
        val from = items.indexOfFirst { it.id == fromId }
        val to = items.indexOfFirst { it.id == toId }
        if (from < 0 || to < 0 || from == to) return
        items = items.toMutableList().apply { add(to, removeAt(from)) }
    }
}
