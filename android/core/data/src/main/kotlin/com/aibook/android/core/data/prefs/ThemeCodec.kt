package com.aibook.android.core.data.prefs

import com.aibook.android.core.model.PageTurnMode
import com.aibook.android.core.model.ReaderImportedFont
import com.aibook.android.core.model.ReaderSettings
import com.aibook.android.core.model.ReadingBackdrop
import com.aibook.android.core.model.ReadingMotion
import com.aibook.android.core.model.ReadingScene
import java.net.URLDecoder
import java.net.URLEncoder

data class SavedReaderTheme(
    val id: String,
    val name: String,
    val settings: ReaderSettings,
    val includeType: Boolean,
    val includeTurn: Boolean,
    val effects: List<Int> = emptyList()
) {
    // Merge only the groups explicitly selected by the reader.
    fun applyTo(current: ReaderSettings): ReaderSettings {
        val styled = current.copy(
            theme = settings.theme,
            backdrop = settings.backdrop,
            pageTurnMode = if (includeTurn) settings.pageTurnMode else current.pageTurnMode
        )
        if (!includeType) return styled
        return styled.copy(
            fontScale = settings.fontScale,
            fontType = settings.fontType,
            customFontName = settings.customFontName,
            customFontPath = settings.customFontPath,
            lineHeight = settings.lineHeight,
            paragraphSpacing = settings.paragraphSpacing,
            textAlignment = settings.textAlignment,
            layout = settings.layout.copy(summary = current.layout.summary),
            compressTxtBlankLines = settings.compressTxtBlankLines,
            mergeTxtShortLines = settings.mergeTxtShortLines,
            indentTxtParagraphs = settings.indentTxtParagraphs
        )
    }
}

internal object ThemeCodec {
    private val token = Regex("[a-f0-9]{32}")
    private val typography = setOf(
        "fontScale", "fontType", "customFontName", "lineHeight", "paragraphSpacing", "textAlignment",
        "tracking", "horizontalMargin", "verticalMargin", "indentOther", "compressTxtBlankLines",
        "mergeTxtShortLines", "indentTxtParagraphs"
    )

    fun pack(b: ReadingBackdrop): String {
        val legacy = listOf(
            b.scene?.name.orEmpty(), b.motion.name, b.strength, b.speed, b.playing,
            b.protectText, b.opacity, b.paper ?: "", b.ink ?: "", b.photoId.orEmpty()
        ).joinToString(",")
        return if (b.touchEnabled && b.touchStrength == 1) legacy
        else legacy + "," + b.touchEnabled + "," + b.touchStrength
    }

    fun unpack(raw: String?): ReadingBackdrop {
        val p = raw?.split(',') ?: return ReadingBackdrop()
        if (p.size != 10 && p.size != 12) return ReadingBackdrop()
        fun rgb(value: String) = value.toIntOrNull()?.takeIf { it in 0..0xffffff }
        val scene = ReadingScene.entries.find { it.name == p[0] }
        return ReadingBackdrop(
            scene = scene,
            motion = ReadingMotion.entries.find { it.name == p[1] } ?: ReadingMotion.STILL,
            strength = p[2].toIntOrNull()?.coerceIn(0, 100) ?: 45,
            speed = p[3].toIntOrNull()?.coerceIn(0, 2) ?: 0,
            playing = p[4].toBooleanStrictOrNull() ?: true,
            protectText = p[5].toBooleanStrictOrNull() ?: true,
            opacity = p[6].toIntOrNull()?.coerceIn(0, 100) ?: 83,
            paper = rgb(p[7]),
            ink = rgb(p[8]),
            photoId = p[9].takeIf { scene == null && token.matches(it) },
            touchEnabled = p.getOrNull(10)?.toBooleanStrictOrNull() ?: true,
            touchStrength = p.getOrNull(11)?.toIntOrNull()?.takeIf { it in 0..2 } ?: 1
        )
    }

    fun encode(theme: SavedReaderTheme): String {
        val values = BookReaderOptions.encode(theme.settings).filterKeys {
            it == "theme" || it == "backdrop" || (theme.includeType && it in typography) ||
                (theme.includeTurn && it == "pageTurnMode")
        }.toMutableMap()
        values["name"] = theme.name
        if (theme.includeTurn) values["effects"] = theme.effects.joinToString(",")
        return values.entries.joinToString("&") { it.key + "=" + URLEncoder.encode(it.value, "UTF-8") }
    }

    fun decode(id: String, raw: String, fonts: List<ReaderImportedFont>): SavedReaderTheme? {
        if (!token.matches(id) || raw.length > 2048) return null
        val map = try {
            raw.split('&').associate {
                it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8")
            }
        } catch (_: IllegalArgumentException) {
            return null
        }
        val name = map["name"]?.trim()?.takeIf { it.length in 1..16 } ?: return null
        val settings = BookReaderOptions.decode(map, fonts) ?: return null
        val values = map["effects"]?.split(',')?.mapNotNull { it.toIntOrNull() }.orEmpty()
        val ranges = when (settings.pageTurnMode) {
            PageTurnMode.RIPPLE -> listOf(RippleOptions.counts, RippleOptions.speeds)
            PageTurnMode.MIST -> listOf(
                MistOptions.densities, MistOptions.speeds, MistOptions.layerCounts, MistOptions.drifts
            )
            PageTurnMode.INK -> InkSetting.entries.map { it.range }
            else -> emptyList()
        }
        val valid = values.size == ranges.size && values.indices.all { values[it] in ranges[it] }
        return SavedReaderTheme(
            id, name, settings, "fontScale" in map, "pageTurnMode" in map,
            if (valid) values else emptyList()
        )
    }
}
