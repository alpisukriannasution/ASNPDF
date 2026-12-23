package com.asnproject.asnpdf.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.asnproject.asnpdf.R
import com.asnproject.asnpdf.ui.theme.Motion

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
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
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
fun AsnSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    destructive: Boolean = false
) {
    val source = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp).pressFeedback(source),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer
        ),
        elevation = null,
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
        modifier = modifier.pressFeedback(source),
        colors = ButtonDefaults.textButtonColors(containerColor = pressedColor(source)),
        interactionSource = source
    ) {
        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun AsnIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    IconButton(
        onClick = onClick,
        modifier = modifier.pressFeedback(source),
        colors = IconButtonDefaults.iconButtonColors(containerColor = pressedColor(source)),
        interactionSource = source,
        content = content
    )
}

/** Panel/kartu datar di atas latar. Bila bisa diklik, latarnya berubah ke `chip` saat ditekan. */
@Composable
fun AsnPanel(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val container by animateColorAsState(
        targetValue = if (pressed) MaterialTheme.colorScheme.secondaryContainer else color,
        animationSpec = tween(Motion.FAST_MS, easing = Motion.EaseSoft),
        label = "panelColor"
    )
    val interaction = if (onClick == null) {
        Modifier
    } else {
        Modifier
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .pressFeedback(source)
    }
    Surface(
        modifier = modifier.then(interaction),
        shape = shape,
        color = container,
        contentColor = MaterialTheme.colorScheme.onSurface,
        content = content
    )
}

@Composable
private fun pressedColor(source: InteractionSource): Color {
    val pressed by source.collectIsPressedAsState()
    val chip = MaterialTheme.colorScheme.secondaryContainer
    val color by animateColorAsState(
        targetValue = if (pressed) chip else chip.copy(alpha = 0f),
        animationSpec = tween(Motion.FAST_MS, easing = Motion.EaseSoft),
        label = "pressedColor"
    )
    return color
}

@Composable
fun AsnTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    isError: Boolean = false,
    errorText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None
) {
    val panel = MaterialTheme.colorScheme.surfaceContainer
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier,
        singleLine = singleLine,
        isError = isError,
        supportingText = errorText?.let { { Text(it) } },
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = panel,
            unfocusedContainerColor = panel,
            errorContainerColor = panel
        )
    )
}

/** Umpan balik sentuh pengganti ripple: konten memudar lembut saat ditekan. */
fun Modifier.pressFeedback(source: InteractionSource): Modifier = composed {
    val pressed by source.collectIsPressedAsState()
    val opacity = animateFloatAsState(
        targetValue = if (pressed) Motion.PRESSED_ALPHA else 1f,
        animationSpec = tween(Motion.FAST_MS, easing = Motion.EaseSoft),
        label = "pressFeedback"
    )
    graphicsLayer { alpha = opacity.value }
}

/** `clickable` tanpa ripple, dengan [pressFeedback] sebagai umpan balik. */
fun Modifier.asnClickable(onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
        .pressFeedback(source)
}

@Composable
private fun ButtonContent(text: String, icon: ImageVector?) {
    if (icon != null) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
    }
    Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
}

private val SegmentHeight = 44.dp
private val SegmentGap = 4.dp
private val SegmentCorner = 12.dp
private val SegmentShape = RoundedCornerShape(SegmentCorner)

/**
 * Kontrol segmen. Penanda aktif digambar di fase draw dan label aktif digambar ulang dengan warna
 * kontras ((`panel`)) yang dipotong tepat pada penanda, sehingga teks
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
        animationSpec = tween(Motion.BASE_MS, easing = Motion.EaseSoft),
        label = "segmentPosition"
    )
    val trackColor = MaterialTheme.colorScheme.secondaryContainer
    val indicatorColor = MaterialTheme.colorScheme.onSurface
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
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                selectedIndex = selectedIndex,
                onSelect = onSelect
            )
            SegmentLabels(
                options = options,
                color = MaterialTheme.colorScheme.surfaceContainer,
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
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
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
