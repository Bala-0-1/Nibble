package com.nibble.app.core.domain

import kotlinx.serialization.Serializable

/** Why the reader left a location; labels are resolved by the UI, never stored as copy. */
@Serializable
enum class ReadingJumpReason { SEARCH_RESULT, SAVED_LINE, CHAPTER, HISTORY }

/** A prior canonical bookmark, independent of nibble boundaries and screen dimensions. */
@Serializable
data class ReadingHistoryEntry(
    val id: Long,
    val position: ReadingPosition,
    val mode: ReaderMode,
    val reason: ReadingJumpReason,
    val createdAt: Long,
)

/** Navigation history is local to this device, bounded and deduplicated by location/mode. */
object ReadingHistory {
    const val MAX_ENTRIES = 50

    fun remember(entries: List<ReadingHistoryEntry>, entry: ReadingHistoryEntry): List<ReadingHistoryEntry> =
        (entries.filterNot {
            it.position.bookId == entry.position.bookId &&
                it.position.spineIndex == entry.position.spineIndex &&
                it.position.charOffset == entry.position.charOffset && it.mode == entry.mode
        } + entry).takeLast(MAX_ENTRIES)
}
