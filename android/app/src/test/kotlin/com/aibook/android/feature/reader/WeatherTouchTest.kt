package com.aibook.android.feature.reader

import androidx.compose.ui.geometry.Offset
import com.aibook.android.core.model.ReadingMotion
import kotlin.test.*

class WeatherTouchTest {
    private val center = Offset(160f, 320f)

    @Test
    fun firefliesScatterThenGatherAndRecoverAfterRelease() {
        val touch = WeatherTouch(ReadingMotion.FIREFLIES, 1)
        val point = center + Offset(95f, 0f)
        touch.contact(center)
        fun step(i: Int): Offset {
            touch.tick(i * 32_000_000L)
            return touch.displacement(0, point, 0.5f)
        }
        step(1)
        assertTrue(step(2).x > 0)
        for (i in 3..37) step(i)
        assertTrue(step(38).x < -20f)
        touch.release()
        for (i in 39..200) step(i)
        assertTrue(step(201).getDistance() < 0.1f)
        assertTrue(touch.trail.all { it.age > 1.8f })
        assertTrue(touch.activity < 1f)
    }

    @Test
    fun gustFollowsPageAndScalesWithFeedbackLevel() {
        val winds = (0..2).map {
            val touch = WeatherTouch(ReadingMotion.LEAVES, it)
            touch.pageWind(-1)
            val left = touch.gust
            touch.pageWind(1)
            assertEquals(-left, touch.gust)
            touch.gust
        }
        assertTrue(winds[0] > 0 && winds[0] < winds[1] && winds[1] < winds[2])
    }

    @Test
    fun rapidDragsHaveBoundedTrailsAndFiniteOffsetsForAllMotions() {
        for (motion in ReadingMotion.entries) {
            val touch = WeatherTouch(motion, 2)
            repeat(600) { i ->
                touch.contact(if (i % 2 == 0) center else Offset.Zero)
                touch.tick(i * 70_000_000L)
                val offset = touch.displacement(0, center, 0.7f)
                assertTrue(offset.getDistance() < 1000f)
            }
            assertEquals(22, touch.trail.size)
            touch.release()
            touch.tick(100_000_000_000L)
            assertTrue(touch.dt <= 0.07f)
        }
    }
}
