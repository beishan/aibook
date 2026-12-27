package com.aibook.android.feature.reader

import android.app.Application
import android.content.Intent
import com.aibook.android.core.data.prefs.InkSetting
import com.aibook.android.core.data.prefs.SavedReaderTheme
import com.aibook.android.core.model.ReadingBackdrop
import kotlinx.coroutines.flow.first
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aibook.android.core.data.prefs.ReaderSettingsStore
import com.aibook.android.core.data.repository.BookRepository
import com.aibook.android.core.data.repository.ServerRepository
import com.aibook.android.core.data.repository.ReaderBookmarkRepository
import com.aibook.android.core.data.repository.ReaderHighlightRepository
import com.aibook.android.core.model.BookFormat
import com.aibook.android.core.model.LocalBook
import com.aibook.android.core.model.PageTurnMode
import com.aibook.android.core.model.ParagraphSpacing
import com.aibook.android.core.model.ReaderContentsStyle
import com.aibook.android.core.model.ReaderAutoScrollSpeed
import com.aibook.android.core.model.ReaderFontCatalog
import com.aibook.android.core.model.ReaderFontType
import com.aibook.android.core.model.ReaderImportedFont
import com.aibook.android.core.model.ReaderOrientationMode
import com.aibook.android.core.model.ReaderLayout
import com.aibook.android.core.model.ReaderSettings
import com.aibook.android.core.model.ReaderTheme
import com.aibook.android.core.model.ReadingProgress
import com.aibook.android.core.model.TextAlignment
import com.aibook.android.core.reader.EpubBookContent
import com.aibook.android.core.reader.EpubContentParser
import com.aibook.android.core.reader.BookContentError
import com.aibook.android.core.reader.BookContentLoaderRegistry
import com.aibook.android.core.reader.BookContentRequest
import com.aibook.android.core.reader.BookContentResult
import com.aibook.android.core.reader.ReaderChapter
import com.aibook.android.core.reader.ReaderChapterSelection
import com.aibook.android.core.reader.ReaderAnchor
import com.aibook.android.core.reader.ReaderBookmark
import com.aibook.android.core.reader.ReaderHighlight
import com.aibook.android.core.reader.ReaderProgressCalculator
import com.aibook.android.core.reader.TextChapterParser
import com.aibook.android.core.reader.TextFileDecoder
import com.aibook.android.core.network.api.dto.structuredChapters
import com.aibook.android.di.ServiceLocator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.Instant
import com.aibook.android.core.network.api.dto.ReadingProgressDTO
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import org.json.JSONObject

data class ReaderUiState(
    val book: LocalBook? = null,
    val loadedChapters: List<ReaderChapter> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val scrollProgress: Float = 0f,
    val chapters: List<ReaderChapter> = emptyList(),
    val currentChapterIndex: Int = 0,
    val currentLineIndex: Int = 0,
    val currentScrollOffset: Int = 0,
    val isRemote: Boolean = false,
    val remoteBookId: Long? = null,
    val remoteVersionId: Long? = null,
    val remoteFormat: String? = null,
    val structuredChapterIds: Map<Int, Long> = emptyMap(),
    val remoteTitle: String? = null,
    val remoteDuration: Long = 0,
    val remoteFavorite: Boolean? = null,
    val notice: String? = null,
    val remoteProgress: ReadingProgress? = null,
    val settings: ReaderSettings = ReaderSettings(),
    val themes: List<SavedReaderTheme> = emptyList(),
    val importedFonts: List<ReaderImportedFont> = emptyList(),
    val isBookSpecific: Boolean = false,
    val bookmarks: List<ReaderBookmark> = emptyList(),
    val highlights: List<ReaderHighlight> = emptyList(),
    val returnPositions: List<ReaderBookmark> = emptyList(),
    val bookmarkNavigation: BookmarkNavigation? = null,
    val chapterWindowNavigation: ChapterWindowNavigation? = null
) {
    val content: String get() = loadedChapters.joinToString("\n") { it.content }
    val hasReadableContent: Boolean get() =
        loadedChapters.any { it.content.isNotBlank() || !it.imageUri.isNullOrBlank() }
    val currentChapterTitle: String get() =
        chapters.getOrNull(currentChapterIndex)?.title
            ?: book?.progress?.chapterTitle
            ?: remoteProgress?.chapterTitle
            ?: ""
    val chapterPercent: Float get() = (scrollProgress * chapters.size - currentChapterIndex).coerceIn(0f, 1f)

    val activeBookmark: ReaderBookmark? get() = bookmarks.firstOrNull {
        val sameChapter = if (it.chapterHref.isNullOrBlank()) it.chapterIndex == currentChapterIndex
            else it.chapterHref == chapters.getOrNull(currentChapterIndex)?.href
        sameChapter && it.lineIndex == currentLineIndex &&
            (ReaderAnchor.index(it.scrollOffset) ?: 0) == (ReaderAnchor.index(currentScrollOffset) ?: 0)
    }
    val isCurrentPositionBookmarked: Boolean get() = activeBookmark != null
}

data class BookmarkNavigation(
    val requestId: Long,
    val chapterIndex: Int,
    val lineIndex: Int,
    val scrollOffset: Int
)

data class ChapterWindowNavigation(
    val requestId: Long,
    val chapterIndex: Int,
    val lineIndex: Int
)

