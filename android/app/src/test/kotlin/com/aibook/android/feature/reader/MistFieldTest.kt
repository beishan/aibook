package com.aibook.android.feature.reader

import com.aibook.android.core.data.prefs.MistOptions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MistFieldTest {
    private fun frame(turn: Float, time: Float = 0f, options: MistOptions = MistOptions()) =
        MistField(90, 160).apply {
            render(45f, 80f, turn, time, options, 0x203047, 0xfff7ed)
        }

    @Test
    fun startAndBothEndsAreFreeOfMist() {
        for (turn in listOf(-1f, 0f, 1f)) {
            val field = frame(turn)
            assertTrue(field.fog.all { it ushr 24 == 0 })
            assertTrue(field.reveal.all { it ushr 24 == if (turn == 0f) 0 else 255 })
        }
    }

    @Test
    fun heldMistMovesWhileCenterAndDistantTextStayStill() {
        val first = frame(0.32f)
        val later = frame(0.32f, 1.5f)
        assertFalse(first.fog.contentEquals(later.fog))
        for (field in listOf(first, later)) {
            assertEquals(255, field.reveal[80 * 90 + 45] ushr 24)
            assertEquals(0, field.reveal.first() ushr 24)
            assertTrue(field.fog.any { it ushr 24 > 240 })
        }
    }

    @Test
    fun touchAndDirectionControlRevealAndReturningRestoresSameMask() {
        val field = MistField(90, 160)
        field.render(15f, 130f, 0.09f, 0f, MistOptions(), 0, 0xffffff)
        assertTrue(field.reveal[130 * 90 + 15] ushr 24 > 200)
        assertEquals(0, field.reveal[80 * 90 + 45])
        val forward = frame(0.32f)
        val back = frame(-0.32f)
        assertTrue(forward.reveal[80 * 90 + 2] ushr 24 > back.reveal[80 * 90 + 2] ushr 24)
        field.render(15f, 130f, 0f, 1f, MistOptions(), 0, 0xffffff)
        assertTrue(field.reveal.all { it == 0 })
    }

    @Test
    fun densityLayersAndDriftAffectFogButSpeedOnlyAffectsTiming() {
        val normal = frame(0.45f, 1f)
        val light = frame(0.45f, 1f, MistOptions(density = 10))
        assertTrue(light.fog.sumOf { it ushr 24 } < normal.fog.sumOf { it ushr 24 })
        assertFalse(normal.fog.contentEquals(frame(0.45f, 1f, MistOptions(layers = 5)).fog))
        assertFalse(normal.fog.contentEquals(frame(0.45f, 1f, MistOptions(drift = 1)).fog))
        assertTrue(normal.fog.contentEquals(frame(0.45f, 1f, MistOptions(speedPercent = 50)).fog))
        assertEquals(1500, MistOptions().turnMillis)
        assertEquals(3000, MistOptions(speedPercent = 50).turnMillis)
        assertEquals(600, MistOptions(speedPercent = 150).releaseMillis)
    }
}
