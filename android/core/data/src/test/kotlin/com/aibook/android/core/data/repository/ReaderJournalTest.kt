package com.aibook.android.core.data.repository

import com.aibook.android.core.network.api.AnnotationApi
import com.aibook.android.core.network.api.dto.BookmarkDTO
import com.aibook.android.core.network.api.dto.CreateBookmarkRequest
import com.aibook.android.core.network.api.dto.CreateHighlightRequest
import com.aibook.android.core.network.api.dto.HighlightDTO
import com.aibook.android.core.network.api.dto.ReaderTimeEntry
import java.io.IOException
import com.aibook.android.core.network.api.dto.BookVersionDTO
import com.aibook.android.core.network.api.dto.ReaderSnapshot
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class ReaderJournalTest {
    @Test
    fun legacyNotesBelongToThePrimaryVersionOnly() {
        val snapshot = ReaderSnapshot(versions = listOf(
            BookVersionDTO(4, "第二版", "epub"),
            BookVersionDTO(8, "原版", "epub", primaryVersion = true)
        ))
        assertTrue(snapshot.belongsTo(null, 8))
        assertTrue(!snapshot.belongsTo(null, 4))
        assertTrue(snapshot.belongsTo(4, 4))
        assertTrue(!snapshot.belongsTo(4, 8))
    }

    @Test
    fun deletedDraftDoesNotReturnAfterLostUploadResponse() = runTest {
        val store = ReaderJournal(Files.createTempDirectory("reader-delete").toFile())
        val api = Remote()
        api.loseResponse = true
        store.edit("a", 1) { it.copy(bookmarks = listOf(BookmarkDTO(-1, cfi = "pending"))) }
        assertFailsWith<IOException> { store.sync("a", 1, api) {} }
        store.edit("a", 1) { it.copy(bookmarks = emptyList(), cancelledMarks = setOf("pending")) }
        store.sync("a", 1, api) {}
        assertTrue(api.marks.isEmpty())
        assertTrue(store.pending("a").isEmpty())
    }

    private class Remote : AnnotationApi {
        val marks = mutableListOf<BookmarkDTO>()
        val notes = mutableListOf<HighlightDTO>()
        var loseResponse = false
        var duringUpload: suspend () -> Unit = {}

        override suspend fun getBookmarks(bookId: Long) = marks.toList()
        override suspend fun getHighlights(bookId: Long) = notes.toList()

        override suspend fun createBookmark(bookId: Long, request: CreateBookmarkRequest): BookmarkDTO {
            val mark = BookmarkDTO(10, cfi = request.cfi)
            marks += mark
            duringUpload()
            if (loseResponse) throw IOException("response lost")
            return mark
        }

        override suspend fun createHighlight(bookId: Long, request: CreateHighlightRequest): HighlightDTO {
            return HighlightDTO(20, request.cfiRange, request.text).also { notes += it }
        }

        override suspend fun deleteBookmark(bookId: Long, bookmarkId: Long) {
            marks.removeAll { it.id == bookmarkId }
        }

        override suspend fun deleteHighlight(bookId: Long, highlightId: Long) {
            notes.removeAll { it.id == highlightId }
        }
    }

    @Test
    fun lostResponseDoesNotDuplicateAndAnotherAccountCannotSeeDrafts() = runTest {
        val root = Files.createTempDirectory("reader-journal").toFile()
        val store = ReaderJournal(root)
        store.edit("alice", 7) {
            it.copy(
                bookmarks = listOf(BookmarkDTO(-1, cfi = "unique1")),
                highlights = listOf(HighlightDTO(-2, "unique2", "正文"))
            )
        }
        val api = Remote()
        api.loseResponse = true
        assertFailsWith<IOException> { store.sync("alice", 7, api) {} }
        assertTrue(store.pending("bob").isEmpty())
        assertTrue(store.read("bob", 7).bookmarks.isEmpty())
        val reopened = ReaderJournal(root)
        assertEquals(listOf(7L), reopened.pending("alice"))
        api.loseResponse = false
        reopened.sync("alice", 7, api) {}
        assertEquals(1, api.marks.size)
        assertEquals(1, api.notes.size)
        assertTrue(reopened.pending("alice").isEmpty())
        reopened.edit("alice", 7) { it.copy(deletedBookmarks = setOf(10L), deletedHighlights = setOf(20L)) }
        reopened.sync("alice", 7, api) {}
        assertTrue(api.marks.isEmpty() && api.notes.isEmpty())
    }

    @Test
    fun concurrentDeletionAndNewTimeArePreserved() = runTest {
        val store = ReaderJournal(Files.createTempDirectory("reader-sync").toFile())
        val api = Remote()
        store.edit("a", 3) { it.copy(bookmarks = listOf(BookmarkDTO(-1, cfi = "one"))) }
        api.duringUpload = {
            store.edit("a", 3) {
                it.copy(bookmarks = emptyList(), times = listOf(ReaderTimeEntry(5, 12, "session")))
            }
        }
        val result = store.sync("a", 3, api) {}
        assertEquals(setOf(10L), result.deletedBookmarks)
        assertEquals(12L, result.times.single().seconds)
        assertTrue(result.bookmarks.isEmpty())
        store.sync("a", 3, api) {}
        assertTrue(api.marks.isEmpty())
    }
}
