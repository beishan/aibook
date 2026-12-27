package com.aibook.android.feature.reader

import com.aibook.android.core.reader.ReaderAnchor

internal data class PageFragment(val line: Int, val text: String, val offset: Int, val start: Int)

internal data class ReaderPageContent(
    val chapterIndex: Int,
    val title: String?,
    val fragments: List<PageFragment>,
    val imageUri: String?
) {
    val startLineIndex = fragments.firstOrNull()?.line ?: 0
    val endLineIndex = fragments.lastOrNull()?.line ?: 0
    val offset = fragments.firstOrNull()?.offset ?: 0
    val anchor = fragments.firstOrNull()?.let { ReaderAnchor.character(it.start) } ?: 0
    val key = "page_${chapterIndex}_${startLineIndex}_${offset}_${fragments.isEmpty()}"
}

internal fun List<ReaderPageContent>.findPage(chapter: Int, line: Int, offset: Int): Int {
    val first = indexOfFirst { it.chapterIndex == chapter }
    if (line == 0 && offset == 0) return first
    val character = ReaderAnchor.index(offset)
    return indexOfLast { page ->
        page.chapterIndex == chapter && page.fragments.any {
            it.line == line && if (character != null) it.start <= character else it.offset <= offset
        }
    }.takeIf { it >= 0 } ?: first
}

internal data class MeasuredLine(val end: Int, val bottom: Int)

internal fun paginateChapter(
    chapter: Int,
    title: String,
    image: String?,
    paragraphs: List<String>,
    height: Int,
    gap: Int,
    titleHeight: Int,
    measure: (String) -> List<MeasuredLine>
): List<ReaderPageContent> {
    val pages = mutableListOf<ReaderPageContent>()
    var heading: String? = title
    var used = titleHeight
    val fragments = mutableListOf<PageFragment>()

    fun flush() {
        if (heading == null && fragments.isEmpty()) return
        pages += ReaderPageContent(chapter, heading, fragments.toList(), image.takeIf { heading != null })
        fragments.clear()
        heading = null
        used = 0
    }

    if (image != null) flush()
    paragraphs.forEachIndexed { index, text ->
        val lines = measure(text)
        var start = 0
        var offset = 0
        var row = 0
        while (row < lines.size) {
            if (used > 0 && used + gap + lines[row].bottom - offset > height) flush()
            if (used > 0) used += gap
            var last = row
            while (last < lines.lastIndex && used + lines[last + 1].bottom - offset <= height) {
                last++
            }
            val end = lines[last].end
            fragments += PageFragment(index, text.substring(start, end), offset, start)
            used += lines[last].bottom - offset
            offset = lines[last].bottom
            start = end
            row = last + 1
            if (row < lines.size) flush()
        }
    }
    flush()
    return pages
}
