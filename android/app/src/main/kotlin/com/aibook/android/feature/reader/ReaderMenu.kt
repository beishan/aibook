package com.aibook.android.feature.reader

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aibook.android.core.model.*
import com.aibook.android.core.reader.ReaderProgressCalculator
import kotlin.math.roundToInt

private enum class Panel(val parent: Panel? = null) {
    CONTENTS, TYPE, THEME, SETTINGS,
    CATALOG(CONTENTS), FONTS(TYPE), LAYOUT(TYPE), AUTO(SETTINGS), EFFECT(SETTINGS)
}

internal class ReaderMenuHistory {
    var paper = ReaderTheme.PAPER
    var night = ReaderTheme.DARK
    var lightBackdrop: ReadingBackdrop? = null
    var darkBackdrop: ReadingBackdrop? = null
    val recent = mutableStateListOf<String>()
}

private val ReaderTheme.dark get() = this == ReaderTheme.GRAY || this == ReaderTheme.DARK
private val ReaderSettings.fontKey get() = customFontPath?.takeIf { fontType == ReaderFontType.CUSTOM } ?: fontType.name

@Composable
internal fun rememberMenuHistory(state: ReaderUiState): ReaderMenuHistory {
    val history = remember(state.book?.id, state.remoteBookId, state.isBookSpecific) { ReaderMenuHistory() }
    val settings = state.settings
    LaunchedEffect(history, settings.theme, settings.backdrop) {
        if (settings.theme.dark) {
            history.night = settings.theme
            history.darkBackdrop = settings.backdrop
        } else {
            history.paper = settings.theme
            history.lightBackdrop = settings.backdrop
        }
    }
    LaunchedEffect(history, settings.fontKey) {
        history.recent.remove(settings.fontKey)
        history.recent.add(0, settings.fontKey)
        if (history.recent.size > 8) history.recent.removeAt(8)
    }
    return history
}

