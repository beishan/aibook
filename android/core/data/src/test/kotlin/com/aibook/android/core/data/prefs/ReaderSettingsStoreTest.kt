package com.aibook.android.core.data.prefs

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.aibook.android.core.model.PageTurnMode
import com.aibook.android.core.model.ReaderContentsStyle
import java.nio.file.Files
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import com.aibook.android.core.model.ReaderSettings
import com.aibook.android.core.model.ContentsSummary
import com.aibook.android.core.model.ReaderLayout
import com.aibook.android.core.model.ReaderFontType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ReaderSettingsStoreTest {
    private fun memoryPreferences() = object : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())
        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
            data.value = transform(data.value)
            return data.value
        }
    }

    @Test
    fun readerThemesReopenDeleteAndKeepBookSeparate() = runTest {
        val data = memoryPreferences()
        val store = ReaderSettingsStore(data)
        val scene = com.aibook.android.core.model.ReadingScene.MOON
        val book = ReaderSettings(theme = scene.theme, backdrop = scene.backdrop())
        store.saveBookSettings("cloud-99", book)
        store.setAppearance(scene.theme, scene.backdrop())
        val item = SavedReaderTheme("a".repeat(32), "月夜", book, false, false)
        store.editTheme(item.id, item)
        val reopened = ReaderSettingsStore(data)
        assertEquals(scene.theme to scene.backdrop(), reopened.appearance.first())
        assertEquals(item, reopened.savedThemes.first().single())
        reopened.editTheme(item.id, null)
        assertEquals(emptyList(), reopened.savedThemes.first())
        reopened.setTheme(com.aibook.android.core.model.ReaderTheme.LIGHT)
        assertEquals(null, reopened.appearance.first().second.scene)
        assertEquals(book, reopened.bookSettings("cloud-99").first())
    }

    @Test
    fun layoutDefaultsAndBookOverridesRemainSeparateAfterReopening() = runTest {
        val data = memoryPreferences()
        val store = ReaderSettingsStore(data)
        val layout = ReaderLayout(2, 0, 2, true, ContentsSummary.DURATION)
        val book = ReaderSettings(layout = layout.copy(tracking = 1, summary = ContentsSummary.CHAPTER))
        store.setLayout(layout)
        store.saveBookSettings("cloud-12", book)
        val reopened = ReaderSettingsStore(data)
        assertEquals(layout, reopened.layout.first())
        assertEquals(book, reopened.bookSettings("cloud-12").first())
        reopened.saveBookSettings("cloud-12", null)
        assertEquals(null, reopened.bookSettings("cloud-12").first())
        assertEquals(layout, reopened.layout.first())
    }

    @Test
    fun layoutFitsExistingPreferenceApiAndReadsLegacyValues() {
        val encoded = BookReaderOptions.encode(ReaderSettings())
        kotlin.test.assertTrue(encoded.size <= 24)
        kotlin.test.assertTrue(encoded.keys.all { it.matches(Regex("[a-zA-Z]{1,40}")) })
        val legacy = mapOf("fontScale" to "1.25", "indentTxtParagraphs" to "true")
        val previous = requireNotNull(BookReaderOptions.decode(legacy, emptyList()))
        assertEquals(ReaderLayout(), previous.layout)
        assertEquals(true, previous.indentTxtParagraphs)
        assertEquals(1.25f, previous.fontScale)
        val invalid = mapOf(
            "tracking" to "-9", "horizontalMargin" to "12", "verticalMargin" to "abc",
            "contentsSummary" to "UNKNOWN", "indentOther" to "maybe"
        )
        assertEquals(ReaderLayout(horizontal = 2), BookReaderOptions.decode(invalid, emptyList())?.layout)
    }

    @Test
    fun bookSettingsAreIndependentAndCanReturnToDefaults() = runTest {
        val file = Files.createTempDirectory("reader-book").resolve("prefs.preferences_pb").toFile()
        val data = PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { file })
        val store = ReaderSettingsStore(data)
        val value = ReaderSettings(fontScale = 1.25f, pageTurnMode = PageTurnMode.RIPPLE)
        store.saveBookSettings("local-1", value)
        assertEquals(value, ReaderSettingsStore(data).bookSettings("local-1").first())
        assertEquals(null, store.bookSettings("local-2").first())
        assertEquals(1f, store.fontScale.first())
    }

    @Test
    fun clearingBookSettingsRemovesOverrides() = runTest {
        val data = memoryPreferences()
        val store = ReaderSettingsStore(data)
        store.saveBookSettings("local-1", ReaderSettings())
        assertEquals(ReaderSettings(), store.bookSettings("local-1").first())
        store.saveBookSettings("local-1", null)
        assertEquals(null, store.bookSettings("local-1").first())
    }

    @Test
    fun remoteOptionsCannotInjectFontPathsOrInvalidSizes() {
        val options = mapOf(
            "customFontPath" to "/tmp/unknown",
            "fontType" to "CUSTOM",
            "fontScale" to "NaN",
            "brightness" to "3"
        )
        val settings = requireNotNull(BookReaderOptions.decode(options, emptyList()))
        assertEquals(null, settings.customFontPath)
        assertEquals(ReaderFontType.SYSTEM, settings.fontType)
        assertEquals(1f, settings.fontScale)
        assertEquals(1f, settings.brightness)
    }

    @Test
    fun rippleSurvivesReopeningLocalSettings() = runTest {
        val file = Files.createTempDirectory("reader-ripple").resolve("prefs.preferences_pb").toFile()
        val data = PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { file })
        ReaderSettingsStore(data).setPageTurnMode(PageTurnMode.RIPPLE)
        assertEquals(PageTurnMode.RIPPLE, ReaderSettingsStore(data).pageTurnMode.first())
    }

    @Test
    fun `contents style defaults to classic and persists grouped`() = runTest {
        val file = Files.createTempDirectory("reader-settings")
            .resolve("prefs.preferences_pb")
            .toFile()
        val store = ReaderSettingsStore(
            PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { file }
            )
        )

        assertEquals(ReaderContentsStyle.CLASSIC, store.contentsStyle.first())
        store.setContentsStyle(ReaderContentsStyle.GROUPED)
        assertEquals(ReaderContentsStyle.GROUPED, store.contentsStyle.first())
    }

    @Test
    fun `contents progress defaults to visible and persists hidden`() = runTest {
        val file = Files.createTempDirectory("reader-progress-visibility")
            .resolve("prefs.preferences_pb")
            .toFile()
        val store = ReaderSettingsStore(
            PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { file }
            )
        )

        assertEquals(true, store.showContentsProgress.first())
        store.setShowContentsProgress(false)
        assertEquals(false, store.showContentsProgress.first())
    }
}
