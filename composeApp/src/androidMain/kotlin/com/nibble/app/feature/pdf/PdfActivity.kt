package com.nibble.app.feature.pdf

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.FileProvider
import com.google.android.material.appbar.MaterialToolbar
import com.nibble.app.R
import java.io.File

/**
 * Full-screen native PDF viewer — Nibble's "open like Google Drive" surface. Hosts a
 * [NibblePdfViewerFragment] (rendered pages, pinch-zoom, in-document search, long-press
 * select/copy, and a Nibble "Define" action wired to the offline dictionary).
 *
 * Kept entirely separate from the Compose single-Activity app: the fragment's chrome is
 * built from Material Components and needs a Material3/AppCompat host, so this — and only
 * this — is an [AppCompatActivity]. [MainActivity] launches it by book id via [intent].
 *
 * API 28+ only (androidx.pdf's floor); [MainActivity] gates imports so a PDF book with
 * [com.nibble.app.core.domain.BookFormat.PDF] is never created on older devices.
 */
class PdfActivity : AppCompatActivity() {

    private var searchActive = false

    /** Accrued foreground reading time, resumed/paused with the Activity. */
    private var activeMillis = 0L
    private var resumedAtMillis = 0L

    /** Quotes "liked" from the selection menu this visit — "page\ttext" — handed back to
     *  the store on finish (the viewer can't reach it directly). */
    private val likedQuotes = ArrayList<String>()

    /** The book being read; exposed so the fragment can key its page prefs and likes. */
    val bookId: String get() = intent.getStringExtra(EXTRA_BOOK_ID).orEmpty()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Match the app's current day/night choice (incl. manual Light/Dark/Sunset), not
        // just the system setting, so the viewer never flips theme when you open a PDF.
        if (intent.hasExtra(EXTRA_DARK)) {
            delegate.localNightMode =
                if (intent.getBooleanExtra(EXTRA_DARK, false)) AppCompatDelegate.MODE_NIGHT_YES
                else AppCompatDelegate.MODE_NIGHT_NO
        }
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pdf)

        val bookId = intent.getStringExtra(EXTRA_BOOK_ID)
        val uri = bookId?.let { pdfUri(it) }
        if (uri == null) {
            Toast.makeText(this, R.string.pdf_open_failed, Toast.LENGTH_LONG).show()
            finish()
            return
        }

        val toolbar = findViewById<MaterialToolbar>(R.id.pdf_toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)   // back arrow
            title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        }

        // Retained across config changes by the fragment manager; only load the document the
        // first time so rotation doesn't reset the page or scroll position.
        if (savedInstanceState == null) {
            val fragment = NibblePdfViewerFragment()
            supportFragmentManager.beginTransaction()
                .replace(R.id.pdf_container, fragment, FRAGMENT_TAG)
                .commitNow()
            fragment.documentUri = uri
        }
    }

    override fun onResume() {
        super.onResume()
        resumedAtMillis = SystemClock.elapsedRealtime()
    }

    override fun onPause() {
        if (resumedAtMillis != 0L) {
            activeMillis += SystemClock.elapsedRealtime() - resumedAtMillis
            resumedAtMillis = 0L
        }
        super.onPause()
    }

    /** Called by the fragment when the reader likes a selected passage. */
    fun onLikeQuote(page: Int, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        likedQuotes.add("$page\t$trimmed")
    }

    /** Hand the visit's reading time and liked quotes back to [MainActivity]. Set here
     *  (not onStop) because back / home-up both route through finish(). */
    override fun finish() {
        val seconds = ((activeMillis + if (resumedAtMillis != 0L)
            SystemClock.elapsedRealtime() - resumedAtMillis else 0L) / 1000L).toInt()
        val data = Intent()
            .putExtra(RESULT_BOOK_ID, bookId)
            .putExtra(RESULT_SECONDS, seconds)
            .putStringArrayListExtra(RESULT_LIKES, likedQuotes)
        setResult(RESULT_OK, data)
        super.finish()
    }

    private fun currentFragment(): NibblePdfViewerFragment? =
        supportFragmentManager.findFragmentByTag(FRAGMENT_TAG) as? NibblePdfViewerFragment

    /** Content URI for the verbatim imported file (filesDir/epubs/<bookId>.epub). */
    private fun pdfUri(bookId: String): Uri? {
        val file = File(File(filesDir, "epubs"), "$bookId.epub")
        if (!file.exists() || file.length() == 0L) return null
        return runCatching {
            FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        }.getOrNull()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.pdf_viewer, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        android.R.id.home -> { finish(); true }
        R.id.action_search -> {
            // Toggle the fragment's built-in search bar (its PdfSearchView slides in).
            searchActive = !searchActive
            currentFragment()?.isTextSearchActive = searchActive
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    companion object {
        private const val EXTRA_BOOK_ID = "nibble.pdf.bookId"
        private const val EXTRA_TITLE = "nibble.pdf.title"
        private const val EXTRA_DARK = "nibble.pdf.dark"
        private const val FRAGMENT_TAG = "nibble-pdf"

        const val RESULT_BOOK_ID = "nibble.pdf.result.bookId"
        const val RESULT_SECONDS = "nibble.pdf.result.seconds"
        const val RESULT_LIKES = "nibble.pdf.result.likes"

        fun intent(context: Context, bookId: String, title: String?, dark: Boolean): Intent =
            Intent(context, PdfActivity::class.java)
                .putExtra(EXTRA_BOOK_ID, bookId)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_DARK, dark)
    }
}
