package com.aibook.android.feature.settings

import com.aibook.android.ui.design.LocalFloatingBarContentPadding
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoDelete
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.content.ContextCompat
import com.aibook.android.core.model.LocalBook
import com.aibook.android.core.data.repository.CacheCleanupWorker
import com.aibook.android.core.data.backup.LocalBackupManager
import com.aibook.android.di.ServiceLocator
import com.aibook.android.feature.shelf.ShelfPreferences
import com.aibook.android.ui.design.DesignPage
import com.aibook.android.ui.design.DesignTokens
import com.aibook.android.ui.design.SoftCard
import com.aibook.android.ui.design.SlidingSegmentedControl
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun SettingsScreen(
    onThemeClick: () -> Unit = {},
    onReadingSettingsClick: () -> Unit = {},
    onShelfSettingsClick: () -> Unit = {},
    onScanDirectoriesClick: () -> Unit = {},
    onSyncConnectionClick: () -> Unit = {},
    onStorageClick: () -> Unit = {},
    onDownloadsClick: () -> Unit = {},
    onRecentReadingClick: () -> Unit = {},
    onBackupClick: () -> Unit = {},
    onPrivacyClick: () -> Unit = {},
    onAboutClick: () -> Unit = {},
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val versionName = remember { appVersionName(context) }

    LaunchedEffect(state.serverUrl) {
        if (state.serverUrlInput.isBlank() && state.serverUrl.isNotBlank()) {
            viewModel.updateServerUrlInput(state.serverUrl)
        }
    }

    DesignPage(
        title = "设置",
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState())
                .padding(bottom = LocalFloatingBarContentPadding.current.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Space24)
        ) {
            SectionLabel("阅读与外观")
            SoftCard {
                SettingsLine(
                    Icons.Default.ColorLens,
                    "页面主题",
                    "${appThemeModeLabel(state.appThemeMode)} · ${readerThemeLabel(state.readerTheme)}",
                    onClick = onThemeClick
                )
                SettingsLine(
                    Icons.Default.FormatSize,
                    "字体与排版",
                    "字号 ${"%.0f".format(state.fontScale * 100)}% · 行距 ${"%.2f".format(state.lineHeight)}",
                    onClick = onReadingSettingsClick
                )
                SettingsLine(
                    Icons.Default.Book,
                    "书架设置",
                    "设置书架页面的内容显示",
                    onClick = onShelfSettingsClick
                )
                SettingsLine(
                    Icons.Default.History,
                    "最近阅读",
                    "查看阅读历史、章节和进度",
                    showDivider = false,
                    onClick = onRecentReadingClick
                )
            }

            SectionLabel("书库与扫描")
            SoftCard {
                SettingsLine(
                    Icons.Default.Menu,
                    "扫描目录管理",
                    "管理本地书籍扫描规则与目录",
                    showDivider = false,
                    onClick = onScanDirectoriesClick
                )
            }

            SectionLabel("同步与连接")
            SoftCard {
                SettingsLine(
                    Icons.Default.CloudSync,
                    "云端与同步",
                    SettingsSummary.connectionSubtitle(
                        serverUrl = state.serverUrl,
                        isLoggedIn = state.isLoggedIn,
                        username = state.username
                    ),
                    onClick = onSyncConnectionClick
                )
                SettingsLine(
                    Icons.Default.Storage,
                    "存储与缓存",
                    "管理本机缓存、导入书籍与下载文件",
                    onClick = onStorageClick
                )
                SettingsLine(
                    Icons.Default.Download,
                    "下载管理",
                    "查看进度，暂停、继续、重试或清理任务",
                    onClick = onDownloadsClick
                )
                SettingsLine(
                    Icons.Default.Backup,
                    "数据备份与恢复",
                    "备份书架、阅读记录、书签与设置",
                    showDivider = false,
                    onClick = onBackupClick
                )
            }

            SectionLabel("隐私与安全")
            SettingsRowCard(
                icon = { Icon(Icons.Default.Lock, null, tint = DesignTokens.Accent) },
                title = "隐私与权限",
                subtitle = SettingsSummary.privacySubtitle(
                    personalizedRecommendations = state.personalizedRecommendations,
                    usageStatistics = state.usageStatistics
                ),
                onClick = onPrivacyClick
            )

            SectionLabel("关于")
            SettingsRowCard(
                icon = { AboutAppIcon() },
                title = "关于",
                subtitle = "版本信息、用户协议与帮助",
                trailing = "版本 $versionName",
                onClick = onAboutClick
            )
        }
    }
}

