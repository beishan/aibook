package com.aibook.android.core.data.repository

import com.aibook.android.core.data.prefs.ServerConfigStore
import com.aibook.android.core.network.api.ApiServiceFactory
import com.aibook.android.core.network.api.AuthApi
import com.aibook.android.core.network.api.loginWithValidatedResponse
import com.aibook.android.core.network.api.AuthTokenProvider
import com.aibook.android.core.network.api.BookApi
import com.aibook.android.core.network.api.ReadingProgressApi
import com.aibook.android.core.network.api.ServerLibraryApi
import com.aibook.android.core.network.api.PersonalLibraryApi
import com.aibook.android.core.network.api.AddToLibraries
import com.aibook.android.core.network.api.ShelfPinChange
import com.aibook.android.core.network.api.AnnotationApi
import com.aibook.android.core.network.api.dto.AuthResponse
import com.aibook.android.core.network.api.dto.BookDTO
import com.aibook.android.core.network.api.dto.BookPage
import com.aibook.android.core.network.api.dto.LoginRequest
import com.aibook.android.core.network.api.dto.ProcessedContentResponse
import com.aibook.android.core.network.api.dto.StructuredChapterDTO
import com.aibook.android.core.network.api.dto.StructuredManifestDTO
import com.aibook.android.core.network.api.dto.RegisterRequest
import com.aibook.android.core.network.api.dto.SaveProgressRequest
import com.aibook.android.core.network.api.dto.UpdateReadingTimeRequest
import com.aibook.android.core.network.api.dto.ReadingProgressDTO
import com.aibook.android.core.network.api.dto.ShelfOverviewDTO
import com.aibook.android.core.network.api.dto.BookListDTO
import com.aibook.android.core.network.api.dto.BookmarkDTO
import com.aibook.android.core.network.api.dto.ReaderSnapshot
import com.aibook.android.core.network.api.dto.ReaderTimeEntry
import com.aibook.android.core.network.api.dto.BookVersionDTO
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import com.aibook.android.core.network.api.dto.HighlightDTO
import com.aibook.android.core.reader.ReaderAnchor
import com.aibook.android.core.reader.ReaderBookmark
import com.aibook.android.core.reader.ReaderHighlight
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import retrofit2.Retrofit
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.io.File
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.Instant
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

