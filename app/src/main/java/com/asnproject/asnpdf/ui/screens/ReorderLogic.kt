package com.asnproject.asnpdf.ui.screens

import kotlin.math.abs

/**
 * Logika murni (tanpa dependensi Compose) untuk pengurutan drag-and-drop pada daftar dan grid.
 * Dipisahkan agar mudah diuji dan agar keputusan tukar posisi dihitung sekali per frame.
 */
internal data class Slot(
    val key: Any,
    val index: Int,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
)

internal const val AUTO_SCROLL_EDGE_FRACTION = 0.14f
internal const val AUTO_SCROLL_MAX_SPEED = 1300f
internal const val MAX_FRAME_SECONDS = 0.05f

/**
 * Daftar satu kolom: item yang diseret bertukar dengan tetangga ketika tepi depannya melewati titik
 * tengah tetangga tersebut. Membandingkan tepi (bukan titik tengah) mencegah bolak-balik tukar
 * posisi pada item yang tingginya berbeda.
 */
internal fun listSwapTarget(slots: List<Slot>, draggedKey: Any, top: Float): Slot? {
    val dragged = slots.firstOrNull { it.key == draggedKey } ?: return null
    val bottom = top + dragged.height
    var down: Slot? = null
    var up: Slot? = null
    for (slot in slots) {
        if (slot.key == draggedKey) continue
        val mid = slot.y + slot.height / 2f
        if (slot.index > dragged.index) {
            if (bottom > mid && (down == null || slot.index > down.index)) down = slot
        } else if (top < mid && (up == null || slot.index < up.index)) {
            up = slot
        }
    }
    return down ?: up
}

/** Grid: item yang diseret bertukar dengan sel yang memuat titik tengahnya. */
internal fun gridSwapTarget(slots: List<Slot>, draggedKey: Any, left: Float, top: Float): Slot? {
    val dragged = slots.firstOrNull { it.key == draggedKey } ?: return null
    val centerX = left + dragged.width / 2f
    val centerY = top + dragged.height / 2f
    return slots.firstOrNull {
        it.key != draggedKey &&
            centerX >= it.x && centerX < it.x + it.width &&
            centerY >= it.y && centerY < it.y + it.height
    }
}

/**
 * Perpindahan gulir (piksel) untuk satu frame saat item diseret ke tepi viewport.
 * Kecepatan naik kuadratik terhadap kedalaman di zona tepi sehingga mulai dan berhenti halus,
 * dan dihitung dari waktu frame sehingga sama di layar 60/90/120 Hz.
 */
internal fun autoScrollDelta(
    top: Float,
    bottom: Float,
    viewStart: Float,
    viewEnd: Float,
    dtSeconds: Float
): Float {
    val edge = (viewEnd - viewStart) * AUTO_SCROLL_EDGE_FRACTION
    if (edge <= 0f || dtSeconds <= 0f) return 0f
    val intoTop = (viewStart + edge) - top
    val intoBottom = bottom - (viewEnd - edge)
    val depth = when {
        intoTop > 0f -> -(intoTop / edge).coerceAtMost(1f)
        intoBottom > 0f -> (intoBottom / edge).coerceAtMost(1f)
        else -> 0f
    }
    return depth * abs(depth) * AUTO_SCROLL_MAX_SPEED * dtSeconds.coerceAtMost(MAX_FRAME_SECONDS)
}
