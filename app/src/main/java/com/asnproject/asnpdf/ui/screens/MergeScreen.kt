package com.asnproject.asnpdf.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.asnproject.asnpdf.R
import com.asnproject.asnpdf.data.FileManager
import com.asnproject.asnpdf.domain.operations.PdfMerger
import com.asnproject.asnpdf.ui.components.AsnButton
import com.asnproject.asnpdf.ui.components.AsnDialog
import com.asnproject.asnpdf.ui.components.AsnScreen
import com.asnproject.asnpdf.ui.components.AsnSecondaryButton
import com.asnproject.asnpdf.ui.components.AsnTextButton
import com.asnproject.asnpdf.ui.components.BottomActionBar
import com.asnproject.asnpdf.ui.components.MessageState
import com.asnproject.asnpdf.ui.components.ProgressDialog
import com.asnproject.asnpdf.ui.components.ResultDialog
import com.asnproject.asnpdf.ui.theme.mute
import com.asnproject.asnpdf.util.ExternalViewer
import com.asnproject.asnpdf.util.OutputWriter
import com.asnproject.asnpdf.util.launchSafely
import kotlinx.coroutines.launch

private val MergeMimeTypes = arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp")

@Composable
fun MergeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vm: MergeViewModel = viewModel()
    val merger = remember { PdfMerger() }

    var processing by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var result by remember { mutableStateOf<Triple<Boolean, String, Uri?>?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        vm.addFiles(context, uris)
    }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val snapshot = vm.items
        scope.launch {
            processing = true
            progress = 0f
            val outcome = OutputWriter.write(context, uri) { out ->
                merger.mergeItems(context, snapshot, out) { progress = it }
            }
            processing = false
            result = if (outcome.isSuccess) {
                Triple(
                    true,
                    context.getString(
                        R.string.merge_success,
                        snapshot.size,
                        FileManager.formatFileSize(outcome.getOrThrow().bytes)
                    ),
                    uri
                )
            } else {
                Triple(false, outcome.exceptionOrNull()?.message ?: context.getString(R.string.error_unknown), null)
            }
        }
    }

    AsnScreen(
        title = stringResource(R.string.feature_merge),
        onBack = onBack,
        bottomBar = {
            if (vm.items.isNotEmpty()) {
                BottomActionBar {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        AsnSecondaryButton(
                            text = stringResource(R.string.merge_add),
                            icon = Icons.Rounded.Add,
                            enabled = !vm.isAdding,
                            onClick = { picker.launchSafely(MergeMimeTypes, context) },
                            modifier = Modifier.weight(1f)
                        )
                        AsnButton(
                            text = stringResource(R.string.merge_action, vm.items.size),
                            enabled = vm.items.size >= 2 && !vm.isAdding,
                            onClick = { saver.launchSafely("gabungan.pdf", context) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    ) { padding ->
        if (vm.items.isEmpty()) {
            MessageState(
                title = stringResource(R.string.merge_empty_title),
                message = stringResource(R.string.merge_empty_message),
                modifier = Modifier.fillMaxSize().padding(padding),
                action = {
                    AsnButton(
                        text = stringResource(R.string.merge_add),
                        icon = Icons.Rounded.Add,
                        enabled = !vm.isAdding,
                        onClick = { picker.launchSafely(MergeMimeTypes, context) }
                    )
                }
            )
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                Text(
                    text = stringResource(R.string.merge_hint, vm.items.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.mute,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp)
                )
                MergeList(
                    items = vm.items,
                    onMove = vm::move,
                    onRemove = vm::remove,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (processing) ProgressDialog(label = stringResource(R.string.merge_progress), progress = progress)

    if (vm.skipped.isNotEmpty()) {
        AsnDialog(
            onDismissRequest = vm::dismissSkipped,
            title = stringResource(R.string.merge_skipped_title),
            text = { Text(stringResource(R.string.merge_skipped_message, vm.skipped.joinToString("\n"))) },
            confirmButton = { close ->
                AsnTextButton(text = stringResource(R.string.action_close), onClick = { close(vm::dismissSkipped) })
            }
        )
    }

    result?.let { (success, message, uri) ->
        ResultDialog(
            success = success,
            message = message,
            onDismiss = { result = null },
            onOpen = uri?.let { { ExternalViewer.openPdf(context, it) } }
        )
    }
}
