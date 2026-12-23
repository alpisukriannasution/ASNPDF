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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.asnproject.asnpdf.R
import com.asnproject.asnpdf.data.FileInfo
import com.asnproject.asnpdf.data.FileManager
import com.asnproject.asnpdf.domain.operations.CompressionLevel
import com.asnproject.asnpdf.domain.operations.PdfCompressor
import com.asnproject.asnpdf.ui.components.AsnButton
import com.asnproject.asnpdf.ui.components.AsnPanel
import com.asnproject.asnpdf.ui.components.AsnScreen
import com.asnproject.asnpdf.ui.components.AsnSecondaryButton
import com.asnproject.asnpdf.ui.components.AsnTextField
import com.asnproject.asnpdf.ui.components.BottomActionBar
import com.asnproject.asnpdf.ui.components.ProgressDialog
import com.asnproject.asnpdf.ui.components.ResultDialog
import com.asnproject.asnpdf.ui.components.SegmentedControl
import com.asnproject.asnpdf.ui.theme.mute
import com.asnproject.asnpdf.util.ExternalViewer
import com.asnproject.asnpdf.util.OutputWriter
import com.asnproject.asnpdf.util.launchSafely
import kotlinx.coroutines.launch

@Composable
fun CompressScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val compressor = remember { PdfCompressor() }

    var file by remember { mutableStateOf<FileInfo?>(null) }
    var modeIndex by remember { mutableIntStateOf(0) }
    var strength by remember { mutableFloatStateOf(50f) }
    var targetText by remember { mutableStateOf("") }
    var unitIndex by remember { mutableIntStateOf(0) }

    var processing by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var result by remember { mutableStateOf<Triple<Boolean, String, Uri?>?>(null) }

    val level = when {
        strength < 25f -> CompressionLevel.LOW
        strength < 50f -> CompressionLevel.MEDIUM
        strength < 75f -> CompressionLevel.HIGH
        else -> CompressionLevel.MAXIMUM
    }
    val targetBytes: Long? = targetText.replace(',', '.').toDoubleOrNull()
        ?.let { (it * if (unitIndex == 0) 1024.0 else 1024.0 * 1024.0).toLong() }
        ?.takeIf { it > 0 }
    val canStart = file != null && (modeIndex == 0 || targetBytes != null)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) file = FileManager.getFileInfo(context, uri)
    }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val source = file
        if (uri == null || source == null) return@rememberLauncherForActivityResult
        val target = if (modeIndex == 1) targetBytes else null
        val currentLevel = level
        val currentStrength = strength.toInt()
        scope.launch {
            processing = true
            progress = 0f
            val outcome = OutputWriter.write(context, uri) { out ->
                if (target != null) {
                    compressor.compressPdfToTargetSize(context, source.uri, out, target) { progress = it }
                } else {
                    compressor.compressPdf(context, source.uri, out, currentLevel, currentStrength) { progress = it }
                }
            }
            processing = false
            result = if (outcome.isSuccess) {
                val saved = outcome.getOrThrow()
                Triple(true, describe(context, saved.value.originalSize, saved.bytes, target), uri)
            } else {
                Triple(false, outcome.exceptionOrNull()?.message ?: context.getString(R.string.error_unknown), null)
            }
        }
    }

    AsnScreen(
        title = stringResource(R.string.feature_compress),
        onBack = onBack,
        bottomBar = {
            BottomActionBar {
                AsnButton(
                    text = stringResource(R.string.compress_action),
                    enabled = canStart,
                    onClick = {
                        val name = FileManager.baseName(file?.name ?: "dokumen")
                        saver.launchSafely("${name}_terkompres.pdf", context)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            AsnPanel {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = file?.name ?: stringResource(R.string.compress_no_file),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = file?.formattedSize ?: stringResource(R.string.compress_no_file_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.mute
                        )
                    }
                    AsnSecondaryButton(
                        text = stringResource(if (file == null) R.string.action_select_pdf else R.string.action_change),
                        onClick = { picker.launchSafely(arrayOf("application/pdf"), context) }
                    )
                }
            }

            SegmentedControl(
                options = listOf(stringResource(R.string.compress_mode_normal), stringResource(R.string.compress_mode_target)),
                selectedIndex = modeIndex,
                onSelect = { modeIndex = it }
            )

            if (modeIndex == 0) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = levelLabel(level), style = MaterialTheme.typography.titleMedium)
                    Slider(
                        value = strength,
                        onValueChange = { strength = it },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(inactiveTrackColor = MaterialTheme.colorScheme.secondaryContainer)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            stringResource(R.string.compress_better_quality),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.mute
                        )
                        Text(
                            stringResource(R.string.compress_smaller_file),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.mute
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AsnTextField(
                        value = targetText,
                        onValueChange = { targetText = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                        label = stringResource(R.string.compress_target_label),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = targetText.isNotEmpty() && targetBytes == null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    SegmentedControl(
                        options = listOf("KB", "MB"),
                        selectedIndex = unitIndex,
                        onSelect = { unitIndex = it }
                    )
                }
            }
        }
    }

    if (processing) ProgressDialog(label = stringResource(R.string.compress_progress), progress = progress)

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
private fun levelLabel(level: CompressionLevel): String = stringResource(
    when (level) {
        CompressionLevel.LOW -> R.string.compress_level_high_quality
        CompressionLevel.MEDIUM -> R.string.compress_level_balanced
        CompressionLevel.HIGH -> R.string.compress_level_compressed
        CompressionLevel.MAXIMUM -> R.string.compress_level_maximum
    }
)

private fun describe(
    context: android.content.Context,
    originalSize: Long,
    resultBytes: Long,
    target: Long?
): String {
    val before = FileManager.formatFileSize(originalSize)
    val after = FileManager.formatFileSize(resultBytes)
    val reduction = originalSize - resultBytes
    val percent = if (originalSize > 0) (reduction * 100 / originalSize).toInt() else 0

    return buildString {
        if (target != null) {
            append(
                context.getString(
                    if (resultBytes <= target) R.string.compress_target_reached else R.string.compress_target_missed,
                    FileManager.formatFileSize(target)
                )
            ).append("\n\n")
        }
        append(context.getString(R.string.compress_sizes, before, after))
        if (reduction > 0) {
            append("\n").append(context.getString(R.string.compress_saved, FileManager.formatFileSize(reduction), percent))
        } else {
            append("\n\n").append(context.getString(R.string.compress_not_reduced))
        }
    }
}
