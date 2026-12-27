package com.aibook.android.feature.reader

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.aibook.android.core.model.AccentColor
import com.aibook.android.core.model.AppThemeMode
import com.aibook.android.core.model.BookFormat
import com.aibook.android.core.model.ContentsSummary
import com.aibook.android.core.model.PageTurnMode
import com.aibook.android.core.model.ParagraphSpacing
import com.aibook.android.core.model.ReaderAutoScrollSpeed
import com.aibook.android.core.model.ReaderContentsStyle
import com.aibook.android.core.model.ReaderFontType
import com.aibook.android.core.model.ReaderImportedFont
import com.aibook.android.core.model.ReaderSettings
import com.aibook.android.core.model.ReaderTheme
import com.aibook.android.core.model.TextAlignment
import com.aibook.android.core.model.usesPagedReading
import com.aibook.android.core.reader.ReaderAnchor
import com.aibook.android.core.reader.ReaderBookmark
import com.aibook.android.core.reader.ReaderChapter
import com.aibook.android.core.reader.ReaderHighlight
import com.aibook.android.feature.settings.SettingsViewModel
import com.aibook.android.ui.design.BookCover
import com.aibook.android.ui.design.DesignTokens
import com.aibook.android.ui.design.SlidingSegmentedControl
import com.aibook.android.ui.design.WarmProgress
import java.io.File
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

private data class ReaderVisiblePosition(
    val chapterIndex: Int,
    val lineIndex: Int,
    val scrollOffset: Int,
    val atEnd: Boolean
)

private fun ReaderHighlight.matches(chapter: ReaderChapter, line: Int): Boolean =
    lineIndex == line && if (chapterHref.isNullOrBlank()) chapterIndex == chapter.index
    else chapterHref == chapter.href

private data class HighlightDraft(val chapter: ReaderChapter, val lineIndex: Int, val text: String)


@Composable
fun ReaderScreen(
    bookId: String,
    isRemote: Boolean,
    onBack: () -> Unit,
    viewModel: ReaderViewModel = viewModel(factory = ReaderViewModel.Factory),
    requestedVersionId: Long? = null,
    versionLabel: String? = null,
    onChooseVersion: (() -> Unit)? = null
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = state.settings
    var controlsVisible by rememberSaveable(bookId, isRemote) { mutableStateOf(false) }
    var touchLocked by remember(bookId, isRemote) { mutableStateOf(false) }
    var autoPlaying by remember(bookId, isRemote) { mutableStateOf(false) }
    // 提升 scrollState 到此处，避免打开目录/设置后返回时丢失滚动位置
    val scrollState = rememberLazyListState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalView.current.context
    LaunchedEffect(state.notice) {
        state.notice?.let {
            android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_SHORT).show()
            viewModel.clearNotice()
        }
    }

    ReaderWindowEffects(settings = settings, autoPlaying = autoPlaying)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                autoPlaying = false
                viewModel.setReadingActive(false)
            }
            if (event == Lifecycle.Event.ON_START) viewModel.setReadingActive(true)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(bookId, isRemote, requestedVersionId) {
        if (isRemote) {
            val remoteId = bookId.toLongOrNull() ?: 0L
            val current = viewModel.uiState.value
            if (requestedVersionId == null || current.remoteBookId != remoteId ||
                current.remoteVersionId != requestedVersionId || !current.hasReadableContent
            ) {
                viewModel.loadRemoteBook(remoteId, requestedVersionId)
            }
        } else {
            viewModel.loadLocalBook(bookId)
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.saveProgress() }
    }

    BackHandler { viewModel.saveProgressThen(onBack) }

    Box(Modifier.fillMaxSize()) {
        ReaderMainPage(
            state = state,
            settings = settings,
            scrollState = scrollState,
            viewModel = viewModel,
            controlsVisible = controlsVisible,
            onControlsChange = { controlsVisible = it },
            onLockTouch = { touchLocked = true },
            versionLabel = versionLabel,
            onChooseVersion = onChooseVersion?.let { choose ->
                {
                    autoPlaying = false
                    viewModel.saveProgressThen(choose)
                }
            },
            touchLocked = touchLocked,
            autoPlaying = autoPlaying,
            onUnlockTouch = { touchLocked = false },
            onAutoPlayingChange = { autoPlaying = it }
        )
        if (!controlsVisible && state.returnPositions.isNotEmpty() && !touchLocked) {
            TextButton(
                onClick = viewModel::returnToReadingPosition,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 96.dp)
            ) {
                Text("返回阅读位置（${state.returnPositions.size}）")
            }
        }
    }
}

@Composable
fun ReaderThemeSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ThemeSettingsPage(
        appThemeMode = state.appThemeMode,
        accentColor = state.accentColor,
        readerTheme = state.readerTheme,
        onBack = onBack,
        onAppThemeModeChange = viewModel::setAppThemeMode,
        onAccentColorChange = viewModel::setAccentColor,
        onReaderThemeChange = viewModel::setReaderTheme
    )
}

