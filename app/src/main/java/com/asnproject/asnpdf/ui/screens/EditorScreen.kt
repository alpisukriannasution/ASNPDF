package com.asnproject.asnpdf.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.asnproject.asnpdf.R
import com.asnproject.asnpdf.data.FileManager
import com.asnproject.asnpdf.ui.AppViewModel
import com.asnproject.asnpdf.ui.components.AsnButton
import com.asnproject.asnpdf.ui.components.AsnOutlinedButton
import com.asnproject.asnpdf.ui.components.AsnScreen
import com.asnproject.asnpdf.ui.components.AsnTextButton
import com.asnproject.asnpdf.ui.components.BottomActionBar
import com.asnproject.asnpdf.ui.components.ConfirmDialog
import com.asnproject.asnpdf.ui.components.LoadingState
import com.asnproject.asnpdf.ui.components.MessageState
import com.asnproject.asnpdf.ui.components.ProgressDialog
import com.asnproject.asnpdf.ui.components.ResultDialog
import com.asnproject.asnpdf.ui.components.SegmentedControl
import com.asnproject.asnpdf.util.ExternalViewer
import com.asnproject.asnpdf.util.PdfSession
import com.asnproject.asnpdf.util.Saved
import com.asnproject.asnpdf.util.launchSafely
import kotlinx.coroutines.launch

private const val MODE_FADE_MS = 150

private enum class SaveKind { ALL, SELECTED }

@Composable
fun EditorScreen(app: AppViewModel, transitionSettled: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val vm: EditorViewModel = viewModel()

    LaunchedEffect(Unit) { vm.start(context, app.takePending()) }

    // Konten berat (grid thumbnail) baru disusun setelah transisi halaman selesai agar animasi
    // geser tidak tersendat; selama itu layar pemuatan tetap tampil.
    val phase = vm.phase.let { if (it is EditorPhase.Ready && !transitionSettled) EditorPhase.Loading else it }

    when (phase) {
        EditorPhase.Idle, EditorPhase.Loading -> AsnScreen(title = vm.fileName.ifBlank { stringResource(R.string.action_open_pdf) }, onBack = onBack) { padding ->
            LoadingState(
                message = stringResource(R.string.editor_opening),
                modifier = Modifier.fillMaxSize().padding(padding)
            )
        }
        is EditorPhase.NeedPassword -> {
            AsnScreen(title = vm.fileName, onBack = onBack) { _ -> Box(Modifier.fillMaxSize()) }
            PasswordDialog(wrong = phase.wrong, onSubmit = vm::submitPassword, onCancel = onBack)
        }
        is EditorPhase.Failed -> AsnScreen(title = vm.fileName.ifBlank { stringResource(R.string.action_open_pdf) }, onBack = onBack) { padding ->
            MessageState(
                title = stringResource(R.string.editor_open_failed_title),
                message = phase.message,
                modifier = Modifier.fillMaxSize().padding(padding),
                action = { AsnButton(text = stringResource(R.string.action_back), onClick = onBack) }
            )
        }
        is EditorPhase.Ready -> EditorContent(vm = vm, session = phase.session, onBack = onBack)
    }
}

@Composable
private fun PasswordDialog(wrong: Boolean, onSubmit: (String) -> Unit, onCancel: () -> Unit) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.password_required)) },
        text = {
            Column {
                Text(stringResource(R.string.password_prompt), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    singleLine = true,
                    isError = wrong,
                    label = { Text(stringResource(R.string.label_password)) },
                    supportingText = if (wrong) {
                        { Text(stringResource(R.string.password_wrong)) }
                    } else {
                        null
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                )
            }
        },
        confirmButton = {
            AsnTextButton(
                text = stringResource(R.string.action_open),
                onClick = { onSubmit(password) },
                enabled = password.isNotEmpty()
            )
        },
        dismissButton = { AsnTextButton(text = stringResource(R.string.action_cancel), onClick = onCancel) }
    )
}

