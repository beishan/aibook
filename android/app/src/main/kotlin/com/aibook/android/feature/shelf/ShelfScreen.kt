package com.aibook.android.feature.shelf

import com.aibook.android.ui.design.LocalFloatingBarContentPadding
import com.aibook.android.ui.design.floatingGlass
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import android.content.Context
import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import android.widget.Toast

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aibook.android.core.model.LocalBook
import com.aibook.android.core.model.ShelfFolder
import com.aibook.android.feature.importer.LocalBookImportViewModel
import com.aibook.android.feature.importer.rememberLocalBookImportLauncher
import com.aibook.android.feature.importer.supportedBookMimeTypes
import com.aibook.android.ui.design.BookCardTitle
import com.aibook.android.ui.design.BookCover
import com.aibook.android.ui.design.BookCoverLabels
import com.aibook.android.ui.design.BookLayoutSwitch
import com.aibook.android.ui.design.bookLayoutColumns
import com.aibook.android.ui.design.DesignTokens
import com.aibook.android.ui.design.SoftCard
import com.aibook.android.ui.design.SectionHeader
import com.aibook.android.ui.design.WarmProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShelfScreen(
    onBookClick: (String) -> Unit,
    onReadClick: (String) -> Unit,
    onRemoteReadClick: (Long) -> Unit = {},
    onFoldersClick: () -> Unit = {},
    onFolderClick: (String) -> Unit = {},
    onRemoteBookClick: (Long) -> Unit = onRemoteReadClick,
    onRecentReadingClick: () -> Unit = {},
    onSortClick: () -> Unit = {},
    initialViewMode: Int? = null,
    initialManagementMode: Boolean = false,
    viewModel: ShelfViewModel = viewModel(factory = ShelfViewModel.Factory),
    importViewModel: LocalBookImportViewModel = viewModel(factory = LocalBookImportViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        viewModel.refreshRemoteShelf()
        viewModel.reloadPins()
    }
    val importState by importViewModel.state.collectAsStateWithLifecycle()
    val picker = rememberLocalBookImportLauncher { uris ->
        importViewModel.importBooks(uris)
    }
    var onlyUnread by remember { mutableStateOf(false) }
    var favoriteOnly by remember { mutableStateOf(false) }
    var sourceFilter by remember { mutableIntStateOf(0) }
    val visibleBooks = state.filteredBooks.filter { book ->
        val sourceMatches = when (sourceFilter) {
            1 -> book.isLocalSource()
            2 -> book.isOpdsSource()
            3 -> book.isServerBook()
            else -> true
        }
        sourceMatches && (!onlyUnread || book.progress.percent <= 0f) && (!favoriteOnly || book.favorite)
    }
    val visibleLocalBooks = visibleBooks.filterNot { it.isServerBook() }
    val featuredBook = visibleBooks.filter { it.progress.percent in 0.0001f..<1f }
        .maxByOrNull { it.lastReadAt ?: java.time.Instant.EPOCH }
    val hasBooks = state.books.isNotEmpty() || state.remoteBooks.isNotEmpty()
    val allVisibleSelected = visibleBooks.isNotEmpty() && visibleBooks.all { it.id in state.selectedIds }
    val selectedFavorite = state.selectedBooks.isNotEmpty() && state.selectedBooks.all { it.favorite }
    var showMoveDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var booksPendingExport by remember { mutableStateOf<List<LocalBook>>(emptyList()) }
    val exportFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folderUri ->
        val selectedBooks = booksPendingExport
        booksPendingExport = emptyList()
        if (folderUri != null && selectedBooks.isNotEmpty()) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    exportBooksToFolder(context.contentResolver, folderUri, selectedBooks)
                }
                Toast.makeText(context, result, Toast.LENGTH_LONG).show()
            }
        }
    }
    val prefs = remember(context) { ShelfPreferences.preferences(context) }
    var viewMode by rememberSaveable { mutableIntStateOf(initialViewMode ?: prefs.getInt("reading_view_mode", 0).coerceIn(0, 2)) }
    var showContinueReadingCards by remember {
        mutableStateOf(ShelfPreferences.showContinueReadingCards(prefs))
    }
    var showSearch by remember { mutableStateOf(state.query.isNotBlank()) }
    var showTopMenu by remember { mutableStateOf(false) }

    LaunchedEffect(initialViewMode, initialManagementMode) {
        if (initialManagementMode) viewModel.setManagementMode(true)
    }

    LaunchedEffect(prefs) {
        val savedSort = prefs.getString(ShelfPreferences.KEY_SORT_OPTION, null)
            ?.let { value -> runCatching { com.aibook.android.core.model.ShelfSortOption.valueOf(value) }.getOrNull() }
        if (savedSort != null) viewModel.setSortOption(savedSort)
        onlyUnread = prefs.getBoolean(ShelfPreferences.KEY_FILTER_UNREAD, false)
        favoriteOnly = prefs.getBoolean("filter_favorite", false)
    }

    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { preferences, key ->
            if (key == ShelfPreferences.KEY_SHOW_CONTINUE_READING_CARDS) {
                showContinueReadingCards = ShelfPreferences.showContinueReadingCards(preferences)
            } else if (key == ShelfPreferences.KEY_SORT_OPTION) {
                preferences.getString(key, null)
                    ?.let { value -> runCatching { com.aibook.android.core.model.ShelfSortOption.valueOf(value) }.getOrNull() }
                    ?.let(viewModel::setSortOption)
            } else if (key == ShelfPreferences.KEY_FILTER_UNREAD) {
                onlyUnread = preferences.getBoolean(key, false)
            } else if (key == "filter_favorite") {
                favoriteOnly = preferences.getBoolean(key, false)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    val screenPadding = LocalFloatingBarContentPadding.current
    if (initialManagementMode && state.managementMode) {
        Box(Modifier.padding(top = screenPadding.calculateTopPadding())) {
            ShelfBatchContent(
                books = visibleLocalBooks,
                selectedIds = state.selectedIds,
                onToggle = { viewModel.toggleBookSelection(it) },
                onSelectAll = {
                    if (allVisibleSelected) viewModel.clearSelection() else viewModel.selectAllVisible()
                },
                onDone = { viewModel.setManagementMode(false) },
                onMove = { showMoveDialog = true },
                onFavorite = { viewModel.setSelectedFavorite(!selectedFavorite) },
                onRemove = viewModel::removeSelectedFromShelf,
                onExportSelected = { books ->
                    booksPendingExport = books
                    exportFolderPicker.launch(null)
                }
            )
        }
        if (showMoveDialog) {
            MoveToFolderDialog(
                folders = state.folders,
                selectedCount = state.selectedIds.size,
                onDismiss = { showMoveDialog = false },
                onMoveToUnfiled = { viewModel.moveSelectedToFolder(null); showMoveDialog = false },
                onMoveToFolder = { viewModel.moveSelectedToFolder(it); showMoveDialog = false },
                onCreateFolder = { viewModel.createFolderAndMoveSelected(it); showMoveDialog = false }
            )
        }
        return
    }

    val shelfScroll = rememberLazyListState()
    val collapseOffset = with(LocalDensity.current) { DesignTokens.Space16.roundToPx() }
    val headerCollapsed by remember(shelfScroll, collapseOffset) {
        derivedStateOf {
            shelfScroll.firstVisibleItemIndex > 0 || shelfScroll.firstVisibleItemScrollOffset >= collapseOffset
        }
    }
    var layoutExpanded by remember { mutableStateOf(false) }
    BackHandler(layoutExpanded) { layoutExpanded = false }
    LaunchedEffect(headerCollapsed) {
        if (headerCollapsed) showTopMenu = false
        layoutExpanded = false
    }
    val shelfActions: @Composable () -> Unit = {
        if (layoutExpanded) {
            BookLayoutSwitch(
                viewMode,
                onSelected = {
                    viewMode = it
                    layoutExpanded = false
                },
                allowFourColumns = true,
                compact = true
            )
        } else {
            IconButton(
                onClick = { layoutExpanded = true },
                modifier = Modifier.size(32.dp)
            ) {
                val icon = when (viewMode) {
                    1 -> Icons.AutoMirrored.Filled.ViewList
                    2 -> Icons.Default.GridOn
                    else -> Icons.Default.GridView
                }
                Icon(icon, contentDescription = "切换书架视图", modifier = Modifier.size(20.dp))
            }
        }
        Icon(
            if (showSearch) Icons.Default.Close else Icons.Default.Search,
            contentDescription = if (showSearch) "关闭搜索" else "搜索书架",
            modifier = Modifier.clickable {
                layoutExpanded = false
                showSearch = !showSearch
                if (showSearch) scope.launch { shelfScroll.scrollToItem(0) }
            }
        )
        if (state.managementMode) {
            Text("完成", modifier = Modifier.clickable { viewModel.setManagementMode(false) })
        } else if (!headerCollapsed) {
            Box {
                Icon(
                    Icons.Default.MoreVert,
                    contentDescription = "更多",
                    modifier = Modifier.clickable { showTopMenu = true }
                )
                DropdownMenu(expanded = showTopMenu, onDismissRequest = { showTopMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("排序与筛选") },
                        onClick = { showTopMenu = false; onSortClick() }
                    )
                    listOf("全部来源", "本地", "OPDS", "云端").forEachIndexed { index, source ->
                        DropdownMenuItem(
                            text = { Text(if (index == sourceFilter) "✓ $source" else source) },
                            onClick = {
                                sourceFilter = index
                                showTopMenu = false
                            }
                        )
                    }
                }
            }
        }
    }
    val shelfLayer = rememberGraphicsLayer()
    val shelfPosition = remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = shelfScroll,
            modifier = Modifier.fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .onGloballyPositioned { shelfPosition.value = it.positionInRoot() }
                .drawWithContent {
                    shelfLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(shelfLayer)
                },
            contentPadding = PaddingValues(
                start = DesignTokens.PagePadding,
                end = DesignTokens.PagePadding,
                bottom = screenPadding.calculateBottomPadding() + DesignTokens.Space16
            ),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Space16)
        ) {
            item(key = "shelf-header") {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(top = screenPadding.calculateTopPadding())
                        .height(48.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!headerCollapsed) {
                        Text(
                            if (state.managementMode) "已选 ${state.selectedIds.size} 本" else "我的书架",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.displaySmall
                        )
                        Row(
                            modifier = Modifier.animateContentSize(alignment = Alignment.CenterEnd),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            shelfActions()
                        }
                    }
                }
            }
            if (showSearch) {
                item {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = viewModel::setQuery,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        placeholder = { Text("搜索书名或作者") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )
                }
            }
            if (showContinueReadingCards && featuredBook != null && !state.managementMode) {
                item {
                    ContinueReadingHero(
                        book = featuredBook,
                        onReadClick = {
                            featuredBook.serverBookId()?.let(onRemoteReadClick) ?: onReadClick(featuredBook.id)
                        }
                    )
                }
            }
            if (!state.managementMode) {
                item { SectionHeader("文件夹", "查看全部 ›", onFoldersClick) }
                if (state.folders.isNotEmpty()) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.folders, key = { it.id }) { folder ->
                                Column(
                                    modifier = Modifier.width(104.dp)
                                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                                        .clickable { onFolderClick(folder.id) }
                                        .padding(10.dp)
                                ) {
                                    Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${state.folderCounts[folder.id] ?: 0} 本", color = DesignTokens.SoftText)
                                }
                            }
                        }
                    }
                }
            }
            if (state.managementMode) {
                item {
                    ShelfSelectionActions(
                        state = state,
                        books = visibleBooks,
                        viewModel = viewModel,
                        onMove = { showMoveDialog = true }
                    )
                }
            }
            if (state.isLoading) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            if (visibleBooks.isNotEmpty()) {
                if (!state.managementMode) {
                    item {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("全部书籍", style = MaterialTheme.typography.titleLarge)
                            TextButton(onClick = onRecentReadingClick) { Text("最近阅读") }
                        }
                    }
                }
                shelfBookItems(
                    books = visibleBooks,
                    viewMode = viewMode,
                    state = state,
                    onOpen = { book -> book.serverBookId()?.let(onRemoteBookClick) ?: onBookClick(book.id) },
                    onSelect = { viewModel.toggleBookSelection(it.id) },
                    onLongPress = { viewModel.beginSelection(it.id) }
                )
                if (state.hasMore) item("load-more") {
                    LaunchedEffect(state.visibleBooks.size) { viewModel.loadNextPage() }
                    Spacer(Modifier.height(12.dp))
                }
            }
            if (!hasBooks) {
                item {
                    ImportLocalBookCard(
                        message = importState.message,
                        isImporting = importState.isImporting,
                        onImportClick = { picker.launch(supportedBookMimeTypes) }
                    )
                }
            } else if (visibleBooks.isEmpty()) {
                item {
                    SoftCard(color = DesignTokens.WarmCard) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "没有匹配的书籍",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text("换个关键词再试试", color = DesignTokens.SoftText)
                        }
                    }
                }
            }
        }
        if (headerCollapsed) {
            Box(
                modifier = Modifier.align(Alignment.TopEnd)
                    .padding(top = screenPadding.calculateTopPadding(), end = DesignTokens.PagePadding)
                    .height(48.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(
                    modifier = Modifier
                        .floatingGlass(shelfLayer, shelfPosition, compact = true)
                        .animateContentSize(alignment = Alignment.CenterEnd)
                        .padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    shelfActions()
                }
            }
        }
    }

    if (showMoveDialog) {
        MoveToFolderDialog(
            folders = state.folders,
            selectedCount = state.selectedIds.size,
            onDismiss = { showMoveDialog = false },
            onMoveToUnfiled = {
                viewModel.moveSelectedToFolder(null)
                showMoveDialog = false
            },
            onMoveToFolder = {
                viewModel.moveSelectedToFolder(it)
                showMoveDialog = false
            },
            onCreateFolder = {
                viewModel.createFolderAndMoveSelected(it)
                showMoveDialog = false
            }
        )
    }

}

