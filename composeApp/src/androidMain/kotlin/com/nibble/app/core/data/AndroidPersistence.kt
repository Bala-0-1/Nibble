package com.nibble.app.core.data

import android.content.Context
import com.nibble.app.core.data.db.nibbleDb
import com.nibble.app.core.domain.BookFormat
import com.nibble.app.widget.refreshNibbleWidget
import java.io.File

/**
 * Room-backed persistence plus the two Android-only side files: the widget snapshot
 * (read by Glance without touching the DB) and extracted book images. The old
 * nibble_state.json is migrated into the DB on first load, then kept as .bak.
 */
class AndroidPersistence(private val context: Context) : RoomPersistence(
    db = nibbleDb(context),
    legacyJson = {
        File(context.filesDir, "nibble_state.json").takeIf { it.exists() }?.readText()
    },
    archiveLegacy = {
        val legacy = File(context.filesDir, "nibble_state.json")
        legacy.renameTo(File(context.filesDir, "nibble_state.json.bak"))
    },
) {
    private val widgetFile = File(context.filesDir, "nibble_widget.json")

    /** Written after the mimetype backfill runs, so it never scans files again. */
    private val pdfBackfillMarker = File(context.filesDir, "pdf_format_backfill.done")

    override suspend fun load(): PersistedState? {
        val state = super.load() ?: return null
        if (pdfBackfillMarker.exists()) return state
        // One-time pass: promote pre-viewer TEXT rows whose file is really a PDF.
        val promoted = runCatching { backfillPdfFormats { epubFile(it).isPdf() } }.getOrDefault(emptySet())
        runCatching { pdfBackfillMarker.writeText("1") }   // mark done even on read error — don't rescan each launch
        return if (promoted.isEmpty()) state
        else state.copy(importedBooks = state.importedBooks.map {
            if (it.id in promoted) it.copy(format = BookFormat.PDF) else it
        })
    }

    /** The original file's true mimetype: PDFs start with the "%PDF-" signature. */
    private fun File.isPdf(): Boolean = runCatching {
        if (!exists() || length() < HEADER) return false
        inputStream().use { s ->
            val head = ByteArray(HEADER)
            if (s.read(head) < HEADER) return false
            head.contentEquals(PDF_MAGIC)
        }
    }.getOrDefault(false)

    override fun saveWidget(json: String) {
        runCatching {
            val tmp = File(widgetFile.parentFile, "nibble_widget.tmp")
            tmp.writeText(json)
            tmp.renameTo(widgetFile)
            refreshNibbleWidget(context)
        }
    }

    override fun deleteBookImages(bookId: String) {
        // bookId is app-generated ("import-<hash36>"), never raw user input.
        runCatching { File(AndroidEpub.imagesDir(context), bookId).deleteRecursively() }
    }

    // ---- original EPUB copies (uploaded verbatim by Drive sync) ----

    private fun epubFile(bookId: String) = File(File(context.filesDir, "epubs"), "$bookId.epub")

    override fun saveEpubCopy(bookId: String, bytes: ByteArray) {
        runCatching {
            val f = epubFile(bookId)
            f.parentFile?.mkdirs()
            f.writeBytes(bytes)
        }
    }

    override fun loadEpubCopy(bookId: String): ByteArray? =
        runCatching { epubFile(bookId).takeIf { it.exists() }?.readBytes() }.getOrNull()

    override fun deleteEpubCopy(bookId: String) {
        runCatching { epubFile(bookId).delete() }
    }

    private companion object {
        /** "%PDF-" — the PDF file signature (ISO 32000), checked at offset 0. */
        val PDF_MAGIC = byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x2D)
        const val HEADER = 5
    }
}