@Composable
private fun EditorContent(vm: EditorViewModel, session: PdfSession, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var saveKind by remember { mutableStateOf(SaveKind.ALL) }
    var saving by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var result by remember { mutableStateOf<Triple<Boolean, String, Uri?>?>(null) }
    var confirmExit by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val baseName = FileManager.baseName(vm.fileName)
    val selectedCount = vm.selected.size
    val zoomTenths by remember(vm.reader) { derivedStateOf { vm.reader.zoomTenths } }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            saving = true
            progress = 0f
            val outcome: Result<Saved<Int>> = if (saveKind == SaveKind.ALL) {
                vm.saveAll(context, uri) { progress = it }
            } else {
                vm.saveSelected(context, uri) { progress = it }
            }
            saving = false
            result = outcome.fold(
                onSuccess = {
                    if (saveKind == SaveKind.ALL) vm.markSaved()
                    Triple(
                        true,
                        context.getString(R.string.editor_saved, it.value, FileManager.formatFileSize(it.bytes)),
                        uri
                    )
                },
                onFailure = { Triple(false, it.message ?: context.getString(R.string.error_unknown), null) }
            )
        }
    }

    fun requestSave(kind: SaveKind) {
        saveKind = kind
        val suffix = if (kind == SaveKind.ALL) "edit" else "ekstrak"
        saveLauncher.launchSafely("${baseName}_$suffix.pdf", context)
    }

    BackHandler {
        when {
            selectedCount > 0 -> vm.clearSelection()
            vm.isDirty -> confirmExit = true
            else -> onBack()
        }
    }

    AsnScreen(
        title = vm.fileName,
        onBack = {
            if (vm.isDirty) confirmExit = true else onBack()
        },
        actions = {
            if (!vm.readMode) {
                if (vm.history.isNotEmpty()) {
                    AsnTextButton(text = stringResource(R.string.action_undo), onClick = vm::undo)
                }
                AsnTextButton(text = stringResource(R.string.action_save), onClick = { requestSave(SaveKind.ALL) })
            } else {
                AsnTextButton(
                    text = stringResource(R.string.reader_zoom, zoomTenths / 10f),
                    onClick = { vm.reader.toggleZoom(scope) }
                )
            }
        },
        bottomBar = {
            if (!vm.readMode) {
                BottomActionBar {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        AsnOutlinedButton(
                            text = stringResource(R.string.action_rotate),
                            icon = Icons.Rounded.Refresh,
                            enabled = selectedCount > 0,
                            onClick = vm::rotateSelected,
                            modifier = Modifier.weight(1f)
                        )
                        AsnOutlinedButton(
                            text = stringResource(R.string.action_extract),
                            icon = Icons.AutoMirrored.Rounded.ExitToApp,
                            enabled = selectedCount > 0,
                            onClick = { requestSave(SaveKind.SELECTED) },
                            modifier = Modifier.weight(1f)
                        )
                        AsnOutlinedButton(
                            text = stringResource(R.string.action_delete),
                            icon = Icons.Rounded.Delete,
                            destructive = true,
                            enabled = selectedCount in 1 until vm.pages.size,
                            onClick = { confirmDelete = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SegmentedControl(
                options = listOf(stringResource(R.string.mode_edit), stringResource(R.string.mode_read)),
                selectedIndex = if (vm.readMode) 1 else 0,
                onSelect = { vm.readMode = it == 1 },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            Crossfade(
                targetState = vm.readMode,
                animationSpec = tween(MODE_FADE_MS),
                modifier = Modifier.weight(1f),
                label = "editorMode"
            ) { readMode ->
                if (readMode) {
                    ReaderView(pages = vm.pages, session = session, state = vm.reader)
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (selectedCount == 0) {
                                    stringResource(R.string.editor_hint, vm.pages.size)
                                } else {
                                    stringResource(R.string.editor_selected, selectedCount, vm.pages.size)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            AsnTextButton(
                                text = stringResource(
                                    if (selectedCount == vm.pages.size) R.string.action_select_none else R.string.action_select_all
                                ),
                                onClick = { if (selectedCount == vm.pages.size) vm.clearSelection() else vm.selectAll() }
                            )
                        }
                        PageGrid(
                            pages = vm.pages,
                            selected = vm.selected,
                            session = session,
                            onToggle = vm::toggleSelection,
                            onMoveStart = vm::beginMove,
                            onMove = vm::move,
                            onMoveEnd = vm::endMove,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (saving) ProgressDialog(label = stringResource(R.string.action_saving), progress = progress)

    result?.let { (success, message, uri) ->
        ResultDialog(
            success = success,
            message = message,
            onDismiss = { result = null },
            onOpen = uri?.let { { ExternalViewer.openPdf(context, it) } }
        )
    }

    if (confirmExit) {
        ConfirmDialog(
            title = stringResource(R.string.editor_discard_title),
            message = stringResource(R.string.editor_discard_message),
            confirmLabel = stringResource(R.string.action_discard),
            onConfirm = {
                confirmExit = false
                onBack()
            },
            onDismiss = { confirmExit = false }
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.editor_delete_title, selectedCount),
            message = stringResource(R.string.editor_delete_message),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                confirmDelete = false
                vm.deleteSelected()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}