@OptIn(ExperimentalFoundationApi::class)
internal fun LazyListScope.shelfBookItems(
    books: List<LocalBook>,
    viewMode: Int,
    state: ShelfUiState,
    onOpen: (LocalBook) -> Unit,
    onSelect: (LocalBook) -> Unit,
    onLongPress: (LocalBook) -> Unit
) {
    val columns = bookLayoutColumns(viewMode)
    items(books.chunked(columns), key = { it.first().id }) { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { book ->
                val selected = book.id in state.selectedIds
                val click = { if (state.managementMode) onSelect(book) else onOpen(book) }
                val modifier = Modifier.weight(1f).combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onLongClick = { if (!state.managementMode) onLongPress(book) },
                    onClick = click
                )
                if (columns == 1) {
                    Row(
                        modifier.padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ShelfBookCover(book, 75.dp, 50.dp, state.isPinned(book))
                        Column(Modifier.weight(1f)) {
                            Text(book.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(book.author.orEmpty())
                            if (book.progress.percent > 0f) Text("${(book.progress.percent * 100).toInt()}%")
                        }
                        if (state.managementMode) ShelfSelectionMark(selected)
                    }
                } else {
                    BoxWithConstraints(modifier) {
                        val coverHeight = maxWidth * 1.5f
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box {
                                BookCover(book.title, width = null, height = coverHeight, imageUri = book.coverUri)
                                BookCoverLabels(
                                    author = book.author,
                                    format = book.remoteFormat ?: book.format.displayName,
                                    category = book.category,
                                    leadingBadge = if (state.isPinned(book)) ({ ShelfPinBadge() }) else null,
                                    trailingBadge = if (state.managementMode) ({ ShelfSelectionMark(selected) }) else null
                                )
                            }
                            BookCardTitle(book.title, fontWeight = FontWeight.SemiBold)
                            if (book.progress.percent > 0f) {
                                WarmProgress(book.progress.percent, Modifier.fillMaxWidth())
                            } else {
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                }
            }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun ShelfBookCover(book: LocalBook, height: androidx.compose.ui.unit.Dp, width: androidx.compose.ui.unit.Dp?, pinned: Boolean) {
    Box {
        BookCover(book.title, width = width, height = height, imageUri = book.coverUri)
        if (pinned) {
            ShelfPinBadge(Modifier.align(Alignment.TopStart).padding(4.dp))
        }
    }
}

@Composable
private fun ShelfPinBadge(modifier: Modifier = Modifier) {
    Text(
        "置顶",
        modifier = modifier
            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        color = MaterialTheme.colorScheme.onPrimary,
        style = MaterialTheme.typography.labelSmall
    )
}

@Composable
internal fun ShelfSelectionActions(
    state: ShelfUiState,
    books: List<LocalBook>,
    viewModel: ShelfViewModel,
    onMove: (() -> Unit)? = null
) {
    var confirmRemove by remember { mutableStateOf(false) }
    val hasSelection = state.selectedBooks.isNotEmpty()
    val allSelected = books.isNotEmpty() && books.all { it.id in state.selectedIds }
    val pinned = hasSelection && state.selectedBooks.all(state::isPinned)
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = {
                if (allSelected) viewModel.clearSelection() else viewModel.selectBooks(books.map { it.id })
            }) { Text(if (allSelected) "取消全选" else "全选") }
            TextButton(enabled = hasSelection, onClick = { viewModel.setSelectedPinned(!pinned) }) {
                Text(if (pinned) "取消置顶" else "置顶")
            }
            if (onMove != null) {
                TextButton(
                    enabled = hasSelection && state.selectedBooks.none { it.id.startsWith("server:") },
                    onClick = onMove
                ) { Text("移入文件夹") }
            }
            TextButton(enabled = hasSelection, onClick = { confirmRemove = true }) { Text("移出书架") }
        }
        state.pinMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    if (confirmRemove) AlertDialog(
        onDismissRequest = { confirmRemove = false },
        title = { Text("移出书架？") },
        text = { Text("移出所选 ${state.selectedBooks.size} 本书，书籍文件会保留。") },
        confirmButton = {
            TextButton(onClick = { confirmRemove = false; viewModel.removeSelectedFromShelf() }) { Text("移出") }
        },
        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("取消") } }
    )
}