@Composable
fun ReadingSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var eyeCare by remember { mutableStateOf(true) }
    var keepScreenOn by remember { mutableStateOf(false) }
    var pageMargin by remember { mutableStateOf(0.5f) }
    var brightness by remember { mutableStateOf(0.78f) }
    val turnModes = listOf(
        com.aibook.android.core.model.PageTurnMode.SIMULATION,
        com.aibook.android.core.model.PageTurnMode.COVER,
        com.aibook.android.core.model.PageTurnMode.VERTICAL,
        com.aibook.android.core.model.PageTurnMode.PAN
    )
    DesignPage(
        title = "阅读设置",
        modifier = Modifier.fillMaxSize(),
        centerTitle = true,
        navigation = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } }
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Space16)
        ) {
            SoftCard {
                SectionLabel("翻页方式")
                Row(Modifier.fillMaxWidth().padding(top = DesignTokens.Space16), horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space12)) {
                    listOf("仿真翻页", "覆盖", "平滑滚动", "无").forEachIndexed { index, label ->
                        val selected = turnModes.indexOf(state.pageTurnMode).coerceAtLeast(0) == index
                        Column(Modifier.weight(1f).clickable { viewModel.setPageTurnMode(turnModes[index]) }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.fillMaxWidth().height(92.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(DesignTokens.RadiusMedium))
                                    .border(if (selected) 2.dp else 1.dp, if (selected) DesignTokens.Accent else DesignTokens.Hairline, RoundedCornerShape(DesignTokens.RadiusMedium))
                                    .padding(10.dp)
                            ) {
                                TurnModePreview(index)
                                if (selected) Text("✓", color = Color.White, modifier = Modifier.align(Alignment.TopEnd).background(DesignTokens.Accent, CircleShape).padding(4.dp))
                            }
                            Text(label, modifier = Modifier.padding(top = DesignTokens.Space8), color = if (selected) DesignTokens.Accent else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            SoftCard {
                SectionLabel("字体设置")
                ReadingValueRow("字体", "系统字体")
                ReadingValueRow("字体大小", "${(18 * state.fontScale).toInt()}")
                ReadingValueRow("字间距", "2")
                ReadingValueRow("行间距", "${"%.1f".format(state.lineHeight)}")
            }
            SoftCard {
                SectionLabel("页面设置")
                Text("背景颜色", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = DesignTokens.Space12))
                Row(Modifier.fillMaxWidth().padding(vertical = DesignTokens.Space16), horizontalArrangement = Arrangement.SpaceAround) {
                    listOf(
                        Triple("纸张", Color(0xFFF2E4CE), com.aibook.android.core.model.ReaderTheme.PAPER),
                        Triple("护眼绿", Color(0xFFD3E8C9), com.aibook.android.core.model.ReaderTheme.GREEN),
                        Triple("浅绿色", Color(0xFFE3EBDD), com.aibook.android.core.model.ReaderTheme.LIGHT),
                        Triple("浅灰", Color(0xFFE0DED8), com.aibook.android.core.model.ReaderTheme.GRAY),
                        Triple("夜间", Color(0xFF2B2B2B), com.aibook.android.core.model.ReaderTheme.DARK)
                    ).forEach { (label, color, theme) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { viewModel.setReaderTheme(theme) }) {
                            Box(Modifier.size(44.dp).background(color, CircleShape).border(if (state.readerTheme == theme) 2.dp else 0.dp, DesignTokens.Accent, CircleShape))
                            Text(label, style = MaterialTheme.typography.labelSmall, color = if (state.readerTheme == theme) DesignTokens.Accent else DesignTokens.SoftText)
                        }
                    }
                }
                HorizontalDivider(color = DesignTokens.Hairline)
                ReadingSwitchRow("护眼模式", "减少蓝光，缓解视觉疲劳", eyeCare) { eyeCare = it }
                ReadingSwitchRow("屏幕常亮", "阅读时屏幕保持常亮", keepScreenOn) { keepScreenOn = it }
                Text("页面边距", fontWeight = FontWeight.Bold)
                Slider(value = pageMargin, onValueChange = { pageMargin = it }, colors = SliderDefaults.colors(thumbColor = DesignTokens.Accent, activeTrackColor = DesignTokens.Accent, inactiveTrackColor = DesignTokens.Hairline))
                Text("屏幕亮度 · ${(brightness * 100).toInt()}%", fontWeight = FontWeight.Bold)
                Slider(value = brightness, onValueChange = { brightness = it }, colors = SliderDefaults.colors(thumbColor = DesignTokens.Accent, activeTrackColor = DesignTokens.Accent, inactiveTrackColor = DesignTokens.Hairline))
            }
            Spacer(Modifier.height(DesignTokens.Space24))
        }
    }
}

@Composable
private fun TurnModePreview(index: Int) {
    val ink = DesignTokens.SoftText.copy(alpha = 0.24f)
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(if (index == 1) 3.dp else 0.dp)
    ) {
        repeat(if (index == 1) 2 else 1) { page ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .background(
                        if (index == 2) Color.White.copy(alpha = 0.42f) else Color.Transparent,
                        RoundedCornerShape(5.dp)
                    )
                    .padding(horizontal = 5.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                repeat(if (index == 3) 8 else 6) { line ->
                    Box(
                        Modifier
                            .fillMaxWidth(if ((line + page) % 3 == 2) 0.58f else 0.9f)
                            .height(2.dp)
                            .background(ink, RoundedCornerShape(2.dp))
                    )
                }
                if (index == 0) {
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .align(Alignment.End)
                            .size(26.dp)
                            .background(Color.White.copy(alpha = 0.58f), RoundedCornerShape(topStart = 18.dp))
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadingValueRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = DesignTokens.Space12), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = FontWeight.Medium)
        Text("$value  ›", color = DesignTokens.SoftText)
    }
    HorizontalDivider(color = DesignTokens.Hairline)
}

@Composable
private fun ReadingSwitchRow(label: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = DesignTokens.Space12), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(label, fontWeight = FontWeight.Medium); Text(subtitle, color = DesignTokens.SoftText, style = MaterialTheme.typography.bodySmall) }
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = DesignTokens.Accent))
    }
    HorizontalDivider(color = DesignTokens.Hairline)
}

