package com.asnproject.asnpdf.ui.screens

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.asnproject.asnpdf.R
import com.asnproject.asnpdf.ui.components.asnClickable
import com.asnproject.asnpdf.ui.theme.Motion
import com.asnproject.asnpdf.ui.theme.mute
import com.asnproject.asnpdf.util.PdfSession
import kotlinx.coroutines.isActive

internal const val THUMBNAIL_WIDTH = 260
private const val DRAG_SCALE = 1.05f
private val CellShape = RoundedCornerShape(12.dp)

@Composable
fun rememberRotated(bitmap: Bitmap?, degrees: Int): ImageBitmap? = remember(bitmap, degrees) {
    when {
        bitmap == null -> null
        degrees == 0 -> bitmap.asImageBitmap()
        else -> {
            val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).asImageBitmap()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PageGrid(
    pages: List<EditPage>,
    selected: Set<Long>,
    session: PdfSession,
    onToggle: (Long) -> Unit,
    onMoveStart: () -> Unit,
    onMove: (Long, Long) -> Unit,
    onMoveEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gridState = rememberLazyGridState()
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val reorder = remember { ReorderState<Long>(scope) }
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnMoveEnd by rememberUpdatedState(onMoveEnd)

    fun topLeftOf(key: Long): Offset? {
        val info = gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return null
        return Offset(info.offset.x.toFloat(), info.offset.y.toFloat())
    }

    // Satu loop per frame selama drag: tukar posisi + gulir otomatis (tanpa polling/penantian).
    LaunchedEffect(reorder.draggingKey) {
        val id = reorder.draggingKey ?: return@LaunchedEffect
        var last = withFrameNanos { it }
        while (isActive) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, MAX_FRAME_SECONDS)
            last = now

            val info = gridState.layoutInfo
            val visible = info.visibleItemsInfo
            val dragged = visible.firstOrNull { it.key == id } ?: continue
            val left = reorder.position.x
            val top = reorder.position.y

            if (reorder.canSwap(dragged.index, now)) {
                val slots = visible.map {
                    Slot(
                        it.key, it.index,
                        it.offset.x.toFloat(), it.offset.y.toFloat(),
                        it.size.width.toFloat(), it.size.height.toFloat()
                    )
                }
                val target = gridSwapTarget(slots, id, left, top)
                if (target != null) {
                    reorder.markSwap(target.index, now)
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestOnMove(id, target.key as Long)
                }
            }

            val delta = autoScrollDelta(
                top = top,
                bottom = top + dragged.size.height,
                viewStart = info.viewportStartOffset.toFloat(),
                viewEnd = info.viewportEndOffset.toFloat(),
                dtSeconds = dt
            )
            if (delta != 0f) gridState.dispatchRawDelta(delta)
        }
    }

    ReorderGestureScope {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 104.dp),
            state = gridState,
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            userScrollEnabled = reorder.draggingKey == null
        ) {
            itemsIndexed(pages, key = { _, page -> page.id }) { index, page ->
                val lifted = reorder.isLifted(page.id)
                PageCell(
                    page = page,
                    number = index + 1,
                    selected = page.id in selected,
                    session = session,
                    onClick = { onToggle(page.id) },
                    modifier = Modifier
                        .then(if (lifted) Modifier else Modifier.animateItemPlacement(ReorderPlacementSpec))
                        .zIndex(if (lifted) 1f else 0f)
                        .pointerInput(page.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    reorder.begin(page.id, topLeftOf(page.id) ?: Offset.Zero)
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onMoveStart()
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    reorder.dragBy(amount)
                                },
                                onDragEnd = {
                                    reorder.finish(topLeftOf(page.id))
                                    latestOnMoveEnd()
                                },
                                onDragCancel = {
                                    reorder.finish(topLeftOf(page.id))
                                    latestOnMoveEnd()
                                }
                            )
                        }
                        .graphicsLayer { reorder.applyLayer(this, page.id, topLeftOf(page.id), DRAG_SCALE) }
                )
            }
        }
    }
}

@Composable
private fun PageCell(
    page: EditPage,
    number: Int,
    selected: Boolean,
    session: PdfSession,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cached = remember(session, page.source) { session.cached(page.source, THUMBNAIL_WIDTH) }
    val bitmap by produceState<Bitmap?>(initialValue = cached, page.source, session) {
        if (value == null) value = session.render(page.source, THUMBNAIL_WIDTH)
    }
    val image = rememberRotated(bitmap, page.rotation)

    // Satu nilai 0..1 menggerakkan warna/tebal bingkai dan ikon centang. Hanya dibaca di fase draw.
    val selection = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(Motion.FAST_MS),
        label = "pageSelection"
    )
    val idleColor = MaterialTheme.colorScheme.surfaceContainer
    val selectedColor = MaterialTheme.colorScheme.secondaryContainer
    val activeBorder = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val activeWidth = with(density) { 3.dp.toPx() }
    val cornerPx = with(density) { 12.dp.toPx() }

    Box(
        modifier = modifier
            .aspectRatio(0.72f)
            .clip(CellShape)
            .drawWithContent {
                val fraction = selection.value
                drawRect(lerp(idleColor, selectedColor, fraction))
                drawContent()
                if (fraction > 0f) {
                    val stroke = activeWidth * fraction
                    drawRoundRect(
                        color = activeBorder.copy(alpha = fraction),
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius(cornerPx - stroke / 2f),
                        style = Stroke(width = stroke)
                    )
                }
            }
            .asnClickable(onClick = onClick)
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = stringResource(R.string.cd_page, number),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
            )
        }
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp),
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.background.copy(alpha = 0.8f),
            contentColor = MaterialTheme.mute
        ) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = if (selected) stringResource(R.string.cd_selected) else null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(24.dp)
                .graphicsLayer { alpha = selection.value }
                .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
        )
    }
}
