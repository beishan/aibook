package com.aibook.android.core.data.repository

import com.aibook.android.core.network.api.AnnotationApi
import com.aibook.android.core.network.api.dto.BookmarkDTO
import com.aibook.android.core.network.api.dto.CreateBookmarkRequest
import com.aibook.android.core.network.api.dto.CreateHighlightRequest
import com.aibook.android.core.network.api.dto.HighlightDTO
import com.aibook.android.core.network.api.dto.ReaderSnapshot
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.HttpException

/** 文件按服务器、账号、书籍隔离。负数 ID 表示本地待上传，网络等待不持有磁盘锁。 */
internal class ReaderJournal(private val root: File) {
    private val disk = Mutex()
    private val transfer = Mutex()

    private fun file(account: String, book: Long) = File(root, "$account/$book.json")

    private fun readFile(file: File): ReaderSnapshot =
        if (file.isFile) ReaderSnapshot.decode(file.readText()) else ReaderSnapshot()

    suspend fun read(account: String, book: Long) = withContext(Dispatchers.IO) {
        disk.withLock { readFile(file(account, book)) }
    }

    suspend fun pending(account: String): List<Long> = withContext(Dispatchers.IO) {
        disk.withLock {
            File(root, account).listFiles().orEmpty().mapNotNull { item ->
                if (item.extension == "pending") item.nameWithoutExtension.toLongOrNull() else null
            }
        }
    }

    suspend fun edit(account: String, book: Long, change: (ReaderSnapshot) -> ReaderSnapshot) =
        withContext(Dispatchers.IO) {
            disk.withLock {
                val target = file(account, book)
                val old = readFile(target)
                val next = change(old)
                if (old != next) {
                    target.parentFile?.mkdirs()
                    val temp = File(target.parentFile, "$book.tmp")
                    temp.writeText(next.encode())
                    val marker = File(target.parentFile, "$book.pending")
                    if (next.pending) marker.createNewFile()
                    Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
                    if (!next.pending) marker.delete()
                }
                next
            }
        }

    suspend fun sync(
        account: String,
        book: Long,
        api: AnnotationApi,
        checkAccount: suspend () -> Unit
    ) = transfer.withLock {
        checkAccount()
        val local = read(account, book)
        val bookmarks = api.getBookmarks(book).toMutableList()
        checkAccount()
        val highlights = api.getHighlights(book).toMutableList()
        // 创建请求可能已到达服务端但响应丢失，删除本机草稿时也要按客户端标识核对。
        val removedMarks = bookmarks.filter { it.cfi in local.cancelledMarks }.map { it.id }
        val removedNotes = highlights.filter { it.cfiRange in local.cancelledNotes }.map { it.id }
        for (id in local.deletedBookmarks + removedMarks) {
            checkAccount()
            if (bookmarks.removeAll { it.id == id }) delete { api.deleteBookmark(book, id) }
        }
        for (id in local.deletedHighlights + removedNotes) {
            checkAccount()
            if (highlights.removeAll { it.id == id }) delete { api.deleteHighlight(book, id) }
        }
        val createdMarks = mutableMapOf<Long, BookmarkDTO>()
        for (mark in local.bookmarks.filter { it.id < 0 }) {
            checkAccount()
            // 定位中包含客户端生成的唯一标识，响应丢失后重试时复用服务端记录。
            val saved = bookmarks.find { it.cfi == mark.cfi } ?: api.createBookmark(
                book,
                CreateBookmarkRequest(
                    mark.title, mark.excerpt, mark.chapter, mark.chapterIndex,
                    mark.cfi, mark.scrollPosition, mark.page
                )
            ).also { bookmarks.add(0, it) }
            createdMarks[mark.id] = saved
        }
        val createdNotes = mutableMapOf<Long, HighlightDTO>()
        for (note in local.highlights.filter { it.id < 0 }) {
            checkAccount()
            val saved = highlights.find { it.cfiRange == note.cfiRange } ?: api.createHighlight(
                book,
                CreateHighlightRequest(note.cfiRange, note.text, note.color, note.chapter, note.note)
            ).also { highlights.add(0, it) }
            createdNotes[note.id] = saved
        }
        checkAccount()
        edit(account, book) { current ->
            // 合并请求期间发生的新增、删除，不能用旧响应覆盖它们。
            val deletedMarks = current.deletedBookmarks - local.deletedBookmarks +
                createdMarks.filterKeys { id -> current.bookmarks.none { it.id == id } }.values.map { it.id }
            val deletedNotes = current.deletedHighlights - local.deletedHighlights +
                createdNotes.filterKeys { id -> current.highlights.none { it.id == id } }.values.map { it.id }
            current.copy(
                bookmarks = current.bookmarks.filter { it.id < 0 && it.id !in createdMarks } +
                    bookmarks.filterNot { it.id in deletedMarks || it.cfi in current.cancelledMarks },
                highlights = current.highlights.filter { it.id < 0 && it.id !in createdNotes } +
                    highlights.filterNot { it.id in deletedNotes || it.cfiRange in current.cancelledNotes },
                cancelledMarks = current.cancelledMarks - local.cancelledMarks,
                cancelledNotes = current.cancelledNotes - local.cancelledNotes,
                deletedBookmarks = deletedMarks,
                deletedHighlights = deletedNotes
            )
        }
    }

    private suspend fun delete(request: suspend () -> Unit) {
        try {
            request()
        } catch (error: HttpException) {
            if (error.code() != 404) throw error
        }
    }
}
