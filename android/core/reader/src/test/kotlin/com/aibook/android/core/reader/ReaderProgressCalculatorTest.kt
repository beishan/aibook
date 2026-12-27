package com.aibook.android.core.reader

import kotlin.test.Test
import kotlin.test.assertEquals

class ReaderProgressCalculatorTest {
    @Test
    fun chapterStartsRoundTripAndFinalPageCompletes() {
        for (count in listOf(1, 2, 10, 137)) {
            repeat(count) { index ->
                val progress = ReaderProgressCalculator.chapterProgress(index, count)
                assertEquals(index, ReaderProgressCalculator.chapterAt(progress, count))
            }
            assertEquals(count - 1, ReaderProgressCalculator.chapterAt(1f, count))
            assertEquals(1f, ReaderProgressCalculator.chapterProgress(count - 1, count, atEnd = true))
        }
        assertEquals(0.5f, ReaderProgressCalculator.chapterProgress(0, 1, 5, 10))
    }


    @Test
    fun chapterProgressUsesChapterPosition() {
        assertEquals(0.5f, ReaderProgressCalculator.chapterProgress(chapterIndex = 2, totalChapters = 4))
    }

    @Test
    fun chapterProgressClampsInvalidValues() {
        assertEquals(0f, ReaderProgressCalculator.chapterProgress(chapterIndex = -1, totalChapters = 4))
        assertEquals(1f, ReaderProgressCalculator.chapterProgress(chapterIndex = 8, totalChapters = 4))
        assertEquals(0f, ReaderProgressCalculator.chapterProgress(chapterIndex = 1, totalChapters = 0))
    }
}
