package com.aibook.android.feature.reader

import com.aibook.android.core.reader.ReaderChapter
import com.aibook.android.core.model.ReaderSettings

data class ReaderSearchMatch(
    val chapterIndex: Int,
    val lineIndex: Int
)

object ReaderSearchCatalog {

    fun paragraphs(chapter: ReaderChapter, settings: ReaderSettings, isTxt: Boolean): List<String> {
        if (!isTxt) return chapter.content.lineSequence().filter { it.isNotBlank() }.toList()
        val lines = TxtParagraphNormalizer.normalize(chapter.content, settings.compressTxtBlankLines)
        return if (settings.mergeTxtShortLines) TxtParagraphNormalizer.mergeHardWrappedLines(lines) else lines
    }

    fun find(
        chapters: List<ReaderChapter>,
        query: String,
        settings: ReaderSettings = ReaderSettings(),
        isTxt: Boolean = false
    ): List<ReaderSearchMatch> {
        if (query.isBlank()) return emptyList()
        return chapters.flatMap { chapter ->
            paragraphs(chapter, settings, isTxt).mapIndexedNotNull { index, text ->
                if (text.contains(query, ignoreCase = true)) ReaderSearchMatch(chapter.index, index) else null
            }
        }
    }

    fun nextIndex(currentIndex: Int, count: Int, forward: Boolean): Int {
        if (count <= 0) return -1
        if (currentIndex !in 0 until count) return if (forward) 0 else count - 1
        return if (forward) (currentIndex + 1).mod(count) else (currentIndex - 1).mod(count)
    }
}
