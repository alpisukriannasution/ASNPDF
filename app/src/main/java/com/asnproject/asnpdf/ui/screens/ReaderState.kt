package com.asnproject.asnpdf.ui.screens

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val ZOOM_ANIMATION_MS = 240

/**
 * Status Mode Baca: skala, translasi X, dan posisi gulir. Disimpan di ViewModel agar posisi dan
 * zoom bertahan saat berpindah antara Mode Edit dan Mode Baca. Skala dan translasi hanya dibaca di
 * fase draw/layout, sehingga mencubit atau menggeser tidak memicu rekomposisi.
 */
@Stable
class ReaderState {

    val listState = LazyListState()

    var scale by mutableFloatStateOf(READER_MIN_ZOOM)
        private set
    var translationX by mutableFloatStateOf(0f)
        private set

    /** Skala render bitmap; mengikuti [scale] setelah gestur berhenti sejenak. */
    var renderScale by mutableFloatStateOf(READER_MIN_ZOOM)

    var viewportWidth by mutableFloatStateOf(0f)
        private set
    private var viewportHeight = 0f
    private var animation: Job? = null

    val zoomTenths: Int get() = (scale * 10f).roundToInt()

    fun setViewport(width: Float, height: Float) {
        viewportWidth = width
        viewportHeight = height
        translationX = clampTranslationX(translationX, width, scale)
    }

    fun zoomBy(focal: Offset, factor: Float) {
        if (viewportWidth <= 0f) return
        val step = zoomAbout(scale, translationX, viewportWidth, focal.x, focal.y, factor)
        scale = step.scale
        translationX = step.translationX
        if (step.scrollDelta != 0f) listState.dispatchRawDelta(step.scrollDelta)
    }

    fun panBy(pan: Offset) {
        if (viewportWidth <= 0f) return
        translationX = clampTranslationX(translationX + pan.x, viewportWidth, scale)
        if (pan.y != 0f) listState.dispatchRawDelta(-pan.y / scale)
    }

    fun stopAnimation() {
        animation?.cancel()
        animation = null
    }

    fun animateZoomTo(scope: CoroutineScope, target: Float, focal: Offset) {
        stopAnimation()
        animation = scope.launch {
            animate(
                initialValue = scale,
                targetValue = clampZoom(target),
                animationSpec = tween(ZOOM_ANIMATION_MS, easing = FastOutSlowInEasing)
            ) { value, _ -> zoomBy(focal, value / scale) }
        }
    }

    fun toggleZoom(scope: CoroutineScope) {
        animateZoomTo(scope, doubleTapTarget(scale), Offset(viewportWidth / 2f, viewportHeight / 2f))
    }

    /** Lanjutan gerak setelah jari diangkat; berhenti di tepi tanpa memantul. */
    fun fling(scope: CoroutineScope, velocity: Velocity, decay: DecayAnimationSpec<Float>) {
        stopAnimation()
        val zoom = scale
        animation = scope.launch {
            launch {
                var last = 0f
                AnimationState(0f, -velocity.y / zoom).animateDecay(decay) {
                    val delta = value - last
                    last = value
                    val consumed = listState.dispatchRawDelta(delta)
                    if (abs(delta - consumed) > 0.5f) cancelAnimation()
                }
            }
            if (zoom > READER_MIN_ZOOM) {
                launch {
                    var last = 0f
                    AnimationState(0f, velocity.x).animateDecay(decay) {
                        val delta = value - last
                        last = value
                        val before = translationX
                        val clamped = clampTranslationX(before + delta, viewportWidth, scale)
                        translationX = clamped
                        if (clamped != before + delta) cancelAnimation()
                    }
                }
            }
        }
    }
}
