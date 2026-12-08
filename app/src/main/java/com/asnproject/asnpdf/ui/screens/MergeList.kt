package com.asnproject.asnpdf.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.asnproject.asnpdf.R
import com.asnproject.asnpdf.domain.operations.MergeItem
import com.asnproject.asnpdf.domain.operations.MergeItemType
import com.asnproject.asnpdf.ui.components.AsnIconButton
import kotlinx.coroutines.isActive

private const val DRAG_SCALE = 1.02f

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MergeList(
    items: List<MergeItem>,
    onMove: (fromId: String, toId: String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val reorder = remember { ReorderState<String>(scope) }
    val latestOnMove by rememberUpdatedState(onMove)

    fun topLeftOf(key: String): Offset? {
        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return null
        return Offset(0f, info.offset.toFloat())
    }

    // Satu loop per frame selama drag: tukar posisi + gulir otomatis. Tidak ada polling timer
    // dan tidak menunggu animasi selesai, sehingga item mengikuti jari tanpa jeda.
    LaunchedEffect(reorder.draggingKey) {
        val id = reorder.draggingKey ?: return@LaunchedEffect
        var last = withFrameNanos { it }
        while (isActive) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, MAX_FRAME_SECONDS)
            last = now

            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            val dragged = visible.firstOrNull { it.key == id } ?: continue
            val top = reorder.position.y

            if (reorder.canSwap(dragged.index, now)) {
                val slots = visible.map {
                    Slot(it.key, it.index, 0f, it.offset.toFloat(), 0f, it.size.toFloat())
                }
                val target = listSwapTarget(slots, id, top)
                if (target != null) {
                    reorder.markSwap(target.index, now)
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestOnMove(id, target.key as String)
                }
            }

            val delta = autoScrollDelta(
                top = top,
                bottom = top + dragged.size,
                viewStart = info.viewportStartOffset.toFloat(),
                viewEnd = info.viewportEndOffset.toFloat(),
                dtSeconds = dt
            )
            if (delta != 0f) listState.dispatchRawDelta(delta)
        }
    }

    ReorderGestureScope {
        LazyColumn(
            state = listState,
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            userScrollEnabled = reorder.draggingKey == null
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                val lifted = reorder.isLifted(item.id)
                MergeRow(
                    number = index + 1,
                    item = item,
                    lifted = lifted,
                    onRemove = { onRemove(item.id) },
                    modifier = Modifier
                        .then(if (lifted) Modifier else Modifier.animateItemPlacement(ReorderPlacementSpec))
                        .zIndex(if (lifted) 1f else 0f)
                        .pointerInput(item.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    reorder.begin(item.id, topLeftOf(item.id) ?: Offset.Zero)
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    reorder.dragBy(Offset(0f, amount.y))
                                },
                                onDragEnd = { reorder.finish(topLeftOf(item.id)) },
                                onDragCancel = { reorder.finish(topLeftOf(item.id)) }
                            )
                        }
                        .graphicsLayer { reorder.applyLayer(this, item.id, topLeftOf(item.id), DRAG_SCALE) }
                )
            }
        }
    }
}

@Composable
private fun MergeRow(
    number: Int,
    item: MergeItem,
    lifted: Boolean,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (lifted) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = item.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val detail = if (item.type == MergeItemType.PDF) {
                    stringResource(R.string.merge_item_pdf, item.pageCount, item.formattedSize)
                } else {
                    stringResource(R.string.merge_item_image, item.formattedSize)
                }
                Text(text = detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AsnIconButton(onClick = onRemove) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_remove))
            }
        }
    }
}
