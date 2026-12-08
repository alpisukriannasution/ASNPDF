package com.asnproject.asnpdf.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Tahan lebih singkat dari bawaan sistem (±400 ms) agar drag terasa langsung. */
private const val REORDER_LONG_PRESS_MS = 240L
private const val SETTLE_MS = 140
private const val SWAP_TIMEOUT_NANOS = 100_000_000L

/** Animasi geser item lain saat urutan berubah: singkat dan tanpa pantulan. */
internal val ReorderPlacementSpec = tween<IntOffset>(
    durationMillis = 130,
    easing = FastOutSlowInEasing
)

private class FastLongPressConfiguration(base: ViewConfiguration) : ViewConfiguration by base {
    override val longPressTimeoutMillis: Long get() = REORDER_LONG_PRESS_MS
}

@Composable
internal fun ReorderGestureScope(content: @Composable () -> Unit) {
    val base = LocalViewConfiguration.current
    val configuration = remember(base) { FastLongPressConfiguration(base) }
    CompositionLocalProvider(LocalViewConfiguration provides configuration, content = content)
}

/**
 * Status drag satu item. [position] adalah pojok kiri-atas item yang diseret di koordinat viewport
 * (mengikuti jari). Posisi, skala, dan animasi lepas hanya dibaca di fase draw (graphicsLayer),
 * sehingga menyeret tidak memicu rekomposisi.
 */
internal class ReorderState<K : Any>(private val scope: CoroutineScope) {

    var draggingKey by mutableStateOf<K?>(null)
        private set
    var settlingKey by mutableStateOf<K?>(null)
        private set
    var position by mutableStateOf(Offset.Zero)
        private set

    private var releaseFrom by mutableStateOf(Offset.Zero)
    private var releaseProgress by mutableFloatStateOf(0f)
    private var releaseJob: Job? = null
    private var pendingIndex = -1
    private var pendingAtNanos = 0L

    fun isLifted(key: K): Boolean = key == draggingKey || key == settlingKey

    fun begin(key: K, topLeft: Offset) {
        releaseJob?.cancel()
        releaseJob = null
        settlingKey = null
        pendingIndex = -1
        position = topLeft
        draggingKey = key
    }

    fun dragBy(delta: Offset) {
        position += delta
    }

    /** Mengakhiri drag; item meluncur halus dari posisi jari ke slot barunya. */
    fun finish(currentTopLeft: Offset?) {
        val key = draggingKey ?: return
        draggingKey = null
        if (currentTopLeft == null) return
        releaseFrom = position - currentTopLeft
        releaseProgress = 1f
        settlingKey = key
        releaseJob = scope.launch {
            animate(
                initialValue = 1f,
                targetValue = 0f,
                animationSpec = tween(SETTLE_MS, easing = FastOutSlowInEasing)
            ) { value, _ -> releaseProgress = value }
            if (settlingKey == key) settlingKey = null
        }
    }

    /**
     * Setelah menukar, layout baru baru terlihat pada frame berikutnya. Selama itu belum terjadi,
     * jangan menilai tukar lagi (mencegah tukar ganda). Ada batas waktu agar tidak pernah macet.
     */
    fun canSwap(draggedIndex: Int, nowNanos: Long): Boolean {
        if (pendingIndex < 0) return true
        if (draggedIndex == pendingIndex || nowNanos - pendingAtNanos > SWAP_TIMEOUT_NANOS) {
            pendingIndex = -1
            return true
        }
        return false
    }

    fun markSwap(targetIndex: Int, nowNanos: Long) {
        pendingIndex = targetIndex
        pendingAtNanos = nowNanos
    }

    fun applyLayer(layer: GraphicsLayerScope, key: K, currentTopLeft: Offset?, liftScale: Float) {
        when (key) {
            draggingKey -> {
                if (currentTopLeft == null) return
                layer.translationX = position.x - currentTopLeft.x
                layer.translationY = position.y - currentTopLeft.y
                layer.scaleX = liftScale
                layer.scaleY = liftScale
            }
            settlingKey -> {
                val fraction = releaseProgress
                layer.translationX = releaseFrom.x * fraction
                layer.translationY = releaseFrom.y * fraction
                val scale = 1f + (liftScale - 1f) * fraction
                layer.scaleX = scale
                layer.scaleY = scale
            }
        }
    }
}
