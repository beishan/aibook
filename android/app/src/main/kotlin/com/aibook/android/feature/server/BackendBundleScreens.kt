package com.aibook.android.feature.server

import com.aibook.android.ui.design.statusBarContentPadding

import android.app.Application
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aibook.android.core.data.repository.ServerRepository
import com.aibook.android.core.data.repository.BookRepository
import com.aibook.android.core.data.repository.DownloadTaskRepository
import com.aibook.android.background.DownloadQueueManager
import com.aibook.android.core.network.api.dto.BookVersionDTO
import com.aibook.android.core.network.api.dto.BookDTO
import com.aibook.android.core.network.api.dto.ReadingProgressDTO
import com.aibook.android.di.ServiceLocator
import com.aibook.android.feature.reader.RemoteReaderSource
import com.aibook.android.feature.reader.resolveRemoteReaderSource
import com.aibook.android.core.network.api.PersonalLibrary
import com.aibook.android.ui.design.BookCollectionScreen
import com.aibook.android.ui.design.BookCollectionState
import com.aibook.android.ui.design.BookCover
import com.aibook.android.ui.design.BookDetailHero
import com.aibook.android.ui.design.BookDetailDock
import com.aibook.android.ui.design.BookDetailTopBar
import com.aibook.android.ui.design.BookSource
import com.aibook.android.ui.design.BookSourceType
import com.aibook.android.ui.design.CollectionBook
import com.aibook.android.ui.design.DesignPage
import com.aibook.android.ui.design.DesignTokens
import com.aibook.android.ui.design.DetailActionButton
import com.aibook.android.ui.design.DetailInfoCard
import com.aibook.android.ui.design.DetailInfoItem
import com.aibook.android.ui.design.DetailIntroduction
import com.aibook.android.ui.design.DetailPrimaryButton
import com.aibook.android.ui.design.DetailTag
import com.aibook.android.ui.design.SoftCard
import com.aibook.android.ui.design.SlidingSegmentedControl
import com.aibook.android.ui.design.WarmProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun BackendCollectionScreen(
    section: ServerLibrarySection,
    title: String,
    onBack: () -> Unit,
    onBookClick: (Long) -> Unit,
    listId: Long? = null,
    columns: Int = 3,
    listMode: Boolean = false,
    viewModel: ServerLibraryViewModel = viewModel(factory = ServerLibraryViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsState()
    var showList by rememberSaveable { mutableStateOf(listMode) }
    var viewMenuExpanded by remember { mutableStateOf(false) }
    var shelfFilter by rememberSaveable { mutableIntStateOf(0) }
    var searchVisible by rememberSaveable { mutableStateOf(false) }
    var filtersVisible by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var formatFilterIndex by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(section, listId) {
        viewModel.selectSection(section)
        if (listId != null) viewModel.selectBookList(listId)
    }
    val formatFilter = BackendFormatFilter.entries.getOrElse(formatFilterIndex) { BackendFormatFilter.ALL }
    val visibleBooks = filterBackendBooks(state.books, query, formatFilter, shelfFilter, state.shelfBookIds)
    val hasActiveFilter = query.isNotBlank() || formatFilter != BackendFormatFilter.ALL || shelfFilter != 0
    val shouldPrefetchFilteredResults = section == ServerLibrarySection.ALL &&
        hasActiveFilter && visibleBooks.size < 12 && state.hasMore && !state.isLoading &&
        !state.isLoadingMore && state.loadMoreErrorMessage == null
    LaunchedEffect(
        section,
        query,
        formatFilter,
        shelfFilter,
        state.books.size,
        state.hasMore,
        state.isLoading,
        state.isLoadingMore,
        state.loadMoreErrorMessage
    ) {
        if (shouldPrefetchFilteredResults) viewModel.loadNextPage()
    }
    val collectionState = when {
        state.isLoading -> BookCollectionState.Loading
        state.errorMessage != null -> BookCollectionState.Error(state.errorMessage.orEmpty())
        visibleBooks.isEmpty() && state.isLoadingMore -> BookCollectionState.Loading
        visibleBooks.isEmpty() && section == ServerLibrarySection.ALL && state.loadMoreErrorMessage != null ->
            BookCollectionState.Error("继续加载失败：${state.loadMoreErrorMessage}")
        visibleBooks.isEmpty() -> BookCollectionState.Empty(
            if (query.isNotBlank() || formatFilter != BackendFormatFilter.ALL || shelfFilter != 0) "没有匹配的云端书籍"
            else if (section == ServerLibrarySection.FAVORITES) "暂未收藏书籍"
            else "这里还没有书籍"
        )
        else -> BookCollectionState.Content(visibleBooks.map { it.asCollectionBook(viewModel.coverUrl(it), it.id in state.shelfBookIds) })
    }
    val resolvedTitle = if (section == ServerLibrarySection.LISTS) {
        state.bookLists.firstOrNull { it.id == listId }?.name ?: title
    } else title
    DesignPage(
        title = resolvedTitle,
        compactHeader = true,
        modifier = Modifier.fillMaxSize(),
        navigation = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
        actions = {
            if (section == ServerLibrarySection.ALL || section == ServerLibrarySection.LISTS) {
                Box {
                    IconButton(onClick = { viewMenuExpanded = true }) {
                        Icon(
                            imageVector = if (showList) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                            contentDescription = "切换视图，当前为${if (showList) "列表" else "卡片"}视图"
                        )
                    }
                    DropdownMenu(
                        expanded = viewMenuExpanded,
                        onDismissRequest = { viewMenuExpanded = false }
                    ) {
                        listOf("卡片视图", "列表视图").forEachIndexed { index, label ->
                            val selected = showList == (index == 1)
                            DropdownMenuItem(
                                text = { Text(label) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (index == 1) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                                        contentDescription = null
                                    )
                                },
                                trailingIcon = {
                                    if (selected) Icon(Icons.Default.Check, contentDescription = "已选中")
                                },
                                onClick = {
                                    showList = index == 1
                                    viewMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
            IconButton(onClick = { searchVisible = !searchVisible }) { Icon(Icons.Default.Search, "搜索") }
            IconButton(onClick = { filtersVisible = !filtersVisible }) { Icon(Icons.Default.FilterList, "筛选") }
        }
    ) {
        CloudMockNotice()
        Spacer(Modifier.height(DesignTokens.Space4))
        if (searchVisible) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null) },
                placeholder = { Text("搜索书名、作者、分类或标签") }
            )
            Spacer(Modifier.height(DesignTokens.Space12))
        }
        if (filtersVisible) {
            Text("文件类型", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(DesignTokens.Space8))
            SlidingSegmentedControl(
                options = BackendFormatFilter.entries.map { it.label },
                selectedIndex = formatFilterIndex,
                onSelected = { formatFilterIndex = it }
            )
            Spacer(Modifier.height(DesignTokens.Space12))
        }
        if (section == ServerLibrarySection.FAVORITES) {
            SlidingSegmentedControl(
                options = listOf("全部", "已加入书架", "未加入书架"),
                selectedIndex = shelfFilter,
                onSelected = { shelfFilter = it }
            )
            Spacer(Modifier.height(DesignTokens.Space12))
        }
        if (section == ServerLibrarySection.LISTS && collectionState is BookCollectionState.Content) {
            BackendBooklistContent(
                books = visibleBooks,
                coverUrl = viewModel::coverUrl,
                shelfIds = state.shelfBookIds,
                listMode = showList,
                columns = columns,
                onBookClick = { it.id?.let(onBookClick) },
                onToggleShelf = viewModel::toggleShelf
            )
        } else {
            BookCollectionScreen(
                state = collectionState,
                columns = columns,
                listMode = showList,
                onBookClick = { it.id.toLongOrNull()?.let(onBookClick) },
                onRetry = if (section == ServerLibrarySection.ALL && state.hasMore) {
                    viewModel::loadNextPage
                } else {
                    viewModel::refresh
                },
                onLoadMore = if (section == ServerLibrarySection.ALL) viewModel::loadNextPage else null,
                hasMore = state.hasMore,
                isLoadingMore = state.isLoadingMore,
                loadMoreErrorMessage = state.loadMoreErrorMessage
            )
        }
    }
}

@Composable
private fun BackendBooklistContent(
    books: List<BookDTO>,
    coverUrl: (BookDTO) -> String?,
    shelfIds: Set<Long>,
    listMode: Boolean,
    columns: Int,
    onBookClick: (BookDTO) -> Unit,
    onToggleShelf: (BookDTO) -> Unit
) {
    if (listMode) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(DesignTokens.Space12)) {
            items(books, key = { it.id ?: it.title }) { book ->
                BackendBooklistRow(book, coverUrl(book), book.id in shelfIds, onBookClick, onToggleShelf)
            }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space12),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Space12)
        ) {
            gridItems(books, key = { it.id ?: it.title }) { book ->
                BackendBooklistCard(book, coverUrl(book), book.id in shelfIds, onBookClick, onToggleShelf)
            }
        }
    }
}