class ReaderViewModel(
    private val appContext: android.content.Context,
    private val bookRepository: BookRepository,
    private val readerSettingsStore: ReaderSettingsStore,
    private val serverRepository: ServerRepository,
    private val readerBookmarkRepository: ReaderBookmarkRepository,
    private val readerHighlightRepository: ReaderHighlightRepository,
    private val contentLoaderRegistry: BookContentLoaderRegistry
) : ViewModel() {

    private val _state = MutableStateFlow(ReaderUiState())
    private val loadingChapterIndexes = mutableSetOf<Int>()
    private val prefetching = mutableSetOf<Int>()
    private var chapterSelectionRequestId = 0L
    private val structuredChapterCache = StructuredChapterCache(File(appContext.cacheDir, "structured-chapters"))
    private var structuredCacheNamespace: String = "default"
    private var bookmarkObservationJob: Job? = null
    private var highlightObservationJob: Job? = null
    private inline fun updateChapters(transform: (ReaderUiState) -> ReaderUiState) {
        _state.update { current ->
            val next = transform(current)
            if (epubFile == null && next.structuredChapterIds.isEmpty()) next
            else next.copy(chapters = ReaderChapterWindow.releaseDistantContent(next.chapters, next.loadedChapters))
        }
    }

    private var epubFile: File? = null
    private var pendingSave: Job? = null
    private val saveLock = Mutex()
    private var readingActive = true
    private var readingStartedAtMillis: Long = 0L

    val uiState: StateFlow<ReaderUiState> = _state
        .asStateFlow()

    private var globalSettings = ReaderSettings()
    private var optionsKey: String? = null
    private var optionsJob: Job? = null
    private var syncOptions: Job? = null
    private val optionsLock = Mutex()

    private fun <T> observeDefault(
        flow: kotlinx.coroutines.flow.Flow<T>,
        change: ReaderSettings.(T) -> ReaderSettings
    ) {
        viewModelScope.launch {
            flow.collect { value ->
                globalSettings = globalSettings.change(value)
                _state.update { if (it.isBookSpecific) it else it.copy(settings = globalSettings) }
            }
        }
    }

    private fun observeOptions(key: String) {
        if (optionsKey == key) return
        optionsKey = key
        optionsJob?.cancel()
        optionsJob = viewModelScope.launch {
            readerSettingsStore.bookSettings(key).collect { options ->
                _state.update {
                    it.copy(isBookSpecific = options != null, settings = options ?: globalSettings)
                }
            }
        }
    }

    private fun saveOptions(options: ReaderSettings?) {
        val key = optionsKey ?: return
        _state.update {
            it.copy(isBookSpecific = options != null, settings = options ?: globalSettings)
        }
        viewModelScope.launch {
            optionsLock.withLock {
                readerSettingsStore.saveBookSettings(key, options)
                syncOptions?.cancel()
                syncOptions = viewModelScope.launch {
                    delay(350)
                    readerSettingsStore.syncBookSettings(key)
                }
            }
        }
    }

    private fun changeSettings(change: ReaderSettings.() -> ReaderSettings, save: suspend () -> Unit) {
        val state = _state.value
        if (state.isBookSpecific) saveOptions(state.settings.change())
        else viewModelScope.launch { save() }
    }

    init {
        observeDefault(readerSettingsStore.layout) { copy(layout = it) }
        observeDefault(readerSettingsStore.fontScale) { copy(fontScale = it) }
        observeDefault(readerSettingsStore.fontType) { copy(fontType = it) }
        observeDefault(readerSettingsStore.customFontName) { copy(customFontName = it) }
        observeDefault(readerSettingsStore.customFontPath) { copy(customFontPath = it) }
        viewModelScope.launch { readerSettingsStore.importedFonts.collect { v -> _state.update { it.copy(importedFonts = v) } } }
        observeDefault(readerSettingsStore.lineHeight) { copy(lineHeight = it) }
        observeDefault(readerSettingsStore.appearance) { copy(theme = it.first, backdrop = it.second) }
        viewModelScope.launch {
            readerSettingsStore.savedThemes.collect { themes ->
                _state.update { it.copy(themes = themes) }
            }
        }
        observeDefault(readerSettingsStore.paragraphSpacing) { copy(paragraphSpacing = it) }
        observeDefault(readerSettingsStore.textAlignment) { copy(textAlignment = it) }
        observeDefault(readerSettingsStore.pageTurnMode) { copy(pageTurnMode = it) }
        observeDefault(readerSettingsStore.autoBrightness) { copy(autoBrightness = it) }
        observeDefault(readerSettingsStore.brightness) { copy(brightness = it) }
        observeDefault(readerSettingsStore.orientationMode) { copy(orientationMode = it) }
        observeDefault(readerSettingsStore.autoPageIntervalSeconds) { copy(autoPageIntervalSeconds = it) }
        observeDefault(readerSettingsStore.autoScrollSpeed) { copy(autoScrollSpeed = it) }
        observeDefault(readerSettingsStore.screenAlwaysOn) { copy(screenAlwaysOn = it) }
        observeDefault(readerSettingsStore.compressTxtBlankLines) { copy(compressTxtBlankLines = it) }
        observeDefault(readerSettingsStore.mergeTxtShortLines) { copy(mergeTxtShortLines = it) }
        observeDefault(readerSettingsStore.indentTxtParagraphs) { copy(indentTxtParagraphs = it) }
        observeDefault(readerSettingsStore.contentsStyle) { copy(contentsStyle = it) }
        observeDefault(readerSettingsStore.showContentsProgress) { copy(showContentsProgress = it) }
    }

    fun loadLocalBook(bookId: String) {
        viewModelScope.launch {
            structuredCacheNamespace = "default"
            readingStartedAtMillis = android.os.SystemClock.elapsedRealtime()
            _state.value = _state.value.copy(
                isLoading = true,
                errorMessage = null,
                isRemote = false,
                remoteBookId = null,
                remoteVersionId = null,
                remoteFormat = null,
                structuredChapterIds = emptyMap(),
                remoteProgress = null
            )

            val local = bookRepository.getBook(bookId)
            if (local != null) {
                observeOptions(local.remoteBookId?.let { "cloud-" + it } ?: "local-" + (local.sha256 ?: local.id))
            }
            val book = if (local?.remoteBookId != null) restoreDownloadedProgress(local) else local
            epubFile = null
            if (book == null) {
                _state.value = _state.value.copy(isLoading = false, errorMessage = "书籍不存在")
                return@launch
            }

            _state.value = _state.value.copy(
                book = book,
                isRemote = false,
                remoteBookId = null,
                currentChapterIndex = book.progress.chapterIndex ?: 0,
                currentLineIndex = book.progress.lineIndex ?: 0,
                currentScrollOffset = book.progress.scrollOffset,
                scrollProgress = book.progress.percent
            )
            // 下载副本沿用本地批注，断网时也能读取。
            observeBookmarks(book.id)
            observeHighlights(book.id)

            try {
                val file = File(book.uri)
                if (!file.exists()) {
                    _state.value = _state.value.copy(isLoading = false, errorMessage = "文件不存在")
                    return@launch
                }
                when (book.format) {
                    BookFormat.EPUB -> {
                        val epub = readEpub(file, book.progress)
                        val chapters = epub.chapters
                        val fallback = if (chapters.isEmpty()) {
                            epub.fullText.ifBlank { readTxtFile(file) }
                        } else null
                        applyChapters(chapters, fallbackText = fallback)
                        if (chapters.isNotEmpty()) prefetchNextEpubChapter(_state.value.currentChapterIndex)
                    }
                    BookFormat.PDF -> _state.value = _state.value.copy(
                        isLoading = false,
                        errorMessage = "PDF 阅读器正在开发中，当前请先导入 EPUB 或 TXT 阅读"
                    )
                    BookFormat.MARKDOWN,
                    BookFormat.MOBI,
                    BookFormat.AZW3 -> {
                        val loader = contentLoaderRegistry.loaderFor(book.format)
                        val result = loader?.load(
                            BookContentRequest(
                                bookId = book.id,
                                file = file,
                                format = book.format,
                                contentHash = book.sha256,
                                preferredChapterHref = book.progress.chapterHref,
                                cacheDirectory = bookRepository.parsedBookDirectory(book.id)
                            )
                        ) ?: BookContentResult.Failure(BookContentError.UnsupportedVariant)
                        when (result) {
                            is BookContentResult.Success -> applyChapters(result.content.chapters, fallbackText = null)
                            is BookContentResult.Failure -> {
                                val error = result.error
                                _state.value = _state.value.copy(
                                isLoading = false,
                                errorMessage = BookContentErrorText.forError(error)
                            )
                            }
                        }
                    }
                    BookFormat.TXT,
                    BookFormat.HTML,
                    BookFormat.HTM -> {
                        val text = withContext(Dispatchers.IO) { readTxtFile(file) }
                        val chapters = withContext(Dispatchers.Default) { TextChapterParser.parse(text) }
                        applyChapters(chapters, fallbackText = text)
                    }
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = "读取失败：${e.message ?: e::class.java.simpleName}"
                )
            }
        }
    }

    private fun ReadingProgressDTO.toProgress(): ReadingProgress {
        val position = locator?.let(::decodeRemoteLocator)
        return ReadingProgress(
            chapterHref = currentChapter,
            chapterTitle = currentChapterTitle,
            chapterIndex = position?.chapterIndex,
            lineIndex = position?.lineIndex,
            scrollOffset = position?.scrollOffset ?: 0,
            percent = (totalProgress / 100f).coerceIn(0f, 1f)
        )
    }

    private suspend fun restoreDownloadedProgress(book: LocalBook): LocalBook {
        val id = book.remoteBookId ?: return book
        val saved = withTimeoutOrNull(1800) {
            serverRepository.getReadingProgress(id).getOrNull()
        } ?: return book
        val stamp = saved.lastReadAt ?: saved.updatedAt ?: return book
        val remoteTime = runCatching { Instant.parse(stamp) }.getOrNull()
            ?: runCatching { LocalDateTime.parse(stamp).atZone(ZoneId.systemDefault()).toInstant() }
                .getOrNull() ?: return book
        if (book.lastReadAt?.let { !remoteTime.isAfter(it) } == true) return book
        val progress = saved.toProgress()
        if (progress.chapterIndex == null && progress.chapterHref.isNullOrBlank() &&
            progress.chapterTitle.isNullOrBlank()
        ) return book
        return book.copy(progress = progress)
    }

    fun loadRemoteBook(bookId: Long, requestedVersionId: Long? = null) {
        viewModelScope.launch {
            structuredCacheNamespace = serverRepository.structuredCacheNamespace()
            readingStartedAtMillis = android.os.SystemClock.elapsedRealtime()
            bookmarkObservationJob?.cancel()
            highlightObservationJob?.cancel()
            _state.value = _state.value.copy(
                book = null,
                bookmarks = emptyList(),
                isLoading = true,
                errorMessage = null,
                isRemote = true,
                remoteBookId = bookId,
                remoteVersionId = null,
                remoteFormat = null,
                structuredChapterIds = emptyMap(),
                remoteProgress = null
            )
            observeOptions("cloud-" + bookId)
            epubFile = null
            launch {
                val cached = serverRepository.cachedReader(bookId)
                _state.update { it.copy(remoteTitle = cached.title) }
                val details = serverRepository.readerDetails(bookId).getOrNull()
                val title = details?.title?.takeIf { it.isNotBlank() } ?: cached.title
                _state.update { it.copy(remoteFavorite = details?.isFavorite ?: false, remoteTitle = title) }
            }
            try {
                val versions = serverRepository.readerVersions(bookId)
                val version = resolveReaderVersion(versions, requestedVersionId)
                _state.update { it.copy(remoteVersionId = version.id) }
                serverRepository.readerProgress(bookId, version.id).let { saved ->
                    val progress = saved.toProgress()
                    _state.update {
                        it.copy(
                            remoteVersionId = version.id,
                            remoteDuration = saved.readingTimeSeconds,
                            remoteProgress = progress,
                            scrollProgress = progress.percent
                        )
                    }
                }
                launch { loadCloudAnnotations(bookId) }
                _state.update { it.copy(remoteFormat = version.format.lowercase()) }
                val versionId = _state.value.remoteVersionId
                launch { serverRepository.recordBookOpen(bookId, versionId) }
                if (version.format.equals("structured", ignoreCase = true)) {
                    loadRemoteStructuredBook(bookId, versionId)
                    return@launch
                }
                val format = BookFormat.fromFileName("book.${version.format.lowercase()}")
                    ?: throw IllegalArgumentException("暂不支持该书籍格式")
                val cacheFile = File(appContext.cacheDir, "server-books/$structuredCacheNamespace/$bookId/${version.id}.${format.extension}")
                val downloaded = serverRepository.downloadBookContent(bookId, cacheFile, versionId)
                if (downloaded.isFailure && (downloaded.exceptionOrNull() !is java.io.IOException ||
                        !cacheFile.exists() || cacheFile.length() == 0L)
                ) {
                    throw downloaded.exceptionOrNull() ?: IllegalStateException("下载书籍失败")
                }
                loadRemoteFile(bookId, cacheFile, format)
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                val cachedPublication = if (e !is java.io.IOException || _state.value.remoteVersionId == null) null else withContext(Dispatchers.IO) {
                    structuredChapterCache.readManifest(
                        structuredCacheNamespace,
                        bookId,
                        _state.value.remoteVersionId
                    )
                }
                if (cachedPublication != null) {
                    _state.update {
                        it.copy(
                            remoteFormat = STRUCTURED_FORMAT,
                            remoteVersionId = cachedPublication.versionId
                        )
                    }
                    loadStructuredPublication(bookId, cachedPublication, allowWholeBookFallback = false)
                } else {
                    _state.value = _state.value.copy(isLoading = false, errorMessage = "加载失败：${e.message}")
                }
            }
        }
    }

    /**
     * 更新当前视图对应的章节索引（由滚动位置计算得出）
     */
    fun updateCurrentChapterIndex(index: Int) {
        updateReadingPosition(chapterIndex = index, lineIndex = 0, scrollOffset = 0)
    }

    /**
     * 更新当前视图对应的章节、章节内行号与像素偏移。
     */
    fun updateReadingPosition(
        chapterIndex: Int,
        lineIndex: Int,
        scrollOffset: Int,
        lines: Int = 1,
        atEnd: Boolean = false,
        progressUnit: Int = lineIndex
    ) {
        val state = _state.value
        val progress = ReaderProgressCalculator.chapterProgress(
            chapterIndex, state.chapters.size, progressUnit, lines, atEnd
        )
        val changed = chapterIndex != state.currentChapterIndex || lineIndex != state.currentLineIndex ||
            state.scrollProgress != progress
        if (!changed && state.currentScrollOffset == scrollOffset) return
        _state.update {
            it.copy(
                currentChapterIndex = chapterIndex,
                currentLineIndex = lineIndex.coerceAtLeast(0),
                currentScrollOffset = scrollOffset.coerceAtLeast(0),
                scrollProgress = progress
            )
        }
        if ((changed || scrollOffset != state.currentScrollOffset) && pendingSave?.isActive != true) {
            pendingSave = viewModelScope.launch {
                delay(1200)
                // 网络繁忙时只保留最新位置，避免累积等待中的逐行请求。
                saveLock.withLock {
                    pendingSave = null
                    try {
                        persistProgress(_state.value)
                    } catch (_: java.io.IOException) {
                        _state.update { it.copy(notice = "阅读进度暂未保存，请检查设备空间") }
                    }
                }
            }
        }
    }

    fun updateScrollProgress(percent: Float) {
        _state.update { it.copy(scrollProgress = percent) }
    }

    fun clearNotice() {
        _state.update { it.copy(notice = null) }
    }

    fun toggleFavorite() {
        val state = _state.value
        if (state.remoteBookId != null) {
            val favorite = state.remoteFavorite ?: return
            _state.update { it.copy(remoteFavorite = null) }
            viewModelScope.launch {
                serverRepository.toggleFavorite(state.remoteBookId)
                    .onSuccess { result ->
                        _state.update { it.copy(remoteFavorite = result.isFavorite ?: !favorite) }
                    }
                    .onFailure {
                        _state.update { it.copy(remoteFavorite = favorite, notice = "收藏更新失败，请重试") }
                    }
            }
            return
        }
        val book = _state.value.book ?: return
        viewModelScope.launch {
            val newFavorite = !book.favorite
            bookRepository.setFavorite(book.id, newFavorite)
            _state.update { it.copy(book = it.book?.copy(favorite = newFavorite)) }
        }
    }

    fun toggleBookmark() {
        val state = _state.value
        val existing = state.activeBookmark
        val remoteBookId = state.remoteBookId
        viewModelScope.launch {
            if (remoteBookId != null) {
                changeAnnotation(remoteBookId) {
                    if (existing != null) {
                        serverRepository.deleteBookmark(remoteBookId, existing.id)
                    } else {
                        val chapter = state.chapters.getOrNull(state.currentChapterIndex)
                        serverRepository.createBookmark(
                            remoteBookId, requireNotNull(state.remoteVersionId),
                            ReaderBookmark(
                                bookId = "server:" + remoteBookId,
                                chapterHref = chapter?.href,
                                chapterTitle = chapter?.title,
                                progress = state.scrollProgress,
                                chapterIndex = state.currentChapterIndex,
                                lineIndex = state.currentLineIndex,
                                scrollOffset = state.currentScrollOffset
                            )
                        )
                    }
                }
            } else {
                val book = state.book ?: return@launch
                val chapter = state.chapters.getOrNull(state.currentChapterIndex)
                if (existing != null) readerBookmarkRepository.remove(existing.id)
                else readerBookmarkRepository.add(ReaderBookmark(
                    bookId = book.id,
                    chapterHref = chapter?.href,
                    chapterTitle = chapter?.title,
                    progress = state.scrollProgress,
                    chapterIndex = state.currentChapterIndex,
                    lineIndex = state.currentLineIndex,
                    scrollOffset = state.currentScrollOffset
                ))
            }
        }
    }

    fun removeBookmark(bookmark: ReaderBookmark) {
        val remoteBookId = _state.value.remoteBookId
        viewModelScope.launch {
            if (remoteBookId != null) {
                changeAnnotation(remoteBookId) {
                    serverRepository.deleteBookmark(remoteBookId, bookmark.id)
                }
            } else readerBookmarkRepository.remove(bookmark.id)
        }
    }

    fun addHighlight(chapter: ReaderChapter, lineIndex: Int, text: String, note: String?, color: Long) {
        val state = _state.value
        val remoteBookId = state.remoteBookId
        val highlight = ReaderHighlight.create(
            bookId = remoteBookId?.let { "server:$it" } ?: state.book?.id ?: return,
            chapterHref = chapter.href,
            text = text,
            startOffset = 0,
            endOffset = text.length,
            note = note,
            chapterIndex = chapter.index,
            lineIndex = lineIndex,
            color = color
        )
        viewModelScope.launch {
            if (remoteBookId != null) {
                changeAnnotation(remoteBookId) {
                    serverRepository.createHighlight(remoteBookId, requireNotNull(state.remoteVersionId), highlight)
                }
            } else readerHighlightRepository.add(highlight)
        }
    }

    fun removeHighlight(highlight: ReaderHighlight) {
        val remoteBookId = _state.value.remoteBookId
        viewModelScope.launch {
            if (remoteBookId != null) {
                changeAnnotation(remoteBookId) {
                    serverRepository.deleteHighlight(remoteBookId, highlight.id)
                }
            } else readerHighlightRepository.remove(highlight.id)
        }
    }

    fun openBookmark(bookmark: ReaderBookmark, rememberOrigin: Boolean = true) {
        val targetIndex = ReaderAnchor.chapter(
            _state.value.chapters, bookmark.chapterHref, bookmark.chapterIndex
        ) ?: run {
            _state.update { it.copy(notice = "书签对应的章节已不可用") }
            return
        }
        val chapter = _state.value.chapters.getOrNull(targetIndex) ?: return
        if (rememberOrigin) rememberReadingPosition()
        val selectionRequestId = ++chapterSelectionRequestId

        viewModelScope.launch {
            val loaded = if (
                isStructuredChapterOnDemand(_state.value, targetIndex) &&
                chapter.content.isBlank() && chapter.imageUri.isNullOrBlank()
            ) {
                loadStructuredChapter(targetIndex) ?: run {
                    if (selectionRequestId == chapterSelectionRequestId) {
                        _state.update { it.copy(notice = "目标章节加载失败，请检查网络后重试") }
                    }
                    return@launch
                }
            } else if (
                epubFile != null &&
                chapter.content.isBlank() && chapter.imageUri.isNullOrBlank()
            ) {
                runCatching { ReadiumEpubReader(appContext).parseChapter(requireNotNull(epubFile), targetIndex) }.getOrNull()
                    ?: run {
                        if (selectionRequestId == chapterSelectionRequestId) {
                            _state.update { it.copy(notice = "目标章节加载失败，请重试") }
                        }
                        return@launch
                    }
            } else chapter
            if (selectionRequestId != chapterSelectionRequestId) return@launch
            val updatedChapters = _state.value.chapters.map { if (it.index == targetIndex) loaded else it }
            updateChapters {
                it.copy(
                    returnPositions = if (rememberOrigin) it.returnPositions else ReaderPositionHistory.consume(it.returnPositions, bookmark),
                    chapters = updatedChapters,
                    loadedChapters = listOf(loaded),
                    currentChapterIndex = targetIndex,
                    currentLineIndex = bookmark.lineIndex,
                    currentScrollOffset = bookmark.scrollOffset,
                    scrollProgress = bookmark.progress,
                    chapterWindowNavigation = ChapterWindowNavigation(System.nanoTime(), targetIndex, bookmark.lineIndex),
                    bookmarkNavigation = BookmarkNavigation(
                        requestId = System.nanoTime(),
                        chapterIndex = targetIndex,
                        lineIndex = bookmark.lineIndex,
                        scrollOffset = bookmark.scrollOffset
                    )
                )
            }
            if (isStructuredChapterOnDemand(_state.value, targetIndex)) {
                prefetchStructuredChapters(targetIndex)
            }
        }
    }

    suspend fun search(query: String): List<ReaderSearchMatch> {
        if (query.isBlank()) return emptyList()
        val state = _state.value
        if (state.structuredChapterIds.isNotEmpty() && state.remoteBookId != null &&
            state.remoteVersionId != null
        ) {
            if (query.length > 512) {
                _state.update { it.copy(notice = "结构化书籍搜索最多输入 512 个字符") }
                return emptyList()
            }
            val response = runCatching {
                serverRepository.searchStructured(state.remoteBookId, state.remoteVersionId, query)
            }.getOrNull()
            currentCoroutineContext().ensureActive()
            if (response != null) {
                val indices = state.structuredChapterIds.entries.associate { it.value to it.key }
                val matches = response.matches.mapNotNull { hit ->
                    indices[hit.chapterId]?.let { ReaderSearchMatch(it, hit.lineIndex) }
                }
                if (response.truncated) _state.update { it.copy(notice = "仅显示前 5000 个匹配段落") }
                if (matches.size != response.matches.size) {
                    _state.update { it.copy(notice = "目录已变化，请重新打开书籍") }
                }
                return matches
            }
        }
        val results = mutableListOf<ReaderSearchMatch>()
        var incomplete = false
        val file = epubFile
        val isTxt = state.book?.format == BookFormat.TXT || state.remoteFormat == "txt"
        withContext(Dispatchers.IO) {
            suspend fun scan(chapter: ReaderChapter) {
                currentCoroutineContext().ensureActive()
                results += ReaderSearchCatalog.find(listOf(chapter), query, state.settings, isTxt)
            }
            if (file != null && state.chapters.any { it.content.isBlank() }) {
                runCatching {
                    ReadiumEpubReader(appContext).scan(file, state.chapters, ::scan)
                }.onFailure {
                    currentCoroutineContext().ensureActive()
                    incomplete = true
                }
            } else {
                for (chapter in state.chapters) {
                    currentCoroutineContext().ensureActive()
                    val item = if (chapter.content.isBlank() &&
                        isStructuredChapterOnDemand(state, chapter.index)
                    ) loadStructuredChapter(chapter.index, cachedOnly = true) else chapter
                    if (item == null) incomplete = true else scan(item)
                }
            }
        }
        if (incomplete) _state.update { it.copy(notice = "部分章节不可用，仅显示本机可读取的搜索结果") }
        return results
    }

    fun openSearchMatch(match: ReaderSearchMatch) {
        val state = _state.value
        val chapter = state.chapters.getOrNull(match.chapterIndex) ?: return
        rememberReadingPosition()
        val selectionRequestId = ++chapterSelectionRequestId

        fun publish(loaded: ReaderChapter) {
            if (selectionRequestId != chapterSelectionRequestId) return
            updateChapters { current ->
                current.copy(
                    chapters = current.chapters.map { if (it.index == match.chapterIndex) loaded else it },
                    loadedChapters = listOf(loaded),
                    currentChapterIndex = match.chapterIndex,
                    currentLineIndex = match.lineIndex,
                    currentScrollOffset = 0,
                    scrollProgress = ReaderProgressCalculator.chapterProgress(match.chapterIndex, current.chapters.size),
                    bookmarkNavigation = BookmarkNavigation(
                        requestId = System.nanoTime(),
                        chapterIndex = match.chapterIndex,
                        lineIndex = match.lineIndex,
                        scrollOffset = 0
                    ),
                    chapterWindowNavigation = ChapterWindowNavigation(
                        requestId = System.nanoTime(),
                        chapterIndex = match.chapterIndex,
                        lineIndex = match.lineIndex
                    )
                )
            }
            saveProgress()
        }

        if (chapter.content.isBlank() && (epubFile != null ||
                isStructuredChapterOnDemand(state, match.chapterIndex))
        ) {
            viewModelScope.launch {
                val loaded = epubFile?.let { file ->
                    runCatching { ReadiumEpubReader(appContext).parseChapter(file, match.chapterIndex) }.getOrNull()
                } ?: loadStructuredChapter(match.chapterIndex)
                if (loaded != null) publish(loaded)
                else _state.update { it.copy(notice = "目标章节未能读取") }
            }
        } else {
            publish(chapter)
        }
    }

    private fun observeBookmarks(bookId: String) {
        bookmarkObservationJob?.cancel()
        bookmarkObservationJob = viewModelScope.launch {
            readerBookmarkRepository.observeForBook(bookId).collect { bookmarks ->
                _state.update { it.copy(bookmarks = bookmarks) }
            }
        }
    }

    private fun observeHighlights(bookId: String) {
        highlightObservationJob?.cancel()
        highlightObservationJob = viewModelScope.launch {
            readerHighlightRepository.observeForBook(bookId).collect { highlights ->
                _state.update { it.copy(highlights = highlights) }
            }
        }
    }

    private suspend fun changeAnnotation(bookId: Long, change: suspend () -> Unit) {
        try {
            change()
        } catch (error: Exception) {
            currentCoroutineContext().ensureActive()
            _state.update { it.copy(notice = "标注未能保存到本机，请重试") }
            return
        }
        loadCloudAnnotations(bookId, changed = true)
    }

    private suspend fun loadCloudAnnotations(bookId: Long, changed: Boolean = false) {
        val version = _state.value.remoteVersionId ?: return
        suspend fun display() {
            val (marks, notes) = serverRepository.annotations(bookId, version)
            _state.update { state ->
                state.copy(
                    bookmarks = marks.map { mark ->
                        mark.copy(chapterIndex = ReaderAnchor.chapter(state.chapters, mark.chapterHref, mark.chapterIndex)
                            ?: mark.chapterIndex)
                    },
                    highlights = notes
                )
            }
        }
        try {
            display()
            serverRepository.refreshAnnotations(bookId, structuredCacheNamespace)
            display()
        } catch (error: Exception) {
            currentCoroutineContext().ensureActive()
            val message = if (changed) "标注已保存到本机，联网后重试同步" else "未能刷新标注，显示本机记录"
            _state.update { it.copy(notice = message) }
        }
    }

    private fun rememberReadingPosition() {
        val current = _state.value
        val chapter = current.chapters.getOrNull(current.currentChapterIndex) ?: return
        val position = ReaderBookmark(
            bookId = current.book?.id ?: "server:${current.remoteBookId}",
            chapterHref = chapter.href,
            chapterTitle = chapter.title,
            progress = current.scrollProgress,
            chapterIndex = current.currentChapterIndex,
            lineIndex = current.currentLineIndex,
            scrollOffset = current.currentScrollOffset
        )
        _state.update {
            it.copy(returnPositions = ReaderPositionHistory.push(it.returnPositions, position))
        }
    }

    fun returnToReadingPosition() {
        val position = _state.value.returnPositions.lastOrNull() ?: return

        openBookmark(position, rememberOrigin = false)
    }

    fun selectChapter(index: Int) {
        if (_state.value.chapters.getOrNull(index) == null) return
        rememberReadingPosition()
        val chapters = _state.value.chapters
        val chapter = chapters.getOrNull(index) ?: return
        val selectionRequestId = ++chapterSelectionRequestId

        if (isStructuredChapterOnDemand(_state.value, index) &&
            chapter.content.isBlank() && chapter.imageUri.isNullOrBlank()
        ) {
            viewModelScope.launch {
                val loaded = loadStructuredChapter(index)
                if (selectionRequestId != chapterSelectionRequestId) return@launch
                if (loaded == null) {
                    _state.update { it.copy(notice = "章节加载失败，请检查网络后重试") }
                    return@launch
                }
                publishSelectedChapter(index, loaded)
                prefetchStructuredChapters(index)
            }
        } else if (epubFile != null && chapter.content.isBlank() && chapter.imageUri.isNullOrBlank()) {
            // 需要先从 Readium 加载这个章节
            viewModelScope.launch {
                val loaded = runCatching {
                    ReadiumEpubReader(appContext).parseChapter(requireNotNull(epubFile), index)
                }.getOrNull()
                if (selectionRequestId != chapterSelectionRequestId) return@launch
                if (loaded == null) return@launch
                // 更新 chapters 列表中这个章节的内容
                val updatedChapters = _state.value.chapters.map {
                    if (it.index == index) loaded else it
                }
                publishSelectedChapter(index, loaded, updatedChapters)
                prefetchNextEpubChapter(index)
            }
        } else {
            // 缓存命中和按需加载使用同一明确导航请求，重复点击当前章节也回到章首。
            publishSelectedChapter(index, chapter)
            prefetchNextEpubChapter(index)
            if (_state.value.remoteFormat == STRUCTURED_FORMAT) prefetchStructuredChapters(index)
        }
    }

    /**
     * 滚动到已加载内容底部时，追加下一章到 loadedChapters 尾部
     */
    fun appendNextChapter() {
        val state = _state.value
        if (state.isLoading) return
        val lastLoaded = state.loadedChapters.lastOrNull()
        val nextIndex = (lastLoaded?.index ?: state.currentChapterIndex) + 1
        if (nextIndex >= state.chapters.size) return
        val nextChapter = state.chapters[nextIndex]

        if (isStructuredChapterOnDemand(state, nextIndex) &&
            nextChapter.content.isBlank() && nextChapter.imageUri.isNullOrBlank()
        ) {
            if (!loadingChapterIndexes.add(nextIndex)) return
            viewModelScope.launch {
                val loaded = loadStructuredChapter(nextIndex)
                loadingChapterIndexes.remove(nextIndex)
                if (loaded == null) {
                    _state.update { it.copy(notice = "下一章加载失败，请检查网络后重试") }
                    return@launch
                }
                updateChapters {
                    it.copy(
                        chapters = it.chapters.map { item -> if (item.index == nextIndex) loaded else item },
                        loadedChapters = ReaderChapterWindow.append(it.loadedChapters, loaded),
                        errorMessage = null
                    )
                }
                prefetchStructuredChapters(nextIndex)
            }
        } else if (epubFile != null && nextChapter.content.isBlank() && nextChapter.imageUri.isNullOrBlank()) {
            if (!loadingChapterIndexes.add(nextIndex)) return
            viewModelScope.launch {
                val loaded = runCatching {
                    ReadiumEpubReader(appContext).parseChapter(requireNotNull(epubFile), nextIndex)
                }.getOrNull()
                loadingChapterIndexes.remove(nextIndex)
                if (loaded == null) return@launch
                val updatedChapters = _state.value.chapters.map {
                    if (it.index == nextIndex) loaded else it
                }
                updateChapters {
                    it.copy(
                        chapters = updatedChapters,
                        loadedChapters = ReaderChapterWindow.append(it.loadedChapters, loaded)
                    )
                }
            }
        } else {
            updateChapters {
                it.copy(
                    loadedChapters = ReaderChapterWindow.append(it.loadedChapters, nextChapter)
                )
            }
        }
    }

    /**
     * 滑动到已加载内容顶部时，在章节窗口前插入上一章。
     */
    fun prependPreviousChapter() {
        val state = _state.value
        if (state.isLoading) return
        val firstLoaded = state.loadedChapters.firstOrNull() ?: return
        val previousIndex = firstLoaded.index - 1
        if (previousIndex < 0) return
        val previousChapter = state.chapters.getOrNull(previousIndex) ?: return

        fun prepend(loaded: ReaderChapter) {
            updateChapters { current ->
                val window = ReaderChapterWindow.prepend(current.loadedChapters, loaded)
                if (window === current.loadedChapters) return@updateChapters current
                current.copy(
                    chapters = current.chapters.map {
                        if (it.index == previousIndex) loaded else it
                    },
                    loadedChapters = window,
                    chapterWindowNavigation = ChapterWindowNavigation(
                        requestId = System.nanoTime(),
                        chapterIndex = current.currentChapterIndex,
                        lineIndex = current.currentLineIndex
                    )
                )
            }
        }

        if (isStructuredChapterOnDemand(state, previousIndex) &&
            previousChapter.content.isBlank() && previousChapter.imageUri.isNullOrBlank()
        ) {
            if (!loadingChapterIndexes.add(previousIndex)) return
            viewModelScope.launch {
                val loaded = loadStructuredChapter(previousIndex)
                loadingChapterIndexes.remove(previousIndex)
                if (loaded == null) {
                    _state.update { it.copy(notice = "上一章加载失败，请检查网络后重试") }
                    return@launch
                }
                prepend(loaded)
                prefetchStructuredChapters(previousIndex)
            }
        } else if (epubFile != null &&
            previousChapter.content.isBlank() && previousChapter.imageUri.isNullOrBlank()
        ) {
            if (!loadingChapterIndexes.add(previousIndex)) return
            viewModelScope.launch {
                val loaded = runCatching {
                    ReadiumEpubReader(appContext).parseChapter(requireNotNull(epubFile), previousIndex)
                }.getOrNull()
                loadingChapterIndexes.remove(previousIndex)
                if (loaded != null) prepend(loaded)
            }
        } else {
            prepend(previousChapter)
        }
    }

    fun setReadingActive(active: Boolean) {
        if (readingActive == active) return
        readingActive = active
        if (active) {
            readingStartedAtMillis = android.os.SystemClock.elapsedRealtime()
        } else {
            saveProgress()
        }
    }

    fun saveProgress() = saveProgressThen {}

    fun saveProgressThen(afterSave: () -> Unit) {
        pendingSave?.cancel()
        pendingSave = null
        val now = android.os.SystemClock.elapsedRealtime()
        val elapsed = if (readingStartedAtMillis > 0) now - readingStartedAtMillis else 0L
        val seconds = elapsed / 1000
        readingStartedAtMillis = if (readingActive) now - elapsed % 1000 else 0L
        val snapshot = _state.value
        viewModelScope.launch {
            try {
                saveLock.withLock {
                    persistProgress(snapshot)
                    if (seconds > 0 && snapshot.hasReadableContent && !snapshot.isLoading) {
                        _state.update { current ->
                            current.copy(
                                remoteDuration = current.remoteDuration + seconds,
                                book = current.book?.let { it.copy(readingDurationSeconds = it.readingDurationSeconds + seconds) }
                            )
                        }
                        snapshot.book?.let { bookRepository.addReadingDuration(it.id, seconds) }
                        val remote = snapshot.remoteBookId ?: snapshot.book?.remoteBookId
                        if (remote != null) {
                            serverRepository.queueTime(remote, seconds, snapshot.remoteVersionId)
                        }
                    }
                }
                afterSave()
            } catch (error: java.io.IOException) {
                _state.update { it.copy(notice = "无法保存阅读位置，请检查设备空间后重试") }
            }
        }
    }

    fun setLayout(value: ReaderLayout) {
        changeSettings({ copy(layout = value) }) {
            readerSettingsStore.setLayout(value)
        }
    }

    fun openHighlight(highlight: ReaderHighlight) {
        val chapter = ReaderAnchor.chapter(_state.value.chapters, highlight.chapterHref, highlight.chapterIndex)
        if (chapter == null) {
            _state.update { it.copy(notice = "笔记对应的章节已不可用") }
            return
        }
        openSearchMatch(ReaderSearchMatch(chapter, highlight.lineIndex))
    }

    fun setFontScale(value: Float) {
        changeSettings({ copy(fontScale = value) }) {
            readerSettingsStore.setFontScale(value)
        }
    }


    fun setFontType(type: ReaderFontType) {
        changeSettings({ copy(fontType = type) }) {
            readerSettingsStore.setFontType(type)
        }
    }


    fun importFonts(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val results = withContext(Dispatchers.IO) { uris.map(::copyFontToPrivateStorage) }
            val imported = results.mapNotNull { it.getOrNull() }
            if (imported.isNotEmpty()) {
                val scoped = _state.value.isBookSpecific
                readerSettingsStore.addImportedFonts(imported, select = !scoped)
                if (scoped) selectImportedFont(imported.first())
            }
            val failedCount = results.count { it.isFailure }
            if (failedCount > 0) {
                _state.update {
                    it.copy(notice = "字体导入完成：成功 ${imported.size} 个，失败 $failedCount 个")
                }
            }
        }
    }

    fun selectImportedFont(font: ReaderImportedFont) {
        changeSettings({
            copy(fontType = ReaderFontType.CUSTOM, customFontName = font.name, customFontPath = font.path)
        }) { readerSettingsStore.setCustomFont(font.name, font.path) }
    }

    fun setLineHeight(value: Float) {
        changeSettings({ copy(lineHeight = value) }) {
            readerSettingsStore.setLineHeight(value)
        }
    }


    private var appearanceSync: Job? = null

    fun setTheme(theme: ReaderTheme) = setAppearance(theme, ReadingBackdrop().withTouchFrom(_state.value.settings.backdrop))

    fun setAppearance(theme: ReaderTheme, backdrop: ReadingBackdrop) {
        changeSettings({ copy(theme = theme, backdrop = backdrop) }) {
            readerSettingsStore.setAppearance(theme, backdrop)
            appearanceSync?.cancel()
            appearanceSync = viewModelScope.launch {
                delay(350)
                readerSettingsStore.syncAppearance()
            }
        }
    }

    fun setBackdrop(value: ReadingBackdrop) = setAppearance(_state.value.settings.theme, value)

    fun photoUri(token: String) = readerSettingsStore.localPhoto(token)

    fun choosePhoto(uri: Uri) {
        viewModelScope.launch {
            val token = UUID.randomUUID().toString().replace("-", "")
            try {
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                readerSettingsStore.registerPhoto(token, uri.toString())
                setBackdrop(_state.value.settings.backdrop.copy(scene = null, photoId = token, opacity = 44))
            } catch (_: SecurityException) {
                _state.update { it.copy(notice = "无法保留图片读取权限，请重新选择本地图片") }
            }
        }
    }

    fun saveTheme(name: String, includeType: Boolean, includeTurn: Boolean) {
        val settings = _state.value.settings
        viewModelScope.launch {
            val prefs = readerSettingsStore.pageEffectPreferences
            val effects = if (!includeTurn) emptyList() else when (settings.pageTurnMode) {
                PageTurnMode.RIPPLE -> prefs.options.first().let { listOf(it.count, it.speedPercent) }
                PageTurnMode.MIST -> prefs.mistOptions.first().let {
                    listOf(it.density, it.speedPercent, it.layers, it.drift)
                }
                PageTurnMode.INK -> prefs.inkOptions.first().let { ink -> InkSetting.entries.map { ink[it] } }
                else -> emptyList()
            }
            val id = UUID.randomUUID().toString().replace("-", "")
            val theme = SavedReaderTheme(id, name.trim(), settings, includeType, includeTurn, effects)
            readerSettingsStore.editTheme(id, theme)
        }
    }

    fun deleteTheme(theme: SavedReaderTheme) {
        viewModelScope.launch { readerSettingsStore.editTheme(theme.id, null) }
    }

    fun applyTheme(theme: SavedReaderTheme) {
        val current = _state.value
        val merged = theme.applyTo(current.settings)
        if (current.isBookSpecific) {
            saveOptions(merged)
        } else {
            setAppearance(merged.theme, merged.backdrop)
            if (theme.includeType) viewModelScope.launch { readerSettingsStore.applyTypography(merged) }
            if (theme.includeTurn) setPageTurnMode(merged.pageTurnMode)
        }
        val values = theme.effects
        if (theme.includeTurn && values.isNotEmpty()) viewModelScope.launch {
            val prefs = readerSettingsStore.pageEffectPreferences
            when (merged.pageTurnMode) {
                PageTurnMode.RIPPLE -> prefs.update(count = values[0], speedPercent = values[1])
                PageTurnMode.MIST -> prefs.update(
                    mistDensity = values[0], mistSpeed = values[1], mistLayers = values[2], mistDrift = values[3]
                )
                PageTurnMode.INK -> prefs.applyInk(values)
                else -> Unit
            }
        }
    }

    fun setParagraphSpacing(spacing: ParagraphSpacing) {
        changeSettings({ copy(paragraphSpacing = spacing) }) {
            readerSettingsStore.setParagraphSpacing(spacing)
        }
    }


    fun setTextAlignment(alignment: TextAlignment) {
        changeSettings({ copy(textAlignment = alignment) }) {
            readerSettingsStore.setTextAlignment(alignment)
        }
    }


    fun setPageTurnMode(mode: PageTurnMode) {
        changeSettings({ copy(pageTurnMode = mode) }) {
            readerSettingsStore.setPageTurnMode(mode)
        }
    }


    fun setAutoBrightness(enabled: Boolean) {
        changeSettings({ copy(autoBrightness = enabled) }) {
            readerSettingsStore.setAutoBrightness(enabled)
        }
    }


    fun setBrightness(value: Float) {
        changeSettings({ copy(brightness = value) }) {
            readerSettingsStore.setBrightness(value)
        }
    }


    fun setOrientationMode(mode: ReaderOrientationMode) {
        changeSettings({ copy(orientationMode = mode) }) {
            readerSettingsStore.setOrientationMode(mode)
        }
    }


    fun setAutoPageIntervalSeconds(seconds: Int) {
        changeSettings({ copy(autoPageIntervalSeconds = seconds) }) {
            readerSettingsStore.setAutoPageIntervalSeconds(seconds)
        }
    }


    fun setAutoScrollSpeed(speed: ReaderAutoScrollSpeed) {
        changeSettings({ copy(autoScrollSpeed = speed) }) {
            readerSettingsStore.setAutoScrollSpeed(speed)
        }
    }


    fun setScreenAlwaysOn(enabled: Boolean) {
        changeSettings({ copy(screenAlwaysOn = enabled) }) {
            readerSettingsStore.setScreenAlwaysOn(enabled)
        }
    }


    fun setCompressTxtBlankLines(enabled: Boolean) {
        changeSettings({ copy(compressTxtBlankLines = enabled) }) {
            readerSettingsStore.setCompressTxtBlankLines(enabled)
        }
    }

    fun setMergeTxtShortLines(enabled: Boolean) {
        changeSettings({ copy(mergeTxtShortLines = enabled) }) {
            readerSettingsStore.setMergeTxtShortLines(enabled)
        }
    }

    fun setIndentTxtParagraphs(enabled: Boolean) {
        changeSettings({ copy(indentTxtParagraphs = enabled) }) {
            readerSettingsStore.setIndentTxtParagraphs(enabled)
        }
    }


    fun setContentsStyle(style: ReaderContentsStyle) {
        changeSettings({ copy(contentsStyle = style) }) {
            readerSettingsStore.setContentsStyle(style)
        }
    }


    fun setShowContentsProgress(show: Boolean) {
        changeSettings({ copy(showContentsProgress = show) }) {
            readerSettingsStore.setShowContentsProgress(show)
        }
    }


    fun setBookSpecific(bookSpecific: Boolean) {
        if (_state.value.isBookSpecific == bookSpecific) return
        saveOptions(if (bookSpecific) _state.value.settings else null)
    }

    fun resetSettings() {
        val defaults = ReaderSettings()
        if (_state.value.isBookSpecific) return saveOptions(defaults)
        viewModelScope.launch { readerSettingsStore.setLayout(defaults.layout) }
        viewModelScope.launch {
            readerSettingsStore.setFontScale(defaults.fontScale)
            readerSettingsStore.setFontType(defaults.fontType)
            readerSettingsStore.setLineHeight(defaults.lineHeight)
            readerSettingsStore.setTheme(defaults.theme)
            readerSettingsStore.setParagraphSpacing(defaults.paragraphSpacing)
            readerSettingsStore.setTextAlignment(defaults.textAlignment)
            readerSettingsStore.setPageTurnMode(defaults.pageTurnMode)
            readerSettingsStore.setAutoBrightness(defaults.autoBrightness)
            readerSettingsStore.setBrightness(defaults.brightness)
            readerSettingsStore.setOrientationMode(defaults.orientationMode)
            readerSettingsStore.setAutoPageIntervalSeconds(defaults.autoPageIntervalSeconds)
            readerSettingsStore.setAutoScrollSpeed(defaults.autoScrollSpeed)
            readerSettingsStore.setScreenAlwaysOn(defaults.screenAlwaysOn)
            readerSettingsStore.setCompressTxtBlankLines(defaults.compressTxtBlankLines)
            readerSettingsStore.setMergeTxtShortLines(defaults.mergeTxtShortLines)
            readerSettingsStore.setIndentTxtParagraphs(defaults.indentTxtParagraphs)
            readerSettingsStore.setContentsStyle(defaults.contentsStyle)
            readerSettingsStore.setShowContentsProgress(defaults.showContentsProgress)
        }
    }

    private fun readTxtFile(file: File): String {
        return TextFileDecoder.decode(file.readBytes())
    }

    private fun copyFontToPrivateStorage(uri: Uri): Result<ReaderImportedFont> {
        return runCatching {
            val displayName = fontDisplayName(uri)
            require(ReaderFontCatalog.isSupportedFontFile(displayName)) {
                "请选择 .ttf 或 .otf 字体文件"
            }
            val extension = displayName.substringAfterLast('.', "ttf").lowercase()
            val targetDir = File(appContext.filesDir, "reader_fonts").apply { mkdirs() }
            val target = File(targetDir, "${UUID.randomUUID()}.$extension")
            appContext.contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "无法读取字体文件" }
                target.outputStream().use { output -> input.copyTo(output) }
            }
            ReaderImportedFont(
                name = displayName.substringBeforeLast('.').ifBlank { "本地导入字体" },
                path = target.absolutePath
            )
        }
    }

    private fun fontDisplayName(uri: Uri): String {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) {
                return cursor.getString(index)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "imported-font.ttf"
    }

    private suspend fun persistProgress(state: ReaderUiState) {
        // 正文或进度尚未成功加载时，不能用空位置覆盖服务端已有进度。
        if (state.isLoading || !state.hasReadableContent) return
        if (state.isRemote && state.remoteVersionId == null) return
        val percent = state.scrollProgress
        val chapter = state.chapters.getOrNull(state.currentChapterIndex)
        state.book?.let { book ->
            bookRepository.updateProgress(
                bookId = book.id,
                chapterHref = chapter?.href,
                chapterTitle = chapter?.title,
                percent = percent,
                chapterIndex = state.currentChapterIndex,
                lineIndex = state.currentLineIndex,
                scrollOffset = state.currentScrollOffset
            )
        }
        val linkedRemoteBookId = state.remoteBookId ?: state.book?.remoteBookId
        if (linkedRemoteBookId != null) {
            val chapterProgress = ((percent * state.chapters.size - state.currentChapterIndex) * 100)
                .toInt().coerceIn(0, 100)
            serverRepository.queueReadingProgress(
                bookId = linkedRemoteBookId,
                versionId = state.remoteVersionId,
                chapter = chapter?.href,
                chapterTitle = chapter?.title,
                chapterProgress = chapterProgress,
                totalProgress = (percent * 100).toInt(),
                locator = encodeRemoteLocator(state)
            )
        }
    }

    private fun applyContent(text: String) {
        val chapters = TextChapterParser.parse(text)
        applyChapters(chapters, fallbackText = text)
    }

    private suspend fun readEpub(file: File, progress: ReadingProgress?): EpubBookContent {
        val parsed = withContext(Dispatchers.IO) {
            runCatching { ReadiumEpubReader(appContext).parse(file, progress) }.getOrNull()
        }
        if (parsed != null && parsed.chapters.any { it.content.isNotBlank() || !it.imageUri.isNullOrBlank() }) {
            epubFile = file
            return parsed
        }
        // 全文解析使用另一套章节索引，不能再用 Readium 的章节号补载。
        epubFile = null
        return withContext(Dispatchers.IO) {
            runCatching { EpubContentParser.parse(file.readBytes()) }.getOrNull() ?: parsed ?: EpubBookContent()
        }
    }

    private suspend fun loadRemoteFile(bookId: Long, file: File, format: BookFormat) {
        val preferredHref = _state.value.remoteProgress?.chapterHref
        when (format) {
            BookFormat.EPUB -> {
                val epub = readEpub(file, _state.value.remoteProgress)
                applyChapters(epub.chapters, epub.fullText.takeIf { epub.chapters.isEmpty() })
            }
            BookFormat.PDF -> _state.update {
                it.copy(isLoading = false, errorMessage = "PDF 阅读器正在开发中，当前支持 EPUB、TXT、MOBI、AZW3、Markdown 和 HTML")
            }
            BookFormat.MARKDOWN,
            BookFormat.MOBI,
            BookFormat.AZW3 -> {
                val loader = contentLoaderRegistry.loaderFor(format)
                val result = loader?.load(
                    BookContentRequest(
                        bookId = "remote-$bookId-${_state.value.remoteVersionId}",
                        file = file,
                        format = format,
                        preferredChapterHref = preferredHref,
                        cacheDirectory = bookRepository.parsedBookDirectory("remote-$bookId-${_state.value.remoteVersionId}")
                    )
                ) ?: BookContentResult.Failure(BookContentError.UnsupportedVariant)
                when (result) {
                    is BookContentResult.Success -> applyChapters(result.content.chapters, fallbackText = null)
                    is BookContentResult.Failure -> _state.update {
                        it.copy(isLoading = false, errorMessage = BookContentErrorText.forError(result.error))
                    }
                }
            }
            BookFormat.TXT,
            BookFormat.HTML,
            BookFormat.HTM -> {
                val text = withContext(Dispatchers.IO) { readTxtFile(file) }
                val chapters = withContext(Dispatchers.Default) { TextChapterParser.parse(text) }
                applyChapters(chapters, fallbackText = text)
            }
        }
    }

    private suspend fun loadRemoteStructuredBook(bookId: Long, versionId: Long?) {
        val response = serverRepository.getStructuredManifest(bookId, versionId)
        if (response.isFailure && response.exceptionOrNull() !is java.io.IOException) {
            val status = (response.exceptionOrNull() as? retrofit2.HttpException)?.code()
            if (status == 401 || status == 403) response.getOrThrow()
        }
        val manifest = response.getOrNull()
        val manifestLinks = manifest?.readingOrder.orEmpty()
        val networkEntries = manifestLinks.mapNotNull { link ->
            link.chapterId()?.let { chapterId ->
                CachedStructuredChapter(
                    chapterId = chapterId,
                    key = link.properties.chapterKey,
                    title = link.title
                )
            }
        }
        val networkVersionId = manifestLinks.firstNotNullOfOrNull { it.versionId() } ?: versionId
        val networkPublication = networkVersionId?.let { resolvedVersionId ->
            CachedStructuredManifest(resolvedVersionId, networkEntries)
                .takeIf { networkEntries.isNotEmpty() && networkEntries.size == manifestLinks.size }
        }
        if (networkPublication != null) {
            withContext(Dispatchers.IO) {
                structuredChapterCache.writeManifest(
                    structuredCacheNamespace,
                    bookId,
                    networkPublication,
                    markActive = true
                )
            }
        }
        val publication = networkPublication ?: withContext(Dispatchers.IO) {
            structuredChapterCache.readManifest(structuredCacheNamespace, bookId, versionId)
        }
        if (publication == null) {
            loadRemoteStructuredBookFallback(bookId, versionId)
            return
        }
        loadStructuredPublication(bookId, publication, allowWholeBookFallback = true)
    }

    private suspend fun loadStructuredPublication(
        bookId: Long,
        publication: CachedStructuredManifest,
        allowWholeBookFallback: Boolean
    ) {
        val chapters = publication.chapters.mapIndexed { index, entry ->
            val chapterKey = entry.key.ifBlank { "chapter-$index" }
            ReaderChapter(
                index = index,
                title = entry.title.ifBlank { "第 ${index + 1} 章" },
                href = "structured:$chapterKey",
                content = ""
            )
        }
        val chapterIds = publication.chapters.mapIndexed { index, entry -> index to entry.chapterId }.toMap()
        val progress = _state.value.remoteProgress
        val preferredIndex = ReaderChapterSelection.selectInitialIndex(
            chapters = chapters,
            preferredHref = progress?.chapterHref,
            preferredIndex = progress?.chapterIndex,
            preferredTitle = progress?.chapterTitle?.ifBlank { null } ?: progress?.chapterHref,
            contentPending = true
        )

        _state.update {
            it.copy(
                chapters = chapters,
                loadedChapters = emptyList(),
                structuredChapterIds = chapterIds,
                remoteVersionId = publication.versionId,
                currentChapterIndex = preferredIndex
            )
        }
        val loaded = loadStructuredChapter(preferredIndex)
        if (loaded == null) {
            if (allowWholeBookFallback) {
                loadRemoteStructuredBookFallback(bookId, publication.versionId)
            } else {
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "当前章节尚未缓存，请联网后重试"
                    )
                }
            }
            return
        }
        val updatedChapters = chapters.map { if (it.index == preferredIndex) loaded else it }
        val restorePosition = progress?.chapterIndex == preferredIndex || progress?.chapterHref == loaded.href
        _state.update {
            it.copy(
                chapters = updatedChapters,
                loadedChapters = listOf(loaded),
                currentChapterIndex = preferredIndex,
                currentLineIndex = if (restorePosition) progress?.lineIndex ?: 0 else 0,
                currentScrollOffset = if (restorePosition) progress?.scrollOffset ?: 0 else 0,
                scrollProgress = progress?.percent ?: 0f,
                isLoading = false,
                errorMessage = null
            )
        }
        prefetchStructuredChapters(preferredIndex)
    }

    private suspend fun loadRemoteStructuredBookFallback(bookId: Long, versionId: Long?) {
        val response = serverRepository.getProcessedContent(bookId, versionId).getOrThrow()
        val chapters = response.structuredChapters().mapIndexed { index, info ->
            ReaderChapter(
                index = index,
                title = info.title,
                href = "structured:${info.key}",
                content = response.text.substring(info.startIndex, info.endIndex)
                    .removePrefix(info.title)
                    .trim()
            )
        }
        _state.update { it.copy(structuredChapterIds = emptyMap()) }
        applyChapters(chapters, response.text)
    }

    private suspend fun loadStructuredChapter(index: Int, cachedOnly: Boolean = false): ReaderChapter? {
        val state = _state.value
        val bookId = state.remoteBookId ?: return null
        val versionId = state.remoteVersionId ?: return null
        val chapterId = state.structuredChapterIds[index] ?: return null
        val placeholder = state.chapters.getOrNull(index) ?: return null
        val cachedContent = withContext(Dispatchers.IO) {
            structuredChapterCache.readChapter(
                structuredCacheNamespace,
                bookId,
                versionId,
                chapterId
            )
        }
        if (cachedContent != null) return placeholder.copy(content = cachedContent)
        if (cachedOnly) return null

        val response = serverRepository.getStructuredChapter(bookId, chapterId, versionId)
            .getOrNull() ?: return null
        val content = response.content.replace("\r\n", "\n").replace('\r', '\n').trim()
        withContext(Dispatchers.IO) {
            structuredChapterCache.writeChapter(
                structuredCacheNamespace,
                bookId,
                versionId,
                chapterId,
                content
            )
        }
        return placeholder.copy(
            title = response.title.ifBlank { placeholder.title },
            href = "structured:${response.key.ifBlank { placeholder.href.removePrefix("structured:") }}",
            content = content
        )
    }

    private fun isStructuredChapterOnDemand(state: ReaderUiState, index: Int): Boolean =
        state.remoteFormat == STRUCTURED_FORMAT && state.structuredChapterIds.containsKey(index)

    private fun publishSelectedChapter(
        index: Int,
        loaded: ReaderChapter,
        chapters: List<ReaderChapter> = _state.value.chapters.map {
            if (it.index == index) loaded else it
        }
    ) {
        updateChapters {
            it.copy(
                chapters = chapters,
                loadedChapters = listOf(loaded),
                currentChapterIndex = index,
                currentLineIndex = 0,
                currentScrollOffset = 0,
                scrollProgress = ReaderProgressCalculator.chapterProgress(index, chapters.size),
                bookmarkNavigation = null,
                chapterWindowNavigation = ChapterWindowNavigation(
                    requestId = System.nanoTime(),
                    chapterIndex = index,
                    lineIndex = 0
                ),
                errorMessage = null
            )
        }
        saveProgress()
    }

    private fun prefetchStructuredChapters(aroundIndex: Int) {
        if (_state.value.remoteFormat != STRUCTURED_FORMAT || _state.value.structuredChapterIds.isEmpty()) return
        listOf(aroundIndex - 1, aroundIndex + 1).forEach { index ->
            val state = _state.value
            val chapter = state.chapters.getOrNull(index) ?: return@forEach
            if (chapter.content.isNotBlank() || !chapter.imageUri.isNullOrBlank()) return@forEach
            if (!prefetching.add(index)) return@forEach
            viewModelScope.launch {
                val loaded = loadStructuredChapter(index)
                if (loaded != null) {
                    updateChapters { current ->
                        current.copy(chapters = current.chapters.map {
                            if (it.index == index) loaded else it
                        })
                    }
                }
                prefetching.remove(index)
            }
        }
    }

    private data class RemoteLocator(
        val chapterIndex: Int?,
        val lineIndex: Int?,
        val scrollOffset: Int
    )

    private fun decodeRemoteLocator(value: String): RemoteLocator? = runCatching {
        val json = JSONObject(value)
        RemoteLocator(
            chapterIndex = json.optInt("chapterIndex").takeIf { json.has("chapterIndex") },
            lineIndex = json.optInt("lineIndex").takeIf { json.has("lineIndex") },
            scrollOffset = json.optInt("characterOffset", -1).takeIf { it >= 0 }
                ?.let(ReaderAnchor::character) ?: json.optInt("scrollOffset", 0).coerceAtLeast(0)
        )
    }.getOrNull()

    private fun encodeRemoteLocator(state: ReaderUiState): String = JSONObject()
        .put("type", "aibook-android")
        .put("chapterIndex", state.currentChapterIndex)
        .put("lineIndex", state.currentLineIndex)
        .put("scrollOffset", ReaderAnchor.pixels(state.currentScrollOffset))
        .put("characterOffset", ReaderAnchor.index(state.currentScrollOffset))
        .toString()

    private fun applyChapters(chapters: List<ReaderChapter>, fallbackText: String?) {
        val activeProgress = if (_state.value.remoteBookId != null) {
            _state.value.remoteProgress ?: _state.value.book?.progress
        } else {
            _state.value.book?.progress
        }
        if (chapters.isEmpty()) {
            val loaded = fallbackText?.takeIf { it.isNotBlank() }?.let { text ->
                listOf(ReaderChapter(0, "正文", "fallback", text))
            } ?: emptyList()
            _state.value = _state.value.copy(
                loadedChapters = loaded,
                chapters = loaded,
                currentChapterIndex = 0,
                currentLineIndex = activeProgress?.lineIndex ?: 0,
                currentScrollOffset = activeProgress?.scrollOffset ?: 0,
                scrollProgress = activeProgress?.percent ?: 0f,
                isLoading = false,
                errorMessage = if (loaded.isEmpty()) "未解析到可阅读内容" else null
            )
            return
        }
        val savedProgress = activeProgress
        val initialIndex = ReaderChapterSelection.selectInitialIndex(
            chapters = chapters,
            preferredHref = savedProgress?.chapterHref,
            preferredIndex = savedProgress?.chapterIndex,
            preferredTitle = if (_state.value.isRemote || _state.value.book?.remoteBookId != null) {
                savedProgress?.chapterTitle?.ifBlank { null } ?: savedProgress?.chapterHref
            } else null
        )
        val chapter = chapters.getOrNull(initialIndex)
        val restoredLineIndex = savedProgress
            ?.takeIf { it.chapterIndex == initialIndex || it.chapterHref == chapter?.href }
            ?.lineIndex
            ?: 0
        val restoredScrollOffset = savedProgress
            ?.takeIf { it.chapterIndex == initialIndex || it.chapterHref == chapter?.href }
            ?.scrollOffset
            ?: 0

        _state.value = _state.value.copy(
            loadedChapters = listOfNotNull(chapter),
            chapters = chapters,
            currentChapterIndex = initialIndex,
            currentLineIndex = restoredLineIndex,
            currentScrollOffset = restoredScrollOffset,
            scrollProgress = savedProgress?.percent ?: 0f,
            isLoading = false
        )
    }

    private fun prefetchNextEpubChapter(afterIndex: Int) {
        val state = _state.value
        if (epubFile == null) return
        val nextIndex = afterIndex + 1
        val nextChapter = state.chapters.getOrNull(nextIndex) ?: return
        if (nextChapter.content.isNotBlank() || !nextChapter.imageUri.isNullOrBlank()) return
        if (!prefetching.add(nextIndex)) return

        viewModelScope.launch {
            val loadedChapter = runCatching {
                ReadiumEpubReader(appContext).parseChapter(requireNotNull(epubFile), nextIndex)
            }.getOrNull()
            if (loadedChapter != null) {
                val updatedChapters = _state.value.chapters.map {
                    if (it.index == nextIndex) loadedChapter else it
                }
                updateChapters { it.copy(chapters = updatedChapters) }
            }
            prefetching.remove(nextIndex)
        }
    }

    companion object {
        private const val STRUCTURED_FORMAT = "structured"

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as Application
                val locator = ServiceLocator.get(app)
                ReaderViewModel(
                    app,
                    locator.bookRepository,
                    locator.readerSettingsStore,
                    locator.serverRepository,
                    locator.readerBookmarkRepository,
                    locator.readerHighlightRepository,
                    locator.bookContentLoaderRegistry
                )
            }
        }
    }
}