@Composable
private fun ReaderMainPage(
    state: ReaderUiState,
    settings: ReaderSettings,
    scrollState: androidx.compose.foundation.lazy.LazyListState,
    viewModel: ReaderViewModel,
    controlsVisible: Boolean,
    onControlsChange: (Boolean) -> Unit,
    onLockTouch: () -> Unit,
    versionLabel: String?,
    onChooseVersion: (() -> Unit)?,
    touchLocked: Boolean,
    autoPlaying: Boolean,
    onUnlockTouch: () -> Unit,
    onAutoPlayingChange: (Boolean) -> Unit
) {
    val colors = readingPaper(settings)
    val backdrop = settings.backdrop
    val weather = remember(backdrop.motion, backdrop.touchStrength, backdrop.touchEnabled, backdrop.animated) {
        if (backdrop.animated && backdrop.touchEnabled) {
            WeatherTouch(backdrop.motion, backdrop.touchStrength)
        } else null
    }
    val view = LocalView.current
    val window = (view.context as? Activity)?.window
    val lightStatusBar = colors.background.luminance() > 0.18f
    val chrome = if (settings.backdrop.ink == null && settings.backdrop.paper == null) colors else {
        readerColors(if (lightStatusBar) ReaderTheme.PAPER else ReaderTheme.DARK)
            .copy(background = colors.background)
    }
    DisposableEffect(window, view, lightStatusBar) {
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previous = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = lightStatusBar
        onDispose {
            if (previous != null) controller.isAppearanceLightStatusBars = previous
        }
    }
    val history = rememberMenuHistory(state)
    val config = LocalConfiguration.current
    val pagerHandlesTap = settings.pageTurnMode.usesEffectGestures() &&
        state.hasReadableContent && !state.isLoading && !autoPlaying
    var searchVisible by remember(state.book?.id) { mutableStateOf(false) }
    val docked = controlsVisible && !searchVisible && config.screenWidthDp >= 680 &&
        config.orientation == Configuration.ORIENTATION_LANDSCAPE
    val menuWidth = if (docked) minOf(400.dp, config.screenWidthDp.dp * 0.49f) else 0.dp
    val latestControlsVisible by rememberUpdatedState(controlsVisible)
    val latestAutoPlaying by rememberUpdatedState(autoPlaying)
    fun toggleControls() {
        if (latestAutoPlaying) {
            onAutoPlayingChange(false)
        } else {
            searchVisible = false
            onControlsChange(!latestControlsVisible)
        }
    }
    BackHandler(enabled = controlsVisible) {
        if (searchVisible) searchVisible = false else onControlsChange(false)
    }
    var searchQuery by remember(state.book?.id) { mutableStateOf("") }
    var searchMatchIndex by remember(state.book?.id) { mutableStateOf(-1) }
    var highlightDraft by remember { mutableStateOf<HighlightDraft?>(null) }
    var searchMatches by remember { mutableStateOf(emptyList<ReaderSearchMatch>()) }
    var searching by remember { mutableStateOf(false) }
    LaunchedEffect(searchVisible, searchQuery, settings.compressTxtBlankLines, settings.mergeTxtShortLines) {
        searchMatches = emptyList()
        searchMatchIndex = -1
        searching = searchVisible && searchQuery.isNotBlank()
        if (searching) {
            delay(450)
            try {
                searchMatches = viewModel.search(searchQuery.trim())
            } finally {
                searching = false
            }
        }
    }

    val layouts = remember(settings.pageTurnMode) { mutableStateMapOf<String, TextLayoutResult>() }
    var restoredInitialPosition by remember(state.book?.id, state.remoteBookId, settings.pageTurnMode) { mutableStateOf(false) }

    var appliedChapterNavigationId by remember(state.book?.id, state.remoteBookId) {
        mutableStateOf(state.chapterWindowNavigation?.requestId)
    }

    // 章节切换时滚动到顶部；初次打开时恢复到保存的章节内行号
    LaunchedEffect(
        state.loadedChapters.firstOrNull()?.index,
        state.chapterWindowNavigation?.requestId,
        state.book?.id,
        state.remoteBookId,
        state.isLoading,
        settings.pageTurnMode
    ) {
        if (!state.isLoading && state.loadedChapters.isNotEmpty() && !settings.pageTurnMode.usesPagedReading()) {
            val navigationId = state.chapterWindowNavigation?.requestId
            if (!ReaderChapterWindow.shouldNavigateToPage(restoredInitialPosition, appliedChapterNavigationId, navigationId)) {
                return@LaunchedEffect
            }
            val target = state.currentChapterIndex
            val preceding = state.loadedChapters.takeWhile { it.index != target }
            val isTxt = state.book?.format == BookFormat.TXT || state.remoteFormat == "txt"
            val start = preceding.sumOf { chapter ->
                1 + (if (chapter.imageUri != null) 1 else 0) +
                    ReaderSearchCatalog.paragraphs(chapter, settings, isTxt).size
            }
            val paragraph = state.currentLineIndex > 0 || state.currentScrollOffset > 0 ||
                state.bookmarkNavigation?.chapterIndex == target
            val targetItem = if (paragraph) {
                start + 1 + state.currentLineIndex +
                    (if (state.chapters.getOrNull(target)?.imageUri != null) 1 else 0)
            } else start
            snapshotFlow { scrollState.layoutInfo.totalItemsCount }.first { it > 0 }
            scrollState.scrollToItem(targetItem, ReaderAnchor.pixels(state.currentScrollOffset))
            val character = ReaderAnchor.index(state.currentScrollOffset)
            if (character != null && character > 0) {
                val key = "p_" + target + "_" + state.currentLineIndex
                val layout = kotlinx.coroutines.withTimeoutOrNull(1000) {
                    snapshotFlow { layouts[key] }.first { it != null }
                }
                if (layout != null) {
                    val line = layout.getLineForOffset(character.coerceAtMost(layout.layoutInput.text.length))
                    scrollState.scrollToItem(targetItem, layout.getLineTop(line).toInt())
                }
            }
            restoredInitialPosition = true
            appliedChapterNavigationId = navigationId
        }
    }


    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(end = menuWidth)
                .offset(y = if (controlsVisible) 44.dp else 0.dp)
                .observeWeather(weather?.takeIf {
                    !controlsVisible && !touchLocked && highlightDraft == null && state.hasReadableContent
                })
                .pointerInput(touchLocked, autoPlaying, pagerHandlesTap, state.book?.id) {
                    if (!touchLocked && !pagerHandlesTap) {
                        detectTapGestures {
                            toggleControls()
                        }
                    }
                }
        ) {
            when {
                state.isLoading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = DesignTokens.Accent
                )
                state.errorMessage != null && !state.hasReadableContent -> Text(
                    text = state.errorMessage,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(28.dp),
                    color = colors.foreground,
                    textAlign = TextAlign.Center
                )
                state.hasReadableContent -> ReaderTextContent(
                    weather = weather,
                    pagePaper = { PagePaper(settings, viewModel) },
                    layouts = layouts,
                    state = state,
                    settings = settings,
                    menuWidth = menuWidth,
                    scrollState = scrollState,
                    positionReady = ReaderChapterWindow.isPositionReady(
                        restoredInitialPosition,
                        appliedChapterNavigationId,
                        state.chapterWindowNavigation?.requestId
                    ),
                    foreground = colors.foreground,
                    onLoadNextChapter = viewModel::appendNextChapter,
                    onLoadPreviousChapter = viewModel::prependPreviousChapter,
                    onReadingPositionChanged = viewModel::updateReadingPosition,
                    touchLocked = touchLocked,
                    autoPlaying = autoPlaying,
                    onAutoPlayStopped = { onAutoPlayingChange(false) },
                    onParagraphLongPress = { chapter, lineIndex, text ->
                        onAutoPlayingChange(false)
                        highlightDraft = HighlightDraft(chapter, lineIndex, text)
                    },
                    onParagraphTap = {
                        toggleControls()
                    }
                )
                else -> Text(
                    text = "暂无可阅读内容",
                    modifier = Modifier.align(Alignment.Center),
                    color = colors.muted
                )
            }
        }
        if (state.hasReadableContent) {
            ReaderWeather(settings, weather, Modifier.fillMaxSize().statusBarsPadding().padding(end = menuWidth))
        }
        highlightDraft?.let { draft ->
            var note by remember(draft) { mutableStateOf("") }
            var color by remember(draft) { mutableStateOf(0xFFFFE082L) }
            AlertDialog(
                onDismissRequest = { highlightDraft = null },
                title = { Text("添加高亮") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(draft.text, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            listOf(0xFFFFE082L, 0xFFB9E6A7L, 0xFF90CAF9L).forEach { option ->
                                Box(Modifier.size(28.dp).clip(CircleShape).background(Color(option)).clickable { color = option })
                            }
                        }
                        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("批注（可选）") })
                    }
                },
                confirmButton = { TextButton(onClick = { viewModel.addHighlight(draft.chapter, draft.lineIndex, draft.text, note.ifBlank { null }, color); highlightDraft = null }) { Text("保存") } },
                dismissButton = { TextButton(onClick = { highlightDraft = null }) { Text("取消") } }
            )
        }
        if (controlsVisible) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(end = menuWidth)
                    .background(colors.background)
                    .statusBarsPadding()
                    .fillMaxWidth()
            ) {
                ReaderTopBar(
                    title = state.book?.title ?: state.remoteTitle ?: "在线书籍",
                    versionLabel = versionLabel,
                    onChooseVersion = if (state.isLoading) null else onChooseVersion,
                    chapterTitle = state.currentChapterTitle,
                    colors = chrome,
                    isBookmarked = state.isCurrentPositionBookmarked,
                    isFavorite = state.remoteFavorite ?: state.book?.favorite ?: false,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onOpenSearch = {
                        onAutoPlayingChange(false)
                        searchVisible = true
                    },
                    onToggleBookmark = viewModel::toggleBookmark
                )
            }
            if (searchVisible) {
                Box(Modifier.align(Alignment.BottomCenter).imePadding().navigationBarsPadding()) {
                    ReaderSearchBar(
                        query = searchQuery,
                        searching = searching,
                        matchCount = searchMatches.size,
                        matchIndex = searchMatchIndex,
                        colors = chrome,
                        onQueryChange = {
                            searchQuery = it
                            searchMatchIndex = -1
                        },
                        onPrevious = {
                            searchMatchIndex = ReaderSearchCatalog.nextIndex(
                                currentIndex = searchMatchIndex,
                                count = searchMatches.size,
                                forward = false
                            )
                            searchMatches.getOrNull(searchMatchIndex)?.let(viewModel::openSearchMatch)
                        },
                        onNext = {
                            searchMatchIndex = ReaderSearchCatalog.nextIndex(
                                currentIndex = searchMatchIndex,
                                count = searchMatches.size,
                                forward = true
                            )
                            searchMatches.getOrNull(searchMatchIndex)?.let(viewModel::openSearchMatch)
                        },
                        onClose = { searchVisible = false }
                    )
                }
            } else {
                ReaderMenu(
                    history = history,
                    state = state,
                    viewModel = viewModel,
                    docked = docked,
                    modifier = if (docked) {
                        Modifier.align(Alignment.CenterEnd).width(menuWidth).fillMaxHeight().statusBarsPadding()
                    } else {
                        Modifier.align(Alignment.BottomCenter)
                    },
                    onDismiss = { onControlsChange(false) },
                    onStart = { onAutoPlayingChange(true) },
                    onLock = onLockTouch
                )
            }
        }
        if (autoPlaying) {
            ReaderAutoPlayOverlay(
                modifier = Modifier.align(Alignment.BottomCenter),
                settings = settings,
                colors = chrome,
                onPause = { onAutoPlayingChange(false) }
            )
        }
        if (touchLocked) {
            ReaderTouchLockOverlay(colors = chrome, onUnlock = onUnlockTouch)
        }
    }
}

