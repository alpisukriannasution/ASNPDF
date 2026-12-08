package com.asnproject.asnpdf.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.asnproject.asnpdf.R
import com.asnproject.asnpdf.data.FileInfo
import com.asnproject.asnpdf.data.FileManager
import com.asnproject.asnpdf.domain.operations.EditableMetadata
import com.asnproject.asnpdf.domain.operations.PdfMetadata
import com.asnproject.asnpdf.domain.operations.PdfMetadataManager
import com.asnproject.asnpdf.ui.components.AsnButton
import com.asnproject.asnpdf.ui.components.AsnOutlinedButton
import com.asnproject.asnpdf.ui.components.AsnScreen
import com.asnproject.asnpdf.ui.components.BottomActionBar
import com.asnproject.asnpdf.ui.components.LoadingState
import com.asnproject.asnpdf.ui.components.MessageState
import com.asnproject.asnpdf.ui.components.ProgressDialog
import com.asnproject.asnpdf.ui.components.ResultDialog
import com.asnproject.asnpdf.util.ExternalViewer
import com.asnproject.asnpdf.util.OutputWriter
import com.asnproject.asnpdf.util.launchSafely
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MetadataScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember { PdfMetadataManager() }

    var file by remember { mutableStateOf<FileInfo?>(null) }
    var metadata by remember { mutableStateOf<PdfMetadata?>(null) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var form by remember { mutableStateOf(EditableMetadata()) }

    var processing by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var result by remember { mutableStateOf<Triple<Boolean, String, Uri?>?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val info = FileManager.getFileInfo(context, uri) ?: return@rememberLauncherForActivityResult
        file = info
        metadata = null
        loadError = null
        loading = true
        scope.launch {
            val read = withContext(Dispatchers.IO) { manager.readMetadata(context, uri) }
            loading = false
            read.onSuccess {
                metadata = it
                form = EditableMetadata(
                    title = it.title.orEmpty(),
                    author = it.author.orEmpty(),
                    subject = it.subject.orEmpty(),
                    keywords = it.keywords.orEmpty(),
                    creator = it.creator.orEmpty(),
                    producer = it.producer.orEmpty()
                )
            }.onFailure {
                file = null
                loadError = it.message ?: context.getString(R.string.error_unknown)
            }
        }
    }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val source = file
        if (uri == null || source == null) return@rememberLauncherForActivityResult
        val snapshot = form
        scope.launch {
            processing = true
            progress = 0f
            val outcome = OutputWriter.write(context, uri) { out ->
                manager.updateMetadata(context, source.uri, out, snapshot) { progress = it }
            }
            processing = false
            result = if (outcome.isSuccess) {
                Triple(true, context.getString(R.string.metadata_updated), uri)
            } else {
                Triple(false, outcome.exceptionOrNull()?.message ?: context.getString(R.string.error_unknown), null)
            }
        }
    }

    AsnScreen(
        title = stringResource(R.string.feature_metadata),
        onBack = onBack,
        bottomBar = {
            if (metadata != null) {
                BottomActionBar {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AsnButton(
                            text = stringResource(R.string.metadata_save),
                            onClick = {
                                val suffix = if (form.isEmpty) "bersih" else "metadata"
                                saver.launchSafely("${FileManager.baseName(file?.name ?: "dokumen")}_$suffix.pdf", context)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        AsnOutlinedButton(
                            text = stringResource(R.string.metadata_strip),
                            destructive = true,
                            enabled = !form.isEmpty,
                            onClick = { form = EditableMetadata() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    ) { padding ->
        val current = metadata
        when {
            loading -> LoadingState(
                message = stringResource(R.string.metadata_loading),
                modifier = Modifier.fillMaxSize().padding(padding)
            )
            current == null -> MessageState(
                title = stringResource(if (loadError == null) R.string.metadata_empty_title else R.string.metadata_error_title),
                message = loadError ?: stringResource(R.string.metadata_empty_message),
                modifier = Modifier.fillMaxSize().padding(padding),
                action = {
                    AsnButton(
                        text = stringResource(R.string.action_select_pdf),
                        onClick = { picker.launchSafely(arrayOf("application/pdf"), context) }
                    )
                }
            )
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = file?.name.orEmpty(),
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.metadata_pages_size, current.pageCount, FileManager.formatFileSize(current.fileSize)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AsnOutlinedButton(
                            text = stringResource(R.string.action_change),
                            onClick = { picker.launchSafely(arrayOf("application/pdf"), context) }
                        )
                    }
                }

                MetadataField(stringResource(R.string.label_title), form.title) { form = form.copy(title = it) }
                MetadataField(stringResource(R.string.label_author), form.author) { form = form.copy(author = it) }
                MetadataField(stringResource(R.string.label_subject), form.subject) { form = form.copy(subject = it) }
                MetadataField(stringResource(R.string.label_keywords), form.keywords) { form = form.copy(keywords = it) }
                MetadataField(stringResource(R.string.label_creator), form.creator) { form = form.copy(creator = it) }
                MetadataField(stringResource(R.string.label_producer), form.producer) { form = form.copy(producer = it) }

                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val unknown = stringResource(R.string.metadata_unknown)
                        InfoRow(stringResource(R.string.label_created), current.creationDate ?: unknown)
                        InfoRow(stringResource(R.string.label_modified), current.modificationDate ?: unknown)
                        InfoRow(stringResource(R.string.label_pdf_version), current.pdfVersion)
                    }
                }
            }
        }
    }

    if (processing) ProgressDialog(label = stringResource(R.string.metadata_processing), progress = progress)

    result?.let { (success, message, uri) ->
        ResultDialog(
            success = success,
            message = message,
            onDismiss = { result = null },
            onOpen = uri?.let { { ExternalViewer.openPdf(context, it) } }
        )
    }
}

@Composable
private fun MetadataField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
