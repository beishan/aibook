package com.aibook.android.core.reader

object ReaderChapterSelection {
    fun selectInitialIndex(
        chapters: List<ReaderChapter>,
        preferredHref: String?,
        preferredIndex: Int? = null,
        preferredTitle: String? = null,
        contentPending: Boolean = false
    ): Int {
        // 分章加载时目录只有元数据，正文为空不能用于判断章节是否可读。
        fun ReaderChapter.available() = contentPending || isReadable()

        if (!preferredHref.isNullOrBlank()) {
            val match = chapters.indexOfFirst { it.href == preferredHref && it.available() }
            if (match >= 0) return match
        }
        if (preferredIndex != null && chapters.getOrNull(preferredIndex)?.available() == true) {
            return preferredIndex
        }
        if (!preferredTitle.isNullOrBlank()) {
            val title = preferredTitle.trim()
            chapters.indices.singleOrNull {
                chapters[it].title.trim() == title && chapters[it].available()
            }?.let { return it }
        }

        return chapters.indexOfFirst { it.available() }
            .takeIf { it >= 0 }
            ?: 0
    }

    private fun ReaderChapter.isReadable(): Boolean {
        return content.isNotBlank() || !imageUri.isNullOrBlank()
    }
}