@Composable
private fun ReaderAutoPlayOverlay(
    modifier: Modifier = Modifier,
    settings: ReaderSettings,
    colors: ReaderPalette,
    onPause: () -> Unit
) {
    val speedLabel = if (settings.pageTurnMode.usesPagedReading()) {
        "${settings.autoPageIntervalSeconds} 秒/页"
    } else {
        when (settings.autoScrollSpeed) {
            ReaderAutoScrollSpeed.SLOW -> "慢速"
            ReaderAutoScrollSpeed.MEDIUM -> "中速"
            ReaderAutoScrollSpeed.FAST -> "快速"
        }
    }
    Row(
        modifier = modifier
            .padding(bottom = 28.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(colors.foreground.copy(alpha = 0.88f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onPause
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Default.Pause, contentDescription = "暂停自动阅读", tint = colors.background)
        Text("自动阅读 · $speedLabel", color = colors.background, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ReaderTouchLockOverlay(
    colors: ReaderPalette,
    onUnlock: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(20f)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val released = withTimeoutOrNull(2_000L) { waitForUpOrCancellation() }
                    if (released == null) onUnlock()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(colors.foreground.copy(alpha = 0.78f))
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = colors.background)
            Text("已锁定触摸", color = colors.background, fontWeight = FontWeight.Bold)
            Text("长按 2 秒解锁", color = colors.background.copy(alpha = 0.82f))
        }
    }
}

@Composable
private fun ReaderTopBar(
    title: String,
    versionLabel: String?,
    onChooseVersion: (() -> Unit)?,
    chapterTitle: String,
    colors: ReaderPalette,
    isBookmarked: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenSearch: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .padding(horizontal = 8.dp, vertical = if (isLandscape) 2.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(title, color = colors.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(versionLabel, chapterTitle.takeIf { it.isNotBlank() })
                    .joinToString(" · ").ifBlank { "正在阅读" },
                color = colors.muted,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onChooseVersion != null) {
            TextButton(onClick = onChooseVersion) {
                Text("版本", color = colors.foreground)
            }
        }
        IconButton(onClick = onOpenSearch) {
            Icon(Icons.Default.Search, contentDescription = "搜索书内内容", tint = colors.foreground)
        }
        IconButton(onClick = onToggleFavorite) {
            Icon(
                if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (isFavorite) "取消收藏" else "收藏",
                tint = if (isFavorite) DesignTokens.Accent else colors.foreground
            )
        }
        IconButton(onClick = onToggleBookmark) {
            Icon(
                if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                contentDescription = if (isBookmarked) "取消书签" else "添加书签",
                tint = if (isBookmarked) DesignTokens.Accent else colors.foreground
            )
        }
    }
}

@Composable
private fun ReaderSearchBar(
    query: String,
    searching: Boolean,
    matchCount: Int,
    matchIndex: Int,
    colors: ReaderPalette,
    onQueryChange: (String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .border(1.dp, colors.divider)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.foreground,
                unfocusedTextColor = colors.foreground,
                focusedBorderColor = colors.muted,
                unfocusedBorderColor = colors.divider,
                cursorColor = colors.foreground
            ),
            placeholder = { Text("搜索书内内容", color = colors.muted) }
        )
        Text(
            text = if (searching) "搜索中" else if (query.isBlank()) "" else "${if (matchIndex !in 0 until matchCount) 0 else matchIndex + 1}/$matchCount",
            color = colors.muted,
            modifier = Modifier.padding(start = 8.dp)
        )
        IconButton(onClick = onPrevious, enabled = matchCount > 0) {
            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "上一处", tint = colors.foreground)
        }
        IconButton(onClick = onNext, enabled = matchCount > 0) {
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "下一处", tint = colors.foreground)
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = "关闭搜索", tint = colors.foreground)
        }
    }
}

