package com.aibook.android.core.data.prefs

import com.aibook.android.core.model.ReaderLayout
import com.aibook.android.core.model.ReadingBackdrop
import com.aibook.android.core.model.ContentsSummary
import com.aibook.android.core.model.PageTurnMode
import com.aibook.android.core.model.ParagraphSpacing
import com.aibook.android.core.model.ReaderContentsStyle
import com.aibook.android.core.model.ReaderAutoScrollSpeed
import com.aibook.android.core.model.ReaderFontType
import com.aibook.android.core.model.ReaderImportedFont
import com.aibook.android.core.model.ReaderOrientationMode
import com.aibook.android.core.model.ReaderTheme
import com.aibook.android.core.model.TextAlignment
import com.aibook.android.core.model.ReaderSettings

internal object BookReaderOptions {
    fun layoutOptions(layout: ReaderLayout) = mapOf(
        "tracking" to layout.tracking.toString(),
        "horizontalMargin" to layout.horizontal.toString(),
        "verticalMargin" to layout.vertical.toString(),
        "indentOther" to layout.indentOther.toString(),
        "contentsSummary" to layout.summary.name
    )

    fun encode(settings: ReaderSettings): Map<String, String> = mapOf(
        "fontScale" to settings.fontScale.toString(),
        "fontType" to settings.fontType.name,
        "customFontName" to settings.customFontName.orEmpty().take(128),
        "lineHeight" to settings.lineHeight.toString(),
        "theme" to settings.theme.name,
        "paragraphSpacing" to settings.paragraphSpacing.name,
        "textAlignment" to settings.textAlignment.name,
        "pageTurnMode" to settings.pageTurnMode.name,
        "autoBrightness" to settings.autoBrightness.toString(),
        "brightness" to settings.brightness.toString(),
        "orientationMode" to settings.orientationMode.name,
        "autoPageIntervalSeconds" to settings.autoPageIntervalSeconds.toString(),
        "autoScrollSpeed" to settings.autoScrollSpeed.name,
        "screenAlwaysOn" to settings.screenAlwaysOn.toString(),
        "compressTxtBlankLines" to settings.compressTxtBlankLines.toString(),
        "mergeTxtShortLines" to settings.mergeTxtShortLines.toString(),
        "indentTxtParagraphs" to settings.indentTxtParagraphs.toString(),
        "contentsStyle" to settings.contentsStyle.name,
        "showContentsProgress" to settings.showContentsProgress.toString()
    ) + layoutOptions(settings.layout) + if (settings.backdrop == ReadingBackdrop()) {
        emptyMap()
    } else {
        mapOf("backdrop" to ThemeCodec.pack(settings.backdrop))
    }

    fun decode(values: Map<String, String>, fonts: List<ReaderImportedFont>): ReaderSettings? = with(values) {
        if (isEmpty()) return null
        val defaults = ReaderSettings()
        val font = fonts.firstOrNull { it.name == this["customFontName"] }
        val fontType = ReaderFontType.entries.firstOrNull {
            it.name == this["fontType"] && (it != ReaderFontType.CUSTOM || font != null)
        }
        fun bounded(key: String, min: Float, max: Float) =
            this[key]?.toFloatOrNull()?.takeIf { it.isFinite() }?.coerceIn(min, max)

        ReaderSettings(
            backdrop = ThemeCodec.unpack(this["backdrop"]),
            layout = ReaderLayout(
                tracking = this["tracking"]?.toIntOrNull()?.coerceIn(0, 2) ?: 0,
                horizontal = this["horizontalMargin"]?.toIntOrNull()?.coerceIn(0, 2) ?: 1,
                vertical = this["verticalMargin"]?.toIntOrNull()?.coerceIn(0, 2) ?: 1,
                indentOther = this["indentOther"]?.toBooleanStrictOrNull() ?: false,
                summary = ContentsSummary.entries.firstOrNull { it.name == this["contentsSummary"] }
                    ?: ContentsSummary.ALL
            ),
            fontScale = bounded("fontScale", 0.5f, 2f) ?: defaults.fontScale,
            fontType = fontType ?: defaults.fontType,
            customFontName = font?.name,
            customFontPath = font?.path,
            lineHeight = bounded("lineHeight", 0.6f, 3f) ?: defaults.lineHeight,
            theme = ReaderTheme.entries.firstOrNull { it.name == this["theme"] } ?: defaults.theme,
            paragraphSpacing = ParagraphSpacing.entries.firstOrNull { it.name == this["paragraphSpacing"] } ?: defaults.paragraphSpacing,
            textAlignment = TextAlignment.entries.firstOrNull { it.name == this["textAlignment"] } ?: defaults.textAlignment,
            pageTurnMode = PageTurnMode.entries.firstOrNull { it.name == this["pageTurnMode"] } ?: defaults.pageTurnMode,
            autoBrightness = this["autoBrightness"]?.toBooleanStrictOrNull() ?: defaults.autoBrightness,
            brightness = bounded("brightness", 0.1f, 1f) ?: defaults.brightness,
            orientationMode = ReaderOrientationMode.entries.firstOrNull { it.name == this["orientationMode"] } ?: defaults.orientationMode,
            autoPageIntervalSeconds = this["autoPageIntervalSeconds"]?.toIntOrNull()?.coerceIn(3, 30) ?: defaults.autoPageIntervalSeconds,
            autoScrollSpeed = ReaderAutoScrollSpeed.entries.firstOrNull { it.name == this["autoScrollSpeed"] } ?: defaults.autoScrollSpeed,
            screenAlwaysOn = this["screenAlwaysOn"]?.toBooleanStrictOrNull() ?: defaults.screenAlwaysOn,
            compressTxtBlankLines = this["compressTxtBlankLines"]?.toBooleanStrictOrNull() ?: defaults.compressTxtBlankLines,
            mergeTxtShortLines = this["mergeTxtShortLines"]?.toBooleanStrictOrNull() ?: defaults.mergeTxtShortLines,
            indentTxtParagraphs = this["indentTxtParagraphs"]?.toBooleanStrictOrNull() ?: defaults.indentTxtParagraphs,
            contentsStyle = ReaderContentsStyle.entries.firstOrNull { it.name == this["contentsStyle"] } ?: defaults.contentsStyle,
            showContentsProgress = this["showContentsProgress"]?.toBooleanStrictOrNull() ?: defaults.showContentsProgress
        )
    }
}
