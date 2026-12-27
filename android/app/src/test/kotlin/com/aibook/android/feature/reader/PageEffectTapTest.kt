package com.aibook.android.feature.reader

import com.aibook.android.core.model.PageTurnMode
import kotlin.test.Test
import kotlin.test.assertEquals

class PageEffectTapTest {
    private fun press(x: Float = 0.5f, turning: Boolean = false) =
        PageEffectPress(x, turning, touchSlop = 12f, longPressMillis = 500L)

    @Test
    fun onlyLayeredModesOwnTheirTaps() {
        assertEquals(
            listOf(PageTurnMode.RIPPLE, PageTurnMode.MIST, PageTurnMode.INK),
            PageTurnMode.entries.filter { it.usesEffectGestures() }
        )
    }

    @Test
    fun centerOpensMenuDuringAndAfterTurn() {
        for (down in listOf(false, true)) {
            for (up in listOf(false, true)) {
                for (x in listOf(1f / 3f, 0.5f, 2f / 3f)) {
                    val gesture = press(x, down)
                    gesture.track(4f, 120L, true)
                    assertEquals(PageEffectTap.MENU, gesture.action(up))
                }
            }
        }
    }

    @Test
    fun edgesTurnOnlyWhenIdle() {
        assertEquals(PageEffectTap.PREVIOUS, press(0.2f).action(false))
        assertEquals(PageEffectTap.NEXT, press(0.8f).action(false))
        assertEquals(PageEffectTap.IGNORE, press(0.2f, true).action(false))
        assertEquals(PageEffectTap.IGNORE, press(0.8f).action(true))
    }

    @Test
    fun returningDragLongPressAndMultipleFingersNeverToggleMenu() {
        val drag = press()
        drag.track(20f, 40L, true)
        drag.track(1f, 120L, true)
        assertEquals(PageEffectTap.IGNORE, drag.action(false))
        val held = press()
        held.track(1f, 500L, true)
        assertEquals(PageEffectTap.IGNORE, held.action(false))
        val multi = press()
        multi.track(0f, 20L, false)
        assertEquals(PageEffectTap.IGNORE, multi.action(false))
    }
}
