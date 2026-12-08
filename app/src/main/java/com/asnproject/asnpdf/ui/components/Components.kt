package com.asnproject.asnpdf.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.asnproject.asnpdf.R

@Composable
fun AsnScreen(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AsnTopBar(title = title, onBack = onBack, actions = actions) },
        bottomBar = bottomBar,
        content = content
    )
}

@Composable
private fun AsnTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsnIconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_back)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        actions()
    }
}

@Composable
fun BottomActionBar(content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            content()
        }
    }
}

@Composable
fun AsnButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val source = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp).pressFeedback(source),
        shape = MaterialTheme.shapes.medium,
        interactionSource = source
    ) {
        ButtonContent(text, icon)
    }
}

@Composable
fun AsnOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    destructive: Boolean = false
) {
    val color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val source = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp).pressFeedback(source),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, if (destructive) color else MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
        interactionSource = source
    ) {
        ButtonContent(text, icon)
    }
}

@Composable
fun AsnTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val source = remember { MutableInteractionSource() }
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.pressFeedback(source, TEXT_PRESSED_SCALE),
        interactionSource = source
    ) {
        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun AsnIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.pressFeedback(source, ICON_PRESSED_SCALE),
        interactionSource = source,
        content = content
    )
}

/**
 * Umpan balik sentuh pengganti ripple: konten mengecil sedikit dan memudar saat ditekan, lalu
 * kembali dengan pegas halus. Satu nilai progres 0..1 hanya dibaca di fase draw, jadi tidak ada
 * rekomposisi selama animasi dan mudah diinterupsi bila diketuk cepat.
 */
fun Modifier.pressFeedback(
    source: InteractionSource,
    pressedScale: Float = PRESSED_SCALE,
    pressedAlpha: Float = PRESSED_ALPHA
): Modifier = composed {
    val pressed by source.collectIsPressedAsState()
    val progress = animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = if (pressed) {
            tween(durationMillis = PRESS_IN_MS, easing = FastOutSlowInEasing)
        } else {
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = RELEASE_STIFFNESS)
        },
        label = "pressFeedback"
    )
    graphicsLayer {
        val p = progress.value
        val scale = 1f - (1f - pressedScale) * p
        scaleX = scale
        scaleY = scale
        alpha = 1f - (1f - pressedAlpha) * p
    }
}

/** `clickable` tanpa ripple, dengan [pressFeedback] sebagai umpan balik. */
fun Modifier.asnClickable(
    pressedScale: Float = PRESSED_SCALE,
    onClick: () -> Unit
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
        .pressFeedback(source, pressedScale)
}

@Composable
private fun ButtonContent(text: String, icon: ImageVector?) {
    if (icon != null) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
    }
    Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
}

private const val PRESSED_SCALE = 0.97f
private const val PRESSED_ALPHA = 0.8f
private const val ICON_PRESSED_SCALE = 0.88f
private const val TEXT_PRESSED_SCALE = 0.95f
private const val PRESS_IN_MS = 70
private const val RELEASE_STIFFNESS = 450f
private const val SEGMENT_STIFFNESS = 700f
private val SegmentHeight = 44.dp
private val SegmentGap = 4.dp
private val SegmentCorner = 12.dp
private val SegmentShape = RoundedCornerShape(SegmentCorner)

/**
 * Kontrol segmen. Penanda aktif digambar di fase draw dan label aktif digambar ulang dengan warna
 * kontras ([MaterialTheme.colorScheme.onPrimary]) yang dipotong tepat pada penanda, sehingga teks
 * selalu terbaca: warna "aktif" hanya muncul di atas penanda, warna "diam" hanya di atas
 * kontainer, juga di tengah animasi. Tidak ada rekomposisi atau layout ulang per frame.
 */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val position = animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = SEGMENT_STIFFNESS),
        label = "segmentPosition"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val indicatorColor = MaterialTheme.colorScheme.primary
    val count = options.size

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(trackColor)
            .padding(SegmentGap)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(SegmentHeight)
                .drawBehind {
                    val gap = SegmentGap.toPx()
                    val segmentWidth = (size.width - gap * (count - 1)) / count
                    drawRoundRect(
                        color = indicatorColor,
                        topLeft = Offset((segmentWidth + gap) * position.value, 0f),
                        size = Size(segmentWidth, size.height),
                        cornerRadius = CornerRadius(SegmentCorner.toPx())
                    )
                }
        ) {
            SegmentLabels(
                options = options,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                selectedIndex = selectedIndex,
                onSelect = onSelect
            )
            SegmentLabels(
                options = options,
                color = MaterialTheme.colorScheme.onPrimary,
                selectedIndex = selectedIndex,
                onSelect = null,
                modifier = Modifier
                    .clearAndSetSemantics { }
                    .drawWithContent {
                        val gap = SegmentGap.toPx()
                        val segmentWidth = (size.width - gap * (count - 1)) / count
                        val left = (segmentWidth + gap) * position.value
                        clipRect(left = left, top = 0f, right = left + segmentWidth, bottom = size.height) {
                            this@drawWithContent.drawContent()
                        }
                    }
            )
        }
    }
}

@Composable
private fun SegmentLabels(
    options: List<String>,
    color: Color,
    selectedIndex: Int,
    onSelect: ((Int) -> Unit)?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SegmentGap)
    ) {
        options.forEachIndexed { index, label ->
            val cell = Modifier
                .weight(1f)
                .height(SegmentHeight)
            Box(
                modifier = if (onSelect != null) {
                    cell
                        .clip(SegmentShape)
                        .selectable(
                            selected = index == selectedIndex,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(index) }
                        )
                } else {
                    cell
                },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun LoadingState(message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text(text = message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun MessageState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {}
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        action()
    }
}

@Composable
fun ProgressDialog(label: String, progress: Float) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        confirmButton = {},
        title = { Text(label) },
        text = {
            Column {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${(progress.coerceIn(0f, 1f) * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (success) R.string.result_success else R.string.result_failed)) },
        text = { Text(message) },
        confirmButton = {
            if (success && onOpen != null) {
                AsnTextButton(text = stringResource(R.string.action_open), onClick = onOpen)
            } else {
                AsnTextButton(text = stringResource(R.string.action_close), onClick = onDismiss)
            }
        },
        dismissButton = {
            if (success && onOpen != null) {
                AsnTextButton(text = stringResource(R.string.action_close), onClick = onDismiss)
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { AsnTextButton(text = confirmLabel, onClick = onConfirm) },
        dismissButton = { AsnTextButton(text = stringResource(R.string.action_cancel), onClick = onDismiss) }
    )
}