@Composable
private fun ReaderTextContent(
    weather: WeatherTouch?,
    pagePaper: @Composable () -> Unit,
    menuWidth: androidx.compose.ui.unit.Dp,
    layouts: MutableMap<String, TextLayoutResult>,
    state: ReaderUiState,
    settings: ReaderSettings,
    scrollState: androidx.compose.foundation.lazy.LazyListState,
    positionReady: Boolean,
    foreground: Color,
    onLoadNextChapter: () -> Unit,
    onLoadPreviousChapter: () -> Unit,
    onReadingPositionChanged: (Int, Int, Int, Int, Boolean, Int) -> Unit,
    touchLocked: Boolean,
    autoPlaying: Boolean,
    onAutoPlayStopped: () -> Unit,
    onParagraphLongPress: (ReaderChapter, Int, String) -> Unit,
    onParagraphTap: () -> Unit
) {
    val loadedChapters = state.loadedChapters
    val chapterParagraphs = remember(loadedChapters, state.book?.format, settings.compressTxtBlankLines, settings.mergeTxtShortLines) {
        loadedChapters.map { chapter ->
            val isTxt = state.book?.format == BookFormat.TXT || state.remoteFormat == "txt"
            chapter to ReaderSearchCatalog.paragraphs(chapter, settings, isTxt)
        }
    }
    val fontFamily = rememberReaderFontFamily(settings)

    if (settings.pageTurnMode.usesPagedReading()) {
        ReaderPagedContent(
            weather = weather,
            pagePaper = pagePaper,
            menuWidth = menuWidth,
            state = state,
            settings = settings,
            foreground = foreground,
            chapterParagraphs = chapterParagraphs,
            onLoadNextChapter = onLoadNextChapter,
            onLoadPreviousChapter = onLoadPreviousChapter,
            onReadingPositionChanged = onReadingPositionChanged,
            touchLocked = touchLocked,
            autoPlaying = autoPlaying,
            onAutoPlayStopped = onAutoPlayStopped,
            onParagraphLongPress = onParagraphLongPress,
            onMenuTap = onParagraphTap
        )
        return
    }

    pagePaper()

    // 监听滚动到底部，自动加载下一章
    val shouldLoadMore = remember(scrollState, loadedChapters) {
        derivedStateOf {
            val lastVisible = scrollState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val totalItems = scrollState.layoutInfo.totalItemsCount
            totalItems > 0 && lastVisible >= totalItems - 3
        }
    }
    LaunchedEffect(shouldLoadMore.value, positionReady) {
        if (positionReady && shouldLoadMore.value) onLoadNextChapter()
    }

    val isDragging by scrollState.interactionSource.collectIsDraggedAsState()
    val shouldLoadPrevious = remember(scrollState, loadedChapters, isDragging) {
        derivedStateOf {
            ReaderChapterWindow.shouldPrependPrevious(
                firstVisibleItemIndex = scrollState.firstVisibleItemIndex,
                scrollOffset = scrollState.firstVisibleItemScrollOffset
            ) && isDragging &&
                scrollState.layoutInfo.visibleItemsInfo.firstOrNull()?.key ==
                "title_${loadedChapters.firstOrNull()?.index}"
        }
    }
    LaunchedEffect(shouldLoadPrevious.value, positionReady) {
        if (positionReady && shouldLoadPrevious.value) onLoadPreviousChapter()
    }

    val density = LocalDensity.current.density
    LaunchedEffect(autoPlaying, settings.autoScrollSpeed, loadedChapters.size, positionReady) {
        if (!autoPlaying || !positionReady) return@LaunchedEffect
        while (true) {
            val consumed = scrollState.scrollBy(
                ReaderAutoPlayPolicy.scrollStepPx(settings.autoScrollSpeed, density)
            )
            if (kotlin.math.abs(consumed) < 0.01f) {
                val lastLoadedChapter = loadedChapters.lastOrNull()?.index ?: -1
                if (lastLoadedChapter < state.chapters.lastIndex) {
                    onLoadNextChapter()
                    delay(300)
                } else {
                    onAutoPlayStopped()
                    break
                }
            } else {
                delay(16)
            }
        }
    }

    // 追踪当前所在章节与章节内行号
    LaunchedEffect(scrollState, chapterParagraphs, positionReady) {
        if (!positionReady) return@LaunchedEffect
        snapshotFlow {
            val position = ReaderChapterWindow.positionForItemKey(
                scrollState.layoutInfo.visibleItemsInfo.firstOrNull()?.key
            )
            position?.takeIf { (chapterIndex, _) -> loadedChapters.any { it.index == chapterIndex } }
                ?.let { (chapterIndex, lineIndex) ->
                    val key = scrollState.layoutInfo.visibleItemsInfo.firstOrNull()?.key as? String
                    val layout = key?.let(layouts::get)
                    val pixels = scrollState.firstVisibleItemScrollOffset
                    val offset = if (layout == null) pixels else {
                        val line = layout.getLineForVerticalPosition(pixels.toFloat())
                        ReaderAnchor.character(layout.getLineStart(line))
                    }
                    ReaderVisiblePosition(
                        chapterIndex = chapterIndex,
                        lineIndex = lineIndex,
                        scrollOffset = offset,
                        atEnd = !scrollState.canScrollForward && chapterIndex == state.chapters.lastIndex
                    )
                }
        }.distinctUntilChanged().collect { position ->
            if (position != null) {
                val lines = chapterParagraphs.firstOrNull { it.first.index == position.chapterIndex }
                    ?.second?.size ?: 1
                onReadingPositionChanged(
                    position.chapterIndex, position.lineIndex, position.scrollOffset, lines, position.atEnd, position.lineIndex
                )
            }
        }
    }

    val configuration = LocalConfiguration.current
    val horizontalPadding = readerHorizontalPadding(configuration, settings, menuWidth)
    val verticalPadding = readerVerticalPadding(configuration, settings)

    LazyColumn(
        state = scrollState,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(autoPlaying) {
                if (autoPlaying) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        onAutoPlayStopped()
                    }
                }
            },
        userScrollEnabled = !touchLocked,
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = verticalPadding),
        verticalArrangement = Arrangement.spacedBy(paragraphGap(settings.paragraphSpacing))
    ) {
        chapterParagraphs.forEach { (chapter, paragraphs) ->
            item(key = "title_${chapter.index}") {
                ChapterHeading(chapter.title, headingStyle(fontFamily), foreground, headingHeight(configuration), settings.backdrop)
            }
            chapter.imageUri?.let { imageUri ->
                item(key = "image_${chapter.index}") {
                    ReaderChapterImage(
                        imageUri = imageUri,
                        title = chapter.title,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            items(paragraphs.size, key = { "p_${chapter.index}_$it" }) { index ->
                val key = "p_" + chapter.index + "_" + index
                DisposableEffect(key) { onDispose { layouts.remove(key) } }
                val highlight = state.highlights.firstOrNull { it.matches(chapter, index) }
                Text(
                    text = paragraphs[index],
                    onTextLayout = { layouts[key] = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(highlight?.let { Color(it.color) } ?: Color.Transparent)
                        .pointerInput(chapter.index, index, paragraphs[index]) {
                            detectTapGestures(
                                onTap = { onParagraphTap() },
                                onLongPress = { onParagraphLongPress(chapter, index, paragraphs[index]) }
                            )
                        },
                    color = foreground,
                    fontSize = (19 * settings.fontScale).sp,
                    lineHeight = (35 * settings.fontScale * settings.lineHeight).sp,
                    fontFamily = fontFamily,
                    letterSpacing = settings.layout.tracking.sp,
                    style = readerBodyStyle(settings, state.book?.format == BookFormat.TXT || state.remoteFormat == "txt")
                )
            }
        }
    }
}

@Composable
private fun ReaderPagedContent(
    weather: WeatherTouch?,
    pagePaper: @Composable () -> Unit,
    menuWidth: androidx.compose.ui.unit.Dp,
    state: ReaderUiState,
    settings: ReaderSettings,
    foreground: Color,
    chapterParagraphs: List<Pair<ReaderChapter, List<String>>>,
    onLoadNextChapter: () -> Unit,
    onLoadPreviousChapter: () -> Unit,
    onReadingPositionChanged: (Int, Int, Int, Int, Boolean, Int) -> Unit,
    touchLocked: Boolean,
    autoPlaying: Boolean,
    onAutoPlayStopped: () -> Unit,
    onParagraphLongPress: (ReaderChapter, Int, String) -> Unit,
    onMenuTap: () -> Unit
) {
    val fontFamily = rememberReaderFontFamily(settings)
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val measurementLock = remember(measurer) { kotlinx.coroutines.sync.Mutex() }
    val configuration = LocalConfiguration.current
    val horizontalPadding = readerHorizontalPadding(configuration, settings, menuWidth)
    val verticalPadding = readerVerticalPadding(configuration, settings)
    val gap = paragraphGap(settings.paragraphSpacing)
    val titleStyle = headingStyle(fontFamily)
    val headingMinimum = headingHeight(configuration)
    val isTxt = state.book?.format == BookFormat.TXT || state.remoteFormat == "txt"
    val bodyStyle = readerBodyStyle(settings, isTxt).copy(
        fontSize = (19 * settings.fontScale).sp,
        lineHeight = (35 * settings.fontScale * settings.lineHeight).sp,
        fontFamily = fontFamily,
        letterSpacing = settings.layout.tracking.sp
    )
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val width = constraints.maxWidth - with(density) { horizontalPadding.roundToPx() } * 2
        val height = constraints.maxHeight - with(density) { verticalPadding.roundToPx() } * 2
        val headingPx = with(density) { headingMinimum.roundToPx() }
        val gapPx = with(density) { gap.roundToPx() }
        val bounds = Constraints(maxWidth = width.coerceAtLeast(1))
        val pages = chapterParagraphs.flatMap { (chapter, paragraphs) ->
            androidx.compose.runtime.key(chapter.index, bodyStyle, titleStyle, bounds, height, headingPx, gapPx, measurer) {
                val measured by produceState<List<ReaderPageContent>>(emptyList(), chapter, paragraphs) {
                    value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                        measurementLock.withLock {
                            val job = currentCoroutineContext()
                            paginateChapter(
                                chapter.index, chapter.title, chapter.imageUri, paragraphs, height, gapPx,
                                measurer.measure(headingText(chapter.title), titleStyle, constraints = bounds)
                                    .size.height.coerceAtLeast(headingPx)
                            ) { text ->
                                job.ensureActive()
                                val layout = measurer.measure(text, bodyStyle, constraints = bounds)
                                List(layout.lineCount) { row ->
                                    MeasuredLine(
                                        layout.getLineEnd(row),
                                        kotlin.math.ceil(layout.getLineBottom(row)).toInt()
                                    )
                                }
                            }
                        }
                    }
                }
                measured
            }
        }
        if (pages.none { it.chapterIndex == state.currentChapterIndex }) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
            return@BoxWithConstraints
        }
        val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
        // Read actual pager motion, including animated taps, without interpreting taps ourselves.
        if (weather != null) {
            LaunchedEffect(pagerState, weather) {
                var sent = false
                snapshotFlow {
                    if (pagerState.isScrollInProgress) {
                        pagerState.currentPage - pagerState.settledPage + pagerState.currentPageOffsetFraction
                    } else null
                }.collect { distance ->
                    if (distance == null) {
                        sent = false
                    } else if (!sent && kotlin.math.abs(distance) > 0.18f) {
                        weather.pageWind(if (distance > 0f) -1 else 1)
                        sent = true
                    }
                }
            }
        }
        val ripple = if (settings.pageTurnMode == PageTurnMode.RIPPLE) currentRippleOptions() else null
        val mist = if (settings.pageTurnMode == PageTurnMode.MIST) currentMistOptions() else null
        val ink = if (settings.pageTurnMode == PageTurnMode.INK) currentInkOptions() else null
        val timing = remember(ripple?.speedPercent, mist?.speedPercent, ink?.turnMillis) {
            when {
                ripple != null -> PageEffectTiming(ripple)
                mist != null -> PageEffectTiming(mist.turnMillis, mist.releaseMillis)
                ink != null -> PageEffectTiming(ink.turnMillis, ink.releaseMillis)
                else -> null
            }
        }
        val layered = timing != null
        val scope = rememberCoroutineScope()
        var touch by remember(settings.pageTurnMode, state.book?.id) { mutableStateOf<Offset?>(null) }
        var inkContact by remember(settings.pageTurnMode, touchLocked, autoPlaying) {
            mutableStateOf<Offset?>(null)
        }
        LaunchedEffect(inkContact) {
            if (inkContact != null) {
                delay(400)
                inkContact = null
            }
        }
        var brushBend by remember { mutableStateOf(0f) }
        var strokeSpeed by remember { mutableStateOf(0f) }
        val layoutKey = listOf(width, height, gapPx, bodyStyle, titleStyle, density)
        var restoredInitialPage by remember(state.book?.id, state.remoteBookId, settings.pageTurnMode, layoutKey) {
            mutableStateOf(false)
        }
        var appliedNavigationId by remember(state.book?.id, state.remoteBookId, settings.pageTurnMode) {
            mutableStateOf(state.chapterWindowNavigation?.requestId)
        }

        // 窗口预加载改变页数时保留位置，仅初次打开或明确导航请求才主动定位。
        LaunchedEffect(pages, state.chapterWindowNavigation?.requestId, settings.pageTurnMode, layoutKey) {
            if (pages.isEmpty()) return@LaunchedEffect
            val requestId = state.chapterWindowNavigation?.requestId
            val navigation = state.chapterWindowNavigation?.takeIf { it.requestId != appliedNavigationId }
            if (!ReaderChapterWindow.shouldNavigateToPage(
                    initialized = restoredInitialPage,
                    appliedRequestId = appliedNavigationId,
                    requestId = requestId
                )
            ) return@LaunchedEffect

            val targetChapterIndex = navigation?.chapterIndex ?: state.currentChapterIndex
            val targetLineIndex = navigation?.lineIndex ?: state.currentLineIndex
            val targetOffset = state.currentScrollOffset
            val targetPage = pages.findPage(targetChapterIndex, targetLineIndex, targetOffset)
            if (targetPage < 0) return@LaunchedEffect
            pagerState.scrollToPage(targetPage)
            appliedNavigationId = requestId
            restoredInitialPage = true
        }

        LaunchedEffect(
            layered,
            pagerState,
            pages,
            restoredInitialPage,
            appliedNavigationId,
            state.chapterWindowNavigation?.requestId
        ) {
            snapshotFlow {
                // 使用布局实际显示的页键，避免窗口前插后旧页码被当作前几章。
                pagerState.layoutInfo.visiblePagesInfo
                    .firstOrNull {
                        it.index == (if (layered) pagerState.settledPage else pagerState.currentPage)
                    }?.key
            }.distinctUntilChanged().collect { pageKey ->
                if (!restoredInitialPage || appliedNavigationId != state.chapterWindowNavigation?.requestId) {
                    return@collect
                }
                val pageIndex = pages.indexOfFirst { it.key == pageKey }
                val page = pages.getOrNull(pageIndex) ?: return@collect
                val firstPage = pages.indexOfFirst { it.chapterIndex == page.chapterIndex }
                val lastPage = pages.indexOfLast { it.chapterIndex == page.chapterIndex }
                onReadingPositionChanged(
                    page.chapterIndex, page.startLineIndex, page.anchor, lastPage - firstPage + 1,
                    pageIndex == pages.lastIndex && page.chapterIndex == state.chapters.lastIndex,
                    pageIndex - firstPage
                )
                if (pageIndex <= 1) onLoadPreviousChapter()
                if (pageIndex >= pages.size - 2) onLoadNextChapter()
            }
        }

        LaunchedEffect(autoPlaying, pages.size, settings.autoPageIntervalSeconds, timing) {
            if (!autoPlaying || pages.isEmpty()) return@LaunchedEffect
            while (true) {
                delay(ReaderAutoPlayPolicy.pageDelayMillis(settings.autoPageIntervalSeconds))
                val nextPage = pagerState.currentPage + 1
                if (nextPage < pages.size) {
                    if (layered) {
                        touch = null
                        brushBend = 0f
                        strokeSpeed = 0.4f
                        pagerState.animateScrollToPage(nextPage, animationSpec = timing.turn)
                    } else {
                        pagerState.animateScrollToPage(nextPage)
                    }
                } else {
                    val lastLoadedChapter = state.loadedChapters.lastOrNull()?.index ?: -1
                    if (lastLoadedChapter < state.chapters.lastIndex) {
                        onLoadNextChapter()
                        delay(300)
                    } else {
                        onAutoPlayStopped()
                        break
                    }
                }
            }
        }

        if (pages.isEmpty()) {
            Text(
                text = "暂无可阅读内容",
                modifier = Modifier.fillMaxSize().padding(38.dp),
                color = foreground
            )
            return@BoxWithConstraints
        }

        val currentMenuTap by rememberUpdatedState(onMenuTap)
        val effectGestures = if (layered && !touchLocked && !autoPlaying) {
            // Observe the full gesture before the pager can consume a tap to interrupt a fling.
            // Page preloading must not restart the recognizer between down and up.
            Modifier.pointerInput(pagerState, timing) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val turning = pagerState.isScrollInProgress
                    if (!turning) {
                        touch = down.position
                        if (ink != null) inkContact = down.position
                        brushBend = 0f
                        strokeSpeed = 0f
                    }
                    val press = PageEffectPress(
                        fraction = down.position.x / size.width.coerceAtLeast(1),
                        turningAtDown = turning,
                        touchSlop = viewConfiguration.touchSlop,
                        longPressMillis = viewConfiguration.longPressTimeoutMillis
                    )
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val movement = (change.position - down.position).getDistance()
                        press.track(
                            distance = movement,
                            elapsedMillis = change.uptimeMillis - down.uptimeMillis,
                            singlePointer = event.changes.size == 1
                        )
                        if (!change.pressed || event.changes.size > 1 || movement > viewConfiguration.touchSlop) {
                            inkContact = null
                        }
                        if (ink != null && !turning && change.pressed) {
                            val span = minOf(size.width, size.height).coerceAtLeast(1).toFloat()
                            val deltaMillis = (change.uptimeMillis - change.previousUptimeMillis).coerceAtLeast(1L)
                            val distance = (change.position - change.previousPosition).getDistance()
                            val velocity = (distance * 500f / deltaMillis / span).coerceAtMost(1f)
                            strokeSpeed = strokeSpeed * 0.7f + velocity * 0.3f
                            brushBend = (change.position.y - down.position.y) / span
                        }
                        if (change.pressed) continue
                        val step = when (press.action(pagerState.isScrollInProgress)) {
                            PageEffectTap.MENU -> {
                                currentMenuTap()
                                break
                            }
                            PageEffectTap.IGNORE -> break
                            PageEffectTap.PREVIOUS -> -1
                            PageEffectTap.NEXT -> 1
                        }
                        if (ink != null) strokeSpeed = 0.4f
                        val target = pagerState.currentPage + step
                        if (target in 0 until pagerState.pageCount) {
                            scope.launch {
                                pagerState.animateScrollToPage(target, animationSpec = timing.turn)
                            }
                        }
                        break
                    }
                }
            }
        } else Modifier

        HorizontalPager(
            state = pagerState,
            flingBehavior = if (layered) {
                PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapAnimationSpec = timing.release
                )
            } else {
                PagerDefaults.flingBehavior(state = pagerState)
            },
            modifier = Modifier
                .fillMaxSize()
                .then(effectGestures)
                .pointerInput(autoPlaying) {
                    if (autoPlaying) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            onAutoPlayStopped()
                        }
                    }
                },
            key = { pages[it].key },
            beyondViewportPageCount = 1,
            userScrollEnabled = !touchLocked
        ) { pageIndex ->
            val page = pages.getOrNull(pageIndex) ?: return@HorizontalPager
            val pageOffset = (pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction
            val transform = PageTurnVisuals.transform(settings.pageTurnMode, pageOffset)
            @Composable
            fun PageText(page: ReaderPageContent) {
                Column(
                    modifier = Modifier.fillMaxSize()
                        .padding(horizontal = horizontalPadding, vertical = verticalPadding)
                        .verticalScroll(rememberScrollState(), enabled = !touchLocked),
                    verticalArrangement = Arrangement.spacedBy(paragraphGap(settings.paragraphSpacing))
                ) {
                    if (page.title != null) {
                        ChapterHeading(page.title, titleStyle, foreground, headingMinimum, settings.backdrop)
                    }
                    if (page.imageUri != null) {
                        ReaderChapterImage(
                            imageUri = page.imageUri,
                            title = page.title ?: "",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    page.fragments.forEach { fragment ->
                        val highlight = state.highlights.firstOrNull {
                            it.matches(state.chapters[page.chapterIndex], fragment.line)
                        }
                        val chapter = chapterParagraphs.first { it.first.index == page.chapterIndex }
                        val press = if (touchLocked) Modifier else Modifier.pointerInput(page.key, fragment) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val held = awaitLongPressOrCancellation(down.id)
                                if (held != null) {
                                    held.consume()
                                    onParagraphLongPress(chapter.first, fragment.line, chapter.second[fragment.line])
                                    do {
                                        val event = awaitPointerEvent()
                                        event.changes.forEach { it.consume() }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                        }
                        Text(
                            text = fragment.text,
                            modifier = Modifier.fillMaxWidth()
                                .background(highlight?.let { Color(it.color) } ?: Color.Transparent)
                                .then(press),
                            color = foreground,
                            style = if (fragment.offset == 0) bodyStyle else bodyStyle.copy(textIndent = TextIndent.None)
                        )
                    }
                }
            }

            @Composable
            fun PageBody(page: ReaderPageContent, modifier: Modifier) {
                Box(modifier) {
                    pagePaper()
                    PageText(page)
                }
            }

            if (layered) {
                // Keep both pages in one stationary layer even when currentPage switches halfway.
                val anchor = pagerState.settledPage
                if (pageIndex != anchor) return@HorizontalPager
                val turn = pageOffset.coerceIn(-1f, 1f)
                val next = pages.getOrNull(anchor + if (turn < 0f) -1 else 1)
                val paper = readingPaper(settings).background
                androidx.compose.foundation.layout.BoxWithConstraints(
                    Modifier.fillMaxSize().graphicsLayer { translationX = size.width * pageOffset }
                ) effectBox@ {
                    val width = constraints.maxWidth.toFloat()
                    val height = constraints.maxHeight.toFloat()
                    val origin = touch ?: Offset(width * 0.88f, height * 0.62f)
                    val active = next != null && turn != 0f
                    if (active && ink != null) {
                        InkTransition(
                            width, height, origin, turn, paper, ink, brushBend, strokeSpeed
                        ) { outgoing, incoming ->
                            PageBody(page, outgoing.fillMaxSize().background(paper))
                            PageBody(next, incoming.fillMaxSize().background(paper))
                        }
                        return@effectBox
                    }
                    val frame = if (active && ripple != null) {
                        rippleFrame(width, height, origin.x, origin.y, turn, ripple.count)
                    } else null
                    val base = if (frame != null) rippleLayer(frame, false) else Modifier
                    PageBody(page, base.fillMaxSize().background(paper))
                    if (!active && ink != null) {
                        inkContact?.let { InkContact(it, paper, ink) }
                    }
                    if (active) {
                        val incoming = when {
                            mist != null -> mistLayer(width, height, origin, turn, paper, mist)
                            frame != null -> rippleLayer(frame, true)
                            else -> Modifier
                        }
                        PageBody(next, incoming.fillMaxSize().background(paper))
                    }
                }
                return@HorizontalPager
            }

            PageBody(
                page,
                Modifier
                    .fillMaxSize()
                    .zIndex(transform.zIndex)
                    .graphicsLayer {
                        alpha = transform.alpha
                        scaleX = transform.scale
                        scaleY = transform.scale
                        translationX = size.width * transform.translationXMultiplier
                        rotationY = transform.rotationY
                        cameraDistance = 10f * density.density
                        transformOrigin = TransformOrigin(
                            pivotFractionX = transform.pivotFractionX,
                            pivotFractionY = 0.5f
                        )
                    }
                    .drawWithContent {
                        drawContent()
                        if (settings.pageTurnMode == PageTurnMode.SIMULATION) {
                            val shadow = transform.shadowAlpha.coerceIn(0f, 0.5f)
                            val highlight = transform.highlightAlpha.coerceIn(0f, 0.35f)
                            if (shadow > 0f || highlight > 0f) {
                                val hingeAtStart = transform.pivotFractionX == 0f
                                drawRect(
                                    brush = if (hingeAtStart) {
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color.Black.copy(alpha = shadow),
                                                Color.Transparent,
                                                Color.White.copy(alpha = highlight)
                                            ),
                                            startX = 0f,
                                            endX = size.width
                                        )
                                    } else {
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color.White.copy(alpha = highlight),
                                                Color.Transparent,
                                                Color.Black.copy(alpha = shadow)
                                            ),
                                            startX = 0f,
                                            endX = size.width
                                        )
                                    }
                                )
                            }
                        }
                    }
            )
        }
    }
}

