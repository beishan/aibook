package com.aibook.android.feature.shelf

import android.app.Application
import android.content.SharedPreferences
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aibook.android.core.data.repository.BookRepository
import com.aibook.android.core.data.repository.ServerRepository
import com.aibook.android.core.data.repository.ImportResult
import com.aibook.android.core.model.BookFormat
import com.aibook.android.core.model.LocalBook
import com.aibook.android.core.model.ShelfFolder
import com.aibook.android.core.model.ShelfFolderCatalog
import com.aibook.android.core.model.ShelfFolderSelection
import com.aibook.android.core.model.ShelfBookSorter
import com.aibook.android.core.model.ShelfSortOption
import com.aibook.android.di.ServiceLocator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

data class ShelfUiState(
    val books: List<LocalBook> = emptyList(),
    val visibleBooks: List<LocalBook> = emptyList(),
    val remoteBooks: List<LocalBook> = emptyList(),
    val folders: List<ShelfFolder> = emptyList(),
    val folderSelection: ShelfFolderSelection = ShelfFolderSelection.All,
    val folderCounts: Map<String, Int> = emptyMap(),
    val query: String = "",
    val importMessage: String = "支持 EPUB、TXT、PDF、MOBI、AZW3、Markdown、HTML",
    val isLoading: Boolean = false,
    val sortOption: ShelfSortOption = ShelfSortOption.RECENT_READ,
    val managementMode: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val pinnedKeys: List<String> = emptyList(),
    val pinMessage: String? = null
) {
    val filteredBooks: List<LocalBook>
        get() {
            val downloadedRemoteIds = books.mapNotNull { it.remoteBookId }.toSet()
            val remoteReadTimes = remoteBooks.associate { it.remoteBookId to it.lastReadAt }
            val matchingRemote = when (folderSelection) {
                ShelfFolderSelection.All -> remoteBooks
                ShelfFolderSelection.Favorites -> remoteBooks.filter { it.favorite }
                ShelfFolderSelection.Unfiled,
                is ShelfFolderSelection.Folder -> emptyList()
            }.filter { it.remoteBookId !in downloadedRemoteIds }.filter {
                query.isBlank() || it.title.contains(query, true) || it.author?.contains(query, true) == true
            }
            val promotedLocalBooks = ShelfFolderCatalog.filterBooks(books, folderSelection).filter {
                val remoteReadAt = remoteReadTimes[it.remoteBookId]
                val recentlyReadOnServer = sortOption == ShelfSortOption.RECENT_READ &&
                    compareValues(remoteReadAt, it.lastReadAt) > 0
                (it.shelfPinKey() in pinnedKeys || recentlyReadOnServer) &&
                    (query.isBlank() || it.title.contains(query, true) || it.author?.contains(query, true) == true)
            }
            val combinedBooks = (visibleBooks + promotedLocalBooks + matchingRemote).distinctBy { it.id }.map { book ->
                val remoteReadAt = remoteReadTimes[book.remoteBookId]
                if (compareValues(remoteReadAt, book.lastReadAt) > 0) {
                    book.copy(lastReadAt = remoteReadAt)
                } else {
                    book
                }
            }
            return orderPinned(ShelfBookSorter.sort(combinedBooks, sortOption))

        }

    val hasMore: Boolean
        get() = visibleBooks.size < ShelfFolderCatalog.filterBooks(books, folderSelection).count {
            query.isBlank() || it.title.contains(query, true) || it.author?.contains(query, true) == true
        }

    val selectedBooks: List<LocalBook>
        get() = (books + remoteBooks).filter { it.id in selectedIds }

    fun isPinned(book: LocalBook): Boolean = book.shelfPinKey() in pinnedKeys

    fun orderPinned(books: List<LocalBook>): List<LocalBook> {
        val rank = pinnedKeys.withIndex().associate { it.value to it.index }
        return books.sortedBy { rank[it.shelfPinKey()] ?: Int.MAX_VALUE }
    }
}

private fun LocalBook.shelfPinKey(): String = remoteBookId?.let { "server:$it" }
    ?: sha256?.lowercase()?.takeIf { it.matches(Regex("[a-f0-9]{64}")) }?.let { "sha:$it" }
    ?: "local:$id"

