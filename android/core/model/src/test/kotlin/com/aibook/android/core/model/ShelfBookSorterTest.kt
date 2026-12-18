package com.aibook.android.core.model

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class ShelfBookSorterTest {

    @Test
    fun recentReadingPlacesReadBooksAheadOfNewerUnreadImports() {
        val books = listOf(
            book("c", "新加入"),
            book("b", "前次阅读", lastReadAt = Instant.ofEpochMilli(10)),
            book("a", "最近阅读", lastReadAt = Instant.ofEpochMilli(20))
        )

        val sorted = ShelfBookSorter.sort(books, ShelfSortOption.RECENT_READ)

        assertEquals(listOf("最近阅读", "前次阅读", "新加入"), sorted.map { it.title })
    }

    @Test
    fun titleSortUsesBookTitleAscending() {
        val books = listOf(
            book("b", "Zoo"),
            book("a", "Alpha")
        )

        val sorted = ShelfBookSorter.sort(books, ShelfSortOption.TITLE)

        assertEquals(listOf("Alpha", "Zoo"), sorted.map { it.title })
    }

    @Test
    fun unreadBooksUseShelfAdditionTimeAndFallBackToImportTime() {
        val books = listOf(
            book("z", "新导入"),
            book("a", "旧文件刚加入书架").copy(shelfAddedAt = Instant.ofEpochMilli(200))
        )

        val sorted = ShelfBookSorter.sort(books, ShelfSortOption.RECENT_READ)

        assertEquals(listOf("旧文件刚加入书架", "新导入"), sorted.map { it.title })
    }

    private fun book(
        id: String,
        title: String,
        lastReadAt: Instant? = null
    ): LocalBook {
        return LocalBook(
            id = id,
            title = title,
            format = BookFormat.EPUB,
            uri = "/tmp/$id.epub",
            lastReadAt = lastReadAt,
            importedAt = Instant.ofEpochMilli(id.first().code.toLong())
        )
    }
}
