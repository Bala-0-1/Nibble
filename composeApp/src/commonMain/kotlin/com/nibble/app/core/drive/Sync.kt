package com.nibble.app.core.drive

import com.nibble.app.core.domain.ReadingPosition
import com.nibble.app.core.domain.SavedLine
import com.nibble.app.core.domain.Session
import com.nibble.app.core.text.UiText
import kotlinx.serialization.Serializable

/**
 * What crosses devices: the mutable reading state. Books travel separately as their
 * original EPUBs (catalog books re-ingest locally; segmentation is deterministic, so
 * identical bytes yield identical nibble boundaries — charOffsets stay valid everywhere).
 */
@Serializable
data class SyncSnapshot(
    val version: Int = 1,
    val positions: Map<String, ReadingPosition> = emptyMap(),
    val sessions: List<Session> = emptyList(),
    val savedLines: List<SavedLine> = emptyList(),
    val finishedBookIds: Set<String> = emptySet(),
)

/** Progress a sync emits, so the platform can surface it (notifications) and the UI can react. */
sealed interface SyncEvent {
    data object Started : SyncEvent
    data class Uploading(val title: String) : SyncEvent
    data class Downloading(val title: String) : SyncEvent
    data class Finished(val uploaded: Int, val downloaded: Int, val lines: Int) : SyncEvent
    data class Failed(val message: UiText) : SyncEvent
}

object SyncMerge {

    const val FILE_NAME = "sync.json"
    fun epubName(bookId: String) = "epub-$bookId.epub"
    fun isEpubName(name: String) = name.startsWith("epub-") && name.endsWith(".epub")
    fun bookIdOf(epubName: String) = epubName.removePrefix("epub-").removeSuffix(".epub")

    /**
     * Pure last-writer/union merge:
     *  - positions: per book, newest `updatedAt` wins (§7 — same rule as audio handoff)
     *  - sessions: union; device-local ids collide, so identity is (startedAt, bookId)
     *  - saved lines: union by the line's identity (book, chapter, start offset)
     *  - finished books: a book finished anywhere is finished everywhere
     * Deletions don't propagate in v1 — a line deleted on one device may return. Honest
     * trade for not keeping tombstones.
     */
    fun merge(local: SyncSnapshot, remote: SyncSnapshot): SyncSnapshot {
        val positions = (local.positions.keys + remote.positions.keys).associateWith { id ->
            val l = local.positions[id]
            val r = remote.positions[id]
            when {
                l == null -> r!!
                r == null -> l
                l.updatedAt >= r.updatedAt -> l
                else -> r
            }
        }
        val sessions = (local.sessions + remote.sessions)
            .distinctBy { it.startedAt to it.bookId }
            .sortedBy { it.startedAt }
        val savedLines = (local.savedLines + remote.savedLines)
            .distinctBy { Triple(it.bookId, it.spineIndex, it.startChar) }
            .sortedBy { it.savedAt }
        return SyncSnapshot(
            positions = positions,
            sessions = sessions,
            savedLines = savedLines,
            finishedBookIds = local.finishedBookIds + remote.finishedBookIds,
        )
    }
}
