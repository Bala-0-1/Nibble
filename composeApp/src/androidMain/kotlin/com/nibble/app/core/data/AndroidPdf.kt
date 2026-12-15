package com.nibble.app.core.data

import android.content.Context
import android.net.Uri
import com.nibble.app.R
import com.nibble.app.core.text.UiTextException
import com.nibble.app.core.text.textResource
import com.nibble.app.resources.*
import com.nibble.app.core.domain.Book
import com.nibble.app.core.domain.BookColors
import com.nibble.app.core.domain.BookIngest
import com.nibble.app.core.domain.BookSource
import com.nibble.app.core.domain.SpineItem
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlin.math.absoluteValue

/**
 * Import a PDF by extracting its embedded text layer and running it through the same
 * ingest → nibble pipeline as everything else. Android-only (PdfBox-Android). A scanned
 * PDF with no text layer can't be read here — it's rejected with a plain message, not OCR'd.
 */
object AndroidPdf {

    class NoTextException : UiTextException(textResource(Res.string.error_import_pdf_scanned))

    private val PALETTES = listOf(
        BookColors.slateImport,
        BookColors.warmImport,
        BookColors.dorian,
        BookColors.jekyll,
    )

    private var initialised = false
    private fun ensureInit(context: Context) {
        if (!initialised) { PDFBoxResourceLoader.init(context.applicationContext); initialised = true }
    }

    fun read(context: Context, uri: Uri): AndroidEpub.Imported {
        val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw UiTextException(textResource(Res.string.error_import_open))
        val fallback = displayName(context, uri)?.substringBeforeLast('.')
        return AndroidEpub.Imported(parseBytes(context, raw, fallback), raw)
    }

    /** Extract text from PDF bytes → Book. Shared by SAF import and Drive-sync downloads. */
    fun parseBytes(context: Context, raw: ByteArray, fallbackName: String? = null): Book {
        ensureInit(context)
        val (text, metaTitle) = PDDocument.load(raw).use { doc ->
            val stripper = PDFTextStripper().apply { sortByPosition = true }
            stripper.getText(doc) to doc.documentInformation?.title?.takeIf { it.isNotBlank() }
        }
        val clean = text.trim()
        if (clean.length < 200) {
            throw NoTextException()
        }

        // Deterministic title (so a re-parse on another device yields the same book id, for sync).
        val title = (metaTitle ?: fallbackName ?: firstLine(clean) ?: context.getString(R.string.import_pdf_label)).trim()
        val id = "import-" + title.hashCode().absoluteValue.toString(36)
        val spine = BookIngest.chapters(clean).ifEmpty { listOf(SpineItem(0, "", clean)) }
            .mapIndexed { i, ch -> ch.copy(index = i, title = ch.title.ifBlank { context.getString(R.string.import_section, i + 1) }) }
        val palette = PALETTES[title.hashCode().absoluteValue % PALETTES.size]
        return Book(
            id = id,
            title = title,
            shortTitle = if (title.length > 22) context.getString(R.string.import_short_title, title.take(20).trim()) else title,
            author = context.getString(R.string.import_pdf_label),
            source = BookSource.IMPORT,
            coverGround = palette.ground, coverAccent = palette.accent, onCover = palette.onCover,
            blurb = context.getString(R.string.import_pdf_label),
            spine = spine,
        )
    }

    private fun firstLine(text: String): String? =
        text.lineSequence().map { it.trim() }.firstOrNull { it.length in 3..60 }?.take(48)

    private fun displayName(context: Context, uri: Uri): String? =
        runCatching {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
}