@Composable
fun AppThemeSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("appearance_settings", Context.MODE_PRIVATE) }
    var appIcon by remember { mutableIntStateOf(preferences.getInt("app_icon", 0).coerceIn(0, 2)) }
    var compactMetadata by remember { mutableStateOf(preferences.getBoolean("compact_metadata", false)) }
    var immersiveStatusBar by remember { mutableStateOf(preferences.getBoolean("immersive_status_bar", true)) }
    var coverRadius by remember { mutableStateOf(preferences.getFloat("cover_radius", 8f).coerceIn(0f, 24f)) }

    DesignPage(
        title = "主题与外观",
        modifier = Modifier.fillMaxSize(),
        centerTitle = true,
        navigation = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } }
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Space16)
        ) {
            SectionLabel("主题模式")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space12)) {
                listOf(
                    "浅色" to com.aibook.android.core.model.AppThemeMode.LIGHT,
                    "深色" to com.aibook.android.core.model.AppThemeMode.DARK,
                    "跟随系统" to com.aibook.android.core.model.AppThemeMode.SYSTEM
                ).forEachIndexed { index, (label, mode) ->
                    Column(
                        Modifier.weight(1f).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(DesignTokens.RadiusLarge))
                            .border(if (state.appThemeMode == mode) 2.dp else 1.dp, if (state.appThemeMode == mode) DesignTokens.Accent else DesignTokens.Hairline, RoundedCornerShape(DesignTokens.RadiusLarge))
                            .clickable { viewModel.setAppThemeMode(mode) }.padding(DesignTokens.Space12),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Space8)
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height(88.dp).background(
                                when (index) {
                                    1 -> androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFF282624), Color(0xFF282624)))
                                    2 -> androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFFF6EEE2), Color(0xFF282624)))
                                    else -> androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFFF6EEE2), Color(0xFFF6EEE2)))
                                }, RoundedCornerShape(DesignTokens.RadiusMedium)
                            ), contentAlignment = Alignment.Center
                        ) { Text("A  ━\n▰  ━", color = if (index == 1) Color.LightGray else DesignTokens.SoftText) }
                        Text(label, color = if (state.appThemeMode == mode) DesignTokens.Accent else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            SectionLabel("主题色")
            SoftCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    listOf(Color(0xFF9B5E24), Color(0xFFFF8124), Color(0xFF65A34C), Color(0xFF35A8A8), Color(0xFF477ACD), Color(0xFF7951A8)).forEachIndexed { index, color ->
                        val selectableIndex = index.coerceAtMost(com.aibook.android.core.model.AccentColor.entries.lastIndex)
                        val selected = state.accentColor.ordinal == selectableIndex && index == selectableIndex
                        Box(Modifier.size(46.dp).background(color, CircleShape).border(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.surface, CircleShape).clickable {
                            viewModel.setAccentColor(com.aibook.android.core.model.AccentColor.entries[selectableIndex])
                        })
                    }
                }
            }
            SectionLabel("应用图标")
            SoftCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    repeat(4) { index ->
                        Box(
                            Modifier.size(66.dp).background(
                                listOf(Color(0xFFFFF2DF), Color(0xFF2C231B), Color(0xFFEFD9B8), Color(0xFFF6F2EA))[index], RoundedCornerShape(DesignTokens.RadiusMedium)
                            ).border(if (appIcon == index.coerceAtMost(2)) 2.dp else 0.dp, DesignTokens.Accent, RoundedCornerShape(DesignTokens.RadiusMedium))
                                .clickable { appIcon = index.coerceAtMost(2); preferences.edit().putInt("app_icon", appIcon).apply() },
                            contentAlignment = Alignment.Center
                        ) { Text("书", color = if (index == 1) Color(0xFFFFD58B) else DesignTokens.Accent, style = MaterialTheme.typography.headlineMedium) }
                    }
                }
            }
            SectionLabel("显示设置")
            SoftCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("显示状态栏", fontWeight = FontWeight.Bold)
                        Text("在阅读界面顶部显示系统状态栏", color = DesignTokens.SoftText)
                    }
                    Switch(
                        checked = !compactMetadata,
                        onCheckedChange = {
                            compactMetadata = !it
                            preferences.edit().putBoolean("compact_metadata", compactMetadata).apply()
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = DesignTokens.Accent)
                    )
                }
                HorizontalDivider(color = DesignTokens.Hairline, modifier = Modifier.padding(vertical = DesignTokens.Space8))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("沉浸式状态栏", fontWeight = FontWeight.Bold)
                        Text("阅读界面状态栏透明，内容沉浸式显示", color = DesignTokens.SoftText)
                    }
                    Switch(
                        checked = immersiveStatusBar,
                        onCheckedChange = { immersiveStatusBar = it; preferences.edit().putBoolean("immersive_status_bar", it).apply() },
                        colors = SwitchDefaults.colors(checkedTrackColor = DesignTokens.Accent)
                    )
                }
            }
            SectionLabel("书架封面圆角")
            SoftCard {
                Text("${coverRadius.toInt()} dp", color = DesignTokens.SoftText)
                Slider(
                    value = coverRadius,
                    onValueChange = {
                        coverRadius = it
                        preferences.edit().putFloat("cover_radius", it).apply()
                    },
                    valueRange = 0f..24f,
                    colors = SliderDefaults.colors(thumbColor = DesignTokens.Accent, activeTrackColor = DesignTokens.Accent)
                )
            }
            Spacer(Modifier.height(DesignTokens.Space24))
        }
    }
}

@Composable
fun ShelfSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) { ShelfPreferences.preferences(context) }
    var showContinueReadingCards by remember {
        mutableStateOf(ShelfPreferences.showContinueReadingCards(preferences))
    }

    SettingsSubPage(
        title = "书架设置",
        subtitle = "自定义书架页面的内容显示",
        onBack = onBack
    ) {
        SectionLabel("页面显示")
        SoftCard {
            SwitchLine(
                icon = Icons.Default.Book,
                title = "显示正在阅读卡片",
                subtitle = "在书架页面顶部显示最近阅读的书籍",
                checked = showContinueReadingCards,
                showDivider = false,
                onCheckedChange = { show ->
                    showContinueReadingCards = show
                    ShelfPreferences.setShowContinueReadingCards(preferences, show)
                }
            )
        }
    }
}

