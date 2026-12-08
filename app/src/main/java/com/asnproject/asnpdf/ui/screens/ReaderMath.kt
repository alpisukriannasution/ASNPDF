package com.asnproject.asnpdf.ui.screens

import kotlin.math.abs

/**
 * Matematika murni Mode Baca (tanpa Compose) agar mudah diuji. Konten digambar dengan skala
 * [scale] berporos pojok kiri-atas viewport; geser vertikal ditangani oleh daftar (dalam koordinat
 * daftar, yaitu piksel layar dibagi skala), geser horizontal oleh translasi X.
 */
internal const val READER_MIN_ZOOM = 1f
internal const val READER_MAX_ZOOM = 3f
internal const val READER_DOUBLE_TAP_ZOOM = 2f

private const val ZOOMED_THRESHOLD = 1.05f

internal data class ZoomStep(val scale: Float, val translationX: Float, val scrollDelta: Float)

internal fun clampZoom(scale: Float): Float = scale.coerceIn(READER_MIN_ZOOM, READER_MAX_ZOOM)

/** Translasi X yang valid: tepi kiri/kanan halaman tidak pernah keluar dari viewport. */
internal fun clampTranslationX(translationX: Float, viewportWidth: Float, scale: Float): Float {
    val min = (viewportWidth * (1f - scale)).coerceAtMost(0f)
    return translationX.coerceIn(min, 0f)
}

/**
 * Zoom dengan titik fokus ([focalX], [focalY]) yang tetap berada di bawah jari. Posisi horizontal
 * dikoreksi lewat translasi, posisi vertikal lewat [ZoomStep.scrollDelta] (piksel daftar).
 */
internal fun zoomAbout(
    scale: Float,
    translationX: Float,
    viewportWidth: Float,
    focalX: Float,
    focalY: Float,
    factor: Float
): ZoomStep {
    val target = clampZoom(scale * factor)
    if (abs(target - scale) < 1e-4f) {
        return ZoomStep(scale, clampTranslationX(translationX, viewportWidth, scale), 0f)
    }
    val contentX = (focalX - translationX) / scale
    val newTranslation = clampTranslationX(focalX - contentX * target, viewportWidth, target)
    val scrollDelta = focalY * (1f / scale - 1f / target)
    return ZoomStep(target, newTranslation, scrollDelta)
}

/** Skala render bitmap (kelipatan tetap) agar cache efektif dan render ulang jarang terjadi. */
internal fun renderBucket(scale: Float): Float = when {
    scale <= 1.01f -> 1f
    scale <= 1.5f -> 1.5f
    scale <= 2f -> 2f
    else -> READER_MAX_ZOOM
}

/** Ketuk dua kali: kembali ke 1× bila sedang diperbesar, selain itu ke 2×. */
internal fun doubleTapTarget(scale: Float): Float =
    if (scale > ZOOMED_THRESHOLD) READER_MIN_ZOOM else READER_DOUBLE_TAP_ZOOM