private fun paragraphGap(spacing: ParagraphSpacing) = when (spacing) {
    ParagraphSpacing.NONE -> 12.dp
    ParagraphSpacing.SMALL -> 22.dp
    ParagraphSpacing.LARGE -> 34.dp
}

@Composable
private fun ReaderChapterImage(
    imageUri: String,
    title: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(520.dp)
            .clip(RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = imageUri,
            contentDescription = title,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
internal fun ReaderContentsPage(
    state: ReaderUiState,
    onChapterClick: (Int) -> Unit
) {
    val chapters = state.chapters
    val colors = readerColors(state.settings.theme)
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    var searchVisible by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val visibleChapters = remember(chapters, query) {
        if (query.isBlank()) chapters else chapters.filter { it.title.contains(query, ignoreCase = true) }
    }
    LaunchedEffect(searchVisible) {
        if (searchVisible) {
            searchFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (!searchVisible) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("共 ${chapters.size} 章", color = colors.muted, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { onChapterClick(state.currentChapterIndex) }) {
                    Text("当前章节")
                }
                IconButton(onClick = { searchVisible = true }) {
                    Icon(Icons.Default.Search, contentDescription = "搜索章节")
                }
            }
        }
        if (searchVisible) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(searchFocusRequester),
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            query = ""
                            searchVisible = false
                            keyboardController?.hide()
                        }
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "关闭章节搜索")
                    }
                },
                placeholder = { Text("搜索章节") }
            )
        }
        if (query.isNotBlank()) {
            Text("找到 ${visibleChapters.size} 章", color = colors.muted, style = MaterialTheme.typography.labelMedium)
        }
        if (state.settings.showContentsProgress && !searchVisible) {
            ContentsProgressCard(state)
        }
        when (state.settings.contentsStyle) {
            ReaderContentsStyle.CLASSIC -> ClassicContentsList(
                chapters = visibleChapters,
                state = state,
                colors = colors,
                onChapterClick = onChapterClick
            )

            ReaderContentsStyle.GROUPED -> GroupedContentsList(
                chapters = visibleChapters,
                currentChapterIndex = state.currentChapterIndex,
                errorMessage = state.errorMessage,
                colors = colors,
                onChapterClick = onChapterClick
            )
        }
    }
}

