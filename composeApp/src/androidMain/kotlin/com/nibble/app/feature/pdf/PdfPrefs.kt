package com.nibble.app.feature.pdf

import android.content.Context

/**
 * Durable last-viewed page per PDF book. The native viewer runs in its own Activity with
 * no access to [com.nibble.app.core.data.NibbleStore], and a page index doesn't map onto
 * the charOffset-based [com.nibble.app.core.domain.ReadingPosition] (a PDF book has no text
 * layer), so the resume point lives here. Written in the fragment's onPause — survives a
 * process kill, so reopening always lands on the page you left.
 */
internal object PdfPrefs {
    private const val FILE = "nibble_pdf_pages"

    fun savePage(context: Context, bookId: String, page: Int) {
        if (bookId.isEmpty() || page < 0) return
        runCatching {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .edit().putInt(bookId, page).apply()
        }
    }

    fun lastPage(context: Context, bookId: String): Int =
        runCatching {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt(bookId, 0)
        }.getOrDefault(0)
}
