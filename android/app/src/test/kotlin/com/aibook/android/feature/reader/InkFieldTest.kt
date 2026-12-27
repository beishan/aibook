package com.aibook.android.feature.reader

import com.aibook.android.core.data.prefs.InkOptions
import com.aibook.android.core.data.prefs.InkSetting
import com.aibook.android.core.data.prefs.InkStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InkFieldTest {
    private fun field(style: InkStyle, direction: Float = -1f, splatter: Int = 2) =
        InkField(
            100, 160, 50f, 80f, direction,
            InkOptions(mapOf(InkSetting.STYLE to style.ordinal, InkSetting.SPLATTER to splatter)),
            seed = 436
        )

    private fun InkField.draw(progress: Float, hold: Float = 0f, bend: Float = 0f, speed: Float = 0f) {
        render(progress, hold, bend, speed, 0x302820)
    }

    @Test
    fun completedAndCancelledPagesHaveNoResidualInk() {
        for (style in InkStyle.entries) {
            for (direction in listOf(-1f, 1f)) {
                val f = field(style, direction)
                f.draw(0.45f)
                assertTrue(f.pigment.any { it ushr 24 > 120 })
                assertTrue(f.bleed.any { it != 0 })
                assertTrue(f.bleed.count { it != 0 } < f.bleed.size / 2)
                f.draw(0f)
                assertTrue(f.reveal.all { it == 0 })
                assertTrue(f.pigment.all { it == 0 } && f.bleed.all { it == 0 })
                f.draw(1f)
                assertTrue(f.reveal.all { it == -1 })
                assertTrue(f.pigment.all { it == 0 } && f.bleed.all { it == 0 })
            }
        }
    }

    @Test
    fun inkStartsAtTouchAndSpreadsInTurnDirection() {
        for (direction in listOf(-1f, 1f)) {
            val f = field(InkStyle.DROP, direction)
            f.draw(0.025f)
            assertTrue(f.pigment[8050] ushr 24 > 40)
            assertEquals(0, f.reveal.first())
            f.draw(0.37f)
            assertEquals(255, f.reveal[8050] ushr 24)
            val left = f.reveal[8049 - 36] ushr 24
            val right = f.reveal[8051 + 36] ushr 24
            assertTrue(if (direction < 0) left > right else left < right)
        }
    }

    @Test
    fun heldEdgesSeepOnlyBrieflyAndReverseAlongTheSameGrain() {
        val f = field(InkStyle.SPLASH)
        f.draw(0.4f)
        val start = f.reveal.copyOf()
        f.draw(0.4f, hold = 1f)
        assertTrue(f.reveal.indices.any { (f.reveal[it] ushr 24) > (start[it] ushr 24) })
        val settled = f.reveal.copyOf()
        f.draw(0.4f, hold = 10f)
        assertTrue(settled.contentEquals(f.reveal))
        f.draw(0.75f)
        f.draw(0.4f)
        assertTrue(start.contentEquals(f.reveal))
    }

    @Test
    fun splattersAndDryBrushFollowSettingsAndGesture() {
        val ink = field(InkStyle.SPLASH)
        val clean = field(InkStyle.SPLASH, splatter = 0)
        ink.draw(0.08f)
        clean.draw(0.08f)
        assertFalse(ink.pigment.contentEquals(clean.pigment))
        val brush = field(InkStyle.BRUSH)
        brush.draw(0.45f)
        val wet = brush.pigment.sumOf { it ushr 24 }
        brush.draw(0.45f, speed = 1f)
        assertTrue(brush.pigment.sumOf { it ushr 24 } < wet)
        val straight = brush.reveal.copyOf()
        brush.draw(0.45f, bend = 0.25f, speed = 1f)
        assertFalse(straight.contentEquals(brush.reveal))
    }
}
