package com.aibook.android.feature.reader

import com.aibook.android.core.model.ReaderSettings
import com.aibook.android.core.reader.ReaderChapter
import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderPaginationTest {
    @Test
    fun splitsLongParagraphWithoutDroppingTextOrReusingPageKeys() {
        val paragraphs = listOf("abcdefghijk", "下一段")
        val pages = paginateChapter(4, "第一章", null, paragraphs, 30, 2, 10) { text ->
            text.indices.map { MeasuredLine(it + 1, (it + 1) * 10) }
        }
        assertEquals("a", pages.first().fragments.single().text)
        assertEquals(10, pages[1].offset)
        assertEquals(pages.size, pages.distinctBy { it.key }.size)
        for ((index, text) in paragraphs.withIndex()) {
            val fragments = pages.flatMap { it.fragments }.filter { it.line == index }
            assertEquals(text, fragments.joinToString("") { it.text })
        }
    }

    @Test
    fun tinyViewportStillMakesProgressAndKeepsImages() {
        val pages = paginateChapter(1, "title", "cover", listOf("甲乙"), 3, 5, 50) {
            listOf(MeasuredLine(1, 20), MeasuredLine(2, 40))
        }
        assertEquals("cover", pages.first().imageUri)
        assertEquals(listOf("甲", "乙"), pages.flatMap { it.fragments }.map { it.text })
    }

    @Test
    fun txtSearchUsesDisplayedBlankLinesAndMergedParagraphs() {
        val chapter = ReaderChapter(0, "标题", "a", "甲\n\n乙\n丙")
        val settings = ReaderSettings()
        val normal = ReaderSearchCatalog.paragraphs(chapter, settings, true)
        assertEquals(2, normal.indexOf("乙"))
        val merged = ReaderSearchCatalog.paragraphs(chapter, settings.copy(mergeTxtShortLines = true), true)
        assertEquals(2, merged.indexOf("乙丙"))
        val result = ReaderSearchCatalog.find(
            listOf(chapter), "乙丙", settings.copy(mergeTxtShortLines = true), isTxt = true
        )
        assertEquals(listOf(ReaderSearchMatch(0, 2)), result)
    }

    @Test
    fun titleTracksVisibleChapterInsteadOfLastBufferedChapter() {
        val chapters = listOf(ReaderChapter(0, "甲", "a", "1"), ReaderChapter(1, "乙", "b", "2"))
        assertEquals("甲", ReaderUiState(chapters = chapters, loadedChapters = chapters).currentChapterTitle)
    }
}
