package com.aibook.android.core.data.prefs

import android.content.Context
import com.aibook.android.core.model.ReadingBackdrop
import com.aibook.android.core.model.ReaderLayout
import com.aibook.android.core.model.ReaderSettings
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aibook.android.core.model.AccentColor
import com.aibook.android.core.model.AppThemeMode
import com.aibook.android.core.model.PageTurnMode
import com.aibook.android.core.model.ParagraphSpacing
import com.aibook.android.core.model.ReaderContentsStyle
import com.aibook.android.core.model.ReaderAutoScrollSpeed
import com.aibook.android.core.model.ReaderFontType
import com.aibook.android.core.model.ReaderImportedFont
import com.aibook.android.core.model.ReaderOrientationMode
import com.aibook.android.core.model.ReaderTheme
import com.aibook.android.core.model.TextAlignment
import com.aibook.android.core.data.repository.ServerRepository
import com.aibook.android.core.network.api.CloudViewPreference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.readerSettingsStore: DataStore<Preferences> by preferencesDataStore(name = "reader_settings")

class ReaderSettingsStore(
    private val dataStore: DataStore<Preferences>,
    private val server: ServerRepository? = null
) {

    constructor(context: Context, server: ServerRepository? = null) :
        this(context.readerSettingsStore, server)

    private object Keys {
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val FONT_TYPE = stringPreferencesKey("font_type")
        val CUSTOM_FONT_NAME = stringPreferencesKey("custom_font_name")
        val CUSTOM_FONT_PATH = stringPreferencesKey("custom_font_path")
        val IMPORTED_FONTS = stringSetPreferencesKey("imported_fonts")
        val LINE_HEIGHT = floatPreferencesKey("line_height")
        val THEME = stringPreferencesKey("reader_theme")
        val PARAGRAPH_SPACING = stringPreferencesKey("paragraph_spacing")
        val TEXT_ALIGNMENT = stringPreferencesKey("text_alignment")
        val PAGE_TURN_MODE = stringPreferencesKey("page_turn_mode")
        val AUTO_BRIGHTNESS = booleanPreferencesKey("auto_brightness")
        val BRIGHTNESS = floatPreferencesKey("reader_brightness")
        val ORIENTATION_MODE = stringPreferencesKey("reader_orientation_mode")
        val AUTO_PAGE_INTERVAL_SECONDS = intPreferencesKey("auto_page_interval_seconds")
        val AUTO_SCROLL_SPEED = stringPreferencesKey("auto_scroll_speed")
        val SCREEN_ALWAYS_ON = booleanPreferencesKey("screen_always_on")
        val COMPRESS_TXT_BLANK_LINES = booleanPreferencesKey("compress_txt_blank_lines")
        val MERGE_TXT_SHORT_LINES = booleanPreferencesKey("merge_txt_short_lines")
        val INDENT_TXT_PARAGRAPHS = booleanPreferencesKey("indent_txt_paragraphs")
        val APP_THEME_MODE = stringPreferencesKey("app_theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val CONTENTS_STYLE = stringPreferencesKey("contents_style")
        val SHOW_CONTENTS_PROGRESS = booleanPreferencesKey("show_contents_progress")
    }

    val fontScale: Flow<Float> =
        dataStore.data.map { it[Keys.FONT_SCALE] ?: 1.0f }

    val fontType: Flow<ReaderFontType> = dataStore.data.map {
        val name = it[Keys.FONT_TYPE] ?: ReaderFontType.SYSTEM.name
        runCatching { ReaderFontType.valueOf(name) }.getOrDefault(ReaderFontType.SYSTEM)
    }

    val customFontName: Flow<String?> =
        dataStore.data.map { it[Keys.CUSTOM_FONT_NAME] }

    val customFontPath: Flow<String?> =
        dataStore.data.map { it[Keys.CUSTOM_FONT_PATH] }

    val importedFonts: Flow<List<ReaderImportedFont>> = dataStore.data.map { preferences ->
        val stored = preferences[Keys.IMPORTED_FONTS]
            .orEmpty()
            .mapNotNull(::decodeImportedFont)
        val selectedName = preferences[Keys.CUSTOM_FONT_NAME]
        val selectedPath = preferences[Keys.CUSTOM_FONT_PATH]
        val selected = if (selectedName != null && selectedPath != null) {
            ReaderImportedFont(selectedName, selectedPath)
        } else {
            null
        }
        (stored + listOfNotNull(selected))
            .distinctBy { it.path }
            .sortedBy { it.name.lowercase() }
    }

    val lineHeight: Flow<Float> =
        dataStore.data.map { it[Keys.LINE_HEIGHT] ?: 1.45f }

    private val paperKey = "local-readerPaper"
    val appearance: Flow<Pair<ReaderTheme, ReadingBackdrop>>
        get() = combine(bookSettings(paperKey), dataStore.data) { current, prefs ->
            val legacy = ReaderTheme.entries.firstOrNull { it.name == prefs[Keys.THEME] } ?: ReaderTheme.PAPER
            (current?.theme ?: legacy) to (current?.backdrop ?: ReadingBackdrop())
        }.distinctUntilChanged()

    val theme: Flow<ReaderTheme> get() = appearance.map { it.first }.distinctUntilChanged()

    val paragraphSpacing: Flow<ParagraphSpacing> = dataStore.data.map {
        val name = it[Keys.PARAGRAPH_SPACING] ?: ParagraphSpacing.SMALL.name
        runCatching { ParagraphSpacing.valueOf(name) }.getOrDefault(ParagraphSpacing.SMALL)
    }

    val textAlignment: Flow<TextAlignment> = dataStore.data.map {
        val name = it[Keys.TEXT_ALIGNMENT] ?: TextAlignment.LEFT.name
        runCatching { TextAlignment.valueOf(name) }.getOrDefault(TextAlignment.LEFT)
    }

    private val bookSync = Mutex()
    private val libraryKey = "themes"
    private fun changesKey(id: String) = stringSetPreferencesKey("reader_theme_changes_$id")
    private fun photoKey(id: String?, token: String) = stringPreferencesKey("reader_image_${id ?: "guest"}_$token")

    suspend fun registerPhoto(token: String, uri: String) {
        val key = photoKey(account.first(), token)
        dataStore.edit { it[key] = uri }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun localPhoto(token: String): Flow<String?> = account.flatMapLatest { id ->
        dataStore.data.map { it[photoKey(id, token)] }
    }.distinctUntilChanged()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val savedThemes: Flow<List<SavedReaderTheme>> get() = account.flatMapLatest { id ->
        channelFlow {
            if (id != null) launch { syncBook(id, libraryKey) }
            val library = dataStore.data.map { it[bookKey(id, libraryKey)].orEmpty() }.distinctUntilChanged()
            combine(library, importedFonts.distinctUntilChanged()) { entries, fonts ->
                entries.mapNotNull {
                    ThemeCodec.decode(it.substringBefore('='), it.substringAfter('='), fonts)
                }.sortedBy { it.name }
            }.collect { send(it) }
        }
    }

    suspend fun editTheme(token: String, theme: SavedReaderTheme?) {
        val id = account.first()
        val cache = bookKey(id, libraryKey)
        val encoded = theme?.let(ThemeCodec::encode)
        dataStore.edit { prefs ->
            val entries = prefs[cache].orEmpty().filterNot { it.substringBefore('=') == token }.toMutableSet()
            if (encoded != null) entries.add("$token=$encoded")
            prefs[cache] = entries
            if (id != null) {
                val changes = changesKey(id)
                val dirty = prefs[changes].orEmpty().toMutableSet()
                // Unsynced creates followed by a delete still require a tombstone if a PUT is in flight.
                dirty.add(token)
                prefs[changes] = dirty
                prefs[dirtyKey(id, libraryKey)] = true
            }
        }
        if (id != null) syncBook(id, libraryKey)
    }

    private fun bookKey(id: String?, key: String) = stringSetPreferencesKey("reader_${id ?: "guest"}_$key")
    private fun dirtyKey(id: String, key: String) = booleanPreferencesKey("dirty_${id}_$key")

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun bookSettings(key: String): Flow<ReaderSettings?> = account.flatMapLatest { id ->
        channelFlow {
            if (id != null) launch { syncBook(id, key) }
            combine(dataStore.data, importedFonts) { prefs, fonts ->
                val options = prefs[bookKey(id, key)].orEmpty().associate {
                    it.substringBefore('=') to it.substringAfter('=')
                }
                BookReaderOptions.decode(options, fonts)
            }.distinctUntilChanged().collect { send(it) }
        }
    }

    // Local book keys use IDs. Reserve a stable, account-scoped key for layout defaults.
    private val layoutKey = "local-readerLayoutDefaults"
    val layout: Flow<ReaderLayout> get() = bookSettings(layoutKey).map { it?.layout ?: ReaderLayout() }

    suspend fun setLayout(layout: ReaderLayout) {
        saveOptions(layoutKey, BookReaderOptions.layoutOptions(layout))
        syncBookSettings(layoutKey)
    }

    suspend fun saveBookSettings(key: String, settings: ReaderSettings?) {
        saveOptions(key, settings?.let(BookReaderOptions::encode).orEmpty())
    }

    private suspend fun saveOptions(key: String, options: Map<String, String>) {
        val id = account.first()
        dataStore.edit { prefs ->
            prefs[bookKey(id, key)] = options.map { it.key + "=" + it.value }.toSet()
            if (id != null) prefs[dirtyKey(id, key)] = true
        }
    }

    suspend fun syncBookSettings(key: String) {
        val id = account.first() ?: return
        syncBook(id, key)
    }

    private suspend fun syncBook(id: String, key: String) = bookSync.withLock {
        val repository = server ?: return@withLock
        if (account.first() != id) return@withLock
        val cache = bookKey(id, key)
        val pending = dirtyKey(id, key)
        val snapshot = dataStore.data.first()
        try {
            val api = repository.personalLibraries()
            val options = if (snapshot[pending] == true) {
                val local = snapshot[cache].orEmpty().associate {
                    it.substringBefore('=') to it.substringAfter('=')
                }
                val patch = if (key == libraryKey) {
                    snapshot[changesKey(id)].orEmpty().associateWith { local[it].orEmpty() }
                } else local
                api.saveReaderOptions(key, patch)
            } else {
                api.readerOptions(key)
            }
            dataStore.edit { prefs ->
                if (prefs[cache] == snapshot[cache] && prefs[pending] == snapshot[pending] &&
                    (key != libraryKey || prefs[changesKey(id)] == snapshot[changesKey(id)])
                ) {
                    if (key == libraryKey) prefs.remove(changesKey(id))
                    prefs[cache] = options.map { it.key + "=" + it.value }.toSet()
                    prefs.remove(pending)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // 离线或旧版服务端保留本地更改，下次打开同一本书时重试。
        }
    }

    private val turnSync = Mutex()
    private val account = server?.let { repository ->
        combine(repository.isLoggedIn, repository.serverUrl, repository.username) { loggedIn, _, name ->
            if (loggedIn && !name.isNullOrBlank()) repository.structuredCacheNamespace() else null
        }.distinctUntilChanged()
    } ?: flowOf(null)

    val pageEffectPreferences = PageEffectPreferences(dataStore, account, server)

    private fun modeKey(id: String?) =
        if (id == null) Keys.PAGE_TURN_MODE else stringPreferencesKey("page_turn_mode_$id")

    private fun pendingKey(id: String) = booleanPreferencesKey("page_turn_pending_$id")

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val pageTurnMode: Flow<PageTurnMode> = account.flatMapLatest { id ->
        channelFlow {
            if (id != null) launch { syncPageTurnMode(id) }
            dataStore.data.collect { prefs ->
                val name = prefs[modeKey(id)] ?: prefs[Keys.PAGE_TURN_MODE]
                send(PageTurnMode.entries.firstOrNull { it.name == name } ?: PageTurnMode.SIMULATION)
            }
        }
    }.distinctUntilChanged()

    // A pending offline edit takes precedence over an older server value on reopen.
    private suspend fun syncPageTurnMode(id: String) = turnSync.withLock {
        val repository = server ?: return@withLock
        try {
            if (account.first() != id) return@withLock
            val api = repository.personalLibraries()
            val local = dataStore.data.first()
            val key = modeKey(id)
            val pending = pendingKey(id)
            val mode = if (local[pending] == true) {
                api.saveCloudView(CloudViewPreference(androidPageTurnMode = local[key]))
            } else {
                api.cloudView()
            }.androidPageTurnMode ?: return@withLock
            if (PageTurnMode.entries.none { it.name == mode }) return@withLock
            dataStore.edit {
                if (it[key] == local[key] && it[pending] == local[pending]) {
                    it[key] = mode
                    it.remove(pending)
                }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            // Offline or older server. Keep the cached mode and retry on the next collection.
        }
    }

    val autoBrightness: Flow<Boolean> =
        dataStore.data.map { it[Keys.AUTO_BRIGHTNESS] ?: true }

    val brightness: Flow<Float> =
        dataStore.data.map { (it[Keys.BRIGHTNESS] ?: 0.6f).coerceIn(0.1f, 1f) }

    val orientationMode: Flow<ReaderOrientationMode> = dataStore.data.map {
        val name = it[Keys.ORIENTATION_MODE] ?: ReaderOrientationMode.SYSTEM.name
        runCatching { ReaderOrientationMode.valueOf(name) }.getOrDefault(ReaderOrientationMode.SYSTEM)
    }

    val autoPageIntervalSeconds: Flow<Int> =
        dataStore.data.map { (it[Keys.AUTO_PAGE_INTERVAL_SECONDS] ?: 8).coerceIn(3, 30) }

    val autoScrollSpeed: Flow<ReaderAutoScrollSpeed> = dataStore.data.map {
        val name = it[Keys.AUTO_SCROLL_SPEED] ?: ReaderAutoScrollSpeed.MEDIUM.name
        runCatching { ReaderAutoScrollSpeed.valueOf(name) }.getOrDefault(ReaderAutoScrollSpeed.MEDIUM)
    }

    val screenAlwaysOn: Flow<Boolean> =
        dataStore.data.map { it[Keys.SCREEN_ALWAYS_ON] ?: false }

    val compressTxtBlankLines: Flow<Boolean> =
        dataStore.data.map { it[Keys.COMPRESS_TXT_BLANK_LINES] ?: true }
    val mergeTxtShortLines: Flow<Boolean> = dataStore.data.map { it[Keys.MERGE_TXT_SHORT_LINES] ?: false }
    val indentTxtParagraphs: Flow<Boolean> = dataStore.data.map { it[Keys.INDENT_TXT_PARAGRAPHS] ?: false }

    val appThemeMode: Flow<AppThemeMode> = dataStore.data.map {
        val name = it[Keys.APP_THEME_MODE] ?: AppThemeMode.SYSTEM.name
        runCatching { AppThemeMode.valueOf(name) }.getOrDefault(AppThemeMode.SYSTEM)
    }

    val accentColor: Flow<AccentColor> = dataStore.data.map {
        val name = it[Keys.ACCENT_COLOR] ?: AccentColor.ORANGE.name
        runCatching { AccentColor.valueOf(name) }.getOrDefault(AccentColor.ORANGE)
    }

    val contentsStyle: Flow<ReaderContentsStyle> = dataStore.data.map {
        ReaderContentsStyle.fromStoredValue(it[Keys.CONTENTS_STYLE])
    }

    val showContentsProgress: Flow<Boolean> =
        dataStore.data.map { it[Keys.SHOW_CONTENTS_PROGRESS] ?: true }

    suspend fun setFontScale(value: Float) {
        dataStore.edit { it[Keys.FONT_SCALE] = value }
    }

    suspend fun setFontType(type: ReaderFontType) {
        dataStore.edit { it[Keys.FONT_TYPE] = type.name }
    }

    suspend fun setCustomFont(name: String, path: String) {
        dataStore.edit {
            it[Keys.FONT_TYPE] = ReaderFontType.CUSTOM.name
            it[Keys.CUSTOM_FONT_NAME] = name
            it[Keys.CUSTOM_FONT_PATH] = path
            it[Keys.IMPORTED_FONTS] = it[Keys.IMPORTED_FONTS]
                .orEmpty()
                .plus(encodeImportedFont(ReaderImportedFont(name, path)))
        }
    }

    suspend fun addImportedFonts(fonts: List<ReaderImportedFont>, select: Boolean = true) {
        if (fonts.isEmpty()) return
        dataStore.edit {
            it[Keys.IMPORTED_FONTS] = it[Keys.IMPORTED_FONTS]
                .orEmpty()
                .plus(fonts.map(::encodeImportedFont))
            if (!select) return@edit
            val selected = fonts.first()
            it[Keys.FONT_TYPE] = ReaderFontType.CUSTOM.name
            it[Keys.CUSTOM_FONT_NAME] = selected.name
            it[Keys.CUSTOM_FONT_PATH] = selected.path
        }
    }

    suspend fun setLineHeight(value: Float) {
        dataStore.edit { it[Keys.LINE_HEIGHT] = value }
    }

    suspend fun setTheme(theme: ReaderTheme) {
        setAppearance(theme, ReadingBackdrop())
        syncAppearance()
    }

    suspend fun setAppearance(theme: ReaderTheme, backdrop: ReadingBackdrop) {
        saveOptions(paperKey, mapOf("theme" to theme.name, "backdrop" to ThemeCodec.pack(backdrop)))
    }

    suspend fun syncAppearance() {
        syncBookSettings(paperKey)
    }

    suspend fun applyTypography(settings: ReaderSettings) {
        dataStore.edit { prefs ->
            prefs[Keys.FONT_SCALE] = settings.fontScale
            prefs[Keys.FONT_TYPE] = settings.fontType.name
            if (settings.customFontName != null && settings.customFontPath != null) {
                prefs[Keys.CUSTOM_FONT_NAME] = requireNotNull(settings.customFontName)
                prefs[Keys.CUSTOM_FONT_PATH] = requireNotNull(settings.customFontPath)
            }
            prefs[Keys.LINE_HEIGHT] = settings.lineHeight
            prefs[Keys.PARAGRAPH_SPACING] = settings.paragraphSpacing.name
            prefs[Keys.TEXT_ALIGNMENT] = settings.textAlignment.name
            prefs[Keys.COMPRESS_TXT_BLANK_LINES] = settings.compressTxtBlankLines
            prefs[Keys.MERGE_TXT_SHORT_LINES] = settings.mergeTxtShortLines
            prefs[Keys.INDENT_TXT_PARAGRAPHS] = settings.indentTxtParagraphs
        }
        setLayout(settings.layout)
    }

    suspend fun setParagraphSpacing(spacing: ParagraphSpacing) {
        dataStore.edit { it[Keys.PARAGRAPH_SPACING] = spacing.name }
    }

    suspend fun setTextAlignment(alignment: TextAlignment) {
        dataStore.edit { it[Keys.TEXT_ALIGNMENT] = alignment.name }
    }

    suspend fun setPageTurnMode(mode: PageTurnMode) {
        val id = account.first()
        dataStore.edit {
            it[modeKey(id)] = mode.name
            if (id != null) it[pendingKey(id)] = true
        }
        if (id != null) syncPageTurnMode(id)
    }

    suspend fun setAutoBrightness(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_BRIGHTNESS] = enabled }
    }

    suspend fun setBrightness(value: Float) {
        dataStore.edit { it[Keys.BRIGHTNESS] = value.coerceIn(0.1f, 1f) }
    }

    suspend fun setOrientationMode(mode: ReaderOrientationMode) {
        dataStore.edit { it[Keys.ORIENTATION_MODE] = mode.name }
    }

    suspend fun setAutoPageIntervalSeconds(seconds: Int) {
        dataStore.edit { it[Keys.AUTO_PAGE_INTERVAL_SECONDS] = seconds.coerceIn(3, 30) }
    }

    suspend fun setAutoScrollSpeed(speed: ReaderAutoScrollSpeed) {
        dataStore.edit { it[Keys.AUTO_SCROLL_SPEED] = speed.name }
    }

    suspend fun setScreenAlwaysOn(enabled: Boolean) {
        dataStore.edit { it[Keys.SCREEN_ALWAYS_ON] = enabled }
    }

    suspend fun setCompressTxtBlankLines(enabled: Boolean) {
        dataStore.edit { it[Keys.COMPRESS_TXT_BLANK_LINES] = enabled }
    }
    suspend fun setMergeTxtShortLines(enabled: Boolean) { dataStore.edit { it[Keys.MERGE_TXT_SHORT_LINES] = enabled } }
    suspend fun setIndentTxtParagraphs(enabled: Boolean) { dataStore.edit { it[Keys.INDENT_TXT_PARAGRAPHS] = enabled } }

    suspend fun setAppThemeMode(mode: AppThemeMode) {
        dataStore.edit { it[Keys.APP_THEME_MODE] = mode.name }
    }

    suspend fun setAccentColor(color: AccentColor) {
        dataStore.edit { it[Keys.ACCENT_COLOR] = color.name }
    }

    suspend fun setContentsStyle(style: ReaderContentsStyle) {
        dataStore.edit { it[Keys.CONTENTS_STYLE] = style.name }
    }

    suspend fun setShowContentsProgress(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_CONTENTS_PROGRESS] = show }
    }
}

private const val IMPORTED_FONT_SEPARATOR = '\u001F'

private fun encodeImportedFont(font: ReaderImportedFont): String =
    "${font.name.replace(IMPORTED_FONT_SEPARATOR, ' ')}$IMPORTED_FONT_SEPARATOR${font.path}"

private fun decodeImportedFont(value: String): ReaderImportedFont? {
    val separatorIndex = value.indexOf(IMPORTED_FONT_SEPARATOR)
    if (separatorIndex <= 0 || separatorIndex == value.lastIndex) return null
    return ReaderImportedFont(
        name = value.substring(0, separatorIndex),
        path = value.substring(separatorIndex + 1)
    )
}