@Composable
private fun ShelfBatchContent(
    books: List<LocalBook>,
    selectedIds: Set<String>,
    onToggle: (String) -> Unit,
    onSelectAll: () -> Unit,
    onDone: () -> Unit,
    onMove: () -> Unit,
    onFavorite: () -> Unit,
    onRemove: () -> Unit,
    onExportSelected: (List<LocalBook>) -> Unit
) {
    var showMore by remember { mutableStateOf(false) }
    val hasSelection = selectedIds.isNotEmpty()
    val allSelected = books.isNotEmpty() && books.all { it.id in selectedIds }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().padding(horizontal = DesignTokens.PagePadding).padding(bottom = 78.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(68.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (allSelected) "取消全选" else "全选",
                    modifier = Modifier.clickable(onClick = onSelectAll),
                    color = DesignTokens.Accent,
                    style = MaterialTheme.typography.titleMedium
                )
                Text("已选择 ${selectedIds.size} 本", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("完成", modifier = Modifier.clickable(onClick = onDone), color = DesignTokens.Accent, style = MaterialTheme.typography.titleMedium)
            }
            SoftCard(color = DesignTokens.WarmCard, contentPadding = 14.dp) {
                Text("ⓘ  已选择 ${selectedIds.size} 本书，可进行批量管理操作", color = DesignTokens.SoftText)
            }
            Spacer(Modifier.height(DesignTokens.Space16))
            if (books.isEmpty()) {
                SoftCard { Text("书架中暂无可批量管理的本地书籍", color = DesignTokens.SoftText) }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space12),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Space16),
                    contentPadding = PaddingValues(bottom = DesignTokens.Space16)
                ) {
                    gridItems(books, key = { it.id }) { book ->
                        BatchBookCard(book, book.id in selectedIds) { onToggle(book.id) }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(76.dp)
                .background(MaterialTheme.colorScheme.surface)
                .border(0.5.dp, DesignTokens.Hairline, RoundedCornerShape(0.dp))
                .padding(horizontal = DesignTokens.Space8),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BatchToolbarAction(Icons.Default.CreateNewFolder, "加入文件夹", hasSelection, onMove)
            BatchToolbarAction(Icons.Default.FavoriteBorder, "收藏", hasSelection, onFavorite)
            BatchToolbarAction(Icons.Default.Download, "导出", hasSelection) {
                onExportSelected(books.filter { it.id in selectedIds })
            }
            BatchToolbarAction(Icons.Default.RemoveCircleOutline, "移出书架", hasSelection, onRemove)
            Box {
                BatchToolbarAction(Icons.Default.MoreVert, "更多", hasSelection) { showMore = true }
                DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }) {
                    DropdownMenuItem(text = { Text("取消选择") }, onClick = { showMore = false; onDone() })
                }
            }
        }
    }
}

