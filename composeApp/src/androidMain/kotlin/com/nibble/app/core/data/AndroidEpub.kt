package com.nibble.app.core.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.nibble.app.R
import com.nibble.app.core.text.UiTextException
import com.nibble.app.core.text.textResource
import com.nibble.app.resources.*
import com.nibble.app.core.domain.Book
import com.nibble.app.core.domain.EpubParser
import com.nibble.app.core.domain.BookMetadataLabels
import java.io.BufferedInputStream
import java.io.File
import java.util.zip.ZipInputStream

object AndroidEpub {
    /** Extracted covers/illustrations live here, one subdirectory per imported book. */
    fun imagesDir(context: Context): File = File(context.filesDir, "book-images")

    /** The parsed book plus the untouched source bytes (kept for Drive upload). */
    class Imported(val book: Book, val rawBytes: ByteArray)

    fun read(context: Context, uri: Uri): Imported {
        val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw UiTextException(textResource(Res.string.error_import_open))
        val name = displayName(context, uri)?.substringBeforeLast('.') ?: context.getString(R.string.import_book_fallback)
        return Imported(parseBytes(context, raw, name), raw)
    }

    /** Parse an EPUB from raw bytes — shared by SAF import and Drive-sync downloads. */
    fun parseBytes(context: Context, raw: ByteArray, fallbackName: String = context.getString(R.string.import_book_fallback)): Book {
        val entries = HashMap<String, ByteArray>()
        ZipInputStream(BufferedInputStream(raw.inputStream())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) entries[entry.name] = zis.readBytes()
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val labels = BookMetadataLabels(
            unknownAuthor = context.getString(R.string.import_unknown_author),
            importedBy = { author -> context.getString(R.string.import_epub_by_author, author) },
            chapterTitle = { number -> context.getString(R.string.import_chapter_title, number) },
            shortTitle = { title -> context.getString(R.string.import_short_title, title) },
        )
        return EpubParser.parse(entries, fallbackName, labels) { relativeName, bytes ->
            runCatching {
                val f = File(imagesDir(context), relativeName)
                f.parentFile?.mkdirs()
                f.writeBytes(bytes)
                f.absolutePath
            }.getOrNull()
        }
    }

    private fun displayName(context: Context, uri: Uri): String? =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
}
