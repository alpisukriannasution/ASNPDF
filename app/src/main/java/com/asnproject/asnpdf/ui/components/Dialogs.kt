package com.asnproject.asnpdf.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.asnproject.asnpdf.R
import com.asnproject.asnpdf.ui.theme.Motion
import com.asnproject.asnpdf.ui.theme.mute
import kotlinx.coroutines.launch

/** Menjalankan animasi tutup ("lift"), lalu [action]. */
typealias DialogClose = (action: () -> Unit) -> Unit

/** Dialog dengan animasi "drop" saat muncul, "lift" saat ditutup, dan scrim yang memudar. */
@Composable
fun AsnDialog(
    onDismissRequest: () -> Unit,
    title: String,
    text: @Composable () -> Unit,
    dismissible: Boolean = true,
    confirmButton: @Composable (DialogClose) -> Unit = {},
    dismissButton: @Composable (DialogClose) -> Unit = {}
) {
    val card = remember { Animatable(0f) }
    val scrim = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        launch { scrim.animateTo(1f, tween(Motion.BASE_MS, easing = Motion.EaseSoft)) }
        card.animateTo(1f, tween(Motion.BASE_MS, easing = Motion.EaseSoft))
    }

    val close: DialogClose = { action ->
        if (!closing) {
            closing = true
            scope.launch {
                launch { scrim.animateTo(0f, tween(Motion.FAST_MS, easing = Motion.EaseSoft)) }
                card.animateTo(0f, tween(Motion.FAST_MS, easing = Motion.EaseSoft))
                action()
                // Bila dialog tetap ada setelah aksi, tampilkan kembali agar tidak tertinggal tak terlihat.
                withFrameNanos { }
                withFrameNanos { }
                card.snapTo(1f)
                scrim.snapTo(1f)
                closing = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (dismissible) close(onDismissRequest) },
        properties = DialogProperties(dismissOnBackPress = dismissible, dismissOnClickOutside = dismissible),
        modifier = Modifier.graphicsLayer { alpha = card.value },
        title = {
            DialogScrim { scrim.value }
            Text(title)
        },
        text = text,
        confirmButton = { confirmButton(close) },
        dismissButton = { dismissButton(close) }
    )
}

/** Mengatur kegelapan latar jendela dialog sesuai token scrim tema. */
@Composable
private fun DialogScrim(progress: () -> Float) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val dim = MaterialTheme.colorScheme.scrim.alpha
    LaunchedEffect(window, dim) {
        window.setWindowAnimations(0)
        snapshotFlow(progress).collect { window.setDimAmount(dim * it) }
    }
}

@Composable
fun ProgressDialog(label: String, progress: Float) {
    AsnDialog(
        onDismissRequest = {},
        dismissible = false,
        title = label,
        text = {
            Column {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    trackColor = MaterialTheme.colorScheme.secondaryContainer
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${(progress.coerceIn(0f, 1f) * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.mute
                )
            }
        }
    )
}

@Composable
fun ResultDialog(
    success: Boolean,
    message: String,
    onDismiss: () -> Unit,
    onOpen: (() -> Unit)? = null
) {
    AsnDialog(
        onDismissRequest = onDismiss,
        title = stringResource(if (success) R.string.result_success else R.string.result_failed),
        text = { Text(message) },
        confirmButton = { close ->
            if (success && onOpen != null) {
                AsnTextButton(text = stringResource(R.string.action_open), onClick = onOpen)
            } else {
                AsnTextButton(text = stringResource(R.string.action_close), onClick = { close(onDismiss) })
            }
        },
        dismissButton = { close ->
            if (success && onOpen != null) {
                AsnTextButton(text = stringResource(R.string.action_close), onClick = { close(onDismiss) })
            }
        }
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AsnDialog(
        onDismissRequest = onDismiss,
        title = title,
        text = { Text(message) },
        confirmButton = { close -> AsnTextButton(text = confirmLabel, onClick = { close(onConfirm) }) },
        dismissButton = { close ->
            AsnTextButton(text = stringResource(R.string.action_cancel), onClick = { close(onDismiss) })
        }
    )
}