class ServerRepository(
    private val serverConfigStore: ServerConfigStore,
    private val onPendingProgress: () -> Unit = {}
) : AuthTokenProvider {

    @Volatile
    private var cachedToken: String? = null

    @Volatile
    private var cachedServerUrl: String = ""

    @Volatile
    private var cachedUsername: String? = null

    @Volatile
    private var cachedPassword: String? = null

    @Volatile
    private var failedRefreshToken: String? = null

    @Volatile
    private var failedRefreshAtMillis: Long = 0L

    private val authRefreshLock = Any()
    private val loginClient by lazy { ApiServiceFactory.createOkHttpClient(AuthTokenProvider { null }) }

    @Volatile
    private var retrofit: Retrofit? = null

    @Volatile
    private var okHttpClient: OkHttpClient? = null

    override fun token(): String? = cachedToken

    suspend fun initialize() {
        cachedToken = serverConfigStore.tokenSync()
        cachedServerUrl = serverConfigStore.serverUrl.first()
        serverConfigStore.authCredentials()?.let { credentials ->
            cachedUsername = credentials.username
            cachedPassword = credentials.password
        }
        if (cachedServerUrl.isNotBlank()) {
            ensureRetrofit()
        }
    }

    val serverUrl: Flow<String> = serverConfigStore.serverUrl
    val username: Flow<String?> = serverConfigStore.username
    val isLoggedIn: Flow<Boolean> = serverConfigStore.isLoggedIn
    val pendingProgressCount: Flow<Int> = serverConfigStore.pendingProgressCount
    val lastProgressSyncAt: Flow<Long?> = serverConfigStore.lastProgressSyncAt
    val lastProgressSyncError: Flow<String?> = serverConfigStore.lastProgressSyncError

    suspend fun structuredCacheNamespace(): String {
        val server = cachedServerUrl.ifBlank { serverConfigStore.serverUrl.first() }
        val account = serverConfigStore.username.first().orEmpty()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$server|$account".toByteArray(StandardCharsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    suspend fun setServerUrl(url: String): Result<String> = runCatching {
        val normalizedUrl = normalizeServerUrl(url)
        requireNotNull(normalizedUrl.toHttpUrlOrNull()) { "云端地址格式无效" }
        val previousUrl = cachedServerUrl.ifBlank { serverConfigStore.serverUrl.first().trim().trimEnd('/') }
        val serverChanged = previousUrl.isNotBlank() && previousUrl != normalizedUrl
        if (serverChanged) {
            synchronized(authRefreshLock) {
                clearCachedAuth()
                runBlocking(Dispatchers.IO) {
                    serverConfigStore.clearAllPendingReadingProgress()
                    serverConfigStore.clearAuth()
                }
            }
        }
        serverConfigStore.setServerUrl(normalizedUrl)
        cachedServerUrl = normalizedUrl
        retrofit = null
        okHttpClient = null
        if (normalizedUrl.isNotBlank()) ensureRetrofit()
        normalizedUrl
    }

    suspend fun login(username: String, password: String, serverUrl: String? = null): Result<AuthResponse> =
        runCatching {
            val savedUrl = this.serverUrl.first()
            val targetUrl = normalizeServerUrl(serverUrl ?: savedUrl)
            val address = targetUrl.toHttpUrlOrNull()
            require(address != null && address.username.isEmpty() && address.password.isEmpty() &&
                address.query == null && address.fragment == null) { "请输入有效的云端服务地址" }

            // Authenticate against the address on the form before replacing the saved connection.
            val api = ApiServiceFactory.createAuthApi(ApiServiceFactory.createRetrofit(targetUrl, loginClient))
            val account = username.trim()
            val response = api.loginWithValidatedResponse(LoginRequest(account, password))
            if (targetUrl != savedUrl) setServerUrl(targetUrl).getOrThrow()
            saveAuthResponse(response, account, password)
            response
        }

    suspend fun register(
        username: String,
        email: String,
        password: String,
        nickname: String?
    ): Result<AuthResponse> {
        return runCatching {
            val api = getAuthApi()
            val response = api.register(RegisterRequest(username, email, password, nickname))
            saveAuthResponse(response, username, password)
            response
        }
    }

    suspend fun logout() {
        synchronized(authRefreshLock) {
            clearCachedAuth()
            runBlocking(Dispatchers.IO) {
                serverConfigStore.clearAllPendingReadingProgress()
                serverConfigStore.clearAuth()
            }
        }
    }

    override fun refreshToken(expiredToken: String): String? = synchronized(authRefreshLock) {
        val currentToken = cachedToken
        if (!currentToken.isNullOrBlank() && currentToken != expiredToken) {
            return@synchronized currentToken
        }

        val now = System.currentTimeMillis()
        val refreshIsCoolingDown = failedRefreshToken == expiredToken &&
            now - failedRefreshAtMillis < REFRESH_RETRY_DELAY_MILLIS
        if (refreshIsCoolingDown) {
            return@synchronized null
        }

        try {
            val credentials = if (cachedUsername.isNullOrBlank() || cachedPassword.isNullOrBlank()) {
                runBlocking(Dispatchers.IO) { serverConfigStore.authCredentials() }
                    ?.also {
                        cachedUsername = it.username
                        cachedPassword = it.password
                    }
            } else {
                null
            }
            val username = cachedUsername ?: credentials?.username
            val password = cachedPassword ?: credentials?.password
            if (username.isNullOrBlank() || password.isNullOrBlank()) {
                cachedToken = null
                runBlocking(Dispatchers.IO) { serverConfigStore.clearAuth() }
                return@synchronized null
            }

            val url = cachedServerUrl.ifBlank {
                runBlocking(Dispatchers.IO) { serverConfigStore.serverUrl.first() }
            }
            if (url.isBlank()) return@synchronized null

            // This blocking login uses a separate client with no authenticator, so a failed
            // credential check cannot recursively trigger another automatic login.
            val authRetrofit = ApiServiceFactory.createRetrofit(url, OkHttpClient())
            val loginResponse = ApiServiceFactory.createAuthApi(authRetrofit)
                .loginCall(LoginRequest(username, password))
                .execute()

            if (!loginResponse.isSuccessful) {
                loginResponse.errorBody()?.close()
                if (loginResponse.code() == 401 || loginResponse.code() == 403) {
                    cachedToken = null
                    cachedUsername = null
                    cachedPassword = null
                    runBlocking(Dispatchers.IO) { serverConfigStore.clearAuth() }
                } else {
                    markRefreshFailure(expiredToken)
                }
                return@synchronized null
            }

            val response = loginResponse.body() ?: run {
                markRefreshFailure(expiredToken)
                return@synchronized null
            }
            cachedToken = response.token
            cachedUsername = response.username ?: username
            cachedPassword = password
            failedRefreshToken = null
            failedRefreshAtMillis = 0L
            runBlocking(Dispatchers.IO) {
                serverConfigStore.setAuth(
                    response.token,
                    response.username ?: username,
                    response.email,
                    password
                )
            }
            response.token
        } catch (_: Exception) {
            markRefreshFailure(expiredToken)
            null
        }
    }

    private suspend fun saveAuthResponse(
        response: AuthResponse,
        username: String,
        password: String
    ) {
        synchronized(authRefreshLock) {
            cachedToken = response.token
            cachedUsername = response.username ?: username
            cachedPassword = password
            failedRefreshToken = null
            failedRefreshAtMillis = 0L
        }
        serverConfigStore.setAuth(
            response.token,
            response.username ?: username,
            response.email,
            password
        )
    }

    private fun clearCachedAuth() {
        cachedToken = null
        cachedUsername = null
        cachedPassword = null
        failedRefreshToken = null
        failedRefreshAtMillis = 0L
    }

    private fun markRefreshFailure(expiredToken: String) {
        failedRefreshToken = expiredToken
        failedRefreshAtMillis = System.currentTimeMillis()
    }

    suspend fun getBooks(page: Int = 0, size: Int = 20): Result<BookPage> {
        return runCatching { getBookApi().getBooks(page = page, size = size) }
    }

    suspend fun browseBooks(
        page: Int,
        keyword: String,
        format: String?,
        categoryId: Long?,
        byTitle: Boolean,
        tagId: Long? = null
    ) =
        getBookApi().getBooks(
            page = page,
            size = 24,
            keyword = keyword.ifBlank { null },
            format = format?.lowercase(),
            categoryId = categoryId,
            tagId = tagId,
            includeChildren = categoryId != null,
            sortBy = if (byTitle) "title" else "createdAt",
            sortDir = if (byTitle) "asc" else "desc"
        )

    suspend fun personalLibraries() = ensureRetrofit().create(PersonalLibraryApi::class.java)

    suspend fun getShelfPins(): Result<List<String>> =
        runCatching { personalLibraries().shelfPins() }

    suspend fun changeShelfPins(keys: List<String>, pinned: Boolean): Result<List<String>> =
        runCatching { personalLibraries().changeShelfPins(ShelfPinChange(keys, pinned)) }

    suspend fun addToLibraries(bookId: Long, libraryIds: List<Long>) =
        personalLibraries().add(AddToLibraries(libraryIds, listOf(bookId)))

    suspend fun addBookToList(listId: Long, bookId: Long) =
        getServerLibraryApi().addBookToList(listId, bookId)

    suspend fun searchBooks(keyword: String, page: Int = 0): Result<BookPage> {
        return runCatching { getBookApi().searchBooks(keyword, page = page) }
    }

    suspend fun getFavoriteBooks(page: Int = 0): Result<BookPage> {
        return runCatching { getBookApi().getFavoriteBooks(page = page) }
    }

    suspend fun getAllBooks(pageSize: Int = 100): Result<List<BookDTO>> = runCatching {
        collectBookPages { page -> getBookApi().getBooks(page = page, size = pageSize) }
    }

    suspend fun getAllFavoriteBooks(pageSize: Int = 100): Result<List<BookDTO>> = runCatching {
        collectBookPages { page -> getBookApi().getFavoriteBooks(page = page, size = pageSize) }
    }

    suspend fun getBookById(id: Long): Result<BookDTO> {
        return runCatching { getBookApi().getBookById(id) }
    }

    suspend fun recordBookOpen(bookId: Long, versionId: Long? = null): Result<Unit> =
        runCatching { getBookApi().recordBookOpen(bookId, versionId) }

    suspend fun getBookVersions(bookId: Long) = runCatching {
        getBookApi().getVersions(bookId)
    }

    suspend fun selectBookVersion(bookId: Long, versionId: Long) = runCatching {
        getBookApi().selectVersion(bookId, versionId)
    }

    suspend fun getProcessedContent(
        bookId: Long,
        versionId: Long? = null
    ): Result<ProcessedContentResponse> {
        return runCatching { getBookApi().getProcessedContent(bookId, versionId) }
    }

    suspend fun getStructuredManifest(
        bookId: Long,
        versionId: Long? = null
    ): Result<StructuredManifestDTO> =
        runCatching { getBookApi().getStructuredManifest(bookId, versionId) }

    suspend fun getStructuredChapter(
        bookId: Long,
        chapterId: Long,
        versionId: Long? = null
    ): Result<StructuredChapterDTO> =
        runCatching { getBookApi().getStructuredChapter(bookId, chapterId, versionId) }

    suspend fun downloadBookContent(
        bookId: Long,
        target: File,
        versionId: Long? = null
    ): Result<File> = runCatching {
        target.parentFile?.mkdirs()
        val temporary = File(target.parentFile, "${target.name}.part")
        try {
            getBookApi().getBookContent(bookId, versionId).use { body ->
                body.byteStream().use { input ->
                    temporary.outputStream().buffered().use { output -> input.copyTo(output) }
                }
            }
            check(temporary.length() > 0L) { "云端返回了空文件" }
            Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            if (temporary.exists()) temporary.delete()
        }
        target
    }

    suspend fun saveReadingProgress(
        bookId: Long,
        versionId: Long? = null,
        chapter: String?,
        chapterTitle: String? = null,
        chapterProgress: Int,
        totalProgress: Int,
        locator: String? = null
    ): Result<Unit> {
        val request = SaveProgressRequest(chapter, chapterTitle, chapterProgress, totalProgress, locator)
        val result = runCatching {
            getReadingProgressApi().saveProgress(
                bookId,
                versionId,
                request
            )
        }
        if (result.isSuccess) {
            serverConfigStore.clearPendingReadingProgress(bookId, versionId)
        } else {
            queueReadingProgress(
                bookId, versionId, chapter, chapterTitle, chapterProgress, totalProgress, locator
            )
        }
        return result.map { }
    }

    suspend fun queueReadingProgress(
        bookId: Long,
        versionId: Long? = null,
        chapter: String?,
        chapterTitle: String? = null,
        chapterProgress: Int,
        totalProgress: Int,
        locator: String? = null
    ) {
        serverConfigStore.savePendingReadingProgress(
            bookId, versionId, chapter, chapterTitle, chapterProgress, totalProgress, locator
        )
        onPendingProgress()
    }

    suspend fun getReadingProgress(
        bookId: Long,
        versionId: Long? = null
    ): Result<ReadingProgressDTO> = progressMutex.withLock {
        val remote = runCatching { getReadingProgressApi().getProgress(bookId, versionId) }
        val current = remote.getOrNull() ?: return remote
        val pending = serverConfigStore.pendingReadingProgress(bookId, versionId) ?: return remote
        val remoteUpdatedAt = current.updatedAt.toEpochMillisOrNull()
        if (remoteUpdatedAt != null && pending.savedAtEpochMillis < remoteUpdatedAt) {
            serverConfigStore.clearPendingReadingProgress(bookId, versionId, pending.savedAtEpochMillis)
            return remote
        }
        val flushed = flushPendingReadingProgress(bookId, versionId, pending)
        val saved = flushed.getOrNull() ?: return remote
        if (versionId != null) {
            journal.edit(structuredCacheNamespace(), bookId) {
                it.copy(progress = it.progress + (versionId to saved))
            }
        }
        return flushed
    }

    suspend fun addReadingTime(
        bookId: Long,
        seconds: Long,
        versionId: Long? = null
    ): Result<Unit> = runCatching {
        if (seconds > 0) {
            getReadingProgressApi().updateReadingTime(
                bookId,
                versionId,
                UpdateReadingTimeRequest(seconds)
            )
        }
    }.map { }

    private suspend fun flushPendingReadingProgress(
        bookId: Long,
        versionId: Long?,
        pending: com.aibook.android.core.data.prefs.PendingReadingProgress
    ): Result<ReadingProgressDTO> = runCatching {
            getReadingProgressApi().saveProgress(
                bookId,
                versionId,
                SaveProgressRequest(
                    pending.chapter,
                    pending.chapterTitle,
                    pending.chapterProgress,
                    pending.totalProgress,
                    pending.locator
                )
            )
        }.onSuccess { serverConfigStore.clearPendingReadingProgress(bookId, versionId, pending.savedAtEpochMillis) }

    suspend fun syncPendingReadingProgress(): ProgressSyncResult {
        val pendingItems = serverConfigStore.pendingReadingProgresses()
        if (pendingItems.isEmpty()) {
            serverConfigStore.markProgressSyncSuccess()
            return ProgressSyncResult(0, 0, 0)
        }
        var synced = 0
        var failed = 0
        pendingItems.forEach { pending ->
            val result = getReadingProgress(pending.bookId, pending.versionId)
            if (result.isSuccess && serverConfigStore.pendingReadingProgress(pending.bookId, pending.versionId) == null) {
                synced += 1
            } else {
                failed += 1
            }
        }
        val remaining = serverConfigStore.pendingReadingProgresses().size
        if (failed == 0) {
            serverConfigStore.markProgressSyncSuccess()
        } else {
            serverConfigStore.markProgressSyncFailure("$failed 项阅读进度暂未同步")
        }
        return ProgressSyncResult(synced, failed, remaining)
    }

    suspend fun getShelf(): Result<ShelfOverviewDTO> =
        runCatching { getServerLibraryApi().getShelf() }

    suspend fun addToShelf(bookId: Long): Result<BookDTO> =
        runCatching { getServerLibraryApi().addToShelf(bookId) }

    suspend fun removeFromShelf(bookId: Long): Result<BookDTO> =
        runCatching { getServerLibraryApi().removeFromShelf(bookId) }

    suspend fun toggleFavorite(bookId: Long): Result<BookDTO> =
        runCatching { getServerLibraryApi().toggleFavorite(bookId) }

    suspend fun getBookLists(): Result<List<BookListDTO>> =
        runCatching { getServerLibraryApi().getBookLists() }

    suspend fun getBookList(listId: Long): Result<BookListDTO> =
        runCatching { getServerLibraryApi().getBookList(listId) }

    suspend fun createBookList(name: String, description: String): Result<BookListDTO> =
        runCatching {
            getServerLibraryApi().createBookList(mapOf("name" to name, "description" to description))
        }

    suspend fun updateBookList(listId: Long, name: String, description: String): Result<BookListDTO> =
        runCatching {
            getServerLibraryApi().updateBookList(
                listId,
                mapOf("name" to name, "description" to description)
            )
        }

    suspend fun deleteBookList(listId: Long): Result<Unit> =
        runCatching { getServerLibraryApi().deleteBookList(listId) }

    private val journal by lazy { ReaderJournal(serverConfigStore.readerFiles) }
    private val progressMutex = Mutex()
    private val durationMutex = Mutex()

    suspend fun searchStructured(book: Long, version: Long, query: String) =
        getBookApi().searchStructured(book, version, mapOf("query" to query))

    suspend fun readerVersions(bookId: Long): List<BookVersionDTO> {
        val account = structuredCacheNamespace()
        val result = getBookVersions(bookId)
        val versions = result.getOrNull()
        if (versions != null) {
            journal.edit(account, bookId) { it.copy(versions = versions) }
            return versions
        }
        val failure = result.exceptionOrNull()
        if (failure !is java.io.IOException) throw requireNotNull(failure)
        return journal.read(account, bookId).versions.ifEmpty { throw failure }
    }

    suspend fun readerDetails(bookId: Long): Result<BookDTO> {
        val result = getBookById(bookId)
        val details = result.getOrNull()
        if (details != null && details.title.isNotBlank()) cacheReaderTitle(bookId, details.title)
        if (result.exceptionOrNull() !is java.io.IOException) return result
        val cached = cachedReader(bookId)
        val title = cached.title ?: return result
        return Result.success(BookDTO(id = bookId, title = title))
    }

    suspend fun cachedReader(bookId: Long) = journal.read(structuredCacheNamespace(), bookId)

    suspend fun cacheReaderTitle(bookId: Long, title: String) {
        journal.edit(structuredCacheNamespace(), bookId) { it.copy(title = title) }
    }

    suspend fun readerProgress(bookId: Long, versionId: Long): ReadingProgressDTO {
        val account = structuredCacheNamespace()
        val result = getReadingProgress(bookId, versionId)
        val remote = result.getOrNull()
        if (remote != null) {
            journal.edit(account, bookId) { it.copy(progress = it.progress + (versionId to remote)) }
        } else if (result.exceptionOrNull() !is java.io.IOException) {
            throw requireNotNull(result.exceptionOrNull())
        }
        val cached = remote ?: journal.read(account, bookId).progress[versionId]
        val pending = serverConfigStore.pendingReadingProgress(bookId, versionId)
        if (pending != null) {
            return (cached ?: ReadingProgressDTO()).copy(
                currentChapter = pending.chapter, currentChapterTitle = pending.chapterTitle,
                totalProgress = pending.totalProgress, chapterProgress = pending.chapterProgress,
                locator = pending.locator
            )
        }
        return cached ?: result.getOrThrow()
    }

    suspend fun queueTime(book: Long, seconds: Long, version: Long?) {
        if (seconds <= 0) return
        val entry = ReaderTimeEntry(version, seconds, UUID.randomUUID().toString())
        journal.edit(structuredCacheNamespace(), book) { it.copy(times = it.times + entry) }
        onPendingProgress()
    }

    suspend fun syncReaderChanges(): Boolean {
        val account = structuredCacheNamespace()
        var success = true
        for (book in journal.pending(account)) {
            val result = runCatching {
                durationMutex.withLock {
                    for (entry in journal.read(account, book).times) {
                        check(account == structuredCacheNamespace())
                        getReadingProgressApi().updateReadingTime(
                            book, entry.version, UpdateReadingTimeRequest(entry.seconds, entry.session)
                        )
                        journal.edit(account, book) { it.copy(times = it.times - entry) }
                    }
                }
                if (journal.read(account, book).pending) refreshAnnotations(book, account)
            }
            if (result.isFailure) {
                currentCoroutineContext().ensureActive()
                success = false
            }
        }
        return success
    }

    suspend fun refreshAnnotations(bookId: Long, account: String) {
        journal.sync(account, bookId, getAnnotationApi()) {
            check(account == structuredCacheNamespace())
        }
    }

    private suspend fun changeNotes(book: Long, change: (ReaderSnapshot) -> ReaderSnapshot) {
        journal.edit(structuredCacheNamespace(), book, change)
        onPendingProgress()
    }

    private fun localId() = -kotlin.random.Random.nextLong(1, Long.MAX_VALUE)

    suspend fun createBookmark(bookId: Long, version: Long, bookmark: ReaderBookmark) {
        val mark = BookmarkDTO(
            id = localId(), title = bookmark.chapterTitle ?: "书签", excerpt = bookmark.chapterTitle,
            chapter = bookmark.chapterTitle, chapterIndex = bookmark.chapterIndex?.plus(1),
            cfi = bookmarkLocator(bookmark, version), scrollPosition = ReaderAnchor.pixels(bookmark.scrollOffset).toLong(),
            page = 1, createdAt = LocalDateTime.now().toString()
        )
        changeNotes(bookId) { it.copy(bookmarks = listOf(mark) + it.bookmarks) }
    }

    suspend fun deleteBookmark(bookId: Long, bookmarkId: String) {
        val id = bookmarkId.serverAnnotationId()
        changeNotes(bookId) {
            it.copy(
                bookmarks = it.bookmarks.filterNot { mark -> mark.id == id },
                cancelledMarks = it.cancelledMarks + it.bookmarks
                    .filter { mark -> mark.id == id && id < 0 }.mapNotNull { mark -> mark.cfi },
                deletedBookmarks = if (id > 0) it.deletedBookmarks + id else it.deletedBookmarks
            )
        }
    }

    suspend fun createHighlight(bookId: Long, version: Long, highlight: ReaderHighlight) {
        val note = HighlightDTO(
            id = localId(), cfiRange = highlightLocator(highlight, version),
            text = highlight.excerpt, color = String.format("#%06X", highlight.color and 0xFFFFFF),
            chapter = highlight.chapterHref, note = highlight.note, createdAt = LocalDateTime.now().toString()
        )
        changeNotes(bookId) { it.copy(highlights = listOf(note) + it.highlights) }
    }

    suspend fun deleteHighlight(bookId: Long, highlightId: String) {
        val id = highlightId.serverAnnotationId()
        changeNotes(bookId) {
            it.copy(
                highlights = it.highlights.filterNot { note -> note.id == id },
                cancelledNotes = it.cancelledNotes + it.highlights
                    .filter { note -> note.id == id && id < 0 }.map { note -> note.cfiRange },
                deletedHighlights = if (id > 0) it.deletedHighlights + id else it.deletedHighlights
            )
        }
    }

    suspend fun annotations(book: Long, version: Long): Pair<List<ReaderBookmark>, List<ReaderHighlight>> {
        val snapshot = cachedReader(book)
        fun belongs(locator: String?): Boolean {
            val stored = locator.jsonObjectOrNull()?.optLong("versionId")?.takeIf { it > 0 }
            return snapshot.belongsTo(stored, version)
        }
        return snapshot.bookmarks.filter { belongs(it.cfi) }.map { it.toReaderBookmark(book) } to
            snapshot.highlights.filter { belongs(it.cfiRange) }.map { it.toReaderHighlight(book) }
    }

    fun resolveCoverUrl(coverUrl: String?): String? {
        if (coverUrl.isNullOrBlank()) return null
        val baseUrl = cachedServerUrl.trimEnd('/')
        if (baseUrl.isBlank()) return coverUrl
        return when {
            coverUrl.startsWith("covers/") -> "$baseUrl/api/covers/${coverUrl.removePrefix("covers/")}"
            coverUrl.startsWith("http://") || coverUrl.startsWith("https://") -> {
                val encoded = URLEncoder.encode(coverUrl, StandardCharsets.UTF_8.toString())
                "$baseUrl/api/covers/proxy?url=$encoded"
            }
            coverUrl.startsWith("/") -> "$baseUrl$coverUrl"
            else -> "$baseUrl/$coverUrl"
        }
    }

    private suspend fun ensureRetrofit(): Retrofit {
        retrofit?.let { return it }

        // Application 初始化与首屏请求可能并发，确保第一次真实请求已经拿到持久化 JWT。
        if (cachedToken == null) {
            cachedToken = serverConfigStore.tokenSync()
        }

        val url = cachedServerUrl.ifBlank {
            serverConfigStore.serverUrl.first()
        }

        synchronized(this) {
            retrofit?.let { return it }

            val client = okHttpClient ?: ApiServiceFactory.createOkHttpClient(this).also {
                okHttpClient = it
            }

            cachedServerUrl = url

            return ApiServiceFactory.createRetrofit(url, client).also {
                retrofit = it
            }
        }
    }

    private fun normalizeServerUrl(url: String): String {
        val trimmed = url.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
    }

    suspend fun audioApi(): com.aibook.android.core.network.api.AudioApi =
        ensureRetrofit().create(com.aibook.android.core.network.api.AudioApi::class.java)

    suspend fun audioBaseUrl(): String = cachedServerUrl.ifBlank { serverConfigStore.serverUrl.first() }.trimEnd('/')

    private suspend fun getAuthApi(): AuthApi {
        return ApiServiceFactory.createAuthApi(ensureRetrofit())
    }

    private suspend fun getBookApi(): BookApi {
        return ApiServiceFactory.createBookApi(ensureRetrofit())
    }

    private suspend fun getReadingProgressApi(): ReadingProgressApi {
        return ApiServiceFactory.createReadingProgressApi(ensureRetrofit())
    }

    private suspend fun getServerLibraryApi(): ServerLibraryApi {
        return ApiServiceFactory.createServerLibraryApi(ensureRetrofit())
    }

    private suspend fun getAnnotationApi(): AnnotationApi =
        ApiServiceFactory.createAnnotationApi(ensureRetrofit())

    private suspend fun collectBookPages(loader: suspend (Int) -> BookPage): List<BookDTO> {
        val books = mutableListOf<BookDTO>()
        var pageNumber = 0
        do {
            val page = loader(pageNumber)
            books += page.content
            pageNumber += 1
        } while (!page.last && pageNumber < page.totalPages)
        return books
    }

    private fun String?.toEpochMillisOrNull(): Long? {
        if (this.isNullOrBlank()) return null
        return runCatching {
            LocalDateTime.parse(this).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.getOrNull()
    }

    private fun BookmarkDTO.toReaderBookmark(bookId: Long): ReaderBookmark {
        val locator = cfi.jsonObjectOrNull()
        return ReaderBookmark(
            id = "server:$id",
            bookId = "server:$bookId",
            chapterHref = locator?.optString("href")?.takeIf(String::isNotBlank),
            chapterTitle = chapter,
            progress = locator?.optDouble("progress", 0.0)?.toFloat()?.coerceIn(0f, 1f) ?: 0f,
            chapterIndex = locator?.optInt("chapterIndex")?.takeIf { locator.has("chapterIndex") }
                ?: chapterIndex?.minus(1)?.coerceAtLeast(0),
            lineIndex = locator?.optInt("lineIndex", 0)?.coerceAtLeast(0) ?: 0,
            scrollOffset = locator?.optInt("characterOffset", -1)?.takeIf { it >= 0 }
                ?.let(ReaderAnchor::character)
                ?: (locator?.optInt("scrollOffset") ?: scrollPosition?.toInt() ?: 0).coerceAtLeast(0),
            createdAt = createdAt.toInstantOrNow()
        )
    }

    private fun HighlightDTO.toReaderHighlight(bookId: Long): ReaderHighlight {
        val locator = cfiRange.jsonObjectOrNull()
        return ReaderHighlight(
            id = "server:$id",
            bookId = "server:$bookId",
            chapterHref = locator?.optString("href")?.takeIf(String::isNotBlank) ?: chapter,
            chapterIndex = locator?.optInt("chapterIndex")?.takeIf { locator.has("chapterIndex") },
            lineIndex = locator?.optInt("lineIndex", 0)?.coerceAtLeast(0) ?: 0,
            startOffset = locator?.optInt("startOffset", 0)?.coerceAtLeast(0) ?: 0,
            endOffset = locator?.optInt("endOffset", text.length)?.coerceIn(0, text.length) ?: text.length,
            excerpt = text,
            note = note,
            color = color.removePrefix("#").toLongOrNull(16)?.let { 0xFF000000 or it } ?: 0xFFFFE082,
            createdAt = createdAt.toInstantOrNow()
        )
    }

    private fun bookmarkLocator(bookmark: ReaderBookmark, version: Long): String = JSONObject()
        .put("versionId", version)
        .put("mutationId", bookmark.id)
        .put("href", bookmark.chapterHref)
        .put("chapterIndex", bookmark.chapterIndex)
        .put("lineIndex", bookmark.lineIndex)
        .put("scrollOffset", ReaderAnchor.pixels(bookmark.scrollOffset))
        .put("characterOffset", ReaderAnchor.index(bookmark.scrollOffset))
        .put("progress", bookmark.progress)
        .toString()

    private fun highlightLocator(highlight: ReaderHighlight, version: Long): String = JSONObject()
        .put("versionId", version)
        .put("mutationId", highlight.id)
        .put("href", highlight.chapterHref)
        .put("chapterIndex", highlight.chapterIndex)
        .put("lineIndex", highlight.lineIndex)
        .put("startOffset", highlight.startOffset)
        .put("endOffset", highlight.endOffset)
        .toString()

    private fun String?.jsonObjectOrNull(): JSONObject? =
        this?.let { runCatching { JSONObject(it) }.getOrNull() }

    private fun String?.toInstantOrNow(): Instant = this?.let {
        runCatching { LocalDateTime.parse(it).atZone(ZoneId.systemDefault()).toInstant() }.getOrNull()
    } ?: Instant.now()

    private fun String.serverAnnotationId(): Long =
        removePrefix("server:").toLongOrNull() ?: error("云端标注 ID 无效")

    private companion object {
        const val REFRESH_RETRY_DELAY_MILLIS = 60_000L
    }
}

data class ProgressSyncResult(
    val synced: Int,
    val failed: Int,
    val remaining: Int
)
