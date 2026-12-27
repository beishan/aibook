package com.aibook.android.core.data.prefs

enum class InkSetting(val key: String, val range: IntProgression, val initial: Int) {
    STYLE("style", 0..2, 0),
    DENSITY("density", 10..100 step 5, 70),
    SPEED("speed", 50..150 step 25, 100),
    EDGE("edge", 0..2, 2),
    SPLATTER("splatter", 0..3, 2),
    COLOR("color", 0..4, 0)
}

enum class InkStyle { DROP, SPLASH, BRUSH }

data class InkOptions(private val values: Map<InkSetting, Int> = emptyMap()) {
    operator fun get(field: InkSetting): Int =
        values[field]?.takeIf { it in field.range } ?: field.initial

    val style get() = InkStyle.entries[this[InkSetting.STYLE]]
    val turnMillis get() = 180000 / this[InkSetting.SPEED]
    val releaseMillis get() = 100000 / this[InkSetting.SPEED]
}
