package com.asnproject.asnpdf.ui.theme

import androidx.compose.animation.core.CubicBezierEasing

/**
 * Gerak ringan dan lembut: hanya pudar singkat, tanpa geser atau skala bertingkat.
 * Pengaturan "hapus animasi" perangkat dihormati otomatis oleh Compose.
 */
object Motion {
    val EaseSoft = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

    const val FAST_MS = 120
    const val BASE_MS = 180
    const val REVEAL_MS = 650

    const val PRESSED_ALPHA = 0.75f
}