@Composable
private fun ClassicContentsList(
    chapters: List<ReaderChapter>,
    state: ReaderUiState,
    colors: ReaderPalette,
    onChapterClick: (Int) -> Unit
) {
    val initialIndex = remember(chapters, state.currentChapterIndex) {
        ReaderContentsCatalog.chapterListPosition(chapters, state.currentChapterIndex)
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)

    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        if (chapters.isEmpty()) {
            item {
                ContentsEmptyState(state.errorMessage, colors)
            }
        } else {
            itemsIndexed(chapters) { _, chapter ->
                ChapterRow(
                    index = chapter.index,
                    title = chapter.title,
                    selected = chapter.index == state.currentChapterIndex,
                    locked = false,
                    progressText = chapterProgressText(chapter.index, state.currentChapterIndex, state.chapterPercent),
                    colors = colors,
                    onClick = { onChapterClick(chapter.index) }
                )
            }
        }
        item {
            ContentsLoadedFooter(chapters.isNotEmpty(), colors)
        }
    }
}

@Composable
private fun GroupedContentsList(
    chapters: List<ReaderChapter>,
    currentChapterIndex: Int,
    errorMessage: String?,
    colors: ReaderPalette,
    onChapterClick: (Int) -> Unit
) {
    val groups = remember(chapters) { ReaderContentsCatalog.group(chapters) }
    val currentGroupIndex = remember(groups, currentChapterIndex) {
        ReaderContentsCatalog.currentGroupIndex(groups, currentChapterIndex)
    }
    val expandedGroups = remember(groups, currentChapterIndex) {
        mutableStateMapOf<Int, Boolean>().apply {
            if (groups.isNotEmpty()) put(currentGroupIndex, true)
        }
    }
    val visibleItems = ReaderContentsCatalog.visibleItems(
        groups = groups,
        expandedGroupIndexes = expandedGroups.filterValues { it }.keys
    )
    val initialIndex = remember(visibleItems, currentChapterIndex) {
        ReaderContentsCatalog.visibleItemPosition(visibleItems, currentChapterIndex)
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        if (groups.isEmpty()) {
            item {
                ContentsEmptyState(errorMessage, colors)
            }
        } else {
            itemsIndexed(
                items = visibleItems,
                key = { _, item ->
                    when (item) {
                        is ReaderContentsListItem.GroupHeader -> "group-${item.groupIndex}"
                        is ReaderContentsListItem.Chapter -> "chapter-${item.chapter.index}"
                    }
                }
            ) { _, item ->
                when (item) {
                    is ReaderContentsListItem.GroupHeader -> GroupedContentsHeader(
                        group = item.group,
                        expanded = item.expanded,
                        addTopSpacing = item.groupIndex > 0,
                        colors = colors,
                        onToggle = {
                            expandedGroups[item.groupIndex] = expandedGroups[item.groupIndex] != true
                        }
                    )

                    is ReaderContentsListItem.Chapter -> GroupedChapterRow(
                        chapter = item.chapter,
                        currentChapterIndex = currentChapterIndex,
                        isLast = item.isLast,
                        colors = colors,
                        onClick = { onChapterClick(item.chapter.index) }
                    )
                }
            }
        }
        item {
            ContentsLoadedFooter(groups.isNotEmpty(), colors)
        }
    }
}

@Composable
private fun GroupedContentsHeader(
    group: ReaderContentsGroup,
    expanded: Boolean,
    addTopSpacing: Boolean,
    colors: ReaderPalette,
    onToggle: () -> Unit
) {
    val shape = if (expanded) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    } else {
        RoundedCornerShape(16.dp)
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (addTopSpacing) 12.dp else 0.dp),
        colors = CardDefaults.cardColors(containerColor = colors.background),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.divider),
        shape = shape
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 18.dp, vertical = 17.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = group.title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                color = colors.foreground,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "收起${group.title}" else "展开${group.title}",
                tint = colors.muted
            )
        }
    }
}