@Composable
internal fun ReaderMenu(
    state: ReaderUiState,
    viewModel: ReaderViewModel,
    history: ReaderMenuHistory,
    docked: Boolean,
    modifier: Modifier,
    onDismiss: () -> Unit,
    onStart: () -> Unit,
    onLock: () -> Unit
) {
    val settings = state.settings
    val palette = readingPaper(settings.copy(backdrop = settings.backdrop.copy(paper = null, ink = null)))
    val dark = settings.theme.dark
    var panel by rememberSaveable { mutableStateOf(Panel.TYPE) }
    var shelf by rememberSaveable { mutableIntStateOf(0) }
    val parent = panel.parent
    BackHandler(parent != null) { panel = parent ?: Panel.TYPE }
    val active = parent ?: panel
    val accent = when {
        dark -> Color(0xFFFFBE8E)
        settings.theme == ReaderTheme.GREEN -> Color(0xFF276448)
        else -> Color(0xFF9B5026)
    }
    val surface = lerp(palette.background, Color.White, if (dark) 0.045f else 0.53f)
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = accent,
        onPrimary = surface,
        primaryContainer = accent.copy(alpha = 0.14f),
        surface = surface,
        surfaceVariant = lerp(surface, palette.foreground, 0.065f),
        onSurface = palette.foreground,
        onSurfaceVariant = palette.muted,
        outlineVariant = palette.divider
    )
    val height = LocalConfiguration.current.screenHeightDp.dp
    val limit = if (docked) height else minOf(510.dp, height * 0.61f)
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography) {
        Surface(
            modifier = modifier.fillMaxWidth().imePadding().drawBehind {
                if (docked) return@drawBehind
                val fade = 24.dp.toPx()
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, palette.background),
                        startY = -fade,
                        endY = 0f
                    ),
                    topLeft = Offset(0f, -fade),
                    size = Size(size.width, fade)
                )
            },
            shape = if (docked) RoundedCornerShape(topStart = 22.dp) else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            border = BorderStroke(1.dp, palette.divider)
        ) {
            Column(Modifier.navigationBarsPadding()) {
                Box(
                    Modifier.fillMaxWidth().height(22.dp)
                        .clickable(onClickLabel = "收起菜单", onClick = onDismiss)
                        .pointerInput(Unit) {
                            var distance = 0f
                            detectVerticalDragGestures(
                                onDragStart = { distance = 0f },
                                onDragEnd = { if (distance > 22.dp.toPx()) onDismiss() }
                            ) { _, dy -> distance += dy }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(36.dp, 4.dp).background(palette.muted.copy(alpha = 0.35f), CircleShape))
                }
                Box(Modifier.weight(1f, fill = docked).heightIn(max = limit).padding(horizontal = 16.dp)) {
                    key(panel) {
                        when (panel) {
                            Panel.CONTENTS -> Column(Modifier.height(minOf(limit, 376.dp))) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.weight(1f)) {
                                        EffectSegments(listOf("目录", "书签", "笔记"), shelf) { shelf = it }
                                    }
                                    IconButton(onClick = { panel = Panel.CATALOG }) {
                                        Icon(Icons.Default.Tune, "目录设置")
                                    }
                                }
                                when (shelf) {
                                    0 -> ReaderContentsPage(state) {
                                        viewModel.selectChapter(it)
                                        onDismiss()
                                    }
                                    1 -> ReaderBookmarksPage(state.bookmarks, {
                                        viewModel.openBookmark(it)
                                        onDismiss()
                                    }, viewModel::removeBookmark)
                                    else -> ReaderHighlightsPage(state.highlights, {
                                        viewModel.openHighlight(it)
                                        onDismiss()
                                    }, viewModel::removeHighlight)
                                }
                            }
                            Panel.FONTS -> FontPicker(state, viewModel, history)
                            else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 6.dp)) {
                                if (parent != null) {
                                    val title = when (panel) {
                                        Panel.CATALOG -> "目录设置"
                                        Panel.LAYOUT -> "更多排版"
                                        Panel.AUTO -> "自动阅读设置"
                                        else -> effectName(settings.pageTurnMode) + "效果设置"
                                    }
                                    TextButton(onClick = { panel = parent }) {
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "上一级")
                                        Text(title, fontWeight = FontWeight.Bold)
                                    }
                                }
                                when (panel) {
                                    Panel.TYPE -> QuickType(state, viewModel, history) { panel = it }
                                    Panel.THEME -> ThemeStudio(
                                        state, viewModel,
                                        onType = { panel = Panel.TYPE },
                                        onTurn = { panel = Panel.SETTINGS }
                                    )
                                    Panel.SETTINGS -> Operations(state, viewModel, {
                                        onDismiss()
                                        onStart()
                                    }, {
                                        onDismiss()
                                        onLock()
                                    }) { panel = it }
                                    Panel.LAYOUT -> LayoutSettings(state, viewModel)
                                    Panel.CATALOG -> CatalogSettings(settings, viewModel)
                                    Panel.AUTO -> AutoSettings(settings, viewModel) {
                                        onDismiss()
                                        onStart()
                                    }
                                    Panel.EFFECT -> when (settings.pageTurnMode) {
                                        PageTurnMode.RIPPLE -> RippleControls()
                                        PageTurnMode.MIST -> MistControls()
                                        PageTurnMode.INK -> InkControls()
                                        else -> Unit
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }
                }
                HorizontalDivider()
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Action("目录", Icons.AutoMirrored.Filled.MenuBook, active == Panel.CONTENTS) {
                        viewModel.saveProgress()
                        panel = Panel.CONTENTS
                    }
                    Action("排版", Icons.Default.TextFields, active == Panel.TYPE) { panel = Panel.TYPE }
                    Action("主题", Icons.Default.Palette, active == Panel.THEME) { panel = Panel.THEME }
                    Action(if (dark) "亮色" else "暗色", if (dark) Icons.Default.LightMode else Icons.Default.DarkMode) {
                        val previous = if (dark) history.lightBackdrop else history.darkBackdrop
                        viewModel.setAppearance(
                            if (dark) history.paper else history.night,
                            previous?.withTouchFrom(settings.backdrop) ?: settings.backdrop.copy(paper = null, ink = null)
                        )
                    }
                    Action("更多设置", Icons.Default.Tune, active == Panel.SETTINGS) { panel = Panel.SETTINGS }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Action(label: String, icon: ImageVector, active: Boolean = false, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val color = if (active) colors.primary else colors.onSurfaceVariant
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClick = click)
            .semantics { selected = active }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(50.dp, 30.dp).background(if (active) colors.primaryContainer else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = color, modifier = Modifier.size(21.dp)) }
        Text(label, fontSize = 12.sp, color = color)
    }
}

