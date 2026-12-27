package com.aibook.android.core.network.api.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class StructuredSearchHit(val chapterId: Long, val lineIndex: Int)

@Serializable
data class StructuredSearchResult(val matches: List<StructuredSearchHit>, val truncated: Boolean)

@Serializable
data class ReaderTimeEntry(val version: Long?, val seconds: Long, val session: String)

@Serializable
data class ReaderSnapshot(
    val versions: List<BookVersionDTO> = emptyList(),
    val title: String? = null,
    val progress: Map<Long, ReadingProgressDTO> = emptyMap(),
    val bookmarks: List<BookmarkDTO> = emptyList(),
    val highlights: List<HighlightDTO> = emptyList(),
    val deletedBookmarks: Set<Long> = emptySet(),
    val deletedHighlights: Set<Long> = emptySet(),
    val cancelledMarks: Set<String> = emptySet(),
    val cancelledNotes: Set<String> = emptySet(),
    val times: List<ReaderTimeEntry> = emptyList()
) {
    val pending: Boolean get() = cancelledMarks.isNotEmpty() || cancelledNotes.isNotEmpty() ||
        times.isNotEmpty() || deletedBookmarks.isNotEmpty() ||
        deletedHighlights.isNotEmpty() || bookmarks.any { it.id < 0 } || highlights.any { it.id < 0 }

    fun belongsTo(storedVersion: Long?, version: Long): Boolean {
        val primary = versions.firstOrNull { it.primaryVersion }?.id ?: versions.singleOrNull()?.id
        return (storedVersion ?: primary) == version
    }

    fun encode(): String = codec.encodeToString(this)

    companion object {
        private val codec = Json { ignoreUnknownKeys = true }

        fun decode(text: String): ReaderSnapshot = codec.decodeFromString(text)
    }
}
