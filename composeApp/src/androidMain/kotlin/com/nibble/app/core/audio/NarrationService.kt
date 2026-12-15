package com.nibble.app.core.audio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.nibble.app.R
import androidx.compose.ui.graphics.toArgb
import com.nibble.app.core.design.NibbleLightColors

/**
 * Foreground media service (§8) that owns the TTS engine, a MediaSession, and an ongoing
 * media-style notification with lockscreen/Bluetooth transport controls — so narration
 * keeps playing when the app is backgrounded. State flows back through [NarrationBus].
 */
class NarrationService : Service() {

    companion object {
        const val ACTION_SPEAK = "com.nibble.app.audio.SPEAK"
        const val ACTION_PAUSE = "com.nibble.app.audio.PAUSE"
        const val ACTION_RESUME = "com.nibble.app.audio.RESUME"
        const val ACTION_STOP = "com.nibble.app.audio.STOP"
        const val EX_REQUEST_ID = "request_id"
        const val EX_TEXT = "text"
        const val EX_FROM = "from"
        const val EX_RATE = "rate"
        const val EX_TITLE = "title"
        const val EX_BOOK = "book"
        private const val CHANNEL = "playback"
        private const val NOTIF = 2001
        private val notificationColor = NibbleLightColors.clay.toArgb()
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var destroyed = false
    private var lastStartId = 0
    private var speechGeneration = 0L
    private var requestId: String? = null
    private var spokenOffset: Int? = null
    /** IDs belong to one speech generation; an old callback never borrows new offsets. */
    private var activeUtterances: Map<String, Int> = emptyMap()
    private var tts: TextToSpeech? = null
    private lateinit var session: MediaSessionCompat
    private var ready = false
    private var fullText = ""
    private var baseOffset = 0
    private var rate = 1f
    private var title = ""
    private var bookId = ""
    private var pending: (() -> Unit)? = null
    /** Absolute start offset of each queued utterance chunk (TTS caps one utterance ~4k chars). */
    private var chunkStarts: List<Int> = emptyList()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        title = getString(R.string.app_name)
        createChannel()
        session = MediaSessionCompat(this, "nibble").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = resume()
                override fun onPause() = pause()
                override fun onStop() = stopNarration()
            })
            isActive = true
        }
        tts = TextToSpeech(applicationContext) { status ->
            mainHandler.post {
                if (destroyed) return@post
                ready = status == TextToSpeech.SUCCESS
                if (ready) {
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) {
                            onActiveUtterance(id) { publishPlayback(NarratorState.SPEAKING) }
                        }

                        override fun onRangeStart(id: String?, start: Int, end: Int, frame: Int) {
                            onActiveUtterance(id) { chunk ->
                                val base = chunkStarts.getOrNull(chunk) ?: return@onActiveUtterance
                                publishPlayback(NarratorState.SPEAKING, base + start)
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(id: String?) {
                            onActiveUtterance(id) { finishAll() }
                        }

                        override fun onError(id: String?, errorCode: Int) {
                            onActiveUtterance(id) { finishAll() }
                        }

                        override fun onDone(id: String?) {
                            onActiveUtterance(id) { chunk ->
                                // Chunks are queued; only the current generation's last one finishes.
                                activeUtterances = activeUtterances - id.orEmpty()
                                if (chunk == chunkStarts.lastIndex) finishAll()
                            }
                        }
                    })
                    val queuedStart = pending
                    pending = null
                    queuedStart?.invoke()
                }
            }
        }
    }

    /** TTS can call from binder threads; check identity and mutate playback on main together. */
    private fun onActiveUtterance(id: String?, action: (Int) -> Unit) {
        mainHandler.post {
            if (destroyed) return@post
            val chunk = id?.let { activeUtterances[it] } ?: return@post
            action(chunk)
        }
    }

    private fun publishPlayback(state: NarratorState, offset: Int? = spokenOffset) {
        spokenOffset = offset
        NarrationBus.publish(NarrationPlayback(requestId, state, offset))
    }

    private fun invalidateSpeech(): Long {
        speechGeneration++
        activeUtterances = emptyMap()
        chunkStarts = emptyList()
        pending = null
        return speechGeneration
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        when (intent?.action) {
            ACTION_SPEAK -> {
                requestId = intent.getStringExtra(EX_REQUEST_ID) ?: return START_NOT_STICKY
                fullText = intent.getStringExtra(EX_TEXT).orEmpty()
                baseOffset = intent.getIntExtra(EX_FROM, 0)
                rate = intent.getFloatExtra(EX_RATE, 1f)
                title = intent.getStringExtra(EX_TITLE) ?: getString(R.string.app_name)
                bookId = intent.getStringExtra(EX_BOOK).orEmpty()
                startFrom(baseOffset)
            }
            ACTION_PAUSE -> pause()
            ACTION_RESUME -> resume()
            ACTION_STOP -> stopNarration()
        }
        return START_NOT_STICKY
    }

    private fun startFrom(from: Int) {
        if (requestId == null) return
        val generation = invalidateSpeech()
        tts?.stop()
        baseOffset = from.coerceIn(0, fullText.length)
        publishPlayback(NarratorState.SPEAKING, baseOffset)
        startForeground(NOTIF, buildNotification(true))
        if (ready) speakGeneration(generation) else pending = { speakGeneration(generation) }
    }

    private fun speakGeneration(generation: Long) {
        if (destroyed || generation != speechGeneration || !ready) return
        publishPlayback(NarratorState.SPEAKING)
        updatePlaybackState(true)
        startForeground(NOTIF, buildNotification(true))
        tts?.setSpeechRate(rate)
        // One utterance per ≲3.5k chars, broken at sentence ends — the engine rejects
        // anything over getMaxSpeechInputLength (a whole chapter always is).
        chunkStarts = chunkBoundaries(baseOffset)
        val utteranceIds = chunkStarts.indices.map { "nibble-$generation-$it" }
        activeUtterances = utteranceIds.mapIndexed { i, id -> id to i }.toMap()
        chunkStarts.forEachIndexed { i, s ->
            val e = if (i + 1 < chunkStarts.size) chunkStarts[i + 1] else fullText.length
            val mode = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            tts?.speak(fullText.substring(s, e), mode, Bundle(), utteranceIds[i])
        }
    }

    private fun chunkBoundaries(from: Int): List<Int> {
        val cap = (TextToSpeech.getMaxSpeechInputLength() - 1).coerceAtMost(3500)
        val starts = ArrayList<Int>()
        var pos = from
        while (pos < fullText.length) {
            starts.add(pos)
            var end = (pos + cap).coerceAtMost(fullText.length)
            if (end < fullText.length) {
                val slice = fullText.substring(pos, end)
                val sentenceCut = maxOf(
                    slice.lastIndexOf(". "), slice.lastIndexOf("! "),
                    slice.lastIndexOf("? "), slice.lastIndexOf('\n'),
                )
                end = when {
                    sentenceCut > cap / 2 -> pos + sentenceCut + 1
                    else -> {
                        val space = slice.lastIndexOf(' ')
                        if (space > 0) pos + space + 1 else end
                    }
                }
            }
            pos = end
        }
        if (starts.isEmpty()) starts.add(from)
        return starts
    }

    private fun pause() {
        invalidateSpeech()
        tts?.stop()
        publishPlayback(NarratorState.PAUSED)
        updatePlaybackState(false)
        NotificationManagerCompat.from(this).notify(NOTIF, buildNotification(false))
        stopForeground(STOP_FOREGROUND_DETACH)
    }

    private fun resume() = startFrom(spokenOffset ?: baseOffset)

    private fun stopNarration() {
        invalidateSpeech()
        tts?.stop()
        publishPlayback(NarratorState.IDLE)
        updatePlaybackState(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        // A newer queued SPEAK must outlive this stop/completion.
        stopSelfResult(lastStartId)
    }

    private fun finishAll() {
        invalidateSpeech()
        publishPlayback(NarratorState.IDLE)
        updatePlaybackState(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        // A newer queued SPEAK must outlive this stop/completion.
        stopSelfResult(lastStartId)
    }

    private fun updatePlaybackState(playing: Boolean) {
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or PlaybackStateCompat.ACTION_STOP)
                .setState(
                    if (playing) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED,
                    PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, if (playing) 1f else 0f,
                ).build(),
        )
    }

    private fun servicePending(action: String, req: Int): PendingIntent {
        val i = Intent(this, NarrationService::class.java).setAction(action)
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags = flags or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getService(this, req, i, flags)
    }

    private fun openReaderPending(): PendingIntent {
        val i = Intent(Intent.ACTION_VIEW, Uri.parse("nibble://read/$bookId?mode=audio")).setPackage(packageName)
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags = flags or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(this, 10, i, flags)
    }

    private fun buildNotification(playing: Boolean): android.app.Notification {
        val toggle = if (playing) {
            NotificationCompat.Action(android.R.drawable.ic_media_pause, getString(R.string.narration_pause), servicePending(ACTION_PAUSE, 1))
        } else {
            NotificationCompat.Action(android.R.drawable.ic_media_play, getString(R.string.narration_play), servicePending(ACTION_RESUME, 2))
        }
        val stop = NotificationCompat.Action(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.narration_stop), servicePending(ACTION_STOP, 3))
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(if (playing) getString(R.string.narration_playing) else getString(R.string.narration_paused))
            .setContentIntent(openReaderPending())
            .setColor(notificationColor)
            .addAction(toggle)
            .addAction(stop)
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(0, 1),
            )
            .setOngoing(playing)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            if (mgr.getNotificationChannel(CHANNEL) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(CHANNEL, getString(R.string.notification_channel_narration), NotificationManager.IMPORTANCE_LOW).apply {
                        setShowBadge(false)
                    },
                )
            }
        }
    }

    override fun onDestroy() {
        destroyed = true
        ready = false
        invalidateSpeech()
        mainHandler.removeCallbacksAndMessages(null)
        publishPlayback(NarratorState.IDLE)
        tts?.stop(); tts?.shutdown()
        session.release()
        super.onDestroy()
    }
}