@Composable
fun BackupRestoreScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var isWorking by remember { mutableStateOf(false) }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var showRestoreConfirmation by remember { mutableStateOf(false) }
    val backupPreferences = remember(context) {
        context.getSharedPreferences("backup_restore", Context.MODE_PRIVATE)
    }
    val lastBackupAt = backupPreferences.getLong("last_backup_at", 0L)
    val createBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isWorking = true
                val result = runCatching {
                    withContext(Dispatchers.IO) { LocalBackupManager.create(context, uri) }
                }
                message = result.fold(
                    onSuccess = { summary ->
                        backupPreferences.edit().putLong("last_backup_at", System.currentTimeMillis()).apply()
                        "备份完成：${summary.bookCount} 本书、${summary.bookmarkCount} 个书签、${summary.highlightCount} 条划线"
                    },
                    onFailure = { error -> "备份失败：${error.message ?: "未知错误"}" }
                )
                isWorking = false
            }
        }
    }
    val restoreBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            restoreUri = uri
            showRestoreConfirmation = true
        }
    }

    SettingsSubPage(title = "数据备份与恢复", onBack = onBack) {
        message?.let { SoftCard(color = MaterialTheme.colorScheme.surfaceVariant) { Text(it) } }
        SoftCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space12)) {
                Box(
                    Modifier.size(52.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(DesignTokens.RadiusLarge)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Backup, null, tint = DesignTokens.Accent)
                }
                Column {
                    Text("备份", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("本地书籍文件、书架、阅读进度、书签、划线和文件夹", color = DesignTokens.SoftText)
                }
            }
            Text("上次备份时间", modifier = Modifier.padding(top = DesignTokens.Space16), color = DesignTokens.SoftText)
            Text(
                if (lastBackupAt > 0L) {
                    java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(lastBackupAt))
                } else "尚未创建备份",
                color = DesignTokens.Accent
            )
            Text(
                "备份包含书籍文件，文件较多时会占用相应存储空间；云端登录凭据和阅读器设置不会导出。",
                color = DesignTokens.SoftText,
                modifier = Modifier.padding(top = DesignTokens.Space8)
            )
            Button(
                onClick = { createBackup.launch("ai-book-backup.zip") },
                enabled = !isWorking,
                modifier = Modifier.fillMaxWidth().height(54.dp).padding(top = DesignTokens.Space12),
                colors = ButtonDefaults.buttonColors(containerColor = DesignTokens.Accent),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
            ) { Text(if (isWorking) "正在处理…" else "立即备份") }
        }
        SoftCard {
            Text("恢复", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "从 ZIP 备份恢复。恢复会合并书籍、文件夹、阅读进度、书签和划线；相同 ID 的记录会以备份内容覆盖。",
                color = DesignTokens.SoftText,
                modifier = Modifier.padding(vertical = DesignTokens.Space12)
            )
            OutlinedButton(
                onClick = { restoreBackup.launch(arrayOf("application/zip", "application/octet-stream")) },
                enabled = !isWorking,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("选择备份文件") }
        }
        SoftCard {
            Text("自动备份暂未开放", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("当前可手动创建 ZIP 备份，并选择任意本地或云端文档目录保存。", color = DesignTokens.SoftText)
        }
    }

    if (showRestoreConfirmation) {
        AlertDialog(
            onDismissRequest = {
                showRestoreConfirmation = false
                restoreUri = null
            },
            title = { Text("合并恢复备份？") },
            text = { Text("备份中的书籍和阅读数据会合并到当前书库；ID 相同的记录将更新为备份版本。此操作不会删除其他书籍。") },
            confirmButton = {
                TextButton(onClick = {
                    val uri = restoreUri
                    showRestoreConfirmation = false
                    restoreUri = null
                    if (uri != null) scope.launch {
                        isWorking = true
                        val result = runCatching {
                            withContext(Dispatchers.IO) { LocalBackupManager.restore(context, uri) }
                        }
                        message = result.fold(
                            onSuccess = { summary ->
                                "恢复完成：${summary.bookCount} 本书、${summary.bookmarkCount} 个书签、${summary.highlightCount} 条划线"
                            },
                            onFailure = { error -> "恢复失败：${error.message ?: "未知错误"}" }
                        )
                        isWorking = false
                    }
                }) { Text("合并恢复") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRestoreConfirmation = false
                    restoreUri = null
                }) { Text("取消") }
            }
        )
    }
}

private fun readerThemeLabel(theme: com.aibook.android.core.model.ReaderTheme): String {
    return when (theme) {
        com.aibook.android.core.model.ReaderTheme.LIGHT -> "明亮"
        com.aibook.android.core.model.ReaderTheme.PAPER -> "纸张"
        com.aibook.android.core.model.ReaderTheme.GREEN -> "护眼"
        com.aibook.android.core.model.ReaderTheme.GRAY -> "灰色"
        com.aibook.android.core.model.ReaderTheme.DARK -> "深色"
    }
}

private fun appThemeModeLabel(mode: com.aibook.android.core.model.AppThemeMode): String {
    return when (mode) {
        com.aibook.android.core.model.AppThemeMode.SYSTEM -> "跟随系统"
        com.aibook.android.core.model.AppThemeMode.LIGHT -> "浅色"
        com.aibook.android.core.model.AppThemeMode.DARK -> "深色"
    }
}

