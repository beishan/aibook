package com.aibook.android.core.reader

import kotlin.test.Test
import kotlin.test.assertEquals

class ReaderChapterSelectionTest {

    private val catalog = listOf(
        ReaderChapter(0, "第一章", "structured:a", ""),
        ReaderChapter(1, "第二章", "structured:b", ""),
        ReaderChapter(2, "第三章", "structured:c", "")
    )

    @Test
    fun restoresPendingChapterByKeyEvenIfIndexChanged() {
        val selected = ReaderChapterSelection.selectInitialIndex(
            catalog, "structured:c", preferredIndex = 1, contentPending = true
        )
        assertEquals(2, selected)
    }

    @Test
    fun restoresPendingChapterByIndexWithoutKey() {
        val selected = ReaderChapterSelection.selectInitialIndex(
            catalog, null, preferredIndex = 1, contentPending = true
        )
        assertEquals(1, selected)
    }

    @Test
    fun restoresUniqueWebTitleButDoesNotGuessBetweenDuplicates() {
        fun select(chapters: List<ReaderChapter>) = ReaderChapterSelection.selectInitialIndex(
            chapters, null, preferredIndex = 99, preferredTitle = "第三章", contentPending = true
        )
        assertEquals(2, select(catalog))
        assertEquals(0, select(catalog + ReaderChapter(3, "第三章", "structured:d", "")))
    }

    @Test
    fun selectsFirstReadableChapterWhenNoSavedHref() {
        val chapters = listOf(
            ReaderChapter(index = 0, title = "封面", href = "cover.xhtml", content = ""),
            ReaderChapter(index = 1, title = "正文", href = "chapter-1.xhtml", content = "第一章内容")
        )

        val selected = ReaderChapterSelection.selectInitialIndex(chapters, preferredHref = null)

        assertEquals(1, selected)
    }

    @Test
    fun fallsBackToReadableChapterWhenSavedHrefIsBlank() {
        val chapters = listOf(
            ReaderChapter(index = 0, title = "封面", href = "cover.xhtml", content = ""),
            ReaderChapter(index = 1, title = "正文", href = "chapter-1.xhtml", content = "第一章内容")
        )

        val selected = ReaderChapterSelection.selectInitialIndex(chapters, preferredHref = "cover.xhtml")

        assertEquals(1, selected)
    }

    @Test
    fun treatsImageOnlyChapterAsReadable() {
        val chapters = listOf(
            ReaderChapter(index = 0, title = "封面", href = "cover.xhtml", content = "", imageUri = "data:image/jpeg;base64,abc"),
            ReaderChapter(index = 1, title = "正文", href = "chapter-1.xhtml", content = "第一章内容")
        )

        val selected = ReaderChapterSelection.selectInitialIndex(chapters, preferredHref = null)

        assertEquals(0, selected)
    }

    @Test
    fun fallsBackWhenSavedIndexPointsToBlankChapter() {
        val chapters = listOf(
            ReaderChapter(index = 0, title = "空白页", href = "blank.xhtml", content = ""),
            ReaderChapter(index = 1, title = "正文", href = "chapter-1.xhtml", content = "第一章内容")
        )

        val selected = ReaderChapterSelection.selectInitialIndex(
            chapters = chapters,
            preferredHref = null,
            preferredIndex = 0
        )

        assertEquals(1, selected)
    }
}
