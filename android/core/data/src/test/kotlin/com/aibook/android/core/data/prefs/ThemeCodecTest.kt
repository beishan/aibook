package com.aibook.android.core.data.prefs

import com.aibook.android.core.model.*
import kotlin.test.*

class ThemeCodecTest {
    private val id = "b".repeat(32)

    @Test
    fun previousBackdropsKeepTheirAppearanceAndUseNaturalFeedback() {
        val raw = "MOON,FIREFLIES,64,0,true,true,98,,,"
        assertEquals(ReadingScene.MOON.backdrop(), ThemeCodec.unpack(raw))
        assertEquals(ReadingScene.MOON.backdrop(), ThemeCodec.unpack(raw + ",invalid,5"))
    }

    @Test
    fun feedbackIsIndependentAndRoundTripsWithBooksAndSavedThemes() {
        for (level in 0..2) {
            val b = ReadingBackdrop(
                motion = ReadingMotion.SNOW, photoId = id, touchEnabled = false, touchStrength = level
            )
            assertTrue(b.animated)
            val settings = ReaderSettings(backdrop = b)
            val options = BookReaderOptions.encode(settings)
            assertTrue(options.getValue("backdrop").length <= 128)
            assertEquals(settings, BookReaderOptions.decode(options, emptyList()))
            val saved = SavedReaderTheme(id, "雪", settings, false, false)
            val decoded = requireNotNull(ThemeCodec.decode(id, ThemeCodec.encode(saved), emptyList()))
            assertEquals(b, decoded.applyTo(ReaderSettings()).backdrop)
            val switched = ReadingScene.AUTUMN.backdrop().withTouchFrom(b)
            assertFalse(switched.touchEnabled)
            assertEquals(level, switched.touchStrength)
            assertEquals(ReadingMotion.LEAVES, switched.motion)
        }
    }

    @Test
    fun allPresetsAndMotionsFitBookApiAndRoundTrip() {
        for (scene in ReadingScene.entries) {
            for (motion in ReadingMotion.entries) {
                val settings = ReaderSettings(
                    theme = scene.theme,
                    backdrop = scene.backdrop().copy(motion = motion, ink = 0x112233, paper = 0xffeedc)
                )
                val options = BookReaderOptions.encode(settings)
                assertEquals(25, options.size)
                assertTrue(options.values.all { it.length <= 128 })
                assertEquals(settings, BookReaderOptions.decode(options, emptyList()))
            }
        }
        assertEquals(ReadingBackdrop(), ThemeCodec.unpack(null))
        assertFalse(ReadingBackdrop().animated)
    }

    @Test
    fun appearanceOnlyPreservesReaderPreferencesAndDoesNotSerializeDevicePaths() {
        val source = ReaderSettings(
            fontType = ReaderFontType.CUSTOM, customFontPath = "/private/font.ttf",
            fontScale = 1.4f, customFontName = "手书", pageTurnMode = PageTurnMode.MIST,
            backdrop = ReadingBackdrop(photoId = id, strength = 0), theme = ReaderTheme.GREEN
        )
        val current = ReaderSettings(fontScale = 0.85f, brightness = 0.8f, pageTurnMode = PageTurnMode.VERTICAL)
        val saved = SavedReaderTheme(id, "山&水=夏+夜", source, false, false)
        val encoded = ThemeCodec.encode(saved)
        assertFalse(encoded.contains("private"))
        assertFalse(encoded.contains("fontScale"))
        val decoded = requireNotNull(ThemeCodec.decode(id, encoded, emptyList()))
        assertEquals(saved.name, decoded.name)
        assertEquals(current.copy(theme = source.theme, backdrop = source.backdrop), decoded.applyTo(current))
    }

    @Test
    fun optionalGroupsKeepLocalBrightnessDirectoryAndScreenSettings() {
        val source = ReaderSettings(
            fontType = ReaderFontType.CUSTOM,
            customFontName = "手书", customFontPath = "/private/font.ttf",
            layout = ReaderLayout(2, 1, 2, true, ContentsSummary.CHAPTER),
            pageTurnMode = PageTurnMode.INK, indentTxtParagraphs = true
        )
        val saved = SavedReaderTheme(id, "墨", source, true, true, listOf(1, 60, 125, 2, 1, 4))
        val raw = ThemeCodec.encode(saved)
        assertFalse(raw.contains("private"))
        val fonts = listOf(ReaderImportedFont("手书", "/new/font.otf"))
        val restored = requireNotNull(ThemeCodec.decode(id, raw, fonts))
        val current = ReaderSettings(brightness = 0.2f, screenAlwaysOn = true, orientationMode = ReaderOrientationMode.LANDSCAPE)
        val applied = restored.applyTo(current)
        assertEquals("/new/font.otf", applied.customFontPath)
        assertEquals(0.2f, applied.brightness)
        assertTrue(applied.screenAlwaysOn)
        assertEquals(ReaderOrientationMode.LANDSCAPE, applied.orientationMode)
        assertEquals(ContentsSummary.ALL, applied.layout.summary)
        assertEquals(2, applied.layout.tracking)
        assertTrue(applied.indentTxtParagraphs)
        assertEquals(PageTurnMode.INK, applied.pageTurnMode)
        assertEquals(saved.effects, restored.effects)
        assertEquals(ReaderFontType.SYSTEM, ThemeCodec.decode(id, raw, emptyList())?.settings?.fontType)
    }

    @Test
    fun malformedRemoteOptionsCannotInjectPathsOrInvalidAnimationParameters() {
        val b = ThemeCodec.unpack(",RAIN,130,9,false,true,-3,-5,0,content://bad")
        assertEquals(100, b.strength)
        assertEquals(2, b.speed)
        assertEquals(0, b.opacity)
        assertNull(b.photoId)
        assertNull(b.paper)
        assertFalse(b.animated)
        assertNull(ThemeCodec.decode(id, "name=%GG", emptyList()))
        val invalid = ThemeCodec.decode(id, "name=test&pageTurnMode=RIPPLE&effects=99,300", emptyList())
        assertEquals(emptyList(), invalid?.effects)
    }
}
