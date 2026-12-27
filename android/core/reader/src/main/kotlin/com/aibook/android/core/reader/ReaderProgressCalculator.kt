package com.aibook.android.core.reader

object ReaderProgressCalculator {
    fun chapterProgress(
        chapterIndex: Int,
        totalChapters: Int,
        line: Int = 0,
        lines: Int = 1,
        atEnd: Boolean = false
    ): Float {
        if (totalChapters <= 0) return 0f
        val fraction = if (atEnd) 1f else line.coerceAtLeast(0).toFloat() / lines.coerceAtLeast(1)
        return ((chapterIndex + fraction.coerceAtMost(1f)) / totalChapters).coerceIn(0f, 1f)
    }

    fun chapterAt(progress: Float, count: Int): Int =
        ((progress * count) + 0.00001f).toInt().coerceIn(0, (count - 1).coerceAtLeast(0))
}
