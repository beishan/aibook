package com.aibook.android.feature.reader

import com.aibook.android.core.model.ReaderSettings
import com.aibook.android.core.reader.ReaderChapter
import com.aibook.android.core.reader.ReaderAnchor
import com.aibook.android.core.reader.ReaderBookmark
import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderPaginationTest {
    @Test
    fun characterPositionSurvivesReflowAndOldPixelOffsetsStillWork() {
        val text = "abcdefghijklmnop"
        fun layout(height: Int) = paginateChapter(0, "Title", null, listOf(text), height, 0, 0) {
            text.indices.map { MeasuredLine(it + 1, (it + 1) * 12) }
        }
        val small = layout(36)
        val large = layout(60)
        val anchor = small[2].anchor
        assertEquals(6, ReaderAnchor.index(anchor))
        assertEquals(1, large.findPage(0, 0, anchor))
        assertEquals(2, small.findPage(0, 0, 72))
        assertEquals(0, ReaderAnchor.pixels(anchor))
    }

    @Test
    fun bookmarksOnDifferentPagesDoNotCollideAndLinkWinsOverStaleIndex() {
        val chapters = listOf(ReaderChapter(0, "甲", "a", "A"), ReaderChapter(1, "乙", "b", "B"))
        val bookmark = ReaderBookmark(
            bookId = "1", chapterHref = "b", chapterTitle = "乙", progress = 0.6f,
            chapterIndex = 0, lineIndex = 2, scrollOffset = ReaderAnchor.character(28)
        )
        val state = ReaderUiState(
            chapters = chapters, bookmarks = listOf(bookmark), currentChapterIndex = 1,
            currentLineIndex = 2, currentScrollOffset = ReaderAnchor.character(28), scrollProgress = 0.75f
        )
        assertEquals(1, ReaderAnchor.chapter(chapters, bookmark.chapterHref, bookmark.chapterIndex))
        assertEquals(true, state.isCurrentPositionBookmarked)
        assertEquals(false, state.copy(currentScrollOffset = ReaderAnchor.character(48)).isCurrentPositionBookmarked)
        assertEquals(0.5f, state.chapterPercent)
    }

    @Test
    fun chapterWindowReleasesDistantTextButRetainsCatalog() {
        val chapters = (0..40).map { ReaderChapter(it, it.toString(), it.toString(), "正文") }
        var window = chapters.take(1)
        for (next in chapters.drop(1)) window = ReaderChapterWindow.append(window, next)
        assertEquals((34..40).toList(), window.map { it.index })
        val released = ReaderChapterWindow.releaseDistantContent(chapters, window)
        assertEquals(41, released.size)
        assertEquals(8, released.count { it.content.isNotEmpty() })
        for (prior in chapters.take(34).reversed()) window = ReaderChapterWindow.prepend(window, prior)
        assertEquals(chapters.take(7), window)
    }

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