@Composable
private fun AboutAppIcon() {
    Box(
        modifier = Modifier
            .size(54.dp)
            .background(Color(0xFFFFF1E2), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "书架",
            color = DesignTokens.Accent,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun SettingsRowCard(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    trailing: String? = null,
    onClick: () -> Unit = {}
) {
    SoftCard(
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space16),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            trailing?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    showDivider: Boolean = true,
    onClick: () -> Unit = {}
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = DesignTokens.Space12),
        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(DesignTokens.RadiusMedium)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = DesignTokens.Accent, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (showDivider) {
        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    }
}

@Composable
fun StorageCacheScreen(onBack: () -> Unit, onDownloadsClick: () -> Unit = {}) {
    val context = LocalContext.current
    val repository = remember { ServiceLocator.get(context.applicationContext).bookRepository }
    val books by remember { repository.observeBooks() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val prefs = remember { context.getSharedPreferences("storage_settings", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    var showDownloads by remember { mutableStateOf(false) }
    var showLocation by remember { mutableStateOf(false) }
    var showAutoClean by remember { mutableStateOf(false) }
    var pendingDownloadDelete by remember { mutableStateOf<LocalBook?>(null) }
    val snapshot by produceState<StorageSnapshot?>(null, books, refresh) {
        value = withContext(Dispatchers.IO) { storageSnapshot(context, books) }
    }
    val autoCleanDays = prefs.getInt("auto_clean_days", 30)
    val downloadLocation = prefs.getString("download_location", "internal") ?: "internal"

    LaunchedEffect(autoCleanDays) {
        CacheCleanupWorker.configure(context, autoCleanDays)
    }

    SettingsSubPage(title = "存储与缓存", onBack = onBack) {
        message?.let { SoftCard(color = Color.White) { Text(it, color = DesignTokens.SoftText) } }
        StorageUsageCard(snapshot)
        SectionLabel("清理与管理")
        SoftCard {
            DetailLine(Icons.Default.Book, "缓存数据", "阅读解析与临时文件", trailing = bytesLabel(snapshot?.cacheBytes))
            DetailLine(Icons.Default.Folder, "书籍文件", "应用管理的本地书籍", trailing = "${snapshot?.bookCount ?: books.size} 本")
            DetailLine(Icons.Default.Download, "下载文件", "从 OPDS 与书城下载的文件", trailing = bytesLabel(snapshot?.downloadBytes), showDivider = false)
        }
        SectionLabel("存储设置")
        SoftCard {
            DetailLine(
                Icons.Default.Delete, "清理缓存", "删除可重新生成的解析与临时文件",
                trailing = bytesLabel(snapshot?.cacheBytes), actionText = "立即清理",
                onClick = {
                    scope.launch {
                        val cleared = withContext(Dispatchers.IO) { clearAppCache(context) }
                        message = "已清理 ${bytesLabel(cleared)} 缓存"
                        refresh++
                    }
                }
            )
            DetailLine(Icons.Default.Storage, "管理下载", "查看下载队列、进度与失败任务", onClick = onDownloadsClick)
            DetailLine(Icons.Default.Book, "管理书籍文件", "查看并永久删除应用管理的书籍文件", onClick = { showDownloads = true })
            DetailLine(
                Icons.Default.Folder, "下载位置",
                if (downloadLocation == "external") "外部应用目录" else "内部应用目录",
                onClick = { showLocation = true }
            )
            DetailLine(
                Icons.Default.AutoDelete, "自动清理缓存", "后台每日检查并清理超过期限的缓存",
                trailing = if (autoCleanDays == 0) "已关闭" else "$autoCleanDays 天",
                showDivider = false,
                onClick = { showAutoClean = true }
            )
        }
        Button(
            onClick = {
                scope.launch {
                    val cleared = withContext(Dispatchers.IO) { clearAppCache(context) }
                    message = "清理完成，释放 ${bytesLabel(cleared)}"
                    refresh++
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = DesignTokens.Accent),
            shape = RoundedCornerShape(18.dp)
        ) {
            Icon(Icons.Default.Delete, null)
            Text("清理缓存并优化空间", fontWeight = FontWeight.Bold)
        }
    }

    if (showDownloads) {
        AlertDialog(
            onDismissRequest = { showDownloads = false },
            title = { Text("管理书籍文件", fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()).height(360.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (books.isEmpty()) Text("暂无书籍文件", color = DesignTokens.SoftText)
                    books.forEach { book ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(book.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(bytesLabel(File(book.uri).takeIf(File::isFile)?.length()), color = DesignTokens.SoftText)
                            }
                            TextButton(onClick = { showDownloads = false; pendingDownloadDelete = book }) {
                                Text("删除", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDownloads = false }) { Text("完成") } }
        )
    }
    if (showLocation) {
        ChoiceDialog(
            title = "下载位置",
            choices = listOf("internal" to "内部应用目录", "external" to "外部应用目录"),
            selected = downloadLocation,
            onDismiss = { showLocation = false },
            onSelect = { value ->
                prefs.edit().putString("download_location", value).apply()
                message = "后续下载将保存到${if (value == "external") "外部" else "内部"}应用目录"
                showLocation = false
                refresh++
            }
        )
    }
    pendingDownloadDelete?.let { book ->
        AlertDialog(
            onDismissRequest = { pendingDownloadDelete = null },
            title = { Text("永久删除《${book.title}》？", fontWeight = FontWeight.Bold) },
            text = { Text("将同时删除书籍记录、阅读数据与本地文件，此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDownloadDelete = null
                    scope.launch {
                        repository.deleteBook(book.id)
                        message = "已删除《${book.title}》"
                        refresh++
                    }
                }) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDownloadDelete = null }) { Text("取消") } }
        )
    }
    if (showAutoClean) {
        ChoiceDialog(
            title = "自动清理缓存",
            choices = listOf(0 to "关闭", 7 to "7 天", 30 to "30 天", 90 to "90 天"),
            selected = autoCleanDays,
            onDismiss = { showAutoClean = false },
            onSelect = { days ->
                prefs.edit().putInt("auto_clean_days", days).apply()
                CacheCleanupWorker.configure(context, days)
                showAutoClean = false
                refresh++
            }
        )
    }
}

@Composable
fun SyncConnectionSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.serverUrl) {
        if (state.serverUrlInput.isBlank() && state.serverUrl.isNotBlank()) {
            viewModel.updateServerUrlInput(state.serverUrl)
        }
    }

    SettingsSubPage(title = "云端与同步", subtitle = "配置私有云端、登录状态与同步规则", onBack = onBack) {
        SoftCard {
            DetailLine(
                Icons.Default.CloudSync,
                "连接状态",
                SettingsSummary.connectionSubtitle(
                    serverUrl = state.serverUrl,
                    isLoggedIn = state.isLoggedIn,
                    username = state.username
                ),
                trailing = if (state.serverUrl.isBlank()) "未配置" else "已配置",
                showDivider = false
            )
        }

        SectionLabel("云端服务")
        SoftCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = state.serverUrlInput,
                    onValueChange = viewModel::updateServerUrlInput,
                    enabled = !state.isLoggingIn && !state.isSavingServerUrl,
                    label = { Text("云端服务地址") },
                    placeholder = { Text("http://192.168.1.10:8080") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )
                Button(
                    onClick = viewModel::saveServerUrl,
                    enabled = !state.isLoggingIn && !state.isSavingServerUrl,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DesignTokens.Accent),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("保存云端地址", fontWeight = FontWeight.Bold)
                }
                state.serverUrlMessage?.let {
                    Text(
                        it,
                        color = if (it.contains("已保存")) DesignTokens.Accent else MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        SectionLabel("账号")
        SoftCard {
            if (state.isLoggedIn) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DetailLine(
                        Icons.Default.Security,
                        "当前账号",
                        state.username ?: "当前用户",
                        trailing = "已登录",
                        showDivider = false
                    )
                    Button(
                        onClick = viewModel::logout,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DesignTokens.Accent),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("退出登录", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(),
                        value = state.loginFormUsername,
                        onValueChange = viewModel::updateLoginUsername,
                        label = { Text("用户名") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )
                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(),
                        value = state.loginFormPassword,
                        onValueChange = viewModel::updateLoginPassword,
                        label = { Text("密码") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        shape = RoundedCornerShape(16.dp)
                    )
                    state.loginMessage?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = viewModel::login,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        enabled = !state.isLoggingIn && !state.isSavingServerUrl,
                        colors = ButtonDefaults.buttonColors(containerColor = DesignTokens.Accent),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(if (state.isLoggingIn) "登录中..." else "登录云端", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        SectionLabel("同步规则")
        SoftCard {
            DetailLine(
                Icons.Default.CloudSync,
                "阅读进度同步",
                progressSyncSubtitle(state),
                actionText = if (state.isLoggedIn) "立即同步" else null,
                onClick = if (state.isLoggedIn) viewModel::syncReadingProgressNow else null
            )
            SwitchLine(
                Icons.Default.Wifi,
                "仅在 Wi-Fi 下同步",
                "避免移动网络下载大文件或刷新 OPDS 缓存",
                checked = state.wifiOnlySync,
                onCheckedChange = viewModel::setWifiOnlySync,
                showDivider = false
            )
        }
        state.progressSyncMessage?.let { Text(it, color = DesignTokens.Accent) }
        state.progressSyncError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

private fun progressSyncSubtitle(state: SettingsUiState): String {
    if (!state.isLoggedIn) return "登录后自动同步各设备阅读位置"
    if (state.pendingProgressCount > 0) return "${state.pendingProgressCount} 项待同步"
    val lastSync = state.lastProgressSyncAt ?: return "暂无待同步进度"
    val formatted = java.text.DateFormat.getDateTimeInstance(
        java.text.DateFormat.SHORT,
        java.text.DateFormat.SHORT
    ).format(Date(lastSync))
    return "已同步 · $formatted"
}

@Composable
fun PrivacyPermissionsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val locator = remember { ServiceLocator.get(context.applicationContext) }
    val books by remember { locator.bookRepository.observeBooks() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val folders by remember { locator.bookRepository.observeShelfFolders() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var permissionRefresh by remember { mutableIntStateOf(0) }
    var pendingExport by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var showDeleteData by remember { mutableStateOf(false) }
    val notificationGranted = permissionRefresh.let {
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionRefresh++
        message = if (granted) "通知权限已允许" else "通知权限未允许，可前往系统设置修改"
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(pendingExport) } }
                .onSuccess { message = "数据已导出" }
                .onFailure { message = "导出失败：${it.message ?: "未知错误"}" }
        }
    }

    SettingsSubPage(title = "隐私与权限", subtitle = "管理应用权限与隐私选项", onBack = onBack) {
        message?.let { SoftCard(color = Color.White) { Text(it, color = DesignTokens.SoftText) } }
        SoftCard(color = DesignTokens.WarmCard) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Security, null, tint = DesignTokens.Accent, modifier = Modifier.size(42.dp))
                Column(Modifier.weight(1f)) {
                    Text("我们尊重并保护您的隐私", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("仅在提供服务时使用必要权限，不收集与阅读无关的个人信息。", color = DesignTokens.SoftText)
                }
                Icon(Icons.Default.ChevronRight, null, tint = DesignTokens.SoftText)
            }
        }
        SectionLabel("权限管理")
        SoftCard {
            PermissionLine(
                Icons.Default.Folder, "文件访问", "使用系统文件选择器，应用不会读取未选择的文件",
                status = "按需授权",
                onClick = { openAppSettings(context) }
            )
            PermissionLine(
                Icons.Default.Notifications, "通知权限", "用于书籍更新与后台任务提醒",
                status = if (notificationGranted) "已允许" else "未允许",
                onClick = {
                    if (Build.VERSION.SDK_INT >= 33 && !notificationGranted) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else openAppSettings(context)
                }
            )
            PermissionLine(
                Icons.Default.Wifi, "网络权限", "Android 安装时授予的普通权限",
                status = "已允许", showDivider = false,
                onClick = { openAppSettings(context) }
            )
        }
        SectionLabel("数据与隐私")
        SoftCard {
            SwitchLine(
                Icons.Default.PieChart,
                "个性化推荐",
                "基于您的阅读偏好，为您推荐更合适的书籍",
                checked = state.personalizedRecommendations,
                onCheckedChange = viewModel::setPersonalizedRecommendations
            )
            SwitchLine(
                Icons.Default.PieChart,
                "使用数据统计",
                "帮助我们优化产品体验（不包含个人信息）",
                checked = state.usageStatistics,
                showDivider = false,
                onCheckedChange = viewModel::setUsageStatistics
            )
        }
        SectionLabel("隐私选项")
        SoftCard {
            DetailLine(Icons.Default.Lock, "隐私政策", "查看本应用的数据处理说明", onClick = { showPrivacyPolicy = true })
            DetailLine(
                Icons.Default.Download, "导出个人数据", "导出书籍元数据、标签、评分和阅读进度",
                onClick = {
                    pendingExport = exportLibraryJson(books, folders.map { it.id to it.name })
                    exportLauncher.launch("汗牛充栋-数据导出.json")
                }
            )
            DetailLine(
                Icons.Default.Delete, "删除账号与本机数据", "清除登录信息、书籍、封面和阅读数据",
                showDivider = false,
                onClick = { showDeleteData = true }
            )
        }
        Text(
            "阅读，让知识更有温度",
            modifier = Modifier.fillMaxWidth(),
            color = DesignTokens.SoftText,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }

    if (showPrivacyPolicy) {
        InfoDialog(
            title = "隐私政策",
            text = PRIVACY_POLICY,
            onDismiss = { showPrivacyPolicy = false }
        )
    }
    if (showDeleteData) {
        AlertDialog(
            onDismissRequest = { showDeleteData = false },
            title = { Text("删除全部本机数据？", fontWeight = FontWeight.Bold) },
            text = { Text("此操作不可撤销，将删除本机书籍文件、阅读进度、标签、评分、封面及登录信息。云端数据不会被自动删除。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteData = false
                    scope.launch {
                        locator.bookRepository.deleteAllLibraryData()
                        locator.serverRepository.logout()
                        message = "本机账号与书库数据已删除"
                    }
                }) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteData = false }) { Text("取消") } }
        )
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val versionName = remember { appVersionName(context) }
    var updateStatus by remember { mutableStateOf("点击检查 GitHub Releases") }
    var checkingUpdate by remember { mutableStateOf(false) }
    var dialogTitle by remember { mutableStateOf<String?>(null) }
    var dialogText by remember { mutableStateOf("") }

    SettingsSubPage(title = "关于", onBack = onBack) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = DesignTokens.Space24),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Space12)
        ) {
            Box(
                modifier = Modifier.size(126.dp).background(Color(0xFFFFE5C4), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) { Text("书", style = MaterialTheme.typography.displayLarge, color = DesignTokens.Accent, fontWeight = FontWeight.ExtraBold) }
            Text("阅读器", style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.ExtraBold)
            Text("版本 $versionName", color = DesignTokens.SoftText, style = MaterialTheme.typography.titleLarge)
            Text("一款简洁、强大、支持多书源的小说阅读器", color = DesignTokens.SoftText)
        }
        AboutActionCard(Icons.Default.Download, "检查更新") {
            if (!checkingUpdate) scope.launch { checkingUpdate = true; updateStatus = checkLatestRelease(versionName); checkingUpdate = false }
        }
        AboutActionCard(Icons.Default.Menu, "用户协议") { dialogTitle = "用户协议"; dialogText = USER_AGREEMENT }
        AboutActionCard(Icons.Default.Security, "隐私政策") { dialogTitle = "隐私政策"; dialogText = PRIVACY_POLICY }
        AboutActionCard(Icons.Default.Policy, "开源许可") { dialogTitle = "开源许可证"; dialogText = readLicenseNotices(context) }
        AboutActionCard(Icons.Default.Book, "致谢") { dialogTitle = "致谢"; dialogText = "感谢所有开源项目贡献者与每一位阅读者。" }
        Text(
            "© 2026 Reader All Rights Reserved",
            modifier = Modifier.fillMaxWidth().padding(top = DesignTokens.Space24),
            color = DesignTokens.SoftText,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
    dialogTitle?.let { title -> InfoDialog(title, dialogText) { dialogTitle = null } }
}

@Composable
private fun AboutActionCard(icon: ImageVector, title: String, onClick: () -> Unit) {
    SoftCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space16)) {
            Icon(icon, null, tint = DesignTokens.Accent, modifier = Modifier.size(30.dp))
            Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            Text("›", color = DesignTokens.SoftText, style = MaterialTheme.typography.headlineMedium)
        }
    }
}