private data class ShelfControlState(
    val query: String,
    val importMessage: String,
    val isLoading: Boolean,
    val sortOption: ShelfSortOption,
    val managementMode: Boolean,
    val folderSelection: ShelfFolderSelection
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ShelfViewModel(
    private val bookRepository: BookRepository,
    private val serverRepository: ServerRepository,
    private val savedStateHandle: SavedStateHandle,
    private val pinPreferences: SharedPreferences
) : ViewModel() {

    private val _query = MutableStateFlow(savedStateHandle["shelf.query"] ?: "")
    private val _importMessage = MutableStateFlow("支持 EPUB、TXT、PDF、MOBI、AZW3、Markdown、HTML")
    private val _isLoading = MutableStateFlow(false)
    private val _sortOption = MutableStateFlow(ShelfSortOption.RECENT_READ)
    private val _managementMode = MutableStateFlow(false)
    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())
    private val _folderSelection = MutableStateFlow<ShelfFolderSelection>(ShelfFolderSelection.All)
    private val _pageLimit = MutableStateFlow(40)
    private val _remoteBooks = MutableStateFlow<List<LocalBook>>(emptyList())
    private val pinnedKeys = MutableStateFlow<List<String>>(emptyList())
    private val pinMessage = MutableStateFlow<String?>(null)
    private val pinMutex = Mutex()
    private val account = combine(serverRepository.isLoggedIn, serverRepository.serverUrl, serverRepository.username) {
        loggedIn, url, username -> if (loggedIn) "$url/$username" else null
    }.distinctUntilChanged()

    init {
        viewModelScope.launch {
            account.collectLatest { identity ->
                pinnedKeys.value = if (identity == null) guestPins() else emptyList()
                pinMessage.value = null
                if (identity != null) refreshPins()
            }
        }
    }

    private fun guestPins(): List<String> =
        pinPreferences.getString("guest_shelf_pins", "").orEmpty().split(',').filter(String::isNotBlank)

    private suspend fun refreshPins() {
        pinMutex.withLock {
            val identity = account.first()
            if (identity == null) {
                pinnedKeys.value = guestPins()
            } else {
                val result = serverRepository.getShelfPins()
                if (account.first() == identity) result.onSuccess { pinnedKeys.value = it }
            }
        }
    }

    fun reloadPins() {
        viewModelScope.launch { refreshPins() }
    }

    fun setSelectedPinned(pinned: Boolean) {
        val keys = uiState.value.selectedBooks.map { it.shelfPinKey() }.distinct()
        if (keys.isEmpty()) return
        viewModelScope.launch {
            pinMutex.withLock {
                val identity = account.first()
                val result = if (identity == null) {
                    val previous = guestPins()
                    val next = if (pinned) (keys + previous).distinct() else previous - keys.toSet()
                    pinPreferences.edit().putString("guest_shelf_pins", next.joinToString(",")).apply()
                    Result.success(next)
                } else {
                    serverRepository.changeShelfPins(keys, pinned)
                }
                if (account.first() != identity) return@withLock
                result.onSuccess {
                    pinnedKeys.value = it
                    pinMessage.value = null
                    setManagementMode(false)
                }.onFailure { pinMessage.value = "置顶更新失败，请检查云端连接后重试" }
            }
        }
    }

    private val baseControls = combine(
        _query,
        _importMessage,
        _isLoading,
        _sortOption,
        _managementMode,
    ) { query, message, loading, sortOption, managementMode ->
        ShelfControlState(
            query = query,
            importMessage = message,
            isLoading = loading,
            sortOption = sortOption,
            managementMode = managementMode,
            folderSelection = ShelfFolderSelection.All
        )
    }

    private val controls = combine(baseControls, _folderSelection) { controls, folderSelection ->
        controls.copy(folderSelection = folderSelection)
    }

    private val pagedBooks = combine(_query, _folderSelection, _pageLimit) { query, folder, limit ->
        Triple(query, folder, limit)
    }.flatMapLatest { (query, folder, limit) ->
        bookRepository.observeShelvedBookPage(query, folder, limit)
    }

    private val localUiState = combine(
        bookRepository.observeShelvedBooks(),
        bookRepository.observeShelfFolders(),
        controls,
        _selectedIds,
        pagedBooks
    ) { books, folders, controls, selectedIds, visibleBooks ->
        val visibleIds = books.map { it.id }.toSet()
        val validSelection = when (val selection = controls.folderSelection) {
            is ShelfFolderSelection.Folder -> if (folders.any { it.id == selection.folderId }) selection else ShelfFolderSelection.All
            else -> selection
        }
        ShelfUiState(
            books = books,
            visibleBooks = visibleBooks,
            folders = folders,
            folderSelection = validSelection,
            folderCounts = ShelfFolderCatalog.folderCounts(books),
            query = controls.query,
            importMessage = controls.importMessage,
            isLoading = controls.isLoading,
            sortOption = controls.sortOption,
            managementMode = controls.managementMode,
            selectedIds = selectedIds.intersect(visibleIds)
        )
    }

    val uiState: StateFlow<ShelfUiState> = combine(localUiState, _remoteBooks, _selectedIds, pinnedKeys, pinMessage) {
        state, remoteBooks, selection, pins, message ->
        state.copy(
            remoteBooks = remoteBooks,
            selectedIds = selection.intersect((state.books + remoteBooks).map { it.id }.toSet()),
            pinnedKeys = pins,
            pinMessage = message
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ShelfUiState())

    fun setQuery(query: String) {
        savedStateHandle["shelf.query"] = query
        _query.value = query
        _pageLimit.value = 40
    }

    fun importBook(uri: Uri, fileName: String) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = bookRepository.importBook(uri, fileName)
            _importMessage.value = when (result) {
                is ImportResult.Added -> "已加入书架：${result.book.title}"
                is ImportResult.Replaced -> "已替换：${result.book.title}"
                is ImportResult.Restored -> "已恢复到书城：${result.book.title}"
                is ImportResult.Duplicate -> "书架中已存在：${result.existingBook.title}"
                is ImportResult.UnsupportedFormat -> "当前文件格式暂不支持：${result.fileName}"
                is ImportResult.Failed -> "导入失败：${result.message}"
            }
            _isLoading.value = false
        }
    }

    fun setFavorite(id: String, favorite: Boolean) {
        viewModelScope.launch { bookRepository.setFavorite(id, favorite) }
    }

    fun clearReadingHistory() {
        viewModelScope.launch { bookRepository.clearReadingHistory() }
    }

    fun cycleSortOption() {
        val options = ShelfSortOption.entries
        val currentIndex = options.indexOf(_sortOption.value).takeIf { it >= 0 } ?: 0
        _sortOption.value = options[(currentIndex + 1) % options.size]
    }

    fun setSortOption(option: ShelfSortOption) {
        _sortOption.value = option
    }

    fun setManagementMode(enabled: Boolean) {
        _managementMode.value = enabled
        if (!enabled) {
            _selectedIds.value = emptySet()
        }
    }

    fun beginSelection(id: String) {
        _selectedIds.value = setOf(id)
        _managementMode.value = true
    }

    fun selectBooks(ids: List<String>) {
        _selectedIds.value = ids.toSet()
    }

    fun toggleBookSelection(id: String) {
        _selectedIds.update { selected ->
            if (id in selected) selected - id else selected + id
        }
    }

    fun selectAllVisible() {
        selectBooks(uiState.value.filteredBooks.map { it.id })
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun selectFolder(selection: ShelfFolderSelection) {
        _folderSelection.value = selection
        _pageLimit.value = 40
        _selectedIds.value = emptySet()
    }

    fun loadNextPage() {
        if (uiState.value.hasMore) _pageLimit.value += 40
    }

    fun setSelectedFavorite(favorite: Boolean) {
        val ids = _selectedIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { id ->
                val remote = id.removePrefix("server:").toLongOrNull().takeIf { id.startsWith("server:") }
                if (remote == null) bookRepository.setFavorite(id, favorite)
                else if (uiState.value.remoteBooks.any { it.id == id && it.favorite != favorite }) {
                    serverRepository.toggleFavorite(remote)
                }
            }
            if (ids.any { it.startsWith("server:") }) refreshRemoteShelf()
        }
    }

    fun removeSelectedFromShelf() {
        val ids = _selectedIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { id ->
                val remote = id.removePrefix("server:").toLongOrNull().takeIf { id.startsWith("server:") }
                if (remote == null) bookRepository.setShelved(id, false)
                else serverRepository.removeFromShelf(remote)
            }
            if (ids.any { it.startsWith("server:") }) refreshRemoteShelf()
            _selectedIds.value = emptySet()
            _managementMode.value = false
        }
    }

    fun createFolderAndMoveSelected(name: String) {
        val ids = _selectedIds.value
        val trimmed = name.trim()
        if (ids.isEmpty() || trimmed.isBlank()) return
        viewModelScope.launch {
            val folder = bookRepository.createShelfFolder(trimmed)
            bookRepository.moveBooksToFolder(ids, folder.id)
            _folderSelection.value = ShelfFolderSelection.Folder(folder.id)
            _selectedIds.value = emptySet()
            _managementMode.value = false
        }
    }

    fun createFolder(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch { bookRepository.createShelfFolder(trimmed) }
    }

    fun renameFolder(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch { bookRepository.renameShelfFolder(id, trimmed) }
    }

    fun deleteFolder(id: String) {
        viewModelScope.launch {
            bookRepository.deleteShelfFolder(id)
            if ((_folderSelection.value as? ShelfFolderSelection.Folder)?.folderId == id) {
                _folderSelection.value = ShelfFolderSelection.All
            }
        }
    }

    fun moveSelectedToFolder(folderId: String?) {
        val ids = _selectedIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            bookRepository.moveBooksToFolder(ids, folderId)
            _folderSelection.value = folderId?.let { ShelfFolderSelection.Folder(it) } ?: ShelfFolderSelection.Unfiled
            _selectedIds.value = emptySet()
            _managementMode.value = false
        }
    }

    fun toggleShelved(id: String, shelved: Boolean) {
        viewModelScope.launch { bookRepository.setShelved(id, shelved) }
    }

    fun toggleRemoteFavorite(bookId: Long) {
        viewModelScope.launch {
            serverRepository.toggleFavorite(bookId).onSuccess { refreshRemoteShelf() }
        }
    }

    fun removeRemoteFromShelf(bookId: Long) {
        viewModelScope.launch {
            serverRepository.removeFromShelf(bookId).onSuccess { refreshRemoteShelf() }
        }
    }

    fun refreshRemoteShelf() {
        viewModelScope.launch {
            if (!serverRepository.isLoggedIn.first()) {
                _remoteBooks.value = emptyList()
                return@launch
            }
            serverRepository.getShelf().onSuccess { shelf ->
                _remoteBooks.value = (shelf.ungroupedBooks + shelf.groups.flatMap { it.books })
                    .distinctBy { it.id }
                    .mapNotNull { book ->
                        val remoteId = book.id ?: return@mapNotNull null
                        val format = BookFormat.entries.firstOrNull {
                            it.extension.equals(book.format, true) || it.displayName.equals(book.format, true)
                        } ?: BookFormat.TXT
                        LocalBook(
                            id = "server:$remoteId",
                            title = book.title,
                            author = book.author,
                            description = book.description,
                            rating = book.rating?.toFloat(),
                            tags = book.tagNames.orEmpty(),
                            format = format,
                            uri = "",
                            coverUri = serverRepository.resolveCoverUrl(book.coverUrl),
                            favorite = book.isFavorite == true,
                            shelved = true,
                            visibleInStore = false,
                            source = "SERVER",
                            remoteBookId = remoteId,
                            importedAt = Instant.EPOCH,
                            shelfAddedAt = book.shelfAddedAt?.let { value ->
                                runCatching {
                                    LocalDateTime.parse(value).atZone(ZoneId.systemDefault()).toInstant()
                                }.getOrNull()
                            },
                            lastReadAt = shelf.lastReadAtByBookId[remoteId]?.let { value ->
                                runCatching { Instant.parse(value) }.getOrNull()
                            },
                            category = book.categoryName?.takeIf(String::isNotBlank) ?: book.categoryPath,
                            remoteFormat = book.format?.takeIf(String::isNotBlank)
                        )
                    }
            }
        }
    }

    fun deleteBook(id: String) {
        viewModelScope.launch { bookRepository.deleteBook(id) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as Application
                val locator = ServiceLocator.get(app)
                ShelfViewModel(
                    locator.bookRepository, locator.serverRepository, createSavedStateHandle(),
                    ShelfPreferences.preferences(app)
                )
            }
        }
    }
}
