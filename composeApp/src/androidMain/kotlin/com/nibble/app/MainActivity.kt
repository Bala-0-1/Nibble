package com.nibble.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.lifecycle.lifecycleScope
import com.nibble.app.core.text.resolveText
import com.nibble.app.core.text.UiTextException
import com.nibble.app.core.text.asUiText
import com.nibble.app.core.text.textResource
import com.nibble.app.resources.*
import kotlinx.coroutines.launch
import com.nibble.app.core.audio.AndroidNarrator
import com.nibble.app.core.data.AndroidEpub
import com.nibble.app.core.data.AndroidPdf
import com.nibble.app.core.data.AndroidPersistence
import com.nibble.app.core.data.Event
import com.nibble.app.core.data.Notifier
import com.nibble.app.core.data.StreakWorker
import com.nibble.app.core.data.dripSnapshot
import com.nibble.app.core.domain.EpubParser
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private lateinit var narrator: AndroidNarrator
    private val persistence by lazy { AndroidPersistence(this) }
    private var handle: AppHandle? = null
    private var pendingDeepLink: Uri? = null

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importUri(uri)
    }
    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) postDripNow()
    }
    // The native PDF viewer (separate Activity) hands back reading time + liked quotes on
    // close; fold them into the store so PDFs feed stats and saved lines like EPUBs do.
    private val pdfViewer = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data ?: return@registerForActivityResult
        val store = handle?.store ?: return@registerForActivityResult
        val bookId = data.getStringExtra(com.nibble.app.feature.pdf.PdfActivity.RESULT_BOOK_ID) ?: return@registerForActivityResult
        val seconds = data.getIntExtra(com.nibble.app.feature.pdf.PdfActivity.RESULT_SECONDS, 0)
        if (seconds > 0) store.onEvent(Event.RecordPdfSession(bookId, seconds))
        data.getStringArrayListExtra(com.nibble.app.feature.pdf.PdfActivity.RESULT_LIKES)?.forEach { entry ->
            val tab = entry.indexOf('\t')
            if (tab > 0) {
                val page = entry.substring(0, tab).toIntOrNull() ?: 0
                store.onEvent(Event.SavePdfQuote(bookId, page, entry.substring(tab + 1)))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        narrator = AndroidNarrator(this)
        Notifier.ensureChannel(this)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        scheduleStreakWork()
        captureDeepLink(intent)
        setContent {
            App(
                narrator = narrator,
                persistence = persistence,
                onImportEpub = { picker.launch(arrayOf("application/epub+zip", "application/pdf", "application/octet-stream", "*/*")) },
                onPostDrip = { drip() },
                onShareText = { text ->
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    startActivity(Intent.createChooser(send, null))
                },
                onOpenUrl = { url ->
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                },
                epubFromBytes = { bytes ->
                    // A synced file can be an EPUB or a PDF; dispatch on the magic bytes. On
                    // API 28+ a PDF becomes a visual book (native viewer); older devices keep
                    // the text-extraction path so nothing is dropped. Mirrors importUri().
                    when {
                        isPdf(bytes) && supportsPdfViewer() -> AndroidPdf.parseVisualBytes(applicationContext, bytes)
                        isPdf(bytes) -> AndroidPdf.parseBytes(applicationContext, bytes)
                        else -> AndroidEpub.parseBytes(applicationContext, bytes)
                    }
                },
                onOpenPdf = { bookId -> openPdf(bookId) },
                onSyncEvent = { event -> showSync(event) },
                dictionary = com.nibble.app.core.dict.AndroidDictionary(applicationContext),
                onReaderActive = { active ->
                    // A book outlasts the screen timeout; release the hold the moment we leave.
                    if (active) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                },
                reduceMotion = reduceMotion(),
                onReady = { handle = it; applyDeepLink() },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureDeepLink(intent)
        applyDeepLink()
    }

    // ---- deep links (§5) ----

    private fun captureDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (intent.action != Intent.ACTION_VIEW) return
        // nibble://… (notifications/widget) and com.nibble.app:/oauth2redirect (Drive OAuth).
        if (data.scheme == "nibble" || data.scheme == "com.nibble.app") pendingDeepLink = data
    }

    private fun applyDeepLink() {
        val store = handle?.store ?: return
        val uri = pendingDeepLink ?: return
        pendingDeepLink = null
        when {
            uri.scheme == "com.nibble.app" && uri.path?.startsWith("/oauth2redirect") == true ->
                store.onEvent(Event.DriveAuthCode(uri.getQueryParameter("code")))
            uri.host == "read" -> uri.pathSegments.firstOrNull()?.let { bookId ->
                store.onEvent(Event.OpenReader(bookId))
                if (uri.getQueryParameter("mode") == "audio") store.onEvent(Event.HandoffToAudio)
            }
        }
    }

    // ---- notifications (§9) ----

    private fun drip() {
        if (Notifier.hasPermission(this)) postDripNow()
        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun postDripNow() {
        val snap = handle?.store?.state?.value?.dripSnapshot() ?: return
        lifecycleScope.launch { Notifier.postDrip(applicationContext, snap) }
    }

    // ---- sync progress → one updating notification ----

    private fun showSync(event: com.nibble.app.core.drive.SyncEvent) {
        when (event) {
            // Routine background syncs (a saved line, progress) should back up SILENTLY —
            // we only raise a notification once an actual book starts moving. So Started
            // just secures permission for the ones that will.
            com.nibble.app.core.drive.SyncEvent.Started -> {
                if (!Notifier.hasPermission(this) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            is com.nibble.app.core.drive.SyncEvent.Uploading ->
                Notifier.postSync(applicationContext, getString(R.string.sync_backing_up), getString(R.string.sync_uploading, event.title), ongoing = true)
            is com.nibble.app.core.drive.SyncEvent.Downloading ->
                Notifier.postSync(applicationContext, getString(R.string.sync_restoring), getString(R.string.sync_downloading, event.title), ongoing = true)
            is com.nibble.app.core.drive.SyncEvent.Finished -> {
                // Nothing transferred → stay quiet (and clear any lingering ongoing bar).
                if (event.uploaded == 0 && event.downloaded == 0) {
                    Notifier.postSync(applicationContext, "", null, ongoing = false)
                } else {
                    val parts = buildList {
                        if (event.uploaded > 0) add(getString(R.string.sync_uploaded_count, event.uploaded))
                        if (event.downloaded > 0) add(getString(R.string.sync_downloaded_count, event.downloaded))
                    }
                    Notifier.postSync(
                        applicationContext,
                        getString(R.string.sync_finished),
                        getString(
                            R.string.sync_summary,
                            parts.joinToString(getString(R.string.sync_separator)),
                            resources.getQuantityString(R.plurals.sync_lines_kept, event.lines, event.lines),
                        ),
                        ongoing = false,
                    )
                }
            }
            is com.nibble.app.core.drive.SyncEvent.Failed -> lifecycleScope.launch {
                Notifier.postSync(applicationContext, getString(R.string.sync_failed), event.message.resolveText(), ongoing = false)
            }
        }
    }

    private fun reduceMotion(): Boolean = runCatching {
        android.provider.Settings.Global.getFloat(
            contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        ) == 0f
    }.getOrDefault(false)

    private fun scheduleStreakWork() {
        val request = PeriodicWorkRequestBuilder<StreakWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(this)
            .enqueueUniquePeriodicWork("nibble-streak", ExistingPeriodicWorkPolicy.KEEP, request)
    }

    // ---- import (§10) ----

    private fun importUri(uri: Uri) {
        val store = handle?.store ?: return
        Thread {
            try {
                // Read once, then route by content: PDF ("%PDF") vs EPUB/zip.
                val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw UiTextException(textResource(Res.string.error_import_open))
                val name = runCatching {
                    contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }
                }.getOrNull()?.substringBeforeLast('.')
                val book = when {
                    // Drive-like native viewer for PDFs on API 28+ — scanned PDFs included,
                    // since this path needs no text layer. Older devices fall back to text
                    // extraction (nibble reader), so no device loses PDF import.
                    isPdf(bytes) && supportsPdfViewer() -> AndroidPdf.parseVisualBytes(applicationContext, bytes, name)
                    isPdf(bytes) -> AndroidPdf.parseBytes(applicationContext, bytes, name)
                    else -> AndroidEpub.parseBytes(applicationContext, bytes, name ?: getString(R.string.import_book_fallback))
                }
                // Keep the untouched source so Drive sync can upload it verbatim.
                persistence.saveEpubCopy(book.id, bytes)
                runOnUiThread { store.onEvent(Event.ImportBook(book)) }
            } catch (d: EpubParser.DrmException) {
                runOnUiThread { store.onEvent(Event.ImportFailed(d.asUiText(textResource(Res.string.error_import_copy_protected)))) }
            } catch (p: AndroidPdf.NoTextException) {
                runOnUiThread { store.onEvent(Event.ImportFailed(p.asUiText(textResource(Res.string.error_import_pdf_unreadable)))) }
            } catch (e: Exception) {
                runOnUiThread { store.onEvent(Event.ImportFailed(e.asUiText(textResource(Res.string.error_import_unsupported)))) }
            }
        }.start()
    }

    /** Opens a [com.nibble.app.core.domain.BookFormat.PDF] book in the native page viewer. */
    private fun openPdf(bookId: String) {
        val state = handle?.store?.state?.value
        val title = state?.books?.firstOrNull { it.id == bookId }?.title
        val dark = state?.theme?.let { resolvePdfDark(it) } ?: false
        pdfViewer.launch(com.nibble.app.feature.pdf.PdfActivity.intent(this, bookId, title, dark))
    }

    /** The app's effective day/night for the PDF viewer, resolved the same way App.kt does
     *  so the viewer matches the user's Light/Dark/Sunset choice, not just the OS setting. */
    private fun resolvePdfDark(theme: com.nibble.app.core.domain.ThemeChoice): Boolean = when (theme) {
        com.nibble.app.core.domain.ThemeChoice.LIGHT -> false
        com.nibble.app.core.domain.ThemeChoice.DARK -> true
        com.nibble.app.core.domain.ThemeChoice.SUNSET ->
            com.nibble.app.core.domain.Time.hour().let { it >= 20 || it < 7 }
        com.nibble.app.core.domain.ThemeChoice.SYSTEM ->
            (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
    }

    /** androidx.pdf's floor is API 28; below it, PDFs stay on the text-extraction path. */
    private fun supportsPdfViewer(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    /** PDFs begin with "%PDF"; EPUBs (zip) begin with "PK". */
    private fun isPdf(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'D'.code.toByte() && bytes[3] == 'F'.code.toByte()

    override fun onStop() {
        // Block for the final flush: a launched coroutine might not outlive the process.
        // The write is a handful of small Room upserts — milliseconds.
        handle?.store?.let { kotlinx.coroutines.runBlocking { it.flush() } }
        super.onStop()
    }

    override fun onDestroy() {
        narrator.release()
        super.onDestroy()
    }
}
