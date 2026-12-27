package com.aibook.android.core.model

enum class ReadingMotion(val label: String) {
    STILL("静止"), RAIN("细雨"), FOG("流雾"), LEAVES("落叶"),
    SNOW("飘雪"), FIREFLIES("流萤"), PETALS("花瓣")
}

enum class ReadingScene(
    val label: String,
    val theme: ReaderTheme,
    val motion: ReadingMotion,
    val strength: Int,
    val paper: Int,
    val ink: Int
) {
    JIANGNAN("雨落江南", ReaderTheme.GREEN, ReadingMotion.RAIN, 45, 0xE6EEE6, 0x223B33),
    MOON("月下流萤", ReaderTheme.DARK, ReadingMotion.FIREFLIES, 64, 0x142933, 0xDEE4D9),
    AUTUMN("枫晚山亭", ReaderTheme.PAPER, ReadingMotion.LEAVES, 42, 0xF8EEDB, 0x412C21),
    CLOUDS("云深不知处", ReaderTheme.LIGHT, ReadingMotion.FOG, 56, 0xEDF1ED, 0x26383A),
    WINTER("寒江独钓", ReaderTheme.LIGHT, ReadingMotion.SNOW, 62, 0xEAF0F5, 0x283949),
    SPRING("桃花渡", ReaderTheme.PAPER, ReadingMotion.PETALS, 48, 0xFBEFE8, 0x432C32);

    fun backdrop() = ReadingBackdrop(
        scene = this,
        motion = motion,
        strength = strength,
        opacity = if (this == MOON) 98 else 83
    )
}

data class ReadingBackdrop(
    val scene: ReadingScene? = null,
    val motion: ReadingMotion = ReadingMotion.STILL,
    val strength: Int = 45,
    val speed: Int = 0,
    val playing: Boolean = true,
    val protectText: Boolean = true,
    val opacity: Int = 83,
    val paper: Int? = null,
    val ink: Int? = null,
    // Opaque reference only. A document URI never leaves the Android device.
    val photoId: String? = null,
    val touchEnabled: Boolean = true,
    val touchStrength: Int = 1
) {
    fun withTouchFrom(other: ReadingBackdrop) = copy(
        touchEnabled = other.touchEnabled,
        touchStrength = other.touchStrength
    )

    val animated get() = playing && motion != ReadingMotion.STILL && strength > 0
}