@Composable
private fun SettingsSubPage(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = DesignTokens.PagePadding, vertical = DesignTokens.Space16)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Space16)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.size(48.dp))
        }
        subtitle?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium) }
        content()
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
}

@Composable
private fun StorageUsageCard(snapshot: StorageSnapshot?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(DesignTokens.CardRadius),
        border = androidx.compose.foundation.BorderStroke(1.dp, DesignTokens.Hairline)
    ) {
        Row(
            modifier = Modifier.padding(22.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(132.dp).background(Color(0xFFFFF1E2), RoundedCornerShape(66.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(bytesLabel(snapshot?.usedBytes), color = DesignTokens.Accent, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("已用空间", color = DesignTokens.SoftText)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("存储空间使用情况", fontWeight = FontWeight.Bold)
                StorageLegend("书籍文件", bytesLabel(snapshot?.bookBytes), DesignTokens.Accent)
                StorageLegend("缓存数据", bytesLabel(snapshot?.cacheBytes), Color(0xFFEFA24A))
                StorageLegend("下载文件", bytesLabel(snapshot?.downloadBytes), Color(0xFFF4C286))
                StorageLegend("其他数据", bytesLabel(snapshot?.otherBytes), Color(0xFFF5DDC7))
                HorizontalDivider(color = DesignTokens.Hairline)
                StorageLegend("设备总容量", bytesLabel(snapshot?.totalBytes), DesignTokens.SoftText)
                StorageLegend("设备可用", bytesLabel(snapshot?.availableBytes), DesignTokens.SoftText)
            }
        }
    }
}

@Composable
private fun StorageLegend(label: String, value: String, color: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(color, RoundedCornerShape(4.dp)))
            Text(label, color = DesignTokens.SoftText)
        }
        Text(value, color = DesignTokens.SoftText)
    }
}

