package com.nibble.app.core.data

import android.content.Context
import com.nibble.app.core.data.db.nibbleDb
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
}