@Composable
private fun BackendBooklistRow(
    book: BookDTO,
    coverUrl: String?,
    onShelf: Boolean,
    onBookClick: (BookDTO) -> Unit,
    onToggleShelf: (BookDTO) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onBookClick(book) }
            .padding(vertical = DesignTokens.Space8),
        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookCover(book.title, imageUri = coverUrl, width = 56.dp, height = 80.dp)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Space4)
        ) {
            Text(book.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(book.author ?: "未知作者", color = DesignTokens.SoftText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                book.description?.ifBlank { "暂无简介" } ?: "暂无简介",
                color = DesignTokens.SoftText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall
            )
        }
        TextButton(onClick = { onToggleShelf(book) }) {
            Text(if (onShelf) "已在书架" else "加入书架")
        }
    }
}

@Composable
private fun BackendBooklistCard(
    book: BookDTO,
    coverUrl: String?,
    onShelf: Boolean,
    onBookClick: (BookDTO) -> Unit,
    onToggleShelf: (BookDTO) -> Unit
) {
    SoftCard(contentPadding = DesignTokens.Space8, modifier = Modifier.clickable(
        interactionSource = remember { MutableInteractionSource() }, indication = null
    ) { onBookClick(book) }) {
        BookCover(book.title, imageUri = coverUrl, width = null, height = 128.dp)
        Text(book.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = DesignTokens.Space8))
        Text(book.author ?: "未知作者", color = DesignTokens.SoftText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Icon(Icons.Default.Star, null, tint = DesignTokens.Warning, modifier = Modifier.size(16.dp))
            Text(" ${book.rating ?: 0}.0", color = DesignTokens.SoftText, style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = { onToggleShelf(book) },
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (onShelf) MaterialTheme.colorScheme.surfaceVariant else DesignTokens.Accent,
                contentColor = if (onShelf) DesignTokens.Accent else androidx.compose.ui.graphics.Color.White
            ),
            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
        ) {
            Text(
                if (onShelf) "已在书架" else "加入书架",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
    }
}

@Composable
fun BackendBooklistsScreen(
    onBack: () -> Unit,
    onBooklistClick: (Long) -> Unit,
    onCreate: () -> Unit,
    viewModel: ServerLibraryViewModel = viewModel(factory = ServerLibraryViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsState()
    var showMenu by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.selectSection(ServerLibrarySection.LISTS) }
    DesignPage(
        title = "书单",
        modifier = Modifier.fillMaxSize(),
        navigation = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
        actions = {
            IconButton(onClick = onCreate) { Icon(Icons.Default.Add, "新建书单") }
            Box {
                IconButton(onClick = { showMenu = true }) { Icon(Icons.Default.MoreVert, "更多") }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("刷新书单") },
                        onClick = { showMenu = false; viewModel.refresh() }
                    )
                }
            }
        }
    ) {
        CloudMockNotice()
        Spacer(Modifier.height(DesignTokens.Space12))
        when {
            state.isLoading -> BookCollectionScreen(BookCollectionState.Loading, onBookClick = {})
            state.errorMessage != null -> BookCollectionScreen(BookCollectionState.Error(state.errorMessage.orEmpty()), onBookClick = {}, onRetry = viewModel::refresh)
            state.bookLists.isEmpty() -> BookCollectionScreen(BookCollectionState.Empty("暂未创建书单"), onBookClick = {})
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(DesignTokens.Space12)) {
                items(state.bookLists, key = { it.id }) { list ->
                    SoftCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable(
                                interactionSource = remember { MutableInteractionSource() }, indication = null
                            ) { onBooklistClick(list.id) },
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            BooklistMosaic(list.books)
                            Spacer(Modifier.width(DesignTokens.Space16))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DesignTokens.Space4)) {
                                Text(list.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(list.description?.ifBlank { "暂无描述" } ?: "暂无描述", color = DesignTokens.SoftText)
                                Text("${list.books.size} 本书", color = DesignTokens.Accent)
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = DesignTokens.SoftText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BooklistMosaic(books: List<BookDTO>) {
    Column(Modifier.width(112.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        books.take(4).chunked(2).forEach { rowBooks ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                rowBooks.forEach { book -> BookCover(book.title, width = null, height = 70.dp, modifier = Modifier.weight(1f)) }
                repeat(2 - rowBooks.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (books.isEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(2) { BookCover("书单", width = null, height = 70.dp, modifier = Modifier.weight(1f)) }
            }
        }
    }
}

private fun BookDTO.asCollectionBook(cover: String?, onShelf: Boolean) = CollectionBook(
    id = id?.toString().orEmpty(),
    title = title,
    author = author ?: "未知作者",
    coverUri = cover,
    source = BookSource(BookSourceType.BACKEND, id?.toString(), "云端"),
    inShelf = onShelf,
    favorite = isFavorite == true,
    format = format,
    category = categoryName?.takeIf(String::isNotBlank) ?: categoryPath
)

data class BackendBookDetailState(
    val versions: List<BookVersionDTO> = emptyList(),
    val selectedVersionId: Long? = null,
    val selectingVersion: Boolean = false,
    val downloadVisibleInStore: Boolean = false,
    val downloadedBookId: String? = null,
    val loading: Boolean = true,
    val book: BookDTO? = null,
    val coverUrl: String? = null,
    val progress: ReadingProgressDTO? = null,
    val onShelf: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

class BackendBookDetailViewModel(
    private val repository: ServerRepository,
    private val downloadQueue: DownloadQueueManager,
    private val bookRepository: BookRepository,
    private val downloadTaskRepository: DownloadTaskRepository
) : ViewModel() {
    private val _state = MutableStateFlow(BackendBookDetailState())
    val state: StateFlow<BackendBookDetailState> = _state.asStateFlow()
    private val _downloadState = MutableStateFlow(BackendBookDownloadState.CHECKING)
    internal val downloadState = _downloadState.asStateFlow()
    private var downloadObserver: Job? = null
    private var enqueueing = false

    fun load(id: Long) {
        downloadObserver?.cancel()
        _downloadState.value = BackendBookDownloadState.CHECKING
        downloadObserver = viewModelScope.launch {
            combine(bookRepository.observeBooks(), downloadTaskRepository.observeAll()) { books, tasks ->
                val downloaded = resolveRemoteReaderSource(id, books) as? RemoteReaderSource.Downloaded
                Triple(
                    resolveBackendBookDownloadState(id, books, tasks),
                    books.any { it.id == downloaded?.localBookId && it.visibleInStore },
                    downloaded?.localBookId
                )
            }.flowOn(Dispatchers.IO).collect { (download, visible, localId) ->
                _downloadState.value = download
                _state.update { it.copy(downloadVisibleInStore = visible, downloadedBookId = localId) }
            }
        }
        if (CloudMockData.enabled) {
            val book = CloudMockData.book(id)
            _state.value = if (book == null) {
                BackendBookDetailState(loading = false, error = "Mock 云端书籍不存在")
            } else {
                BackendBookDetailState(
                    loading = false,
                    book = book,
                    coverUrl = book.coverUrl,
                    progress = CloudMockData.progress(id),
                    onShelf = id in CloudMockData.shelfBookIds
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val bookResult = repository.readerDetails(id)
            val shelfResult = repository.getShelf()
            val versionsResult = runCatching { repository.readerVersions(id) }
            if (versionsResult.isFailure) {
                _state.update { it.copy(loading = false, error = "版本列表读取失败，请重试") }
                return@launch
            }
            val versions = versionsResult.getOrThrow()
            val selectedVersion = versions.firstOrNull { it.selected }
                ?: versions.firstOrNull { it.primaryVersion } ?: versions.firstOrNull()
            val progressResult = runCatching {
                repository.readerProgress(id, requireNotNull(selectedVersion?.id))
            }
            bookResult.onSuccess { book ->
                val shelfIds = shelfResult.getOrNull()?.let { it.ungroupedBooks + it.groups.flatMap { group -> group.books } }
                    ?.mapNotNull { it.id }.orEmpty()
                _state.value = BackendBookDetailState(
                    loading = false,
                    book = book,
                    coverUrl = repository.resolveCoverUrl(book.coverUrl),
                    progress = progressResult.getOrNull(),
                    versions = versions,
                    selectedVersionId = selectedVersion?.id,
                    onShelf = id in shelfIds,
                    downloadVisibleInStore = _state.value.downloadVisibleInStore,
                    downloadedBookId = _state.value.downloadedBookId
                )
            }.onFailure { _state.update { current -> current.copy(loading = false, error = it.message ?: "加载失败") } }
        }
    }

    fun selectVersion(versionId: Long) {
        val current = _state.value
        val bookId = current.book?.id ?: return
        if (current.selectingVersion || current.selectedVersionId == versionId) return
        viewModelScope.launch {
            _state.update { it.copy(selectingVersion = true, message = null) }
            val selection = repository.selectBookVersion(bookId, versionId)
            val offline = selection.exceptionOrNull() is java.io.IOException
            if (selection.isSuccess || offline) {
                val progress = runCatching { repository.readerProgress(bookId, versionId) }
                _state.update { state -> state.copy(
                    selectedVersionId = versionId,
                    progress = progress.getOrNull(),
                    message = when {
                        progress.isFailure -> "当前版本进度读取失败，请重试"
                        offline -> "离线查看已缓存版本，未更改云端默认版本"
                        else -> null
                    }
                ) }
            } else {
                _state.update { it.copy(message = selection.exceptionOrNull()?.message ?: "版本选择保存失败") }
            }
            _state.update { it.copy(selectingVersion = false) }
        }
    }

    fun toggleShelf() {
        val book = _state.value.book ?: return
        val id = book.id ?: return
        if (CloudMockData.enabled) {
            _state.update {
                val removing = it.onShelf
                it.copy(onShelf = !removing, message = null)
            }
            return
        }
        viewModelScope.launch {
            val removing = _state.value.onShelf
            val result = if (removing) repository.removeFromShelf(id) else repository.addToShelf(id)
            result.onSuccess {
                _state.value.downloadedBookId?.let { localId -> bookRepository.setShelved(localId, !removing) }
                _state.update { it.copy(onShelf = !removing, message = null) }
            }.onFailure { error -> _state.update { it.copy(message = error.message ?: "操作失败") } }
        }
    }

    fun toggleFavorite() {
        val id = _state.value.book?.id ?: return
        if (CloudMockData.enabled) {
            _state.update { state ->
                val favorite = state.book?.isFavorite != true
                state.copy(book = state.book?.copy(isFavorite = favorite), message = null)
            }
            return
        }
        viewModelScope.launch {
            repository.toggleFavorite(id).onSuccess {
                _state.update { state -> state.copy(book = state.book?.copy(isFavorite = state.book.isFavorite != true), message = null) }
            }.onFailure { error -> _state.update { it.copy(message = error.message ?: "操作失败") } }
        }
    }

    fun importDownloadedBook() {
        val id = _state.value.book?.id ?: return
        viewModelScope.launch {
            val books = bookRepository.observeBooks().first()
            val source = resolveRemoteReaderSource(id, books) as? RemoteReaderSource.Downloaded
            if (source == null) {
                _state.update { it.copy(message = "本机下载文件不可用") }
            } else {
                bookRepository.restoreToStore(source.localBookId)
                _state.update { it.copy(downloadVisibleInStore = true, message = "已导入本地书城") }
            }
        }
    }

    fun downloadToLocal() {
        val book = _state.value.book ?: return
        val id = book.id ?: return
        if (CloudMockData.enabled) {
            _state.update { it.copy(message = "Mock 数据暂不提供文件下载") }
            return
        }
        if (enqueueing) return
        if (!_downloadState.value.canDownload) {
            val message = when (_downloadState.value) {
                BackendBookDownloadState.DOWNLOADED -> "已下载到本地，可直接离线阅读"
                BackendBookDownloadState.PAUSED -> "下载已暂停，请在下载管理中继续"
                BackendBookDownloadState.CHECKING -> "正在检查本地下载状态"
                else -> "已在下载队列，请在下载管理中查看进度"
            }
            _state.update { it.copy(message = message) }
            return
        }
        enqueueing = true
        viewModelScope.launch {
            runCatching { downloadQueue.enqueueServer(id, book.title, book.format) }
                .onSuccess {
                    _state.update { state -> state.copy(message = "已加入下载队列") }
                }
                .onFailure { error ->
                    _state.update { state -> state.copy(message = error.message ?: "加入下载队列失败") }
                }
            enqueueing = false
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as Application
                BackendBookDetailViewModel(
                    ServiceLocator.get(app).serverRepository,
                    DownloadQueueManager(app),
                    ServiceLocator.get(app).bookRepository,
                    ServiceLocator.get(app).downloadTaskRepository
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BackendBookDetailScreen(
    bookId: Long,
    onBack: () -> Unit,
    onRead: (Long, Long?, String?) -> Unit,
    viewModel: BackendBookDetailViewModel = viewModel(factory = BackendBookDetailViewModel.Factory)
) {
    val state by viewModel.state.collectAsState()
    val downloadState by viewModel.downloadState.collectAsState()
    val application = LocalContext.current.applicationContext as Application
    val repository = remember(application) { ServiceLocator.get(application).serverRepository }
    var versionPicker by remember { mutableStateOf(false) }
    var assignment by remember { mutableStateOf<String?>(null) }
    var message by remember(bookId) { mutableStateOf<String?>(null) }
    LaunchedEffect(bookId) { viewModel.load(bookId) }
    val book = state.book
    val version = state.versions.firstOrNull { it.id == state.selectedVersionId }
    val primary = version?.primaryVersion != false
    val progress = state.progress?.totalProgress?.coerceIn(0, 100) ?: 0

    val detailHeader: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().statusBarContentPadding(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
            Text("书籍详情", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            if (book != null) {
                IconButton(onClick = { message = null; viewModel.toggleFavorite() }) {
                    val favorite = book.isFavorite == true
                    Icon(
                        if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        if (favorite) "取消收藏" else "收藏"
                    )
                }
            }
        }
    }

    Scaffold(
        // The application scaffold already applies the system-bar insets for this route.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (book != null && !state.loading && state.error == null) {
                val downloaded = downloadState == BackendBookDownloadState.DOWNLOADED
                BookDetailDock(
                    secondaryLabel = when {
                        downloaded && state.downloadVisibleInStore -> "已导入本地书城"
                        downloaded -> "导入本地书城"
                        !primary && downloadState.canDownload -> "下载主版本"
                        downloadState.canDownload && downloadState != BackendBookDownloadState.FAILED -> "下载离线"
                        else -> downloadState.label
                    },
                    primaryLabel = when {
                        downloaded && primary -> "离线阅读"
                        progress > 0 -> "继续阅读"
                        else -> "开始阅读"
                    },
                    secondaryEnabled = downloadState.canDownload || (downloaded && !state.downloadVisibleInStore),
                    primaryEnabled = !state.selectingVersion,
                    onSecondary = {
                        message = null
                        if (downloaded) viewModel.importDownloadedBook() else viewModel.downloadToLocal()
                    },
                    onPrimary = {
                        if (CloudMockData.enabled) message = "演示数据不提供正文"
                        else onRead(bookId, version?.id, state.downloadedBookId.takeIf { primary })
                    }
                )
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading -> {
                    detailHeader()
                    BookCollectionScreen(BookCollectionState.Loading, onBookClick = {})
                }
                state.error != null -> {
                    detailHeader()
                    BookCollectionScreen(
                        BookCollectionState.Error(state.error.orEmpty()),
                        onBookClick = {},
                        onRetry = { viewModel.load(bookId) }
                    )
                }
                book != null -> Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = DesignTokens.PagePadding)
                        .padding(bottom = DesignTokens.Space16),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Space16)
                ) {
                    detailHeader()
                    CloudMockNotice()
                    BookDetailHero(
                        title = book.title,
                        author = book.author,
                        coverUrl = state.coverUrl.takeUnless { book.coverHidden == true },
                        category = book.categoryPath?.takeIf(String::isNotBlank) ?: book.categoryName,
                        tags = book.tagNames.orEmpty().filter(String::isNotBlank)
                    )
                    if (state.versions.size > 1 && version != null) {
                        OutlinedButton(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            enabled = !state.selectingVersion,
                            onClick = { versionPicker = true }
                        ) {
                            Text(
                                "${version.displayName} · ${version.format.uppercase()}",
                                modifier = Modifier.weight(1f),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text("选择版本 ›")
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("整理书籍", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { message = null; viewModel.toggleShelf() },
                                shape = RoundedCornerShape(12.dp)
                            ) { Text(if (state.onShelf) "移出书架" else "加入书架") }
                            if (!CloudMockData.enabled) {
                                OutlinedButton(onClick = { assignment = "书单" }, shape = RoundedCornerShape(12.dp)) {
                                    Text("加入书单")
                                }
                                OutlinedButton(onClick = { assignment = "图书馆" }, shape = RoundedCornerShape(12.dp)) {
                                    Text("加入图书馆")
                                }
                            }
                        }
                    }
                    (message ?: state.message)?.let { Text(it, color = DesignTokens.Accent) }
                    Text("阅读进度", style = MaterialTheme.typography.titleMedium)
                    if (state.progress == null) {
                        Text("当前版本暂无阅读记录")
                    } else {
                        Text(listOfNotNull("$progress%", state.progress?.currentChapterTitle).joinToString(" · "))
                        WarmProgress(progress / 100f, Modifier.fillMaxWidth())
                        state.progress?.lastReadAt?.let { Text("最后阅读  ${it.take(16).replace('T', ' ')}") }
                    }
                    Text("书籍版本", style = MaterialTheme.typography.titleMedium)
                    val format = version?.format ?: book.format
                    val size = if (version == null) book.fileSize else version.fileSize
                    val chapters = if (version == null) book.chapterCount else version.chapterCount
                    Text(listOfNotNull(format?.uppercase(), size?.let(::backendFileSizeLabel), chapters?.let { "$it 章" }).joinToString(" · "))
                    Text(
                        if (downloadState == BackendBookDownloadState.DOWNLOADED) "主版本已下载到本机" else "主版本尚未下载到本机",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DetailIntroduction(book.description?.takeIf(String::isNotBlank) ?: "暂无简介")
                    val source = book.sourceSiteName ?: when (book.sourceType) {
                        "UPLOAD" -> "手动上传"
                        "DIRECTORY_SCAN" -> "目录扫描"
                        "CRAWLER" -> "网络采集"
                        else -> null
                    }
                    val metadata = listOf(
                        "系列" to book.seriesName?.let { name ->
                            book.seriesIndex?.let { "$name · 第 ${it.toString().removeSuffix(".0")} 册" } ?: name
                        },
                        "出版社" to book.publisher,
                        "出版日期" to book.publishDate,
                        "ISBN" to book.isbn,
                        "语言" to if (book.language == "zh-CN") "简体中文" else book.language,
                        "入库来源" to source,
                        "入库日期" to book.createdAt?.take(10)
                    ).mapNotNull { (label, value) ->
                        value?.takeIf(String::isNotBlank)?.let { DetailInfoItem(label, it, Icons.Default.Description) }
                    }
                    if (metadata.isNotEmpty()) {
                        Text("出版与入库信息", style = MaterialTheme.typography.titleMedium)
                        DetailInfoCard(items = metadata)
                    }
                }
            }
        }
    }
    if (versionPicker) {
        ModalBottomSheet(onDismissRequest = { versionPicker = false }) {
            Text("选择阅读版本", Modifier.padding(16.dp), style = MaterialTheme.typography.titleLarge)
            LazyColumn(
                modifier = Modifier.heightIn(max = 380.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.versions, key = { it.id }) { item ->
                    val selected = item.id == version?.id
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                shape
                            )
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                            .selectable(selected = selected, onClick = {
                                versionPicker = false
                                viewModel.selectVersion(item.id)
                            })
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.displayName, fontWeight = FontWeight.SemiBold)
                            Text(
                                listOfNotNull(item.format.uppercase(), item.fileSize?.let(::backendFileSizeLabel),
                                    item.chapterCount?.let { "$it 章" }).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            Text("✓ 已选", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
    assignment?.let { destination ->
        BookAssignmentSheet(
            repository = repository,
            bookId = bookId,
            destination = destination,
            onDismiss = { assignment = null },
            onSaved = { message = it; assignment = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookAssignmentSheet(
    repository: ServerRepository,
    bookId: Long,
    destination: String,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit
) {
    val libraries = destination == "图书馆"
    var query by remember { mutableStateOf("") }
    var options by remember { mutableStateOf<List<PersonalLibrary>>(emptyList()) }
    var chosen by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(libraries) {
        try {
            options = if (libraries) {
                val api = repository.personalLibraries()
                buildList {
                    var index = 0
                    do {
                        val page = api.libraries("", index++)
                        addAll(page.content)
                    } while (page.hasMore)
                }
            } else {
                repository.getBookLists().getOrThrow().map { PersonalLibrary(it.id, it.name) }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            error = "读取${destination}失败，请关闭后重试"
        } finally {
            loading = false
        }
    }
    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("加入$destination", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(query, { query = it }, placeholder = { Text("搜索$destination") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (loading) Text("正在加载…", Modifier.padding(vertical = 8.dp))
            LazyColumn(Modifier.heightIn(max = 330.dp)) {
                items(options.filter { it.name.contains(query.trim(), true) }, key = { it.id }) { option ->
                    val checked = option.id in chosen
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked,
                            onCheckedChange = {
                                chosen = when {
                                    checked -> chosen - option.id
                                    !libraries -> setOf(option.id)
                                    chosen.size < 20 -> chosen + option.id
                                    else -> chosen
                                }
                            },
                            enabled = !busy
                        )
                        Text(option.name)
                    }
                }
            }
            Button(
                onClick = {
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            if (libraries) {
                                val results = repository.addToLibraries(bookId, chosen.toList())
                                val failures = results.filter { it.status == "failed" }
                                if (failures.isEmpty()) onSaved("已处理所选图书馆")
                                else error = failures.first().reason.ifBlank { "部分图书馆添加失败" }
                            } else {
                                repository.addBookToList(chosen.single(), bookId)
                                onSaved("已加入书单")
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            error = "添加失败，请重试"
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = chosen.isNotEmpty() && !busy,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
            ) { Text("确认加入（${chosen.size}）") }
        }
    }
}

@Composable
fun CloudMockNotice() {
    if (!CloudMockData.enabled) return
    SoftCard(color = DesignTokens.WarmCard, contentPadding = DesignTokens.Space12) {
        Text("演示模式 · 当前页面使用 Mock 云端数据", color = DesignTokens.Accent, fontWeight = FontWeight.Bold)
    }
}

private fun backendFileSizeLabel(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024L -> String.format("%.1f KB", bytes / 1024f)
    else -> "$bytes B"
}
