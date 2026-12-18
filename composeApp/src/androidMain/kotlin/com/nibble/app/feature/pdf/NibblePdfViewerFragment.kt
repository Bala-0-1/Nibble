package com.nibble.app.feature.pdf

import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfDocument
import androidx.pdf.selection.ContextMenuComponent
import androidx.pdf.selection.SelectionMenuComponent
import androidx.pdf.selection.SelectionMenuSession
import androidx.pdf.selection.model.TextSelection
import androidx.pdf.view.PdfView
import androidx.pdf.viewer.fragment.PdfViewerFragment
import com.nibble.app.R
import com.nibble.app.core.dict.AndroidDictionary
import com.nibble.app.core.dict.Dictionary
import com.nibble.app.core.dict.WordEntry
import com.nibble.app.core.dict.normalizeWord
import kotlinx.coroutines.launch

/**
 * The Drive-like PDF reader plus one Nibble-specific touch: a "Define" item on the
 * long-press selection menu that looks the selected word up in the bundled offline
 * dictionary — tap-a-word translation, right on the page. Everything else (page render,
 * zoom, search, copy) is the stock [PdfViewerFragment].
 */
@OptIn(ExperimentalPdfApi::class)
class NibblePdfViewerFragment : PdfViewerFragment() {

    private val dictionary: Dictionary by lazy { AndroidDictionary(requireContext().applicationContext) }

    /** Kept so onPause can read the current page and onLoadDocumentSuccess can restore it. */
    private var pdfViewRef: PdfView? = null

    private val bookId: String get() = (activity as? PdfActivity)?.bookId.orEmpty()

    override fun onPdfViewCreated(pdfView: PdfView) {
        super.onPdfViewCreated(pdfView)
        pdfViewRef = pdfView
        // Append "Define" + "Like" to whatever the stock selection menu offers (Copy, etc.).
        pdfView.addSelectionMenuItemPreparer(object : PdfView.SelectionMenuItemPreparer {
            override fun onPrepareSelectionMenuItems(items: MutableList<ContextMenuComponent>) {
                val define: (SelectionMenuSession) -> Unit = { session -> onDefine(pdfView, session) }
                val like: (SelectionMenuSession) -> Unit = { session -> onLike(pdfView, session) }
                items.add(SelectionMenuComponent(DEFINE_KEY, getString(R.string.pdf_define), getString(R.string.pdf_define), define))
                items.add(SelectionMenuComponent(LIKE_KEY, getString(R.string.pdf_like), getString(R.string.pdf_like), like))
            }
        })
    }

    /** Restore the page we left on (saved by [PdfPrefs] in onPause). Posted so the view is
     *  laid out before scrolling; clamped to the document in case pages changed. */
    override fun onLoadDocumentSuccess(document: PdfDocument) {
        super.onLoadDocumentSuccess(document)
        val pageCount = runCatching { document.pageCount }.getOrDefault(0)
        if (pageCount <= 0) return
        val page = PdfPrefs.lastPage(requireContext(), bookId).coerceIn(0, pageCount - 1)
        if (page <= 0) return
        val view = pdfViewRef ?: return
        view.post { runCatching { view.scrollToPage(page) } }
    }

    override fun onPause() {
        pdfViewRef?.let { v ->
            runCatching { PdfPrefs.savePage(requireContext(), bookId, v.firstVisiblePage) }
        }
        super.onPause()
    }

    override fun onDestroyView() {
        pdfViewRef = null
        super.onDestroyView()
    }

    /** "Like" the selected passage — hand it to [PdfActivity], which saves it on close. */
    private fun onLike(pdfView: PdfView, session: SelectionMenuSession) {
        val text = (pdfView.currentSelection as? TextSelection)?.text?.toString()?.trim()
        session.close()
        if (text.isNullOrBlank()) return
        (activity as? PdfActivity)?.onLikeQuote(pdfView.firstVisiblePage, text)
        context?.let { Toast.makeText(it, R.string.pdf_liked, Toast.LENGTH_SHORT).show() }
    }

    private fun onDefine(pdfView: PdfView, session: SelectionMenuSession) {
        val selected = (pdfView.currentSelection as? TextSelection)?.text?.toString()
        session.close()   // dismiss the selection menu regardless
        // Tap-a-word: if a phrase was selected, define its first token.
        val word = selected
            ?.trim()
            ?.split(WHITESPACE)
            ?.firstOrNull { it.isNotBlank() }
            ?: return
        val normalized = normalizeWord(word)
        if (normalized.isBlank()) return

        viewLifecycleOwner.lifecycleScope.launch {
            val entry = runCatching { dictionary.define(normalized) }.getOrNull()
            if (!isAdded) return@launch
            showDefinition(normalized, entry)
        }
    }

    private fun showDefinition(word: String, entry: WordEntry?) {
        val ctx = context ?: return
        val builder = AlertDialog.Builder(ctx)
            .setPositiveButton(R.string.pdf_define_dismiss, null)
        if (entry == null || entry.senses.isEmpty()) {
            builder.setMessage(getString(R.string.pdf_define_not_found, word))
        } else {
            builder.setTitle(entry.word)
            builder.setMessage(
                entry.senses.take(6).joinToString("\n\n") { sense ->
                    val head = if (sense.pos.isBlank()) sense.definition else "(${sense.pos}) ${sense.definition}"
                    val example = sense.example?.takeIf { it.isNotBlank() }?.let { "\n“$it”" }.orEmpty()
                    head + example
                }
            )
        }
        builder.show()
    }

    private companion object {
        const val DEFINE_KEY = "nibble.pdf.define"
        const val LIKE_KEY = "nibble.pdf.like"
        val WHITESPACE = Regex("\\s+")
    }
}