@Composable
internal fun Line(label: String, value: String = "", click: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 42.dp).then(if (click != null) Modifier.clickable(onClick = click) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), fontSize = 14.sp, fontWeight = if (click == null) FontWeight.Bold else FontWeight.Normal)
        Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        if (click != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp))
    }
}

@Composable
internal fun Toggle(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 46.dp)
            .toggleable(checked, role = Role.Switch, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), fontSize = 14.sp)
        Switch(
            checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                uncheckedBorderColor = Color.Transparent,
                uncheckedTrackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f),
                uncheckedThumbColor = MaterialTheme.colorScheme.surface
            )
        )
    }
}

@Composable
internal fun Choices(label: String, options: List<String>, selected: Int, select: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(if (label.length <= 2) 48.dp else 78.dp), fontSize = 14.sp)
        Box(Modifier.weight(1f)) { EffectSegments(options, selected, select) }
    }
}


private fun fontOptions(state: ReaderUiState) = ReaderFontCatalog.builtInFonts.map {
    FontGridOption(
        it.type.name, it.label,
        if (it.type == ReaderFontType.SYSTEM) FontCategory.SYSTEM else FontCategory.BUILT_IN,
        type = it.type
    )
} + state.importedFonts.map {
    FontGridOption(it.path, it.name, FontCategory.LOCAL, importedFont = it)
}

private fun ReaderViewModel.choose(option: FontGridOption) {
    option.type?.let(::setFontType)
    option.importedFont?.let(::selectImportedFont)
}

@Composable
private fun QuickType(state: ReaderUiState, vm: ReaderViewModel, history: ReaderMenuHistory, open: (Panel) -> Unit) {
    val s = state.settings
    val chapter = state.currentChapterIndex
    var dragging by remember { mutableStateOf<Float?>(null) }
    val progress = (dragging ?: state.scrollProgress).coerceIn(0f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(enabled = chapter > 0, onClick = { vm.selectChapter(chapter - 1) }) { Text("上一章") }
        ReadingSlider(
            value = progress,
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let {
                    if (state.chapters.isNotEmpty()) {
                        vm.selectChapter(ReaderProgressCalculator.chapterAt(it, state.chapters.size))
                    }
                }
                dragging = null
            },
            modifier = Modifier.weight(1f).semantics { contentDescription = "全书进度" }
        )
        Text("%.1f%%".format(progress * 100), fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
        TextButton(enabled = chapter < state.chapters.lastIndex, onClick = { vm.selectChapter(chapter + 1) }) {
            Text("下一章")
        }
    }
    HorizontalDivider()
    val size = (s.fontScale * 18).roundToInt().coerceIn(10, 30)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("字号  $size", fontSize = 14.sp)
        IconButton(enabled = size > 10, onClick = { vm.setFontScale((size - 1) / 18f) }) {
            Icon(Icons.Default.Remove, "减小字号")
        }
        ReadingSlider(
            value = size.toFloat(),
            onValueChange = { if (it.roundToInt() != size) vm.setFontScale(it.roundToInt() / 18f) },
            valueRange = 10f..30f,
            modifier = Modifier.weight(1f).semantics { contentDescription = "字号" }
        )
        IconButton(enabled = size < 30, onClick = { vm.setFontScale((size + 1) / 18f) }) {
            Icon(Icons.Default.Add, "增大字号")
        }
    }
    Choices("行距", listOf("极紧", "紧凑", "适中", "宽松"), lineHeightToIndex(s.lineHeight)) {
        vm.setLineHeight(indexToLineHeight(it))
    }
    Choices("段距", listOf("无", "小", "大"), s.paragraphSpacing.ordinal) {
        vm.setParagraphSpacing(ParagraphSpacing.entries[it])
    }
    val options = remember(state.importedFonts) { fontOptions(state) }
    val quick = remember(options) {
        val keys = (listOf(s.fontKey) + history.recent + options.map { it.key }).distinct()
        keys.mapNotNull { key -> options.find { it.key == key } }.take(3).toMutableStateList()
    }
    LaunchedEffect(s.fontKey) {
        if (quick.none { it.key == s.fontKey }) {
            options.find { it.key == s.fontKey }?.let { quick[2] = it }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Choices("字体", quick.map { it.title.removeSuffix("字体").take(3) }, quick.indexOfFirst { it.key == s.fontKey }) {
                vm.choose(quick[it])
            }
        }
        TextButton(onClick = { open(Panel.FONTS) }) { Text("更多") }
    }
    Line("字距、页边距与对齐方式") { open(Panel.LAYOUT) }
}

