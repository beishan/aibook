package com.aibook.android.core.network.api

import com.aibook.android.core.network.api.dto.SaveProgressRequest
import com.aibook.android.core.network.api.dto.LoginRequest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import java.util.concurrent.CountDownLatch
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServerApiContractTest {
    @Test
    fun `login accepts backend token and rejects a web page at the service address`() = runSuspend<Unit> {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""{"token":"test-token","username":"reader"}"""))
            server.enqueue(MockResponse().setBody("<html>Wrong endpoint</html>"))
            server.enqueue(MockResponse().setBody("""{"token":""}"""))
            server.start()

            val api = ApiServiceFactory.createAuthApi(retrofit(server, null))
            val request = LoginRequest("reader", " example password ")
            assertEquals("test-token", api.loginWithValidatedResponse(request).token)
            val recorded = server.takeRequest()
            assertEquals("/api/auth/login", recorded.path)
            assertNull(recorded.headers["Authorization"])
            assertContains(recorded.body.readUtf8(), """"password":" example password """")
            assertFailsWith<InvalidLoginResponseException> { api.loginWithValidatedResponse(request) }
            assertFailsWith<InvalidLoginResponseException> { api.loginWithValidatedResponse(request) }
        }
    }

    @Test
    fun `selected version is restored and progress requests identify that version`() = runSuspend {
        val server = MockWebServer()
        val versionJson = """{"id":12,"displayName":"修订版","format":"txt","selected":true}"""
        server.enqueue(MockResponse().setBody("[$versionJson]"))
        server.enqueue(MockResponse().setBody(versionJson))
        server.enqueue(MockResponse().setBody("""{"bookId":7,"versionId":12,"totalProgress":42}"""))
        server.start()
        try {
            val bookApi = ApiServiceFactory.createBookApi(retrofit(server, "jwt"))
            val version = bookApi.getVersions(7).single()
            assertTrue(version.selected)
            assertEquals("txt", version.format)
            assertEquals("/api/books/7/versions", server.takeRequest().path)

            assertTrue(bookApi.selectVersion(7, version.id).selected)
            val selectionRequest = server.takeRequest()
            assertEquals("PUT", selectionRequest.method)
            assertEquals("/api/books/7/versions/12/selection", selectionRequest.path)

            val progressApi = ApiServiceFactory.createReadingProgressApi(retrofit(server, "jwt"))
            val progress = progressApi.getProgress(7, version.id)
            assertEquals(12L, progress.versionId)
            assertEquals(42, progress.totalProgress)
            assertEquals("/api/reading-progress/book/7?versionId=12", server.takeRequest().path)
        } finally {
            server.close()
        }
    }

    @Test
    fun `authenticated shelf response matches backend contract`() = runSuspend {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(SHELF_JSON))
        server.start()
        try {
            val api = ApiServiceFactory.createServerLibraryApi(retrofit(server, "test-jwt"))

            val shelf = api.getShelf()
            val request = server.takeRequest()

            assertEquals("Bearer test-jwt", request.headers["Authorization"])
            assertEquals("/api/shelf", request.path)
            assertEquals(1, shelf.totalBooks)
            assertEquals("三体", shelf.ungroupedBooks.single().title)
        } finally {
            server.close()
        }
    }

    @Test
    fun `book list response ignores entity fields and retains books`() = runSuspend {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(BOOK_LIST_JSON))
        server.start()
        try {
            val lists = ApiServiceFactory.createServerLibraryApi(retrofit(server, null)).getBookLists()

            assertEquals("科幻必读", lists.single().name)
            assertEquals(7L, lists.single().books.single().id)
        } finally {
            server.close()
        }
    }

    @Test
    fun `reading progress sends backend field names`() = runSuspend {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(PROGRESS_JSON))
        server.start()
        try {
            val api = ApiServiceFactory.createReadingProgressApi(retrofit(server, "jwt"))

            val saved = api.saveProgress(
                bookId = 7,
                versionId = null,
                request = SaveProgressRequest(
                    currentChapter = "chapter-18",
                    currentChapterTitle = "第 18 章",
                    chapterProgress = 42,
                    totalProgress = 37,
                    locator = "{\"chapterIndex\":17,\"lineIndex\":8}"
                )
            )
            val request = server.takeRequest()
            val body = request.body.readUtf8()

            assertEquals("/api/reading-progress/book/7", request.path)
            assertContains(body, "\"currentChapter\":\"chapter-18\"")
            assertContains(body, "\"totalProgress\":37")
            assertContains(body, "\\\"lineIndex\\\":8")
            assertEquals(37, saved.totalProgress)
        } finally {
            server.close()
        }
    }

    @Test
    fun `record open uses backend route`() = runSuspend {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(204))
        server.start()
        try {
            ApiServiceFactory.createBookApi(retrofit(server, "jwt")).recordBookOpen(7)

            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("/api/books/7/open", request.path)
            assertTrue(request.bodySize == 0L)
        } finally {
            server.close()
        }
    }

    @Test
    fun `structured manifest and chapter use backend publication routes`() = runSuspend {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(STRUCTURED_MANIFEST_JSON))
        server.enqueue(MockResponse().setBody(STRUCTURED_CHAPTER_JSON))
        server.start()
        try {
            val api = ApiServiceFactory.createBookApi(retrofit(server, "jwt"))

            val manifest = api.getStructuredManifest(7, 9)
            val manifestRequest = server.takeRequest()
            assertEquals("/api/books/7/structured/manifest?versionId=9", manifestRequest.path)
            assertEquals(42L, manifest.readingOrder.single().chapterId())

            val chapter = api.getStructuredChapter(7, 42, 9)
            val chapterRequest = server.takeRequest()
            assertEquals("/api/books/7/structured/chapters/42?versionId=9", chapterRequest.path)
            assertEquals("正文内容", chapter.content)
        } finally {
            server.close()
        }
    }

    @Test
    fun structuredSearchSendsQueryOnlyInBodyAndRestoresLineNumbers() = runSuspend {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(
            """{"matches":[{"chapterId":42,"lineIndex":3}],"truncated":false}"""
        ))
        server.start()
        try {
            val api = ApiServiceFactory.createBookApi(retrofit(server, "jwt"))
            val result = api.searchStructured(7, 9, mapOf("query" to "正文"))
            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("/api/books/7/structured/search?versionId=9", request.path)
            assertTrue(request.body.readUtf8().contains("正文"))
            assertEquals(42L, result.matches.single().chapterId)
            assertEquals(3, result.matches.single().lineIndex)
        } finally {
            server.close()
        }
    }

    private fun retrofit(server: MockWebServer, token: String?) = ApiServiceFactory.createRetrofit(
        server.url("/").toString(),
        ApiServiceFactory.createOkHttpClient(object : AuthTokenProvider {
            override fun token() = token
        })
    )

    private fun <T> runSuspend(block: suspend () -> T): T {
        val latch = CountDownLatch(1)
        var outcome: Result<T>? = null
        block.startCoroutine(object : Continuation<T> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(result: Result<T>) {
                outcome = result
                latch.countDown()
            }
        })
        latch.await()
        return checkNotNull(outcome).getOrThrow()
    }

    private companion object {
        const val SHELF_JSON = """{"ungroupedBooks":[{"id":7,"title":"三体","format":"EPUB","onShelf":true}],"groups":[],"totalBooks":1}"""
        const val BOOK_LIST_JSON = """[{"id":3,"name":"科幻必读","description":"经典","sortOrder":0,"user":{"id":1},"books":[{"id":7,"title":"三体"}]}]"""
        const val PROGRESS_JSON = """{"id":9,"bookId":7,"currentChapter":"chapter-18","currentChapterTitle":"第 18 章","chapterProgress":42,"totalProgress":37,"readingTimeSeconds":60}"""
        const val STRUCTURED_MANIFEST_JSON = """{"readingOrder":[{"href":"/api/books/7/structured/chapters/42?versionId=9","title":"第一章","properties":{"chapterKey":"chapter-1","position":0}}]}"""
        const val STRUCTURED_CHAPTER_JSON = """{"id":42,"key":"chapter-1","index":0,"title":"第一章","content":"正文内容","contentHash":"abc"}"""
    }
}