private fun exportBooksToFolder(
    contentResolver: ContentResolver,
    folderUri: Uri,
    books: List<LocalBook>
): String {
    runCatching {
        contentResolver.takePersistableUriPermission(
            folderUri,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
    }

    var exported = 0
    val failures = mutableListOf<String>()
    books.forEach { book ->
        var destinationUri: Uri? = null
        try {
            val extension = book.format.extension
            val sourceFile = File(book.uri)
            val shouldBundleMarkdown = book.format == com.aibook.android.core.model.BookFormat.MARKDOWN && sourceFile.isFile
            val outputExtension = if (shouldBundleMarkdown) "zip" else extension
            val safeTitle = book.title
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                .trim()
                .ifBlank { "未命名书籍" }
            val mimeType = if (shouldBundleMarkdown) {
                "application/zip"
            } else {
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
                    ?: "application/octet-stream"
            }
            destinationUri = DocumentsContract.createDocument(
                contentResolver,
                folderUri,
                mimeType,
                "$safeTitle.$outputExtension"
            ) ?: error("无法在目标文件夹创建文件")

            if (shouldBundleMarkdown) {
                val output = contentResolver.openOutputStream(destinationUri)
                    ?: error("无法写入目标文件")
                ZipOutputStream(output.buffered()).use { zip ->
                    zip.putNextEntry(ZipEntry("book.${book.format.extension}"))
                    sourceFile.inputStream().buffered().use { it.copyTo(zip) }
                    zip.closeEntry()
                    sourceFile.parentFile?.let { parent ->
                        collectExportFiles(parent)
                            .filter { it.canonicalFile != sourceFile.canonicalFile }
                            .forEach { asset ->
                                val relativePath = asset.relativeTo(parent).invariantSeparatorsPath
                                require(isSafeExportPath(relativePath)) { "书籍资源路径无效" }
                                zip.putNextEntry(ZipEntry(relativePath))
                                asset.inputStream().buffered().use { it.copyTo(zip) }
                                zip.closeEntry()
                            }
                    }
                }
            } else {
                val input = if (sourceFile.isFile) {
                    sourceFile.inputStream()
                } else {
                    contentResolver.openInputStream(Uri.parse(book.uri))
                        ?: error("无法读取源文件")
                }
                input.use { source ->
                    contentResolver.openOutputStream(destinationUri, "w")
                        ?.use { output -> source.copyTo(output) }
                        ?: error("无法写入目标文件")
                }
            }
            exported++
        } catch (error: Exception) {
            destinationUri?.let { runCatching { DocumentsContract.deleteDocument(contentResolver, it) } }
            failures += "${book.title}: ${error.message ?: "导出失败"}"
        }
    }

    return when {
        failures.isEmpty() -> "已导出 $exported 本书"
        exported == 0 -> "导出失败：${failures.take(2).joinToString("；")}"
        else -> "已导出 $exported 本，失败 ${failures.size} 本：${failures.take(2).joinToString("；")}"
    }
}

private fun collectExportFiles(directory: File): List<File> = directory.listFiles().orEmpty().flatMap { child ->
    if (runCatching { child.canonicalFile != child.absoluteFile }.getOrDefault(true)) {
        emptyList()
    } else if (child.isDirectory) {
        collectExportFiles(child)
    } else if (child.isFile) {
        listOf(child)
    } else {
        emptyList()
    }
}

private fun isSafeExportPath(path: String): Boolean =
    path.isNotBlank() && !path.startsWith('/') && !path.contains('\\') &&
        path.split('/').none { it.isBlank() || it == "." || it == ".." }

@Composable
private fun BatchBookCard(book: LocalBook, selected: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(DesignTokens.RadiusMedium),
        colors = CardDefaults.cardColors(containerColor = DesignTokens.CardBackground),
        elevation = CardDefaults.cardElevation(defaultElevation = DesignTokens.SoftShadow)
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box {
                BookCover(book.title, width = null, height = 112.dp, imageUri = book.coverUri)
                Box(
                    modifier = Modifier.align(Alignment.TopEnd).size(28.dp)
                        .background(if (selected) DesignTokens.Accent else Color.White.copy(alpha = 0.94f), RoundedCornerShape(7.dp))
                        .border(1.dp, DesignTokens.Accent.copy(alpha = 0.65f), RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) Icon(Icons.Default.CheckCircle, "已选择", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
            Text(book.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
            Text(
                book.author ?: "未知作者",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = DesignTokens.SoftText,
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                if (book.progress.percent > 0f) "已读 ${(book.progress.percent * 100).toInt()}%" else "未读",
                color = DesignTokens.SoftText,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun BatchToolbarAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = label, tint = if (enabled) DesignTokens.AccentDark else DesignTokens.SoftText.copy(alpha = 0.45f))
        Text(label, color = if (enabled) DesignTokens.TextPrimary else DesignTokens.SoftText.copy(alpha = 0.45f), style = MaterialTheme.typography.labelSmall)
    }
}




@Composable
private fun ShelfSelectionMark(selected: Boolean) {
    Icon(
        imageVector = Icons.Default.CheckCircle,
        contentDescription = "选择",
        tint = if (selected) DesignTokens.Accent else DesignTokens.SoftText,
        modifier = Modifier.size(24.dp)
    )
}

private fun shelfFormatLabel(book: LocalBook): String =
    book.format.displayName.firstOrNull()?.uppercaseChar()?.toString().orEmpty()

private fun LocalBook.isServerBook(): Boolean = id.startsWith("server:")

private fun LocalBook.serverBookId(): Long? =
    id.takeIf { isServerBook() }?.removePrefix("server:")?.toLongOrNull()

private fun LocalBook.isOpdsSource(): Boolean =
    source.equals("OPDS", ignoreCase = true) || uri.contains("/downloads/", ignoreCase = true)

private fun LocalBook.isLocalSource(): Boolean = !isServerBook() && !isOpdsSource()



@Composable
private fun MoveToFolderDialog(
    folders: List<ShelfFolder>,
    selectedCount: Int,
    onDismiss: () -> Unit,
    onMoveToUnfiled: () -> Unit,
    onMoveToFolder: (String) -> Unit,
    onCreateFolder: (String) -> Unit
) {
    var newFolderName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("移动 $selectedCount 本书", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("选择目标文件夹，或新建文件夹后移动。", color = DesignTokens.SoftText)
                FolderTargetRow(
                    icon = Icons.Default.Folder,
                    title = "未分组",
                    subtitle = "从当前文件夹移出",
                    onClick = onMoveToUnfiled
                )
                folders.forEach { folder ->
                    FolderTargetRow(
                        icon = Icons.Default.Folder,
                        title = folder.name,
                        subtitle = "移动到此文件夹",
                        onClick = { onMoveToFolder(folder.id) }
                    )
                }
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("新建文件夹名称") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = newFolderName.isNotBlank(),
                onClick = { onCreateFolder(newFolderName) }
            ) {
                Icon(Icons.Default.CreateNewFolder, contentDescription = null)
                Text("新建并移动")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun FolderTargetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFF8F4F0), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = DesignTokens.Accent)
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(subtitle, color = DesignTokens.SoftText, style = MaterialTheme.typography.bodySmall)
        }
    }
}


@Composable
private fun ImportLocalBookCard(
    message: String,
    isImporting: Boolean,
    onImportClick: () -> Unit
) {
    SoftCard(color = DesignTokens.WarmCard) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.AddBusiness, contentDescription = null, tint = DesignTokens.Accent)
            Column(Modifier.weight(1f)) {
                Text(
                    "导入本地书籍",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(message, color = DesignTokens.SoftText)
            }
            Button(
                enabled = !isImporting,
                onClick = onImportClick
            ) {
                if (isImporting) {
                    CircularProgressIndicator()
                } else {
                    Text("导入")
                }
            }
        }
    }
}

