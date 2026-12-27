package com.aibook.android.feature.reader

import com.aibook.android.core.reader.ReaderChapter

object ReaderChapterWindow {
    private const val LIMIT = 7

    /** 按需解析的章节只保留阅读窗口及两侧各一个预取项的正文。 */
    fun releaseDistantContent(
        chapters: List<ReaderChapter>,
        window: List<ReaderChapter>
    ): List<ReaderChapter> {
        if (window.isEmpty()) return chapters
        val keep = (window.first().index - 1)..(window.last().index + 1)
        return chapters.map {
            if (it.index !in keep && (it.content.isNotEmpty() || it.imageUri != null)) {
                it.copy(content = "", imageUri = null)
            } else it
        }
    }

    fun isPositionReady(
        initialized: Boolean,
        appliedRequestId: Long?,
        requestId: Long?
    ): Boolean = initialized && appliedRequestId == requestId

    fun shouldNavigateToPage(
        initialized: Boolean,
        appliedRequestId: Long?,
        requestId: Long?
    ): Boolean = !initialized || (requestId != null && requestId != appliedRequestId)

    fun positionForItemKey(itemKey: Any?): Pair<Int, Int>? {
        val parts = (itemKey as? String)?.split('_') ?: return null
        val chapterIndex = parts.getOrNull(1)?.toIntOrNull() ?: return null
        val lineIndex = when (parts.first()) {
            "title", "image" -> 0
            "p" -> parts.getOrNull(2)?.toIntOrNull() ?: return null
            else -> return null
        }
        return chapterIndex to lineIndex
    }

    fun shouldPrependPrevious(firstVisibleItemIndex: Int, scrollOffset: Int): Boolean =
        firstVisibleItemIndex == 0 && scrollOffset == 0

    fun append(
        loadedChapters: List<ReaderChapter>,
        nextChapter: ReaderChapter
    ): List<ReaderChapter> = if (nextChapter.index == loadedChapters.lastOrNull()?.index?.plus(1)) {
        (loadedChapters + nextChapter).takeLast(LIMIT)
    } else {
        loadedChapters
    }

    fun prepend(
        loadedChapters: List<ReaderChapter>,
        previousChapter: ReaderChapter
    ): List<ReaderChapter> {
        if (previousChapter.index != loadedChapters.firstOrNull()?.index?.minus(1)) {
            return loadedChapters
        }
        return (listOf(previousChapter) + loadedChapters).take(LIMIT)
    }
}
