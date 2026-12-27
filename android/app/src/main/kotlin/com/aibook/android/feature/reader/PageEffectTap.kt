package com.aibook.android.feature.reader

import com.aibook.android.core.model.PageTurnMode

internal fun PageTurnMode.usesEffectGestures() =
    this == PageTurnMode.RIPPLE || this == PageTurnMode.MIST || this == PageTurnMode.INK

internal enum class PageEffectTap { MENU, PREVIOUS, NEXT, IGNORE }

// A drag that returns to its starting point is still a drag.
internal class PageEffectPress(
    private val fraction: Float,
    private val turningAtDown: Boolean,
    private val touchSlop: Float,
    private val longPressMillis: Long
) {
    private var cancelled = false

    fun track(distance: Float, elapsedMillis: Long, singlePointer: Boolean) {
        if (!singlePointer || distance > touchSlop || elapsedMillis >= longPressMillis) {
            cancelled = true
        }
    }

    fun action(turningAtUp: Boolean): PageEffectTap = when {
        cancelled -> PageEffectTap.IGNORE
        fraction in (1f / 3f)..(2f / 3f) -> PageEffectTap.MENU
        turningAtDown || turningAtUp -> PageEffectTap.IGNORE
        fraction < 1f / 3f -> PageEffectTap.PREVIOUS
        else -> PageEffectTap.NEXT
    }
}
