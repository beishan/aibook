package com.aibook.android.feature.reader

import com.aibook.android.core.model.PageTurnMode
import com.aibook.android.core.data.prefs.RippleOptions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PageTurnVisualsTest {

    @Test
    fun rippleSpreadsEvenlyAndLeavesTimeToFinishAfterRelease() {
        val timing = PageEffectTiming(RippleOptions())
        assertEquals(1100, timing.turn.durationMillis)
        assertEquals(700, timing.release.durationMillis)
        for (fraction in listOf(0.25f, 0.5f, 0.75f)) {
            assertEquals(fraction, timing.turn.easing.transform(fraction), 0.05f)
        }
    }

    @Test
    fun outerRingsMoveFasterAndHaveWiderGaps() {
        for (count in RippleOptions.counts) {
            val early = rippleFrame(1080f, 2200f, 900f, 1250f, 0.5f, count)
            val late = rippleFrame(1080f, 2200f, 900f, 1250f, 0.6f, count)
            val radii = List(count, late::ringRadius)
            val gaps = radii.zipWithNext { outer, inner -> outer - inner }
            val speeds = List(count) { late.ringRadius(it) - early.ringRadius(it) }
            assertTrue(radii.last() > 0f)
            assertTrue(gaps.zipWithNext().all { (a, b) -> a > b && b > 0f })
            assertTrue(speeds.zipWithNext().all { (a, b) -> a > b && b > 0f })
        }
    }

    @Test
    fun speedControlsBothTurnAndRelease() {
        val timings = RippleOptions.speeds.map { PageEffectTiming(RippleOptions(speedPercent = it)) }
        assertEquals(2200, timings.first().turn.durationMillis)
        assertTrue(timings.zipWithNext().all { (a, b) ->
            a.turn.durationMillis > b.turn.durationMillis &&
                a.release.durationMillis > b.release.durationMillis
        })
    }

    @Test
    fun rippleStartsUnderFingerAndReversesWithoutChangingOrigin() {
        val start = rippleFrame(1080f, 2200f, 834f, 1600f, 0f)
        assertEquals(834f, start.x)
        assertEquals(1600f, start.y)
        assertEquals(0f, start.radius)
        assertEquals(0f, start.strength)
        val forward = rippleFrame(1080f, 2200f, start.x, start.y, 0.4f)
        val backward = rippleFrame(1080f, 2200f, start.x, start.y, -0.4f)
        assertTrue(forward.x < start.x && backward.x > start.x)
        assertTrue(forward.radius > start.radius && forward.strength > 0f)
        assertEquals(start.y, forward.y)
    }

    @Test
    fun finalRippleClearsAllCornersInBothOrientationsAndDirections() {
        for ((width, height) in listOf(1080f to 2200f, 2200f to 1080f)) {
            for (x in listOf(0f, width / 2, width)) {
                for (y in listOf(0f, height / 2, height)) {
                    for (turn in listOf(-1f, 1f)) {
                        val frame = rippleFrame(width, height, x, y, turn)
                        assertEquals(0f, frame.strength)
                        for (cx in listOf(0f, width)) {
                            for (cy in listOf(0f, height)) {
                                val distance = kotlin.math.hypot(frame.x - cx, frame.y - cy)
                                assertTrue(distance < frame.radius - frame.spacing)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun slideKeepsDefaultPagerTransform() {
        val transform = PageTurnVisuals.transform(PageTurnMode.SLIDE, pageOffset = 0.5f)

        assertEquals(1f, transform.alpha)
        assertEquals(1f, transform.scale)
        assertEquals(0f, transform.translationXMultiplier)
        assertEquals(0f, transform.rotationY)
    }

    @Test
    fun simulationUsesBookPageHingeAndPaperLighting() {
        val transform = PageTurnVisuals.transform(PageTurnMode.SIMULATION, pageOffset = 0.5f)

        assertTrue(transform.rotationY <= -45f)
        assertEquals(0f, transform.pivotFractionX)
        assertEquals(1f, transform.scale)
        assertTrue(transform.shadowAlpha > 0f)
        assertTrue(transform.highlightAlpha > 0f)
        assertTrue(transform.zIndex > 0f)
    }

    @Test
    fun coverPinsCurrentPageButDoesNotPinIncomingPage() {
        val currentPage = PageTurnVisuals.transform(PageTurnMode.COVER, pageOffset = 0.25f)
        val incomingPage = PageTurnVisuals.transform(PageTurnMode.COVER, pageOffset = -0.75f)

        assertEquals(0.25f, currentPage.translationXMultiplier)
        assertEquals(0f, incomingPage.translationXMultiplier)
        assertTrue(currentPage.alpha < 1f)
        assertEquals(1f, currentPage.scale)
    }

    @Test
    fun panUsesParallaxWithoutDimmingOrScalingPages() {
        val transform = PageTurnVisuals.transform(PageTurnMode.PAN, pageOffset = 0.5f)

        assertTrue(transform.translationXMultiplier > 0f)
        assertTrue(transform.translationXMultiplier < 0.5f)
        assertEquals(1f, transform.alpha)
        assertEquals(1f, transform.scale)
    }
}