@Composable
private fun GroupedChapterRow(
    chapter: ReaderChapter,
    currentChapterIndex: Int,
    isLast: Boolean,
    colors: ReaderPalette,
    onClick: () -> Unit
) {
    val readState = ReaderContentsCatalog.readState(chapter.index, currentChapterIndex)
    val selected = readState == ReaderChapterReadState.CURRENT
    val mutedOrAccent = if (selected) DesignTokens.Accent else colors.muted
    val status = when (readState) {
        ReaderChapterReadState.READ -> "已读"
        ReaderChapterReadState.CURRENT -> "当前阅读"
        ReaderChapterReadState.UNREAD -> "未读"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (selected) 8.dp else 0.dp, vertical = if (selected) 4.dp else 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clip(if (selected) RoundedCornerShape(14.dp) else RoundedCornerShape(0.dp))
                .background(if (selected) DesignTokens.Accent.copy(alpha = 0.08f) else colors.background)
                .clickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (selected) DesignTokens.Accent else Color.Transparent)
            )
            Text(
                text = chapter.title.ifBlank { "第${chapter.index + 1}章" },
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 18.dp, end = 14.dp),
                color = if (selected) DesignTokens.Accent else colors.foreground,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = status,
                modifier = Modifier.padding(end = 18.dp),
                color = mutedOrAccent,
                style = MaterialTheme.typography.bodyMedium
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = mutedOrAccent.copy(alpha = if (selected) 1f else 0.55f),
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(22.dp)
            )
        }
        if (!selected && !isLast) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 22.dp),
                color = colors.divider.copy(alpha = 0.55f)
            )
        }
    }
}