@Composable
private fun FontPicker(state: ReaderUiState, vm: ReaderViewModel, history: ReaderMenuHistory) {
    var category by rememberSaveable { mutableStateOf(FontCategory.ALL) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        if (it.isNotEmpty()) {
            vm.importFonts(it)
            category = FontCategory.LOCAL
        }
    }
    val options = remember(state.importedFonts) { fontOptions(state) }
    val visible = when (category) {
        FontCategory.ALL -> options
        FontCategory.RECENT -> history.recent.mapNotNull { key -> options.find { it.key == key } }
        else -> options.filter { it.category == category }
    }
    Column(Modifier.height(340.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ReaderFontCatalog.selectedLabel(state.settings), Modifier.weight(1f), maxLines = 1)
            TextButton(onClick = {
                launcher.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream"))
            }) {
                Icon(Icons.Default.Add, null)
                Text("导入字体")
            }
        }
        EffectSegments(FontCategory.entries.map { it.label }, category.ordinal) { category = FontCategory.entries[it] }
        if (visible.isEmpty()) Text("可批量导入 TTF、OTF 字体", modifier = Modifier.padding(16.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(136.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(visible, key = { it.key }) { option ->
                FontGridCard(option, option.key == state.settings.fontKey) { vm.choose(option) }
            }
        }
    }
}

@Composable
private fun LayoutSettings(state: ReaderUiState, vm: ReaderViewModel) {
    val s = state.settings
    val layout = s.layout
    val txt = state.book?.format == BookFormat.TXT || state.remoteFormat == "txt"
    Choices("字间距", listOf("标准", "稍宽", "宽松"), layout.tracking) { vm.setLayout(layout.copy(tracking = it)) }
    val margins = listOf("窄", "适中", "宽")
    Choices("左右边距", margins, layout.horizontal) { vm.setLayout(layout.copy(horizontal = it)) }
    Choices("上下边距", margins, layout.vertical) { vm.setLayout(layout.copy(vertical = it)) }
    Choices("对齐方式", listOf("居左", "居中", "居右", "两端"), s.textAlignment.ordinal) {
        vm.setTextAlignment(TextAlignment.entries[it])
    }
    if (txt) {
        Toggle("首行缩进", s.indentTxtParagraphs, vm::setIndentTxtParagraphs)
        HorizontalDivider()
        Toggle("压缩 TXT 空行", s.compressTxtBlankLines, vm::setCompressTxtBlankLines)
        Toggle("智能合并短行", s.mergeTxtShortLines, vm::setMergeTxtShortLines)
    } else {
        Toggle("首行缩进", layout.indentOther) { vm.setLayout(layout.copy(indentOther = it)) }
    }
}

@Composable
private fun CatalogSettings(s: ReaderSettings, vm: ReaderViewModel) {
    Choices("目录样式", listOf("经典", "分卷"), s.contentsStyle.ordinal) {
        vm.setContentsStyle(ReaderContentsStyle.entries[it])
    }
    Toggle("显示目录阅读进度", s.showContentsProgress, vm::setShowContentsProgress)
    if (s.showContentsProgress) {
        Choices("进度显示", listOf("全部", "章节", "进度", "时长"), s.layout.summary.ordinal) {
            vm.setLayout(s.layout.copy(summary = ContentsSummary.entries[it]))
        }
    }
}

@Composable
internal fun PaperSettings(s: ReaderSettings, vm: ReaderViewModel) {
    val papers = linkedMapOf(
        ReaderTheme.PAPER to "米纸", ReaderTheme.LIGHT to "纯白", ReaderTheme.GREEN to "青绿",
        ReaderTheme.GRAY to "深灰", ReaderTheme.DARK to "夜间"
    )
    Line("阅读背景", papers.getValue(s.theme))
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceAround) {
        papers.forEach { (theme, name) ->
            val active = s.theme == theme && s.backdrop.scene == null && s.backdrop.photoId == null
            val palette = readerColors(theme)
            val outline = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            Column(
                Modifier.clip(RoundedCornerShape(12.dp)).clickable { vm.setTheme(theme) }
                    .semantics { selected = active },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.size(50.dp).border(if (active) 2.dp else 1.dp, outline, CircleShape)
                        .padding(4.dp).background(palette.background, CircleShape),
                    contentAlignment = Alignment.Center
                ) { if (active) Icon(Icons.Default.Check, null, tint = palette.foreground) }
                Text(name, fontSize = 12.sp)
            }
        }
    }
}

