package com.aibook.android.feature.server

import com.aibook.android.ui.design.LocalFloatingBarContentPadding
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.PaddingValues
import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.aibook.android.core.data.repository.ServerRepository
import com.aibook.android.core.network.api.BookCategory
import com.aibook.android.core.network.api.BookTag
import com.aibook.android.core.network.api.PersonalLibrary
import com.aibook.android.core.network.api.PersonalLibraryHome
import com.aibook.android.core.network.api.dto.BookDTO
import com.aibook.android.di.ServiceLocator
import com.aibook.android.ui.design.BookCardTitle
import com.aibook.android.ui.design.BookCover
import com.aibook.android.ui.design.BookCoverLabels
import com.aibook.android.ui.design.ExpandableBookLayoutSwitch
import com.aibook.android.ui.design.DesignTokens
import com.aibook.android.ui.design.FloatingGlassIconButton
import com.aibook.android.ui.design.floatingGlass
import com.aibook.android.ui.design.FloatingGlassNavigation
import com.aibook.android.ui.design.FloatingNavigationItem
import com.aibook.android.ui.design.compactFloatingNavigationHeight
import com.aibook.android.ui.design.SoftCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import coil3.compose.AsyncImage

private const val CLOUD_TABS_KEY = "tabs"

private data class CloudContent(
    val books: List<BookDTO> = emptyList(),
    val collections: List<PersonalLibrary> = emptyList(),
    val more: Boolean = false,
    val home: PersonalLibraryHome? = null
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun CloudStoreScreen(
    layout: CloudLayout,
    onConnect: () -> Unit,
    onBook: (Long) -> Unit,
    onBookList: (Long) -> Unit,
    onLibrary: (Long) -> Unit,
    onLibraryList: (Long, Long) -> Unit,
    onCreateList: () -> Unit,
    onBack: () -> Unit = {},
    libraryId: Long? = null,
    libraryListId: Long? = null,
    globalListId: Long? = null,
    onEditBookList: (() -> Unit)? = null,
    onAudiobooks: (() -> Unit)? = null
) {
    val application = LocalContext.current.applicationContext as Application
    val repository = remember(application) { ServiceLocator.get(application).serverRepository }
    val loggedIn by repository.isLoggedIn.collectAsState(initial = null)
    val accountName by repository.username.collectAsState(initial = null)
    val serverUrl by repository.serverUrl.collectAsState(initial = "")
    var tab by rememberSaveable(libraryId, libraryListId) { mutableIntStateOf(0) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var format by rememberSaveable { mutableStateOf<String?>(null) }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var tagId by rememberSaveable(serverUrl, accountName) { mutableStateOf<Long?>(null) }
    var byTitle by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(layout, loggedIn) {
        if (loggedIn == true && !layout.initialized) {
            try {
                layout.restore(repository.personalLibraries().cloudView())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep the default layout and retry when the screen is reopened.
            }
        }
    }
    var filterOpen by remember { mutableStateOf(false) }
    var globalListTitle by remember(globalListId) { mutableStateOf<String?>(null) }
    var library by remember(libraryId, loggedIn, serverUrl, accountName) { mutableStateOf<PersonalLibrary?>(null) }
    val browseScroll = rememberLazyListState()
    val searchScroll = rememberLazyListState()
    val tabs = if (libraryId == null) {
        listOf("书库", "收藏", "书单", "图书馆")
    } else {
        listOf("首页", "书架", "书单", "收藏")
    }
    val searchLabel = when {
        libraryListId != null || globalListId != null -> "搜索当前书单"
        libraryId != null && tab == 2 -> "搜索馆内书单"
        libraryId != null -> "搜索当前图书馆"
        else -> listOf("搜索云端书库", "搜索收藏", "搜索书单", "搜索图书馆")[tab]
    }
    val exitSearch = {
        searching = false
        query = ""
    }
    BackHandler(searching, onBack = exitSearch)
    LaunchedEffect(searching, query) {
        if (searching) searchScroll.scrollToItem(0)
    }

    var categories by remember(loggedIn, serverUrl, accountName) { mutableStateOf(emptyList<BookCategory>()) }
    var tags by remember(loggedIn, serverUrl, accountName) { mutableStateOf<List<BookTag>?>(null) }
    var tagError by remember(loggedIn, serverUrl, accountName) { mutableStateOf(false) }
    var categoryError by remember { mutableStateOf(false) }
    LaunchedEffect(filterOpen, loggedIn, serverUrl, accountName) {
        if (filterOpen && loggedIn == true && categories.isEmpty()) {
            try {
                categories = repository.personalLibraries().categories()
                categoryError = false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                categoryError = true
            }
        }
    }

    val requestKey = listOf(
        loggedIn, serverUrl, accountName, libraryId, libraryListId, globalListId,
        tab, searching, query, format, categoryId, byTitle, tagId
    )
    var data by remember(requestKey) { mutableStateOf(CloudContent()) }
    var page by remember(requestKey) { mutableIntStateOf(0) }
    var retry by remember(requestKey) { mutableIntStateOf(0) }
    var loading by remember(requestKey) { mutableStateOf(true) }
    var error by remember(requestKey) { mutableStateOf<String?>(null) }
    LaunchedEffect(requestKey, page, retry) {
        if (loggedIn != true) return@LaunchedEffect
        if (searching && query.isBlank()) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        error = null
        try {
            if (searching) delay(250)
            val keyword = query.trim()
            val next = if (globalListId != null) {
                val list = repository.getBookList(globalListId).getOrThrow()
                globalListTitle = list.name
                CloudContent(books = list.books.filter { book ->
                    book.title.contains(keyword, true) || book.author.orEmpty().contains(keyword, true)
                })
            } else if (libraryId != null) {
                val api = repository.personalLibraries()
                val current = library ?: api.library(libraryId).also { library = it }
                when {
                    libraryListId != null -> api.books(libraryId, page, keyword, false, libraryListId).let {
                        CloudContent(books = it.content, more = it.hasMore)
                    }
                    tab == 2 -> CloudContent(collections = current.lists.filter { it.name.contains(keyword, true) })
                    tab == 0 && !searching -> api.home(libraryId).let {
                        CloudContent(home = it)
                    }
                    else -> api.books(libraryId, page, keyword, tab == 3, null).let {
                        CloudContent(books = it.content, more = it.hasMore)
                    }
                }
            } else {
                loadCloudContent(repository, tab, page, keyword, format, categoryId, byTitle, tagId)
            }
            data = if (page == 0) next else CloudContent(
                books = (data.books + next.books).distinctBy(BookDTO::id),
                collections = (data.collections + next.collections).distinctBy(PersonalLibrary::id),
                more = next.more
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            error = if (page == 0) "加载失败，请检查服务连接" else "加载下一页失败"
        } finally {
            loading = false
        }
    }

    val showTabs = !searching && loggedIn == true && libraryListId == null && globalListId == null
    val floatingTabs = remember(tabs) { tabs.map { FloatingNavigationItem(it) } }
    val floatingHeader: (@Composable (GraphicsLayer, State<Offset>, State<Offset>) -> Unit)? = if (showTabs) {
        { pageLayer, pagePosition, screenOffset ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FloatingGlassNavigation(
                    items = floatingTabs,
                    selectedIndex = tab,
                    pageLayer = pageLayer,
                    pagePosition = pagePosition,
                    onSelected = {
                        tab = it
                        filterOpen = false
                    },
                    modifier = Modifier.weight(1f, fill = false).widthIn(max = 240.dp),
                    compact = true
                )
                if (tab == 0 && libraryId == null) {
                    Box(Modifier.padding(end = 12.dp)) {
                        FloatingGlassIconButton(
                            icon = Icons.Default.FilterList,
                            label = "筛选",
                            expanded = filterOpen,
                            pageLayer = pageLayer,
                            pagePosition = pagePosition,
                            onClick = { filterOpen = !filterOpen }
                        )
                        val panelShape = RoundedCornerShape(20.dp)
                        // The popup and the list have different window origins.
                        DropdownMenu(
                            expanded = filterOpen,
                            onDismissRequest = { filterOpen = false },
                            shape = panelShape,
                            containerColor = Color.Transparent,
                            shadowElevation = 0.dp,
                            modifier = Modifier.floatingGlass(
                                pageLayer = pageLayer,
                                pagePosition = screenOffset,
                                compact = true,
                                popupShape = panelShape
                            )
                        ) {
                            var expandedSection by remember { mutableStateOf<String?>(null) }
                            LaunchedEffect(filterOpen) {
                                if (!filterOpen) expandedSection = null
                            }
                            Column(
                                // Bound the menu's intrinsic width before measuring the wrapping chips.
                                Modifier.width(310.dp).padding(horizontal = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("筛选书库", style = MaterialTheme.typography.titleMedium)
                                    TextButton(onClick = {
                                        categoryId = null
                                        format = null
                                        tagId = null
                                        byTitle = false
                                    }) { Text("重置") }
                                }
                                val categoryName = categories.firstOrNull { it.id == categoryId }?.name
                                    ?: if (categoryId == null) "全部" else "已选"
                                DropdownMenuItem(
                                    text = { Text("分类 · $categoryName", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    trailingIcon = { Text(if (expandedSection == "分类") "▴" else "▾") },
                                    onClick = {
                                        expandedSection = if (expandedSection == "分类") null else "分类"
                                    }
                                )
                                if (expandedSection == "分类") {
                                    if (categoryError) Text("分类加载失败", style = MaterialTheme.typography.labelSmall)
                                    DropdownMenuItem(
                                        text = { Text(if (categoryId == null) "全部 ✓" else "全部") },
                                        onClick = {
                                            categoryId = null
                                            expandedSection = null
                                        }
                                    )
                                    categories.forEach { category ->
                                        DropdownMenuItem(
                                            text = { Text(category.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            trailingIcon = { if (categoryId == category.id) Text("✓") },
                                            onClick = {
                                                categoryId = category.id
                                                expandedSection = null
                                            }
                                        )
                                    }
                                }
                                DropdownMenuItem(
                                    text = { Text("格式 · ${format ?: "全部"}") },
                                    trailingIcon = { Text(if (expandedSection == "格式") "▴" else "▾") },
                                    onClick = {
                                        expandedSection = if (expandedSection == "格式") null else "格式"
                                    }
                                )
                                if (expandedSection == "格式") {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(null, "EPUB", "TXT", "PDF", "CBZ", "MOBI", "AZW3").forEach { value ->
                                            FilterChip(
                                                selected = format == value,
                                                onClick = {
                                                    format = value
                                                    expandedSection = null
                                                },
                                                label = { Text(value ?: "全部") }
                                            )
                                        }
                                    }
                                }
                                val tagName = tags?.firstOrNull { it.id == tagId }?.name
                                    ?: if (tagId == null) "全部" else "已选"
                                DropdownMenuItem(
                                    text = { Text("标签 · $tagName", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    trailingIcon = { Text(if (expandedSection == "标签") "▴" else "▾") },
                                    onClick = {
                                        expandedSection = if (expandedSection == "标签") null else "标签"
                                    }
                                )
                                if (filterOpen && expandedSection == "标签") {
                                    var tagQuery by remember { mutableStateOf("") }
                                    LaunchedEffect(serverUrl, accountName) {
                                        if (tags == null) {
                                            tagError = false
                                            try {
                                                tags = repository.personalLibraries().tags().sortedBy { it.name }
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } catch (_: Exception) {
                                                tagError = true
                                            }
                                        }
                                    }
                                    OutlinedTextField(
                                        value = tagQuery,
                                        onValueChange = { tagQuery = it },
                                        label = { Text("搜索标签名称") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true
                                    )
                                    val matchingTags = remember(tags, tagQuery) {
                                        tags.orEmpty().filter { it.name.contains(tagQuery.trim(), ignoreCase = true) }
                                    }
                                    DropdownMenuItem(
                                        text = { Text(if (tagId == null) "全部 ✓" else "全部") },
                                        onClick = {
                                            tagId = null
                                            expandedSection = null
                                        }
                                    )
                                    when {
                                        tagError -> Text("标签加载失败，收起后可重新展开")
                                        tags == null -> Text("正在加载标签…")
                                        matchingTags.isEmpty() -> Text("没有匹配的标签")
                                    }
                                    matchingTags.take(20).forEach { tag ->
                                        DropdownMenuItem(
                                            text = { Text(tag.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            trailingIcon = { if (tagId == tag.id) Text("✓") },
                                            onClick = {
                                                tagId = tag.id
                                                expandedSection = null
                                            }
                                        )
                                    }
                                    if (matchingTags.size > 20) Text("显示前 20 项，可输入名称缩小范围")
                                }
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { byTitle = !byTitle }) {
                                        Text(if (byTitle) "按书名 ▾" else "最近入库 ▾")
                                    }
                                    key(filterOpen) {
                                        ExpandableBookLayoutSwitch(
                                            selectedIndex = layout.index,
                                            onSelected = layout::select,
                                            modifier = Modifier.animateContentSize(alignment = Alignment.CenterEnd)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    ExpandableBookLayoutSwitch(
                        selectedIndex = layout.index,
                        onSelected = layout::select,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                }
            }
        }
    } else {
        null
    }

    val screenPadding = LocalFloatingBarContentPadding.current
    val topInset = screenPadding.calculateTopPadding()
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (searching) {
            val focus = remember { FocusRequester() }
            Row(
                Modifier.padding(start = 12.dp, end = 12.dp, top = topInset),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = exitSearch) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    placeholder = { Text(searchLabel) },
                    singleLine = true
                )
            }
            LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
        }
        FloatingCloudStoreList(
            state = if (searching) searchScroll else browseScroll,
            contentPadding = PaddingValues(
                top = if (searching) 0.dp else topInset,
                bottom = screenPadding.calculateBottomPadding()
            ),
            floatingHeader = floatingHeader
        ) {
            if (!searching) {
                item("title") {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (libraryId != null || globalListId != null) {
                            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
                        }
                        Column(Modifier.weight(1f)) {
                            val title = if (globalListId != null) {
                                globalListTitle ?: "书单"
                            } else if (libraryListId != null) {
                                library?.lists?.firstOrNull { it.id == libraryListId }?.name ?: "书单"
                            } else {
                                library?.name ?: if (libraryId == null) "云端书城" else "图书馆"
                            }
                            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            if (libraryId == null && globalListId == null && loggedIn == true) {
                                Text("汗牛充栋 · 已登录", color = MaterialTheme.colorScheme.primary)
                            } else if (libraryListId == null) {
                                library?.let { Text("${it.bookCount} 本藏书") }
                            }
                        }
                        if (loggedIn == true) {
                            if (!showTabs) {
                                ExpandableBookLayoutSwitch(layout.index, layout::select)
                            }
                            onEditBookList?.let { action -> TextButton(onClick = action) { Text("编辑") } }
                            onAudiobooks?.let { action -> TextButton(onClick = action) { Text("听书") } }
                            IconButton(onClick = { searching = true }) { Icon(Icons.Default.Search, "搜索") }
                        }
                    }
                }
                if (libraryId != null && libraryListId == null && library != null) {
                    item("library-cover") {
                        LibraryArtwork(library!!, repository, Modifier.padding(horizontal = 16.dp), height = 140)
                    }
                }
                if (showTabs) {
                    stickyHeader(CLOUD_TABS_KEY) {
                        Spacer(Modifier.fillMaxWidth().height(compactFloatingNavigationHeight))
                    }
                }
            }
            when {
                loggedIn == null -> item { CircularProgressIndicator(Modifier.padding(16.dp).size(24.dp)) }
                loggedIn == false -> item {
                    TextButton(onClick = onConnect) { Text("连接并登录汗牛充栋") }
                }
                searching && query.isBlank() -> item { Text("输入关键词查看结果", Modifier.padding(16.dp)) }
                else -> {
                    if (libraryId == null && globalListId == null && tab == 2 && !searching) {
                        item { TextButton(onClick = onCreateList) { Text("新建书单") } }
                    }
                    if (data.collections.isNotEmpty()) {
                        collectionRows(
                            data.collections,
                            columns = layout.columns,
                            repository = repository,
                            showArtwork = libraryId == null && tab == 3
                        ) { collection ->
                            when {
                                libraryId != null -> onLibraryList(libraryId, collection.id)
                                tab == 3 -> onLibrary(collection.id)
                                else -> onBookList(collection.id)
                            }
                        }
                    }
                    data.home?.let { home ->
                        listOf("继续阅读" to home.continuing, "精选馆藏" to home.featured, "最近加入" to home.recent)
                            .forEach { (label, books) ->
                                if (books.isNotEmpty()) {
                                    item { Text(label, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium) }
                                    bookRows(books, layout.columns, repository::resolveCoverUrl, onBook)
                                }
                            }
                        if (home.lists.isNotEmpty() && libraryId != null) {
                            item { Text("推荐书单", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium) }
                            collectionRows(home.lists, layout.columns, repository) {
                                onLibraryList(libraryId, it.id)
                            }
                        }
                    }
                    bookRows(
                        data.books,
                        columns = layout.columns,
                        cover = repository::resolveCoverUrl,
                        onBook = onBook
                    )
                    when {
                        loading -> item {
                            Box(Modifier.fillParentMaxHeight(0.8f).padding(16.dp)) {
                                CircularProgressIndicator(Modifier.size(24.dp))
                            }
                        }
                        error != null -> item {
                            TextButton(onClick = { retry++ }) { Text("${error.orEmpty()} · 重试") }
                        }
                        data.more -> item("more") {
                            LaunchedEffect(page, data) { page++ }
                            Spacer(Modifier.size(12.dp))
                        }
                        data.books.isEmpty() && data.collections.isEmpty() &&
                            data.home?.let { it.continuing.isEmpty() && it.featured.isEmpty() && it.recent.isEmpty() && it.lists.isEmpty() } != false -> item {
                            Text(
                                if (searching) "没有匹配的结果" else "暂无内容",
                                Modifier.fillParentMaxHeight(0.8f).padding(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingCloudStoreList(
    state: LazyListState,
    contentPadding: PaddingValues,
    floatingHeader: (@Composable (GraphicsLayer, State<Offset>, State<Offset>) -> Unit)?,
    content: LazyListScope.() -> Unit
) {
    val pageLayer = rememberGraphicsLayer()
    val pagePosition = remember { mutableStateOf(Offset.Zero) }
    val screenOffset = remember { mutableStateOf(Offset.Zero) }
    val background = MaterialTheme.colorScheme.background
    val headerVisible by remember(state) {
        derivedStateOf { state.layoutInfo.visibleItemsInfo.any { it.key == CLOUD_TABS_KEY } }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = state,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize().then(
                if (floatingHeader == null) {
                    Modifier
                } else {
                    // Record only the list, so the glass can sample it without drawing itself.
                    Modifier.onGloballyPositioned {
                        pagePosition.value = it.positionInRoot()
                        screenOffset.value = it.positionOnScreen()
                    }
                        .drawWithContent {
                            pageLayer.record {
                                drawRect(background)
                                this@drawWithContent.drawContent()
                            }
                            drawLayer(pageLayer)
                        }
                }
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
        if (floatingHeader != null && headerVisible) {
            Box(
                Modifier.align(Alignment.TopStart).offset {
                    val layout = state.layoutInfo
                    val header = layout.visibleItemsInfo.firstOrNull { it.key == CLOUD_TABS_KEY }
                    val offset = (header?.offset ?: 0).coerceAtLeast(0) - layout.viewportStartOffset
                    IntOffset(0, offset)
                }
            ) {
                floatingHeader(pageLayer, pagePosition, screenOffset)
            }
        }
    }
}

private suspend fun loadCloudContent(
    repository: ServerRepository,
    tab: Int,
    page: Int,
    keyword: String,
    format: String?,
    categoryId: Long?,
    byTitle: Boolean,
    tagId: Long?
): CloudContent = when (tab) {
    1 -> if (keyword.isBlank()) {
        repository.getFavoriteBooks(page).getOrThrow().let { CloudContent(books = it.content, more = !it.last) }
    } else {
        CloudContent(books = repository.getAllFavoriteBooks().getOrThrow().filter {
            it.title.contains(keyword, true) || it.author.orEmpty().contains(keyword, true)
        })
    }
    2 -> CloudContent(collections = repository.getBookLists().getOrThrow().filter {
        it.name.contains(keyword, true)
    }.map { PersonalLibrary(it.id, it.name, it.description, it.books.size.toLong()) })
    3 -> repository.personalLibraries().libraries(keyword, page).let {
        CloudContent(collections = it.content, more = it.hasMore)
    }
    else -> repository.browseBooks(page, keyword, format, categoryId, byTitle, tagId).let {
        CloudContent(books = it.content, more = !it.last)
    }
}

private fun LazyListScope.bookRows(
    books: List<BookDTO>,
    columns: Int,
    cover: (String?) -> String?,
    onBook: (Long) -> Unit
) {
    val listMode = columns == 1
    items(books.chunked(columns)) { row ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            row.forEach { book ->
                key(book.id) {
                    val click = { book.id?.let(onBook); Unit }
                    val image = cover(book.coverUrl.takeUnless { book.coverHidden == true })
                    if (listMode) {
                        Row(
                            Modifier.fillMaxWidth().clickable(onClick = click).padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BookCover(book.title, imageUri = image, width = 54.dp, height = 81.dp)
                            Column {
                                Text(book.title, fontWeight = FontWeight.SemiBold)
                                Text(listOfNotNull(book.author, book.format).joinToString(" · "))
                            }
                        }
                    } else {
                        BoxWithConstraints(Modifier.weight(1f).clickable(onClick = click)) {
                            val coverHeight = maxWidth * 1.5f
                            Column {
                                Box {
                                    BookCover(book.title, imageUri = image, width = null, height = coverHeight)
                                    BookCoverLabels(
                                        author = book.author,
                                        format = book.format,
                                        category = book.categoryName?.takeIf(String::isNotBlank) ?: book.categoryPath
                                    )
                                }
                                BookCardTitle(book.title, fontWeight = FontWeight.Normal)
                            }
                        }
                    }
                }
            }
            if (!listMode) repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

private fun LazyListScope.collectionRows(
    collections: List<PersonalLibrary>,
    columns: Int,
    repository: ServerRepository,
    showArtwork: Boolean = false,
    onClick: (PersonalLibrary) -> Unit
) {
    val grid = columns > 1
    items(collections.chunked(columns)) { row ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            row.forEach { collection ->
                SoftCard(
                    modifier = Modifier.weight(1f).clickable { onClick(collection) },
                    contentPadding = if (grid) 6.dp else 16.dp,
                    elevation = 0.dp
                ) {
                    if (grid) {
                        if (showArtwork) {
                            LibraryArtwork(collection, repository, compact = true)
                        } else {
                            Box(
                                Modifier.fillMaxWidth().height(82.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.LibraryBooks,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    Text(
                        collection.name,
                        fontWeight = FontWeight.Bold,
                        minLines = if (grid) 2 else 1,
                        maxLines = if (grid) 2 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("${collection.bookCount} 本", color = DesignTokens.SoftText)
                    collection.description?.takeIf { !grid && it.isNotBlank() }?.let {
                        Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun LibraryArtwork(
    library: PersonalLibrary,
    repository: ServerRepository,
    modifier: Modifier = Modifier,
    height: Int = 82,
    compact: Boolean = false
) {
    var bytes by remember(library.id, library.config?.coverImage) { mutableStateOf<ByteArray?>(null) }
    LaunchedEffect(library.id, library.config?.coverImage) {
        if (!library.config?.coverImage.isNullOrBlank()) {
            try {
                bytes = withContext(Dispatchers.IO) {
                    repository.personalLibraries().cover(library.id).use { it.bytes() }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                bytes = null
            }
        }
    }
    val color = when (library.config?.cover) {
        "arch" -> Color(0xFF9B6E50)
        "lines" -> Color(0xFF506A89)
        else -> Color(0xFF576F55)
    }
    Box(
        modifier.fillMaxWidth().height(height.dp).clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.55f)))),
        contentAlignment = if (compact) Alignment.Center else Alignment.CenterStart
    ) {
        if (bytes != null) {
            AsyncImage(bytes, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else if (compact) {
            Icon(Icons.Default.LocalLibrary, contentDescription = null, tint = Color.White)
        } else {
            Text(library.name, Modifier.padding(horizontal = 12.dp), color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