@Composable
private fun ContinueReadingHero(
    book: LocalBook,
    onReadClick: () -> Unit
) {
    SoftCard(
        modifier = Modifier.clickable(onClick = onReadClick),
        color = MaterialTheme.colorScheme.surface,
        contentPadding = DesignTokens.Space12
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space8)) {
            Text("◷", color = DesignTokens.Accent, style = MaterialTheme.typography.titleMedium)
            Text("继续阅读", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(DesignTokens.Space8))
        Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space12), verticalAlignment = Alignment.CenterVertically) {
            BookCover(
                title = book.title,
                width = 62.dp,
                height = 88.dp,
                imageUri = book.coverUri,
                placeholderTitleMaxLength = 8,
                placeholderMaxLines = 4
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DesignTokens.Space4)) {
                Text(book.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(book.author ?: "未知作者", color = DesignTokens.SoftText, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space8)) {
                    WarmProgress(book.progress.percent, Modifier.weight(1f))
                    Text("${(book.progress.percent * 100).toInt()}%", color = DesignTokens.SoftText, style = MaterialTheme.typography.bodySmall)
                }
                Text(book.progress.chapterTitle ?: book.progress.positionLabel ?: "继续上次阅读", color = DesignTokens.SoftText, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                Button(
                    onClick = onReadClick,
                    colors = ButtonDefaults.buttonColors(containerColor = DesignTokens.Accent),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                    modifier = Modifier.align(Alignment.End).height(36.dp),
                    contentPadding = PaddingValues(horizontal = DesignTokens.Space16, vertical = 0.dp)
                ) { Text("继续阅读") }
            }
        }
    }
}
