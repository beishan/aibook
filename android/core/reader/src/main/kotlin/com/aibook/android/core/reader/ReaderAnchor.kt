package com.aibook.android.core.reader

/** 旧版 Room 的非负偏移字段保存像素。第 30 位标记段落内 UTF-16 字符位置。 */
object ReaderAnchor {
    private const val CHARACTER = 1 shl 30

    fun character(index: Int): Int = CHARACTER or index.coerceIn(0, CHARACTER - 1)
    fun index(offset: Int): Int? = if (offset >= CHARACTER) offset - CHARACTER else null
    fun pixels(offset: Int): Int = if (offset in 0 until CHARACTER) offset else 0

    fun chapter(chapters: List<ReaderChapter>, href: String?, index: Int?): Int? {
        if (!href.isNullOrBlank()) {
            val found = chapters.indexOfFirst { it.href == href }
            if (found >= 0) return found
        }
        return index?.takeIf { it in chapters.indices }
    }
}