private val modes = listOf("仿真", "滑动", "覆盖", "平移", "上下", "涟漪", "云雾", "水墨")
internal fun effectName(mode: PageTurnMode) = modes[mode.ordinal]

@Composable
private fun TurnGrid(mode: PageTurnMode, select: (PageTurnMode) -> Unit) {
    val icons = listOf(
        Icons.Default.AutoStories, Icons.Default.ViewCarousel, Icons.Default.Layers,
        Icons.Default.SwapHoriz, Icons.Default.SwapVert, Icons.Default.WaterDrop,
        Icons.Default.Cloud, Icons.Default.Brush
    )
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val scroll = rememberScrollState()
    BoxWithConstraints {
        val cell = maxOf(64.dp, maxWidth / 4)
        val x by animateDpAsState(cell * (mode.ordinal % 4), label = "turnColumn")
        val y by animateDpAsState((mode.ordinal / 4 * 66).dp, label = "turnRow")
        Box(Modifier.horizontalScroll(scroll).width(cell * 4)) {
            val shape = RoundedCornerShape(12.dp)
            Box(
                Modifier.offset(x, y).size(cell, 66.dp).padding(3.dp)
                    .background(colors.primaryContainer, shape).border(1.dp, colors.primary, shape)
            )
            Column {
                PageTurnMode.entries.chunked(4).forEach { row ->
                    Row {
                        row.forEach { item ->
                            val current = item == mode
                            val tint = if (current) colors.primary else colors.onSurfaceVariant
                            Column(
                                Modifier.size(cell, 66.dp).padding(3.dp).clip(shape)
                                    .background(if (current) Color.Transparent else colors.surfaceVariant)
                                    .onPreviewKeyEvent {
                                        val (delta, direction) = when (it.key) {
                                            Key.DirectionLeft -> -1 to FocusDirection.Left
                                            Key.DirectionRight -> 1 to FocusDirection.Right
                                            Key.DirectionUp -> -4 to FocusDirection.Up
                                            Key.DirectionDown -> 4 to FocusDirection.Down
                                            else -> return@onPreviewKeyEvent false
                                        }
                                        val next = PageTurnMode.entries.getOrNull(item.ordinal + delta)
                                        if (next == null || (kotlin.math.abs(delta) == 1 && item.ordinal / 4 != next.ordinal / 4)) {
                                            return@onPreviewKeyEvent false
                                        }
                                        if (it.type == KeyEventType.KeyDown) {
                                            focus.moveFocus(direction)
                                            select(next)
                                        }
                                        true
                                    }
                                    .selectable(current, role = Role.RadioButton) { select(item) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(icons[item.ordinal], null, tint = tint)
                                Text(effectName(item), fontSize = 12.sp, color = tint)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Operations(
    state: ReaderUiState,
    vm: ReaderViewModel,
    start: () -> Unit,
    lock: () -> Unit,
    open: (Panel) -> Unit
) {
    val s = state.settings
    val mode = s.pageTurnMode
    Line("翻页方式", effectName(mode))
    TurnGrid(mode, vm::setPageTurnMode)
    val summary = when (mode) {
        PageTurnMode.RIPPLE -> with(currentRippleOptions()) { "$count 圈 · ${speedPercent / 100f}×" }
        PageTurnMode.MIST -> with(currentMistOptions()) { "浓度 $density%" }
        PageTurnMode.INK -> "调整风格与墨色"
        else -> null
    }
    if (summary != null) Line(effectName(mode) + "效果设置", summary) { open(Panel.EFFECT) }
    Row(Modifier.padding(vertical = 5.dp)) {
        Action("自动阅读", Icons.Default.PlayArrow, click = start)
        Action("锁定触摸", Icons.Default.Lock, click = lock)
        Action("屏幕常亮", Icons.Default.LightMode, s.screenAlwaysOn) { vm.setScreenAlwaysOn(!s.screenAlwaysOn) }
    }
    HorizontalDivider()
    Choices("屏幕方向", listOf("跟随系统", "竖屏", "横屏"), s.orientationMode.ordinal) {
        vm.setOrientationMode(ReaderOrientationMode.entries[it])
    }
    val speed = if (mode.usesPagedReading()) "${s.autoPageIntervalSeconds} 秒 / 页"
        else listOf("慢速", "中速", "快速")[s.autoScrollSpeed.ordinal]
    Line("自动阅读设置", speed) { open(Panel.AUTO) }
    Toggle("本书独立设置", state.isBookSpecific, vm::setBookSpecific)
    var confirm by remember { mutableStateOf(false) }
    Line("恢复默认设置") { confirm = true }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(if (state.isBookSpecific) "恢复本书默认设置？" else "恢复全局默认设置？") },
            text = { Text("阅读进度、书签和笔记会保留。") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    vm.resetSettings()
                }) { Text("恢复") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun AutoSettings(s: ReaderSettings, vm: ReaderViewModel, start: () -> Unit) {
    if (s.pageTurnMode.usesPagedReading()) {
        Line("每页停留", "${s.autoPageIntervalSeconds} 秒")
        ReadingSlider(
            value = s.autoPageIntervalSeconds.toFloat(),
            valueRange = 3f..30f,
            onValueChange = { vm.setAutoPageIntervalSeconds(it.roundToInt()) },
            modifier = Modifier.semantics { contentDescription = "每页停留秒数" }
        )
    } else {
        Choices("滚动速度", listOf("慢", "中", "快"), s.autoScrollSpeed.ordinal) {
            vm.setAutoScrollSpeed(ReaderAutoScrollSpeed.entries[it])
        }
    }
    Text("自动阅读时保持常亮。轻点正文、打开面板或切到后台会暂停。", fontSize = 13.sp)
    Button(onClick = start, modifier = Modifier.fillMaxWidth(), elevation = null) { Text("开始自动阅读") }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReadingSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val tint = if (enabled) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.45f)
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.padding(horizontal = 6.dp),
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        thumb = {
            Box(Modifier.size(18.dp).background(colors.surface, CircleShape).border(2.dp, tint, CircleShape))
        },
        track = { state ->
            val fraction = ((state.value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(3.dp).background(colors.outlineVariant, CircleShape)) {
                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(tint, CircleShape))
            }
        }
    )
}
