package com.aibook.android.feature.reader

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aibook.android.core.data.prefs.SavedReaderTheme
import com.aibook.android.core.model.*
import kotlin.math.roundToInt

private enum class StudioPage(val title: String) {
    GALLERY("阅读主题"), MOTION("动态背景"), COLOR("纸张与文字"), SAVE("另存为主题")
}

private val ReadingBackdrop.summary get() = if (animated) "${motion.label} · $strength%" else "静止"
private val ReaderSettings.sceneName get() = backdrop.scene?.label
    ?: if (backdrop.photoId != null) "本地图片" else when (theme) {
        ReaderTheme.PAPER -> "米纸"
        ReaderTheme.LIGHT -> "纯白"
        ReaderTheme.GREEN -> "青绿"
        ReaderTheme.GRAY -> "深灰"
        ReaderTheme.DARK -> "夜间"
    }

@Composable
internal fun ThemeStudio(
    state: ReaderUiState,
    vm: ReaderViewModel,
    onType: () -> Unit,
    onTurn: () -> Unit
) {
    val s = state.settings
    val b = s.backdrop
    var page by rememberSaveable { mutableStateOf(StudioPage.GALLERY) }
    var origin by rememberSaveable { mutableStateOf(StudioPage.GALLERY) }
    var tab by rememberSaveable { mutableIntStateOf(if (b.scene == null) 1 else 0) }
    var deleting by remember { mutableStateOf<SavedReaderTheme?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.choosePhoto(uri)
            page = StudioPage.COLOR
        }
    }
    val choosePhoto = { picker.launch(arrayOf("image/*")) }
    val back = { page = if (page == StudioPage.SAVE) origin else StudioPage.GALLERY }
    BackHandler(page != StudioPage.GALLERY, back)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (page == StudioPage.GALLERY) {
            Box(Modifier.weight(1f)) {
                EffectSegments(listOf("意境", "纯色", "我的"), tab) { tab = it }
            }
        } else {
            TextButton(onClick = back) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "上一级")
                Text(page.title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.weight(1f))
        }
        if (page != StudioPage.SAVE) {
            TextButton(onClick = {
                origin = page
                page = StudioPage.SAVE
            }) {
                Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                Text("保存主题", fontSize = 13.sp)
            }
        }
    }
    when (page) {
        StudioPage.GALLERY -> {
            when (tab) {
                0 -> ThemeRows(ReadingScene.entries) { scene ->
                    val preview = ReaderSettings(theme = scene.theme, backdrop = scene.backdrop())
                    ThemeTile(scene.label, preview, vm, b.scene == scene, {
                        vm.setAppearance(scene.theme, scene.backdrop().withTouchFrom(b))
                    })
                }
                1 -> PaperSettings(s, vm)
                else -> {
                    if (state.themes.isEmpty()) {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("还没有自定义主题", fontWeight = FontWeight.Bold)
                            Text("调好背景和排版后，点右上角保存主题。", fontSize = 12.sp)
                            TextButton(onClick = choosePhoto) { Text("用自己的图片") }
                        }
                    } else {
                        ThemeRows(state.themes) { item ->
                            ThemeTile(
                                item.name, item.settings, vm, item.applyTo(s) == s,
                                { vm.applyTheme(item) }, { deleting = item }
                            )
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { page = StudioPage.MOTION }.padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Tune, null, Modifier.size(19.dp), tint = MaterialTheme.colorScheme.primary)
                Text("动态背景", Modifier.weight(1f).padding(start = 9.dp), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(b.summary, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp))
            }
            Line("纸张、文字与背景图片", s.sceneName) { page = StudioPage.COLOR }
            HorizontalDivider()
            BrightnessRow(s, vm)
        }
        StudioPage.MOTION -> {
            MotionControls(b, vm::setBackdrop)
            Line("纸张、文字与背景图片", s.sceneName) { page = StudioPage.COLOR }
        }
        StudioPage.COLOR -> {
            ColorControls(s, vm, choosePhoto)
            Line("动态背景", b.summary) { page = StudioPage.MOTION }
            Line("字体与排版", ReaderFontCatalog.selectedLabel(s).take(10) + " · " + (18 * s.fontScale).roundToInt(), onType)
            Line("翻页方式", effectName(s.pageTurnMode), onTurn)
        }
        StudioPage.SAVE -> SaveReaderTheme(state, vm) {
            tab = 2
            page = StudioPage.GALLERY
        }
    }
    deleting?.let { theme ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("删除「${theme.name}」？") },
            text = { Text("当前阅读外观会保留。") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteTheme(theme)
                    deleting = null
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun <T> ThemeRows(items: List<T>, render: @Composable (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(3).forEach { itemsInRow ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsInRow.forEach { item -> Box(Modifier.weight(1f)) { render(item) } }
                repeat(3 - itemsInRow.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ThemePreview(s: ReaderSettings, vm: ReaderViewModel, modifier: Modifier) {
    val b = s.backdrop
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(readingPaper(s).background)) {
        b.scene?.let {
            Image(
                painterResource(it.art), null, Modifier.matchParentSize(),
                contentScale = ContentScale.FillBounds, alpha = b.opacity / 100f
            )
        }
        b.photoId?.let { PhotoPaper(it, vm, b, Modifier.matchParentSize(), thumbnail = true) }
    }
}

@Composable
private fun ThemeTile(
    name: String,
    s: ReaderSettings,
    vm: ReaderViewModel,
    active: Boolean,
    apply: () -> Unit,
    remove: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(13.dp))
                .selectable(active, role = Role.RadioButton, onClick = apply)
                .semantics { contentDescription = name }
                .border(if (active) 2.dp else 1.dp, if (active) colors.primary else colors.outlineVariant, RoundedCornerShape(13.dp))
                .padding(3.dp)
        ) {
            ThemePreview(s, vm, Modifier.matchParentSize())
            if (active) Icon(
                Icons.Default.Check, null,
                Modifier.align(Alignment.TopEnd).padding(3.dp).size(18.dp)
                    .background(colors.primary, CircleShape).padding(2.dp),
                tint = colors.onPrimary
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                name, fontSize = 12.sp, color = if (active) colors.primary else colors.onSurfaceVariant,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.weight(1f, fill = false).clickable(onClick = apply),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (remove != null) IconButton(onClick = remove, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.DeleteOutline, "删除$name", Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun BrightnessRow(s: ReaderSettings, vm: ReaderViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.LightMode, null, Modifier.size(18.dp))
        ReadingSlider(
            value = s.brightness,
            onValueChange = vm::setBrightness,
            enabled = !s.autoBrightness,
            valueRange = 0.1f..1f,
            modifier = Modifier.weight(1f).semantics { contentDescription = "阅读亮度" }
        )
        Text("${(s.brightness * 100).roundToInt()}%", fontSize = 12.sp)
        val colors = MaterialTheme.colorScheme
        Text(
            "跟随系统",
            modifier = Modifier.padding(start = 10.dp).clip(CircleShape)
                .background(if (s.autoBrightness) colors.primary else colors.surfaceVariant)
                .clickable { vm.setAutoBrightness(!s.autoBrightness) }
                .semantics { selected = s.autoBrightness; contentDescription = "跟随系统亮度" }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            color = if (s.autoBrightness) colors.onPrimary else colors.onSurface,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun Percentage(label: String, value: Int, change: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 14.sp)
        ReadingSlider(
            value = value.toFloat(),
            onValueChange = { if (value != it.roundToInt()) change(it.roundToInt()) },
            valueRange = 0f..100f,
            modifier = Modifier.weight(1f).semantics { contentDescription = label }
        )
        Text("$value%", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun MotionControls(b: ReadingBackdrop, change: (ReadingBackdrop) -> Unit) {
    val icons = listOf(
        Icons.Default.Pause, Icons.Default.WaterDrop, Icons.Default.Air, Icons.Default.Eco,
        Icons.Default.AcUnit, Icons.Default.AutoAwesome, Icons.Default.LocalFlorist
    )
    val choices = ReadingMotion.entries
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints {
        val density = LocalDensity.current
        val cell = maxOf(45.dp * density.fontScale, maxWidth / choices.size)
        val scroll = rememberScrollState()
        val focus = remember { List(choices.size) { FocusRequester() } }
        val target = with(density) {
            (cell * b.motion.ordinal + cell / 2 - maxWidth / 2).roundToPx()
        }
        LaunchedEffect(target) { scroll.animateScrollTo(target.coerceAtLeast(0)) }
        fun select(motion: ReadingMotion) {
            change(b.copy(motion = motion, strength = b.strength.takeIf { it > 0 } ?: 45, playing = true))
        }
        val offset by androidx.compose.animation.core.animateDpAsState(cell * b.motion.ordinal, label = "motion")
        Box(Modifier.horizontalScroll(scroll).width(cell * choices.size)) {
            Box(Modifier.offset(x = offset).size(cell, 44.dp).padding(horizontal = 2.dp)
                .background(colors.primary, RoundedCornerShape(14.dp)))
            Row {
                choices.forEach { motion ->
                    val active = b.motion == motion
                    var focused by remember { mutableStateOf(false) }
                    val shape = RoundedCornerShape(14.dp)
                    Column(
                        Modifier.width(cell).clip(shape)
                            .focusRequester(focus[motion.ordinal])
                            .onFocusChanged { focused = it.isFocused }
                            .then(if (focused) Modifier.border(2.dp, colors.primary, shape) else Modifier)
                            .onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                val step = when (event.key) {
                                    Key.DirectionLeft -> -1
                                    Key.DirectionRight -> 1
                                    else -> return@onPreviewKeyEvent false
                                }
                                val index = (motion.ordinal + step + choices.size) % choices.size
                                focus[index].requestFocus()
                                select(choices[index])
                                true
                            }
                            .selectable(active, role = Role.RadioButton) { select(motion) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            Icon(icons[motion.ordinal], null, Modifier.size(21.dp),
                                tint = if (active) colors.onPrimary else colors.onSurfaceVariant)
                        }
                        Text(motion.label, fontSize = 12.sp, color = if (active) colors.primary else colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
    if (b.motion != ReadingMotion.STILL) {
        Percentage("动效强度", b.strength) { change(b.copy(strength = it)) }
        Choices("飘动速度", listOf("舒缓", "自然", "轻快"), b.speed) { change(b.copy(speed = it)) }
        Toggle("播放动效", b.playing) { change(b.copy(playing = it)) }
        Toggle("触摸反馈", b.touchEnabled) { change(b.copy(touchEnabled = it)) }
        if (b.touchEnabled) {
            Choices("反馈强度", listOf("轻柔", "自然", "明显"), b.touchStrength) {
                change(b.copy(touchStrength = it))
            }
            val hint = when {
                !b.animated -> "开启播放并调高动效强度后生效。"
                b.motion == ReadingMotion.RAIN -> "划过页面，指尖留下一串水纹。"
                b.motion == ReadingMotion.FOG -> "划开流雾，松手后雾气慢慢合拢。"
                b.motion == ReadingMotion.LEAVES -> "拖动带起落叶，翻页时叶片随风卷动。"
                b.motion == ReadingMotion.SNOW -> "指尖附近的雪花会打着旋飘落。"
                b.motion == ReadingMotion.PETALS -> "沿着手指划过的弧线，花瓣缓缓落下。"
                else -> "轻停时流萤聚拢，划动时散开。长按正文仍可批注。"
            }
            Text(hint, fontSize = 12.sp, color = colors.onSurfaceVariant)
        }
    }
    if (b.scene != null || b.photoId != null) {
        Percentage("背景浓度", b.opacity) { change(b.copy(opacity = it)) }
    }
    HorizontalDivider()
    Toggle("正文避让", b.protectText) { change(b.copy(protectText = it)) }
    Text("让文字区域的动效变淡，保留页边的变化。", fontSize = 12.sp, color = colors.onSurfaceVariant)
}

@Composable
private fun ColorControls(s: ReaderSettings, vm: ReaderViewModel, choosePhoto: () -> Unit) {
    val b = s.backdrop
    val palette = readingPaper(s)
    val colors = MaterialTheme.colorScheme
    TextButton(onClick = choosePhoto) {
        Icon(Icons.Default.Image, null)
        Text(if (b.photoId == null) "选择本地图片" else "更换本地图片")
    }
    if (b.photoId != null) {
        Line("移除背景图片") { vm.setBackdrop(b.copy(photoId = null)) }
        Text("图片仅在本机读取，其他设备或原图不可用时请重新选择。", fontSize = 12.sp)
    }
    if (b.scene != null || b.photoId != null) {
        Percentage("背景浓度", b.opacity) { vm.setBackdrop(b.copy(opacity = it)) }
    }
    ColorEntry("纸张颜色", palette.background) { vm.setBackdrop(b.copy(paper = it)) }
    ColorEntry("文字颜色", palette.foreground) { vm.setBackdrop(b.copy(ink = it)) }
    val light = palette.background.luminance()
    val ink = palette.foreground.luminance()
    if ((maxOf(light, ink) + 0.05f) / (minOf(light, ink) + 0.05f) < 4.5f) {
        Text("字色和纸色过于接近，建议使用自动配色。", fontSize = 12.sp, color = colors.error)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = { vm.setBackdrop(b.copy(paper = null, ink = null)) }) { Text("恢复配色") }
        TextButton(onClick = { vm.setBackdrop(b.copy(ink = null)) }) { Text("自动字色") }
    }
    HorizontalDivider()
}

@Composable
private fun ColorEntry(label: String, color: Color, select: (Int) -> Unit) {
    val hex = "%06X".format(color.toArgb() and 0xffffff)
    var editing by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable { editing = true }.heightIn(min = 46.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(label, fontSize = 14.sp)
        Box(Modifier.size(28.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .background(color, CircleShape))
        Text("#$hex", fontSize = 13.sp, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp))
    }
    if (!editing) return
    var value by rememberSaveable { mutableStateOf(hex) }
    val rgb = value.takeIf { it.length == 6 }?.toIntOrNull(16)
    AlertDialog(
        onDismissRequest = { editing = false },
        title = { Text(label) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.fillMaxWidth().height(46.dp).background(rgb?.let(::rgbColor) ?: color, RoundedCornerShape(12.dp)))
                listOf("FFFDF7", "F7EDDA", "DFEDE1", "D9E7F2", "F8E6E2", "182C36",
                    "26342F", "44312A", "315945", "354660", "7F413B", "DDE6DD"
                ).chunked(6).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        row.forEach { code ->
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(rgbColor(code.toInt(16)))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                    .clickable { value = code }.semantics { contentDescription = "#$code" }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value, { next ->
                        value = next.removePrefix("#").uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                    },
                    label = { Text("六位颜色值") }, prefix = { Text("#") }, singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(enabled = rgb != null, onClick = {
                rgb?.let(select)
                editing = false
            }) { Text("应用") }
        },
        dismissButton = { TextButton(onClick = { editing = false }) { Text("取消") } }
    )
}

@Composable
private fun SaveReaderTheme(state: ReaderUiState, vm: ReaderViewModel, saved: () -> Unit) {
    val s = state.settings
    val b = s.backdrop
    var name by rememberSaveable { mutableStateOf(s.sceneName + " · " + b.motion.label) }
    var typography by rememberSaveable { mutableStateOf(false) }
    var turn by rememberSaveable { mutableStateOf(false) }
    val error = when {
        state.themes.size >= 64 -> "已保存 64 个主题，请先删除不需要的主题"
        name.isBlank() -> "请输入主题名称"
        state.themes.any { it.name == name.trim() } -> "主题名称已存在，请换一个名称"
        else -> null
    }
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ThemePreview(s, vm, Modifier.size(108.dp, 64.dp))
        Column {
            Text(s.sceneName, fontWeight = FontWeight.Bold)
            Text(b.summary + if (b.protectText) " · 正文避让" else " · 全页显示", fontSize = 12.sp)
            Text(if (b.ink == null) "自动字色" else "自选字色", fontSize = 12.sp)
        }
    }
    OutlinedTextField(
        name, { name = it.take(16) }, Modifier.fillMaxWidth(),
        label = { Text("主题名称") }, singleLine = true, isError = error != null
    )
    if (error != null) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
    Toggle("包含排版　${ReaderFontCatalog.selectedLabel(s).take(9)} · ${(s.fontScale * 18).roundToInt()}", typography) {
        typography = it
    }
    Toggle("包含翻页方式　${effectName(s.pageTurnMode)}", turn) { turn = it }
    Text(
        if (turn && s.pageTurnMode.usesEffectGestures()) "应用后会更新账户共用的翻页特效参数。"
        else "默认只保存背景、动效和配色，亮度与阅读进度保持不变。",
        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Button(
        enabled = error == null,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        elevation = null,
        onClick = {
            vm.saveTheme(name, typography, turn)
            saved()
        }
    ) { Text("保存到「我的」") }
}
