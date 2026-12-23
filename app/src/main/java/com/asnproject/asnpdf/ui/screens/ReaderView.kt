package com.asnproject.asnpdf.ui.screens

import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.asnproject.asnpdf.R
import com.asnproject.asnpdf.ui.theme.PaperWhite
import com.asnproject.asnpdf.util.PdfSession
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

private const val RENDER_SETTLE_MS = 160L
private const val DOUBLE_TAP_SLOP_FACTOR = 4

@Composable
fun ReaderView(
    pages: List<EditPage>,
    session: PdfSession,
    state: ReaderState,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val decay = rememberSplineBasedDecay<Float>()

    // Render ulang dengan resolusi lebih tinggi hanya setelah zoom berhenti sejenak.
    LaunchedEffect(state) {
        snapshotFlow { state.scale }.collectLatest { zoom ->
            delay(RENDER_SETTLE_MS)
            state.renderScale = renderBucket(zoom)
        }
    }

    val currentPage by remember(state, pages.size) {
        derivedStateOf {
            val info = state.listState.layoutInfo
            val middle = info.viewportSize.height / 2
            val visible = info.visibleItemsInfo
            val item = visible.firstOrNull { it.offset + it.size >= middle } ?: visible.lastOrNull()
            ((item?.index ?: 0) + 1).coerceIn(1, pages.size.coerceAtLeast(1))
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { state.setViewport(it.width.toFloat(), it.height.toFloat()) }
            .pointerInput(state) { readerGestures(state, scope, decay) }
    ) {
        val viewportPx = state.viewportWidth
        if (viewportPx > 0f) {
            val basePx = viewportPx.roundToInt()
            val renderPx = (viewportPx * state.renderScale).roundToInt()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = state.scale
                        scaleY = state.scale
                        translationX = state.translationX
                    }
            ) {
                LazyColumn(
                    state = state.listState,
                    userScrollEnabled = false,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().viewportHeightDividedByZoom(state)
                ) {
                    items(count = pages.size, key = { pages[it].id }) { index ->
                        ReaderPage(pages[index], session, basePx, renderPx)
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Text(
                text = stringResource(R.string.reader_position, currentPage, pages.size),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    }
}

/**
 * Tinggi daftar = tinggi viewport / skala, sehingga setelah diskalakan daftar tepat memenuhi
 * layar dan ujung halaman terakhir selalu dapat dijangkau saat diperbesar. Skala dibaca di fase
 * layout, jadi tidak ada rekomposisi.
 */
private fun Modifier.viewportHeightDividedByZoom(state: ReaderState): Modifier =
    layout { measurable, constraints ->
        val height = (constraints.maxHeight / state.scale).roundToInt().coerceAtLeast(1)
        val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
        layout(placeable.width, constraints.maxHeight) { placeable.place(0, 0) }
    }

@Composable
private fun ReaderPage(page: EditPage, session: PdfSession, basePx: Int, renderPx: Int) {
    // Tampilkan versi beresolusi lebih rendah lebih dulu (tanpa kedip kosong), lalu ganti.
    var bitmap by remember(session, page.source) {
        mutableStateOf(
            session.cached(page.source, renderPx)
                ?: session.cached(page.source, basePx)
                ?: session.cached(page.source, THUMBNAIL_WIDTH)
        )
    }
    LaunchedEffect(session, page.source, renderPx) {
        val ready = session.cached(page.source, renderPx) ?: session.render(page.source, renderPx)
        if (ready != null) bitmap = ready
    }

    val image = rememberRotated(bitmap, page.rotation)
    val aspect = session.aspect(page.source).let { if (page.rotation % 180 == 0) it else 1f / it }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f / aspect)
            .background(PaperWhite)
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Gestur Mode Baca: cubit untuk zoom (titik fokus tetap di bawah jari), seret satu jari untuk
 * menggeser ke segala arah (gulir vertikal + geser horizontal), lempar untuk meluncur, dan ketuk
 * dua kali untuk beralih 1× / 2×. Gerakan langsung diterapkan begitu melewati ambang sentuh,
 * tanpa kehilangan jarak awal.
 */
private suspend fun PointerInputScope.readerGestures(
    state: ReaderState,
    scope: CoroutineScope,
    decay: DecayAnimationSpec<Float>
) {
    var lastTapUptime = 0L
    var lastTapPosition = Offset.Zero

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        state.stopAnimation()

        val tracker = VelocityTracker()
        tracker.addPointerInputChange(down)
        val slop = viewConfiguration.touchSlop

        var pastSlop = false
        var multiTouch = false
        var cancelled = false
        var accumulatedPan = Offset.Zero
        var accumulatedZoom = 1f
        var lastChange: PointerInputChange = down

        do {
            val event = awaitPointerEvent()
            if (event.changes.any { it.isConsumed }) {
                cancelled = true
                break
            }
            event.changes.firstOrNull { it.id == down.id }?.let { lastChange = it }
            if (event.changes.count { it.pressed } > 1) multiTouch = true

            val zoomChange = event.calculateZoom()
            val panChange = event.calculatePan()
            val centroid = event.calculateCentroid(useCurrent = false)

            if (!pastSlop) {
                accumulatedZoom *= zoomChange
                accumulatedPan += panChange
                val zoomMotion = abs(1f - accumulatedZoom) * event.calculateCentroidSize(useCurrent = false)
                if (zoomMotion > slop || accumulatedPan.getDistance() > slop) {
                    pastSlop = true
                    if (centroid.isSpecified) state.zoomBy(centroid, accumulatedZoom)
                    state.panBy(accumulatedPan)
                }
            } else if (zoomChange != 1f || panChange != Offset.Zero) {
                if (centroid.isSpecified) state.zoomBy(centroid, zoomChange)
                state.panBy(panChange)
            }

            if (pastSlop) event.changes.forEach { if (it.positionChanged()) it.consume() }
            if (!multiTouch) tracker.addPointerInputChange(lastChange)
        } while (event.changes.any { it.pressed })

        if (cancelled) return@awaitEachGesture

        if (pastSlop) {
            if (!multiTouch) {
                val velocity = tracker.calculateVelocity()
                if (velocity != Velocity.Zero) state.fling(scope, velocity, decay)
            }
        } else if (!multiTouch && lastChange.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis) {
            val isDoubleTap = lastChange.uptimeMillis - lastTapUptime <= viewConfiguration.doubleTapTimeoutMillis &&
                (lastChange.position - lastTapPosition).getDistance() <= slop * DOUBLE_TAP_SLOP_FACTOR
            if (isDoubleTap) {
                lastTapUptime = 0L
                state.animateZoomTo(scope, doubleTapTarget(state.scale), lastChange.position)
            } else {
                lastTapUptime = lastChange.uptimeMillis
                lastTapPosition = lastChange.position
            }
        }
    }
}