@Composable
private fun ContentsEmptyState(errorMessage: String?, colors: ReaderPalette) {
    Text(
        text = errorMessage ?: "暂无目录，书籍解析完成后会显示章节列表",
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        color = colors.muted,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun ContentsLoadedFooter(hasChapters: Boolean, colors: ReaderPalette) {
    Text(
        if (hasChapters) "已加载全部章节" else "",
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        color = colors.muted,
        textAlign = TextAlign.Center
    )
}

@Composable
internal fun ReaderHighlightsPage(
    highlights: List<ReaderHighlight>,
    onOpen: (ReaderHighlight) -> Unit,
    onDelete: (ReaderHighlight) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Text("全部笔记 · ${highlights.size} 条", modifier = Modifier.padding(vertical = 8.dp))
        if (highlights.isEmpty()) {
            Text("还没有高亮或批注", color = DesignTokens.SoftText, modifier = Modifier.fillMaxWidth().padding(top = 42.dp), textAlign = TextAlign.Center)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(highlights, key = { _, highlight -> highlight.id }) { _, highlight ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color(highlight.color).copy(alpha = 0.25f))) {
                        Row(Modifier.fillMaxWidth().clickable { onOpen(highlight) }.padding(16.dp), verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text(highlight.excerpt, fontWeight = FontWeight.Bold)
                                highlight.note?.takeIf { it.isNotBlank() }?.let { Text(it, color = DesignTokens.SoftText) }
                            }
                            IconButton(onClick = { onDelete(highlight) }) { Icon(Icons.Default.DeleteOutline, contentDescription = "删除笔记") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReaderBookmarksPage(
    bookmarks: List<ReaderBookmark>,
    onBookmarkClick: (ReaderBookmark) -> Unit,
    onDelete: (ReaderBookmark) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Text("书签 · ${bookmarks.size} 条", modifier = Modifier.padding(vertical = 8.dp))
        if (bookmarks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 72.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    Icons.Default.BookmarkBorder,
                    contentDescription = null,
                    tint = DesignTokens.SoftText,
                    modifier = Modifier.size(44.dp)
                )
                Text("还没有书签", fontWeight = FontWeight.Bold)
                Text("点击阅读页顶部的书签图标即可添加", color = DesignTokens.SoftText)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(bookmarks, key = { _, bookmark -> bookmark.id }) { _, bookmark ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onBookmarkClick(bookmark) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.Bookmark, contentDescription = null, tint = DesignTokens.Accent)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    bookmark.chapterTitle?.takeIf { it.isNotBlank() } ?: "正文",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${bookmark.progressLabel} · 第 ${bookmark.lineIndex + 1} 段",
                                    color = DesignTokens.SoftText,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            IconButton(onClick = { onDelete(bookmark) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "删除书签", tint = DesignTokens.SoftText)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContentsProgressCard(state: ReaderUiState) {
    val chapter = "第 ${state.currentChapterIndex + 1} / ${state.chapters.size} 章"
    val progress = "本章 ${(state.chapterPercent * 100).toInt()}% · 全书 ${(state.scrollProgress * 100).toInt()}%"
    val duration = "已读 ${readingDurationLabel(state.book?.readingDurationSeconds ?: state.remoteDuration)}"
    val summary = when (state.settings.layout.summary) {
        ContentsSummary.CHAPTER -> chapter
        ContentsSummary.PROGRESS -> progress
        ContentsSummary.DURATION -> duration
        ContentsSummary.ALL -> listOf(chapter, progress, duration).joinToString(" · ")
    }
    Text(summary, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    WarmProgress(state.chapterPercent, Modifier.fillMaxWidth().padding(vertical = 8.dp))
}

@Composable
private fun ChapterRow(
    index: Int,
    title: String,
    selected: Boolean,
    locked: Boolean,
    progressText: String,
    colors: ReaderPalette,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val tint = when {
        locked -> colors.muted
        selected -> scheme.primary
        else -> colors.foreground
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 46.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) scheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (locked) Icon(Icons.Default.Lock, null, tint = tint, modifier = Modifier.size(18.dp))
        Text(
            title.ifBlank { "第${index + 1}章" },
            modifier = Modifier.weight(1f),
            color = tint,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(progressText, fontSize = 12.sp, color = tint.copy(alpha = 0.8f))
    }
}

private fun headingHeight(config: Configuration) =
    if (config.orientation == Configuration.ORIENTATION_LANDSCAPE) 84.dp else 144.dp

private fun readerHorizontalPadding(
    config: Configuration,
    settings: ReaderSettings,
    menuWidth: androidx.compose.ui.unit.Dp
): androidx.compose.ui.unit.Dp {
    val base = if (config.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        ((config.screenWidthDp - menuWidth.value.toInt() - 760) / 2).coerceAtLeast(16)
    } else 16
    return (base + listOf(-8, 0, 16)[settings.layout.horizontal]).dp
}

private fun readerVerticalPadding(config: Configuration, settings: ReaderSettings): androidx.compose.ui.unit.Dp {
    val base = if (config.orientation == Configuration.ORIENTATION_LANDSCAPE) 24 else 48
    return (base + listOf(-12, 0, 16)[settings.layout.vertical]).dp
}

@Composable
private fun readerBodyStyle(settings: ReaderSettings, isTxt: Boolean) =
    MaterialTheme.typography.bodyLarge.copy(
        textAlign = when (settings.textAlignment) {
            TextAlignment.LEFT -> TextAlign.Left
            TextAlignment.CENTER -> TextAlign.Center
            TextAlignment.RIGHT -> TextAlign.Right
            TextAlignment.JUSTIFY -> TextAlign.Justify
        },
        textIndent = TextIndent(
            firstLine = when {
                isTxt && settings.indentTxtParagraphs -> 2.em
                !isTxt && settings.layout.indentOther -> 2.em
                else -> 0.em
            }
        )
    )

@Composable
private fun SettingsPageHeader(
    title: String,
    trailingText: String? = null,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onBack: () -> Unit,
    onTrailingClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
        }
        Text(
            title,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier
                .width(82.dp)
                .then(if (onTrailingClick != null) Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTrailingClick
                ) else Modifier),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            trailingIcon?.let { Icon(it, null, tint = DesignTokens.SoftText) }
            trailingText?.let { Text(it, color = DesignTokens.SoftText) }
        }
    }
}

@Composable
private fun ThemeSettingsPage(
    appThemeMode: AppThemeMode,
    accentColor: AccentColor,
    readerTheme: ReaderTheme,
    onBack: () -> Unit,
    onAppThemeModeChange: (AppThemeMode) -> Unit,
    onAccentColorChange: (AccentColor) -> Unit,
    onReaderThemeChange: (ReaderTheme) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 24.dp, vertical = 30.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        SettingsPageHeader("页面主题", onBack = onBack)

        // App Theme Mode
        Text("外观模式", style = MaterialTheme.typography.titleLarge)
        val themeModes = listOf(
            AppThemeMode.SYSTEM to "跟随系统",
            AppThemeMode.LIGHT to "浅色",
            AppThemeMode.DARK to "深色",
            AppThemeMode.COLD_WHITE to "冷白"
        )
        SlidingSegmentedControl(
            options = themeModes.map { it.second },
            selectedIndex = themeModes.indexOfFirst { it.first == appThemeMode },
            onSelected = { onAppThemeModeChange(themeModes[it].first) }
        )

        if (appThemeMode != AppThemeMode.COLD_WHITE) {
            // Accent Color
            Text("主题配色", style = MaterialTheme.typography.titleLarge)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AccentColor.entries.forEach { color ->
                        val selected = accentColor == color
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color(color.colorValue), CircleShape)
                                .border(
                                    3.dp,
                                    if (selected) Color(color.colorValue).copy(alpha = 0.35f) else Color.Transparent,
                                    CircleShape
                                )
                                .clickable { onAccentColorChange(color) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) Icon(Icons.Default.Check, null, tint = Color.White)
                        }
                    }
                }
            }
        }
        // Reader Theme
        Text("阅读主题", style = MaterialTheme.typography.titleLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ThemePreviewCard(
                label = "明亮",
                selected = readerTheme == ReaderTheme.LIGHT,
                dark = false,
                modifier = Modifier.weight(1f)
            ) {
                onReaderThemeChange(ReaderTheme.LIGHT)
            }
            ThemePreviewCard(
                label = "纸张",
                selected = readerTheme == ReaderTheme.PAPER,
                dark = false,
                modifier = Modifier.weight(1f)
            ) {
                onReaderThemeChange(ReaderTheme.PAPER)
            }
            ThemePreviewCard(
                label = "护眼",
                selected = readerTheme == ReaderTheme.GREEN,
                dark = false,
                modifier = Modifier.weight(1f)
            ) {
                onReaderThemeChange(ReaderTheme.GREEN)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ThemePreviewCard(
                label = "灰色",
                selected = readerTheme == ReaderTheme.GRAY,
                dark = true,
                modifier = Modifier.weight(1f)
            ) {
                onReaderThemeChange(ReaderTheme.GRAY)
            }
            ThemePreviewCard(
                label = "深色",
                selected = readerTheme == ReaderTheme.DARK,
                dark = true,
                modifier = Modifier.weight(1f)
            ) {
                onReaderThemeChange(ReaderTheme.DARK)
            }
            Spacer(Modifier.weight(1f))
        }

        // Preview
        Text("效果预览", style = MaterialTheme.typography.titleLarge)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BookCover("三体（全集）", width = 86.dp, height = 122.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("三体（全集）", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("刘慈欣", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("阅读进度 42%", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    WarmProgress(0.42f, Modifier.fillMaxWidth())
                    Text("上次阅读：昨天 22:15", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "继续阅读",
                    modifier = Modifier
                        .background(Brush.horizontalGradient(listOf(DesignTokens.Accent, DesignTokens.AccentDark)), RoundedCornerShape(22.dp))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ThemePreviewCard(
    label: String,
    selected: Boolean,
    dark: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            modifier = Modifier
                .height(190.dp)
                .fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = if (dark) Color(0xFF151819) else Color(0xFFFFFCF8)),
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) DesignTokens.Accent else DesignTokens.Hairline)
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("书架", color = if (dark) Color.White else Color(0xFF1F1D1A), fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BookCover("三体", width = 34.dp, height = 50.dp)
                    Column {
                        Text("三体（全集）", color = if (dark) Color.White else Color(0xFF1F1D1A), fontSize = 10.sp)
                        Text("阅读进度 42%", color = if (dark) Color(0xFFB7B2AB) else DesignTokens.SoftText, fontSize = 8.sp)
                    }
                }
                WarmProgress(0.42f, Modifier.fillMaxWidth())
                Spacer(Modifier.weight(1f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    Text("书架", color = DesignTokens.Accent, fontSize = 9.sp)
                    Text("书城", color = if (dark) Color(0xFFD0CCC7) else DesignTokens.SoftText, fontSize = 9.sp)
                    Text("发现", color = if (dark) Color(0xFFD0CCC7) else DesignTokens.SoftText, fontSize = 9.sp)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (selected) {
                Icon(Icons.Default.Check, null, tint = DesignTokens.Accent, modifier = Modifier.size(22.dp))
            }
        }
    }
}

internal data class ReaderPalette(
    val background: Color,
    val foreground: Color,
    val muted: Color,
    val divider: Color
)

internal fun readerColors(theme: ReaderTheme): ReaderPalette = when (theme) {
    ReaderTheme.LIGHT -> ReaderPalette(
        background = Color(0xFFFFFCF8),
        foreground = Color(0xFF201E1B),
        muted = Color(0xFF56524E),
        divider = Color(0xFFE9DDD1)
    )
    ReaderTheme.PAPER -> ReaderPalette(
        background = Color(0xFFFAF3E0),
        foreground = Color(0xFF2D2924),
        muted = Color(0xFF6B6257),
        divider = Color(0xFFE2D1BE)
    )
    ReaderTheme.GREEN -> ReaderPalette(
        background = Color(0xFFEAF5E5),
        foreground = Color(0xFF1F2C22),
        muted = Color(0xFF58705C),
        divider = Color(0xFFCFE0C8)
    )
    ReaderTheme.GRAY -> ReaderPalette(
        background = Color(0xFF3D3D3D),
        foreground = Color(0xFFE8E3DC),
        muted = Color(0xFFC8C0B8),
        divider = Color(0xFF5A5651)
    )
    ReaderTheme.DARK -> ReaderPalette(
        background = Color(0xFF151515),
        foreground = Color(0xFFE8E1D4),
        muted = Color(0xFFC0B9AD),
        divider = Color(0xFF34302C)
    )
}

private fun chapterProgressText(index: Int, currentIndex: Int, progress: Float): String = when {
    index < currentIndex -> "已读"
    index == currentIndex -> "${(progress * 100).toInt()}%"
    index > 5 -> "未读"
    else -> "未读"
}

private fun readingDurationLabel(seconds: Long): String {
    val minutes = (seconds.coerceAtLeast(0) / 60)
    return if (minutes >= 60) "${minutes / 60}小时${minutes % 60}分钟" else "${minutes}分钟"
}

internal fun lineHeightToIndex(lineHeight: Float): Int = when {
    lineHeight < 1.1f -> 0
    lineHeight < 1.3f -> 1
    lineHeight > 1.6f -> 3
    else -> 2
}

internal fun indexToLineHeight(index: Int): Float = when (index) {
    0 -> 1.0f
    1 -> 1.2f
    2 -> 1.45f
    3 -> 1.8f
    else -> 1.45f
}

internal enum class FontCategory(val label: String) {
    ALL("全部"),
    RECENT("最近"),
    SYSTEM("系统"),
    BUILT_IN("内置"),
    LOCAL("本地")
}

internal data class FontGridOption(
    val key: String,
    val title: String,
    val category: FontCategory,
    val type: ReaderFontType? = null,
    val importedFont: ReaderImportedFont? = null
)

@Composable
internal fun FontGridCard(
    option: FontGridOption,
    selected: Boolean,
    onClick: () -> Unit
) {
    val previewFontFamily = remember(option.type, option.importedFont?.path) {
        when (option.type) {
            ReaderFontType.SERIF -> FontFamily.Serif
            ReaderFontType.SANS_SERIF -> FontFamily.SansSerif
            ReaderFontType.MONOSPACE -> FontFamily.Monospace
            ReaderFontType.SYSTEM -> FontFamily.Default
            else -> {
                val file = option.importedFont?.path?.let(::File)
                if (file != null && file.exists()) {
                    runCatching { FontFamily(Typeface.createFromFile(file)) }.getOrDefault(FontFamily.Default)
                } else {
                    FontFamily.Default
                }
            }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) DesignTokens.WarmCard else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
        ),
        border = androidx.compose.foundation.BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) DesignTokens.Accent else DesignTokens.Hairline
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                option.title,
                fontFamily = previewFontFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (selected) DesignTokens.Accent else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun rememberReaderFontFamily(settings: ReaderSettings): FontFamily {
    return remember(settings.fontType, settings.customFontPath) {
        when (settings.fontType) {
            ReaderFontType.SYSTEM -> FontFamily.Default
            ReaderFontType.SERIF -> FontFamily.Serif
            ReaderFontType.SANS_SERIF -> FontFamily.SansSerif
            ReaderFontType.MONOSPACE -> FontFamily.Monospace
            ReaderFontType.CUSTOM -> {
                val path = settings.customFontPath
                val file = path?.let { File(it) }
                if (file != null && file.exists()) {
                    runCatching { FontFamily(Typeface.createFromFile(file)) }.getOrDefault(FontFamily.Default)
                } else {
                    FontFamily.Default
                }
            }
        }
    }
}