@Composable
private fun DetailLine(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailing: String? = null,
    actionText: String? = null,
    showDivider: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = DesignTokens.Accent, modifier = Modifier.size(34.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(subtitle, color = DesignTokens.SoftText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        actionText?.let {
            Text(
                it,
                modifier = Modifier.background(DesignTokens.Accent, RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        } ?: trailing?.let { Text(it, color = if (it.contains("30")) DesignTokens.Accent else DesignTokens.SoftText) }
        if (onClick != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = DesignTokens.SoftText)
    }
    if (showDivider) HorizontalDivider(color = DesignTokens.Hairline)
}

@Composable
private fun PermissionLine(
    icon: ImageVector,
    title: String,
    subtitle: String,
    status: String,
    showDivider: Boolean = true,
    onClick: () -> Unit
) {
    DetailLine(icon, title, subtitle, trailing = status, showDivider = showDivider, onClick = onClick)
}

@Composable
private fun SwitchLine(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    showDivider: Boolean = true,
    onCheckedChange: (Boolean) -> Unit = {}
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = DesignTokens.Accent, modifier = Modifier.size(34.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(subtitle, color = DesignTokens.SoftText)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = DesignTokens.Accent)
        )
    }
    if (showDivider) HorizontalDivider(color = DesignTokens.Hairline)
}

private data class StorageSnapshot(
    val bookBytes: Long,
    val downloadBytes: Long,
    val cacheBytes: Long,
    val otherBytes: Long,
    val totalBytes: Long,
    val availableBytes: Long,
    val bookCount: Int
) {
    val usedBytes: Long get() = bookBytes + downloadBytes + cacheBytes + otherBytes
}

private fun storageSnapshot(context: Context, books: List<LocalBook>): StorageSnapshot {
    var bookBytes = 0L
    var downloadBytes = 0L
    books.forEach { book ->
        val file = File(book.uri)
        val size = if (file.isFile) file.length() else directorySize(file)
        if (file.path.contains("/downloads/", true)) downloadBytes += size else bookBytes += size
    }
    val cacheBytes = directorySize(context.cacheDir) + directorySize(File(context.filesDir, "parsed-books"))
    val otherBytes = directorySize(File(context.filesDir, "covers")) + directorySize(File(context.filesDir, "reader_fonts"))
    val stat = StatFs(context.filesDir.path)
    return StorageSnapshot(bookBytes, downloadBytes, cacheBytes, otherBytes, stat.totalBytes, stat.availableBytes, books.size)
}

private fun directorySize(file: File): Long {
    if (!file.exists()) return 0L
    if (file.isFile) return file.length()
    return file.listFiles()?.sumOf(::directorySize) ?: 0L
}

private fun clearAppCache(context: Context): Long {
    val targets = listOf(context.cacheDir, File(context.filesDir, "parsed-books"))
    val before = targets.sumOf(::directorySize)
    targets.forEach { root -> root.listFiles()?.forEach(File::deleteRecursively) }
    return before - targets.sumOf(::directorySize)
}

private fun bytesLabel(bytes: Long?): String {
    if (bytes == null) return "计算中"
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.getDefault(), "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.getDefault(), "%.1f MB", mb)
    return String.format(Locale.getDefault(), "%.2f GB", mb / 1024.0)
}

@Composable
private fun <T> ChoiceDialog(
    title: String,
    choices: List<Pair<T, String>>,
    selected: T,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                choices.forEach { (value, label) ->
                    Text(
                        label,
                        color = if (value == selected) DesignTokens.Accent else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (value == selected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.fillMaxWidth().clickable { onSelect(value) }.padding(vertical = 14.dp)
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun InfoDialog(title: String, text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(text, modifier = Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

private fun openAppSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

internal fun exportLibraryJson(books: List<LocalBook>, folders: List<Pair<String, String>>): String {
    val root = JSONObject()
    root.put("exportedAt", System.currentTimeMillis())
    root.put("formatVersion", 1)
    root.put("folders", JSONArray().apply {
        folders.forEach { (id, name) -> put(JSONObject().put("id", id).put("name", name)) }
    })
    root.put("books", JSONArray().apply {
        books.forEach { book ->
            put(JSONObject().apply {
                put("id", book.id)
                put("title", book.title)
                put("author", book.author ?: JSONObject.NULL)
                put("description", book.description ?: JSONObject.NULL)
                put("format", book.format.name)
                put("fileName", File(book.uri).name)
                put("sha256", book.sha256 ?: JSONObject.NULL)
                put("rating", book.rating ?: JSONObject.NULL)
                put("tags", JSONArray(book.tags))
                put("favorite", book.favorite)
                put("shelved", book.shelved)
                put("folderId", book.folderId ?: JSONObject.NULL)
                put("status", book.status.name)
                put("progress", book.progress.percent)
                put("chapterTitle", book.progress.chapterTitle ?: JSONObject.NULL)
                put("readingDurationSeconds", book.readingDurationSeconds)
            })
        }
    })
    return root.toString(2)
}

private fun appVersionName(context: Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
}.getOrNull()?.takeIf { it.isNotBlank() } ?: "未知"

private suspend fun checkLatestRelease(currentVersion: String): String = withContext(Dispatchers.IO) {
    runCatching {
        val connection = URL("https://api.github.com/repos/beishan/aibook/releases/latest").openConnection() as HttpURLConnection
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "AiBook-Android")
        connection.inputStream.bufferedReader().use { reader ->
            val latest = JSONObject(reader.readText()).getString("tag_name").removePrefix("v")
            if (latest == currentVersion.removePrefix("v")) "当前已是最新版本 $currentVersion" else "发现新版本 $latest，点击更新记录下载"
        }
    }.getOrElse { "检查失败：${it.message ?: "暂无发布版本"}" }
}

private fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

private fun sendFeedbackEmail(context: Context, versionName: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "汗牛充栋 Android 反馈")
        putExtra(Intent.EXTRA_TEXT, "版本：$versionName\n设备：${Build.MANUFACTURER} ${Build.MODEL}\nAndroid：${Build.VERSION.RELEASE}\n\n反馈内容：")
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "选择反馈方式")) }
}

private fun readLicenseNotices(context: Context): String {
    val files = listOf("licenses/libmobi-LGPL-3.0.txt", "licenses/commonmark-BSD-2-Clause.txt")
    return files.joinToString("\n\n──────────\n\n") { path ->
        runCatching { context.assets.open(path).bufferedReader().use { it.readText() } }.getOrElse { "无法读取 $path" }
    }
}

private const val PRIVACY_POLICY = """汗牛充栋是一款本地优先的私有书库应用。书籍文件、阅读进度、标签和评分默认仅保存在本机；只有在您主动配置私有云端并执行同步时，相关数据才会发送到该云端服务。应用不集成广告 SDK，不出售个人信息。文件导入通过 Android 系统选择器完成，应用只能访问您明确选择的文件或目录。您可以随时导出或删除本机数据。"""

private const val USER_AGREEMENT = """您应仅导入、下载和阅读自己有权使用的内容。应用按现状提供，本地文件删除、云端配置和同步操作由用户确认后执行。请在永久删除前自行备份重要书籍与阅读数据。"""

private const val THIRD_PARTY_NOTICE = """本版本未集成广告、用户画像或第三方统计 SDK。网络访问仅用于用户配置的私有云端、OPDS 数据源以及主动执行的 GitHub 版本检查。开源组件的许可证可在“开源许可证”中查看。"""

private const val PERSONAL_DATA_NOTICE = """本机可能保存：书籍文件及封面、书名和作者等元数据、个人标签与评分、阅读进度、书签和批注、扫描目录授权、OPDS 连接配置以及私有云端登录令牌。上述数据可通过隐私页面导出或删除。"""
