package com.nibble.app.core.data

import com.nibble.app.core.audio.Narrator
import com.nibble.app.core.text.resolveText
import com.nibble.app.core.text.UiText
import com.nibble.app.core.text.textResource
import com.nibble.app.core.text.pluralResource
import com.nibble.app.core.text.asUiText
import com.nibble.app.resources.*
import com.nibble.app.core.audio.NarratorState
import com.nibble.app.core.domain.AttentionTier
import com.nibble.app.core.domain.Book
import com.nibble.app.core.domain.ReadingHistory
import com.nibble.app.core.domain.ReadingHistoryEntry
import com.nibble.app.core.domain.ReadingJumpReason
import com.nibble.app.core.domain.Catalog
import com.nibble.app.core.domain.Nibble
import com.nibble.app.core.domain.NibbleEngine
import com.nibble.app.core.domain.PositionSource
import com.nibble.app.core.domain.ReaderMode
import com.nibble.app.core.domain.ReadingPosition
import com.nibble.app.core.domain.Session
import com.nibble.app.core.domain.Stats
import com.nibble.app.core.domain.ThemeChoice
import com.nibble.app.core.domain.Time
import com.nibble.app.core.domain.Voice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.random.Random

// ---- Navigation ---------------------------------------------------------------

sealed interface Screen {
    data object Diagnosis : Screen
    data object PickBook : Screen
    data object Home : Screen
    data class Reader(val bookId: String) : Screen
    data class Reward(val sessionId: Long) : Screen
    data object SavedLines : Screen
    data object Auth : Screen
}

enum class Tab { TODAY, SHELF, DAMAGE, YOU }

// ---- Reader UI ----------------------------------------------------------------

data class ReaderUi(
    val bookId: String,
    val mode: ReaderMode = ReaderMode.NIBBLES,
    val controlsOpen: Boolean = false,
    val historyOpen: Boolean = false,
    val navigationRevision: Int = 0,
    val currentBeat: Int = 0,
    val audio: NarratorState = NarratorState.IDLE,
    val spokenChar: Int? = null,
    val sessionSeconds: Int = 0,
    val gloss: String? = null,   // on-device "Who?" gloss (§12), grounded before position
    val recap: String? = null,   // on-device "previously" recap when resuming
    val sleepMinutes: Int? = null,   // audio sleep timer selection; null = off
    val rewardNibble: Nibble? = null, // completed text, even after progress advances/resegments
)

// ---- App state ----------------------------------------------------------------

data class AppState(
    val booting: Boolean = true,
    val onboarded: Boolean = false,
    val tier: AttentionTier? = null,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val voice: Voice = Voice.DRY,
    val textScale: Float = 1f,           // 0.8×–1.6×, scales prose only
    val readerInk: com.nibble.app.core.domain.ReaderInk = com.nibble.app.core.domain.ReaderInk.CREAM,
    val nagEnabled: Boolean = true,
    val nagTime: String = "21:40",
    val wpm: Int = 220,
    val backStack: List<Screen> = listOf(Screen.Diagnosis),
    val tab: Tab = Tab.TODAY,
    val books: List<Book> = emptyList(),
    val nibblesByBook: Map<String, List<Nibble>> = emptyMap(),
    val positions: Map<String, ReadingPosition> = emptyMap(),
    val selectedBookId: String? = "jekyll",
    val reader: ReaderUi? = null,
    val sessions: List<Session> = emptyList(),
    val lastSessionId: Long? = null,
    val readingHistory: List<ReadingHistoryEntry> = emptyList(),
    val undoJump: ReadingHistoryEntry? = null,
    val importError: UiText? = null,
    val wittyRotation: Map<String, Int> = emptyMap(),
    val rewardPraiseIndex: Int = 0,
    val declineIndex: Int = 0,
    val lastNudgeMillis: Long = 0L,
    val nudgesToday: Int = 0,
    val nudgeDayEpoch: Int = 0,
    val savedLines: List<com.nibble.app.core.domain.SavedLine> = emptyList(),
    val finishedBookIds: Set<String> = emptySet(),
    val dailyGoalMinutes: Int = 10,
    val audioRate: Float = 1f,
    val account: com.nibble.app.core.auth.Account? = null,
    val authBusy: Boolean = false,
    val authError: UiText? = null,   // PLAIN tone, shown verbatim
    val authNotice: UiText? = null,  // non-error info ("reset email sent")
    val authConfigured: Boolean = true,
    val drive: com.nibble.app.core.drive.DriveTokens? = null,
    val driveBusy: Boolean = false,
    val driveError: UiText? = null,   // PLAIN tone, shown verbatim
    val driveNotice: UiText? = null,  // "Synced · 2 books · 14 lines"
    val lastSyncMillis: Long = 0,
    val syncPhaseLabel: UiText? = null,          // live, transient: "Uploading X…"
    val syncingBookId: String? = null,           // imported book currently uploading
    val syncedBookIds: Set<String> = emptySet(), // imported books backed up in Drive
    val lookup: com.nibble.app.core.dict.WordLookup? = null,  // reader definition popup
) {
    val driveConfigured: Boolean get() = com.nibble.app.core.drive.DriveConfig.configured
    val current: Screen get() = backStack.last()
    val streak: Int get() = Stats.streak(sessions)

    /**
     * True when a system back press means something inside the app; false hands the
     * press to the platform (which closes the app — only ever at a true root).
     */
    val canHandleBack: Boolean get() = when (current) {
        Screen.Diagnosis -> false                 // onboarding root
        Screen.PickBook -> true                   // back to the diagnosis question
        Screen.Home -> tab != Tab.TODAY           // non-primary tab → Today, then exit
        is Screen.Reader -> true                  // sheet/audio/reader all layer here
        is Screen.Reward -> true                  // acts as a decline, back to Home
        Screen.SavedLines -> true
        Screen.Auth -> true
    }
    val todaySeconds: Int get() = Stats.todaySeconds(sessions)
    fun isFinished(id: String?): Boolean = id != null && id in finishedBookIds
    fun isLineSaved(bookId: String, spineIndex: Int, startChar: Int): Boolean =
        savedLines.any { it.bookId == bookId && it.spineIndex == spineIndex && it.startChar == startChar }
    fun bookOf(id: String?): Book? = books.firstOrNull { it.id == id }
    fun nibbles(id: String?): List<Nibble> = nibblesByBook[id] ?: emptyList()
    fun position(id: String?): ReadingPosition? = id?.let { positions[it] }
    fun nibbleCount(id: String?): Int = nibbles(id).size
    fun durationSeconds(id: String?): Int = nibbleCount(id) * 2 * 60

    /** Resume nibble index for a book (0 if unread). */
    fun resumeIndex(id: String?): Int {
        val pos = position(id) ?: return 0
        return NibbleEngine.nibbleContaining(nibbles(id), pos.spineIndex, pos.charOffset)?.index ?: 0
    }
}

/** The lockscreen-drip snapshot for the primary book at its resume point (§9). */
fun AppState.dripSnapshot(): com.nibble.app.core.domain.DripSnapshot? {
    val book = bookOf(selectedBookId) ?: books.firstOrNull() ?: return null
    val nibs = nibbles(book.id)
    if (nibs.isEmpty()) return null
    val pos = position(book.id)
    val nib = if (pos != null) NibbleEngine.nibbleContaining(nibs, pos.spineIndex, pos.charOffset) ?: nibs.first() else nibs.first()
    val chapter = book.spine.firstOrNull { it.index == nib.spineIndex } ?: return null
    val len = chapter.plainText.length
    val beat = nib.beats.firstOrNull() ?: return null
    val excerpt = chapter.plainText.substring(beat.first.coerceIn(0, len), (beat.last + 1).coerceIn(0, len)).trim()
    val secondsLeft = (nib.wordCount / wpm.toDouble().coerceAtLeast(1.0) * 60).toInt().coerceAtLeast(20)
    val chapterLabel = textResource(Res.string.state_chapter_label, nib.spineIndex + 1)
    return com.nibble.app.core.domain.DripSnapshot(
        bookId = book.id, bookTitle = book.title, shortTitle = book.shortTitle,
        chapterLabel = chapterLabel, excerpt = textResource(Res.string.state_book_excerpt, excerpt),
        sub = textResource(Res.string.state_drip_remaining, book.shortTitle, nib.spineIndex + 1,
            secondsLeft / 60, (secondsLeft % 60).toString().padStart(2, '0')), secondsLeft = secondsLeft,
    )
}

/** Derived: the nibble the canonical position currently sits in. Never persisted. */
fun AppState.currentNibble(): Nibble? {
    val r = reader ?: return null
    val pos = position(r.bookId) ?: return nibbles(r.bookId).firstOrNull()
    return NibbleEngine.nibbleContaining(nibbles(r.bookId), pos.spineIndex, pos.charOffset)
        ?: nibbles(r.bookId).firstOrNull()
}

/** Derive the sentence marker from the same bookmark used by chapter and audio modes. */
private fun AppState.beatAtPosition(bookId: String): Int {
    val pos = position(bookId) ?: return 0
    val nib = NibbleEngine.nibbleContaining(nibbles(bookId), pos.spineIndex, pos.charOffset) ?: return 0
    return nib.beats.indexOfLast { it.first <= pos.charOffset }.coerceAtLeast(0)
}

// ---- Events -------------------------------------------------------------------

sealed interface Event {
    data class SelectTier(val tier: AttentionTier) : Event
    data object Diagnose : Event
    data object SkipDiagnosis : Event
    data class SelectBook(val id: String) : Event
    data object StartWithBook : Event

    data class SelectTab(val tab: Tab) : Event
    data class OpenReader(val bookId: String) : Event
    /** Open the reader at an exact canonical position (search hit, saved line). */
    data class OpenReaderAt(val bookId: String, val spineIndex: Int, val charOffset: Int, val reason: ReadingJumpReason = ReadingJumpReason.SEARCH_RESULT) : Event
    data object CloseReader : Event
    data object Back : Event
    /** System back (gesture/button). Routed here so one place decides what it means. */
    data object SystemBack : Event

    data class SetMode(val mode: ReaderMode) : Event
    data object OpenControls : Event
    data object CloseControls : Event
    data object OpenReadingHistory : Event
    data object CloseReadingHistory : Event
    data object UndoReadingJump : Event
    data object DismissReadingJump : Event
    data class RestoreReadingHistory(val id: Long) : Event
    data object ClearReadingHistory : Event
    data class SetTextScale(val scale: Float) : Event
    data class SetReaderInk(val ink: com.nibble.app.core.domain.ReaderInk) : Event
    data object ToggleNag : Event
    data object NextNibble : Event
    data object PrevNibble : Event
    data object NextChapter : Event
    data object PrevChapter : Event
    data class GoToChapter(val spineIndex: Int) : Event
    data object TapAdvanceBeat : Event
    data class SelectBeat(val bookId: String, val nibbleIndex: Int, val charOffset: Int, val navigationRevision: Int) : Event
    data class ScrollTo(val charOffset: Int, val navigationRevision: Int) : Event

    data object HandoffToAudio : Event
    data object AudioPlayPause : Event
    data object AudioBackToText : Event
    data object CycleAudioRate : Event
    data object RestartSentence : Event
    data class SetSleepTimer(val minutes: Int?) : Event

    data object SaveCurrentLine : Event
    /** "Like" an arbitrary drag-selected phrase (Drive-style selection menu). Toggles. */
    data class SaveSelection(
        val bookId: String,
        val spineIndex: Int,
        val startChar: Int,
        val endChar: Int,
        val text: String,
    ) : Event
    data class DeleteSavedLine(val id: Long) : Event
    data object OpenSavedLines : Event

    /** Native PDF viewer closed: fold its active reading time into a reading session so
     *  PDFs count toward streaks and minutes-read just like nibble/chapter reading. */
    data class RecordPdfSession(val bookId: String, val activeSeconds: Int) : Event
    /** "Like" a passage selected in the native PDF viewer — kept as a saved quote. */
    data class SavePdfQuote(val bookId: String, val page: Int, val text: String) : Event

    data class DefineWord(
        val word: String,
        val selection: com.nibble.app.core.dict.WordSelection? = null,
        val navigationRevision: Int? = null,
    ) : Event
    data object DismissDefinition : Event

    data class SetDailyGoal(val minutes: Int) : Event
    data class RemoveBook(val id: String) : Event

    data object OpenAuth : Event
    data class SignIn(val email: String, val password: String) : Event
    data class SignUp(val email: String, val password: String) : Event
    data object SignOut : Event
    data class SendPasswordReset(val email: String) : Event
    data object ClearAuthMessages : Event

    data object SignInWithGoogle : Event
    data object ConnectDrive : Event
    /** Arrives via the OAuth redirect deep link; null code = user declined. */
    data class DriveAuthCode(val code: String?) : Event
    data object SyncNow : Event
    data object DisconnectDrive : Event

    data object FinishNibble : Event
    data object OneMore : Event
    data object DeclineMore : Event

    data class SetTheme(val choice: ThemeChoice) : Event
    data class SetVoice(val voice: Voice) : Event

    data class ImportBook(val book: Book) : Event
    data class ImportFailed(val message: UiText) : Event
    data object ClearImportError : Event
}

// ---- Store --------------------------------------------------------------------

class NibbleStore(
    private val scope: CoroutineScope,
    private val narrator: Narrator,
    private val persistence: Persistence = NoopPersistence(),
    private val auth: com.nibble.app.core.auth.AuthService = com.nibble.app.core.auth.FirebaseAuth(),
    /** Opens the OAuth consent URL in the platform browser. */
    private val openUrl: (String) -> Unit = {},
    /** Parses a Drive-downloaded EPUB on platforms that can (Android). null = skip. */
    private val epubFromBytes: (suspend (ByteArray) -> com.nibble.app.core.domain.Book)? = null,
    /** Platform sink for sync progress (Android turns these into a notification). */
    private val onSyncEvent: (com.nibble.app.core.drive.SyncEvent) -> Unit = {},
    /** Offline word lookup (bundled dictionary). */
    private val dictionary: com.nibble.app.core.dict.Dictionary = com.nibble.app.core.dict.NoopDictionary(),
    /**
     * Opens a [BookFormat.PDF] book in the platform's native page viewer (Android only).
     * null/no-op elsewhere — PDF books only exist on platforms that set this.
     */
    private val openPdf: (bookId: String) -> Unit = {},
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    private val ai: com.nibble.app.core.domain.OnDeviceModel = com.nibble.app.core.domain.HeuristicModel()
    private val aiCache = HashMap<String, String>()

    private var sessionSeq = 100L
    private var lineSeq = 0L
    private var historySeq = 0L
    private var navigationSeq = 0
    // stop() may cross a platform service boundary; invalidate callbacks synchronously.
    private val narrationOwner = Random.nextLong().toString(16)
    private var narrationSeq = 0L
    private var activeNarrationRequest: String? = null
    private var saveJob: Job? = null
    private var sleepJob: Job? = null

    init {
        // State and offsets carry the request that produced them. An old service
        // callback cannot become current merely because new audio was requested.
        scope.launch {
            narrator.playback.collect { playback ->
                val request = activeNarrationRequest ?: return@collect
                if (playback.requestId != request) return@collect
                val st = _state.value
                val reader = st.reader?.takeIf { st.current is Screen.Reader } ?: return@collect
                val spoken = if (playback.state == NarratorState.SPEAKING) playback.charOffset else null
                if (spoken != null) {
                    val chapter = st.position(reader.bookId)?.spineIndex ?: return@collect
                    normalizedPosition(reader.bookId, chapter, spoken)?.let {
                        writePosition(reader.bookId, it.charOffset, PositionSource.AUDIO)
                    }
                }
                _state.update { current ->
                    current.copy(reader = current.reader?.copy(
                        audio = playback.state,
                        spokenChar = if (spoken != null) current.position(reader.bookId)?.charOffset else current.reader.spokenChar,
                        currentBeat = current.beatAtPosition(reader.bookId),
                    ))
                }
            }
        }
        // Session timer.
        scope.launch {
            while (true) {
                delay(1000)
                val r = _state.value.reader
                if (_state.value.current is Screen.Reader && r != null && r.audio != NarratorState.PAUSED && !r.controlsOpen && !r.historyOpen && _state.value.lookup == null) {
                    _state.update { it.copy(reader = it.reader?.copy(sessionSeconds = it.reader!!.sessionSeconds + 1)) }
                }
            }
        }
    }

    /** Ingest bundled books and load persisted state. Call once at app start. */
    suspend fun bootstrap() {
        _state.update { it.copy(booting = true) }
        val persisted = runCatching { persistence.load() }.getOrNull() ?: PersistedState()
        aiCache.putAll(persisted.aiCache)   // byte-identical recaps across restarts (§12)
        // Sequences resume ABOVE anything persisted, or new ids collide with saved rows.
        sessionSeq = maxOf(100L, persisted.sessions.maxOfOrNull { it.id } ?: 0L)
        lineSeq = persisted.savedLines.maxOfOrNull { it.id } ?: 0L
        historySeq = persisted.readingHistory.maxOfOrNull { it.id }?.coerceAtLeast(0L) ?: 0L
        val catalog = Catalog.ingestAll()
        val books = catalog + persisted.importedBooks.filter { imp -> catalog.none { it.id == imp.id } }
        // Use the learned rate; fall back to the onboarding tier seed for a fresh install.
        val wpm = persisted.wpm.takeIf { persisted.sessions.isNotEmpty() || !persisted.onboarded }
            ?: (persisted.tier?.seedWpm ?: com.nibble.app.core.domain.ReadingRate.SEED)
        val nibbles = HashMap<String, List<Nibble>>()
        for (b in books) nibbles[b.id] = NibbleEngine.segmentBook(b, wpm)

        _state.update {
            it.copy(
                booting = false,
                onboarded = persisted.onboarded,
                tier = persisted.tier,
                theme = persisted.theme,
                voice = persisted.voice,
                textScale = persisted.textScale,
                readerInk = persisted.readerInk,
                nagEnabled = persisted.nagEnabled,
                wpm = wpm,
                books = books,
                nibblesByBook = nibbles,
                positions = persisted.positions,
                sessions = persisted.sessions,
                readingHistory = persisted.readingHistory.mapNotNull { entry ->
                    val chapter = books.firstOrNull { b -> b.id == entry.position.bookId }
                        ?.spine?.firstOrNull { ch -> ch.index == entry.position.spineIndex }
                    chapter?.takeIf { ch -> ch.plainText.isNotEmpty() }?.let { ch ->
                        entry.copy(position = entry.position.copy(charOffset = entry.position.charOffset.coerceIn(0, ch.plainText.length)))
                    }
                }.takeLast(ReadingHistory.MAX_ENTRIES),
                undoJump = null,
                wittyRotation = persisted.wittyRotation,
                lastNudgeMillis = persisted.lastNudgeMillis,
                nudgesToday = persisted.nudgesToday,
                nudgeDayEpoch = persisted.nudgeDayEpoch,
                savedLines = persisted.savedLines,
                finishedBookIds = persisted.finishedBookIds,
                dailyGoalMinutes = persisted.dailyGoalMinutes,
                audioRate = persisted.audioRate,
                account = persisted.account,
                authConfigured = auth.isConfigured,
                drive = persisted.drive,
                lastSyncMillis = persisted.lastSyncMillis,
                syncedBookIds = persisted.syncedBookIds,
                selectedBookId = it.selectedBookId ?: books.firstOrNull()?.id,
                backStack = if (persisted.onboarded) listOf(Screen.Home) else listOf(Screen.Diagnosis),
            )
        }
        // Pull other devices' progress once per launch, quietly.
        if (persisted.drive != null) syncNow()
        // Silent refresh: keep a signed-in session fresh without asking anything of the user.
        persisted.account?.let { acc ->
            if (acc.expiresAtMillis < Time.nowMillis() + 300_000) {
                scope.launch {
                    auth.refresh(acc).onSuccess { fresh ->
                        _state.update { it.copy(account = fresh) }
                        requestSave()
                    }
                    // Failure is fine: offline or expired — the account stays until sign-out.
                }
            }
        }
    }

    fun onEvent(e: Event) {
        when (e) {
            is Event.SelectTier -> _state.update { it.copy(tier = e.tier) }.also { requestSave() }
            Event.Diagnose -> { reSegmentForTier(); push(Screen.PickBook) }
            Event.SkipDiagnosis -> push(Screen.PickBook)
            is Event.SelectBook -> _state.update { it.copy(selectedBookId = e.id) }
            Event.StartWithBook -> {
                _state.update { it.copy(onboarded = true, backStack = listOf(Screen.Home), tab = Tab.TODAY) }
                requestSave()
            }

            is Event.SelectTab -> _state.update { it.copy(tab = e.tab) }
            is Event.OpenReader -> openReader(e.bookId)
            is Event.OpenReaderAt -> jumpReader(e.bookId, e.spineIndex, e.charOffset, e.reason)
            Event.CloseReader -> closeReader()
            Event.Back -> back()
            Event.SystemBack -> systemBack()

            is Event.SetMode -> {
                if (_state.value.reader?.mode != e.mode) {
                    dismissDefinition()
                    val revision = ++navigationSeq
                    _state.update { st -> st.copy(reader = st.reader?.let { r ->
                        r.copy(mode = e.mode, currentBeat = st.beatAtPosition(r.bookId), navigationRevision = revision)
                    }) }
                }
            }
            Event.OpenControls -> _state.update { it.copy(reader = it.reader?.copy(controlsOpen = true)) }
            Event.CloseControls -> _state.update { it.copy(reader = it.reader?.copy(controlsOpen = false)) }
            Event.OpenReadingHistory -> _state.update {
                it.copy(reader = it.reader?.copy(historyOpen = true, controlsOpen = false))
            }
            Event.CloseReadingHistory -> _state.update { it.copy(reader = it.reader?.copy(historyOpen = false)) }
            Event.DismissReadingJump -> _state.update { it.copy(undoJump = null) }
            Event.UndoReadingJump -> undoReadingJump()
            is Event.RestoreReadingHistory -> restoreReadingHistory(e.id)
            Event.ClearReadingHistory -> {
                _state.value.reader?.let { reader ->
                    _state.update { st -> st.copy(
                        readingHistory = st.readingHistory.filterNot { it.position.bookId == reader.bookId },
                        undoJump = st.undoJump?.takeUnless { it.position.bookId == reader.bookId },
                    ) }
                    requestSave()
                }
            }
            is Event.SetTextScale -> { _state.update { it.copy(textScale = e.scale) }; requestSave() }
            is Event.SetReaderInk -> { _state.update { it.copy(readerInk = e.ink) }; requestSave() }
            Event.ToggleNag -> { _state.update { it.copy(nagEnabled = !it.nagEnabled) }; requestSave() }
            Event.NextNibble -> advanceNibble()
            Event.PrevNibble -> prevNibble()
            Event.NextChapter -> changeChapter(+1)
            Event.PrevChapter -> changeChapter(-1)
            is Event.GoToChapter -> goToChapter(e.spineIndex)
            Event.TapAdvanceBeat -> advanceBeat()
            is Event.SelectBeat -> selectBeat(e)
            is Event.ScrollTo -> {
                val st = _state.value
                st.reader?.takeIf {
                    st.current is Screen.Reader && it.mode == ReaderMode.CHAPTER &&
                        it.navigationRevision == e.navigationRevision && st.lookup == null && !it.controlsOpen && !it.historyOpen
                }?.let { reader ->
                    normalizedPosition(reader.bookId, st.position(reader.bookId)?.spineIndex ?: 0, e.charOffset)
                        ?.let { writePosition(reader.bookId, it.charOffset, PositionSource.CHAPTER) }
                }
            }

            Event.HandoffToAudio -> handoffToAudio()
            Event.AudioPlayPause -> audioPlayPause()
            Event.AudioBackToText -> { stopNarrationForNavigation(); _state.update { it.copy(reader = it.reader?.copy(audio = NarratorState.IDLE, mode = ReaderMode.NIBBLES)) } }
            Event.CycleAudioRate -> cycleAudioRate()
            Event.RestartSentence -> restartSentence()
            is Event.SetSleepTimer -> setSleepTimer(e.minutes)

            Event.SaveCurrentLine -> toggleSaveCurrentLine()
            is Event.SaveSelection -> saveSelection(e)
            is Event.DeleteSavedLine -> {
                _state.update { st -> st.copy(savedLines = st.savedLines.filter { it.id != e.id }) }
                requestSave()
                requestSync()
            }
            Event.OpenSavedLines -> push(Screen.SavedLines)
            is Event.RecordPdfSession -> recordPdfSession(e)
            is Event.SavePdfQuote -> savePdfQuote(e)

            is Event.DefineWord -> defineWord(e)
            Event.DismissDefinition -> dismissDefinition()

            is Event.SetDailyGoal -> { _state.update { it.copy(dailyGoalMinutes = e.minutes) }; requestSave() }
            is Event.RemoveBook -> removeBook(e.id)

            Event.SignInWithGoogle -> startGoogleSignIn()
            Event.ConnectDrive -> connectDrive()
            is Event.DriveAuthCode -> driveAuthCode(e.code)
            Event.SyncNow -> syncNow()
            Event.DisconnectDrive -> disconnectDrive()

            Event.OpenAuth ->{ _state.update { it.copy(authError = null, authNotice = null) }; push(Screen.Auth) }
            is Event.SignIn -> credentialFlow(e.email, e.password) { em, pw -> auth.signIn(em, pw) }
            is Event.SignUp -> credentialFlow(e.email, e.password) { em, pw -> auth.signUp(em, pw) }
            Event.SignOut -> { _state.update { it.copy(account = null) }; requestSave() }
            is Event.SendPasswordReset -> sendPasswordReset(e.email)
            Event.ClearAuthMessages -> _state.update { it.copy(authError = null, authNotice = null) }

            Event.FinishNibble -> endSession(finishedNibble = true)
            Event.OneMore -> oneMore()
            Event.DeclineMore -> { stopNarrationForNavigation(); _state.update { it.copy(reader = null, backStack = listOf(Screen.Home), tab = Tab.TODAY) } }

            is Event.SetTheme -> { _state.update { it.copy(theme = e.choice) }; requestSave() }
            is Event.SetVoice -> { _state.update { it.copy(voice = e.voice) }; requestSave() }

            is Event.ImportBook -> importBook(e.book)
            is Event.ImportFailed -> _state.update { it.copy(importError = e.message) }
            Event.ClearImportError -> _state.update { it.copy(importError = null) }
        }
    }

    // ---- internals ----

    /** Advance the rotation for a witty-line key so it's never repeated twice running. */
    private fun bumpWit(key: String): Int {
        val next = (_state.value.wittyRotation[key] ?: -1) + 1
        _state.update { it.copy(wittyRotation = it.wittyRotation + (key to next)) }
        return next
    }

    private fun push(s: Screen) = _state.update { it.copy(backStack = it.backStack + s) }
    private fun back() = _state.update { if (it.backStack.size > 1) it.copy(backStack = it.backStack.dropLast(1)) else it }

    /**
     * One system back press, peeled in layers: the topmost dismissable thing goes first
     * (controls sheet → audio → the reader itself), and Home falls back to the Today tab
     * before the platform is allowed to close the app. Mirrors [AppState.canHandleBack].
     */
    private fun systemBack() {
        val s = _state.value
        if (s.lookup != null) {
            dismissDefinition()
            return
        }
        when (s.current) {
            Screen.Diagnosis -> Unit   // root; canHandleBack is false, we never get here
            Screen.PickBook -> back()
            Screen.Home -> if (s.tab != Tab.TODAY) _state.update { it.copy(tab = Tab.TODAY) }
            is Screen.Reader -> {
                val r = s.reader
                when {
                    r == null -> back()
                    r.historyOpen -> _state.update { it.copy(reader = it.reader?.copy(historyOpen = false)) }
                    r.controlsOpen -> _state.update { it.copy(reader = it.reader?.copy(controlsOpen = false)) }
                    r.audio == NarratorState.SPEAKING || r.audio == NarratorState.PAUSED -> {
                        // Same as the hands-free down-chevron: voice stops, page opens on the word.
                        stopNarrationForNavigation()
                        _state.update { it.copy(reader = it.reader?.copy(audio = NarratorState.IDLE, mode = ReaderMode.NIBBLES)) }
                    }
                    else -> closeReader()   // records the session (reward if ≥15s) like the ✕
                }
            }
            is Screen.Reward -> {
                // Backing out of the reward is a decline, not a resume.
                stopNarrationForNavigation()
                _state.update { it.copy(reader = null, backStack = listOf(Screen.Home), tab = Tab.TODAY) }
            }
            Screen.SavedLines -> back()
            Screen.Auth -> back()
        }
    }

    private fun reSegmentForTier() {
        val wpm = _state.value.tier?.seedWpm ?: 220
        _state.update { st ->
            val map = HashMap<String, List<Nibble>>()
            for (b in st.books) map[b.id] = NibbleEngine.segmentBook(b, wpm)
            st.copy(wpm = wpm, nibblesByBook = map)
        }
    }

    private fun openReader(bookId: String) {
        val s = _state.value
        val book = s.bookOf(bookId) ?: return
        // PDF books open in the native page viewer, not the nibble reader. The platform
        // hook launches it; the store stays on the current screen (the shelf).
        if (book.format == com.nibble.app.core.domain.BookFormat.PDF) {
            if (s.current is Screen.Reader) flushSession()
            stopNarrationForNavigation()
            openPdf(bookId)
            return
        }
        if (s.nibbles(bookId).isEmpty()) return
        if (s.current is Screen.Reader && s.reader?.bookId == bookId) return
        if (s.current is Screen.Reader && s.reader?.bookId != bookId) flushSession()
        stopNarrationForNavigation()
        val nibs = s.nibbles(bookId)
        val existing = s.positions[bookId]
        val pos = existing ?: nibs.firstOrNull()?.let {
            ReadingPosition(bookId, it.spineIndex, it.startChar, Time.nowMillis(), PositionSource.NIBBLE)
        }
        _state.update {
            it.copy(
                reader = ReaderUi(bookId = bookId, currentBeat = s.beatAtPosition(bookId), sessionSeconds = 0, navigationRevision = ++navigationSeq),
                undoJump = null,
                lookup = null,
                positions = if (pos != null) it.positions + (bookId to pos) else it.positions,
                backStack = if (it.current is Screen.Reader) it.backStack.dropLast(1) + Screen.Reader(bookId)
                    else it.backStack + Screen.Reader(bookId),
            )
        }
        refreshAi()
    }

    /** Leave the reader. If you actually read, show the session summary; otherwise go home. */
    private fun closeReader() {
        stopNarrationForNavigation()
        _state.update { it.copy(undoJump = null, lookup = null) }
        val r = _state.value.reader
        if (r != null && r.sessionSeconds >= 15) endSession()
        else _state.update { it.copy(reader = null, backStack = listOf(Screen.Home)) }
    }

    /** The one write path for progress (§7). Highest updatedAt wins; ties resolve to AUDIO. */
    private fun writePosition(bookId: String, charOffset: Int, source: PositionSource) {
        _state.update { st ->
            val book = st.bookOf(bookId) ?: return@update st
            val prev = st.positions[bookId]
            val spine = prev?.spineIndex ?: book.spine.firstOrNull()?.index ?: 0
            val next = ReadingPosition(bookId, spine, charOffset, Time.nowMillis(), source)
            if (prev != null && prev.updatedAt > next.updatedAt && prev.source != PositionSource.AUDIO) st
            else st.copy(positions = st.positions + (bookId to next))
        }
        requestSave()
    }

    /** Explicit navigation write — carries the target chapter's spineIndex (fixes cross-chapter). */
    private fun writePositionAt(bookId: String, spineIndex: Int, charOffset: Int, source: PositionSource) {
        _state.update { st ->
            st.copy(positions = st.positions + (bookId to ReadingPosition(bookId, spineIndex, charOffset, Time.nowMillis(), source)))
        }
        requestSave()
    }


    private fun stopNarrationForNavigation() {
        dismissDefinition()
        activeNarrationRequest = null
        cancelSleepTimer()
        narrator.stop()
    }

    private fun normalizedPosition(bookId: String, spineIndex: Int, charOffset: Int): ReadingPosition? {
        val st = _state.value
        val chapter = st.bookOf(bookId)?.spine?.firstOrNull { it.index == spineIndex }
            ?.takeIf { it.plainText.isNotEmpty() } ?: return null
        if (st.nibbles(bookId).isEmpty()) return null
        return ReadingPosition(bookId, spineIndex, charOffset.coerceIn(0, chapter.plainText.length),
            Time.nowMillis(), PositionSource.NIBBLE)
    }

    /** Only deliberate jumps enter history. Ordinary reading keeps its normal write path. */
    private fun jumpReader(
        bookId: String,
        spineIndex: Int,
        charOffset: Int,
        reason: ReadingJumpReason,
        mode: ReaderMode? = null,
        record: Boolean = true,
    ) {
        val destination = normalizedPosition(bookId, spineIndex, charOffset) ?: return
        val st = _state.value
        val active = st.reader?.takeIf { st.current is Screen.Reader && it.bookId == bookId }
        val previous = st.position(bookId) ?: st.nibbles(bookId).firstOrNull()?.let {
            ReadingPosition(bookId, it.spineIndex, it.startChar, Time.nowMillis(), PositionSource.NIBBLE)
        } ?: return
        val previousMode = active?.mode ?: ReaderMode.NIBBLES
        val targetMode = mode ?: previousMode
        val identical = previous.spineIndex == destination.spineIndex &&
            previous.charOffset == destination.charOffset && previousMode == targetMode
        if (identical) {
            if (active == null) openReader(bookId)
            else _state.update { it.copy(reader = it.reader?.copy(historyOpen = false, controlsOpen = false)) }
            return
        }
        val entry = if (record) ReadingHistoryEntry(++historySeq, previous, previousMode, reason, Time.nowMillis()) else null
        if (st.current is Screen.Reader && st.reader?.bookId != bookId) flushSession()
        stopNarrationForNavigation()
        defineJob?.cancel()
        val revision = ++navigationSeq
        _state.update { current ->
            val positioned = current.copy(positions = current.positions + (bookId to destination.copy(
                source = if (targetMode == ReaderMode.CHAPTER) PositionSource.CHAPTER else PositionSource.NIBBLE,
            )))
            positioned.copy(
                reader = (active ?: ReaderUi(bookId)).copy(
                    mode = targetMode, audio = NarratorState.IDLE, spokenChar = null,
                    currentBeat = positioned.beatAtPosition(bookId), controlsOpen = false, historyOpen = false,
                    gloss = null, recap = null, sleepMinutes = null, rewardNibble = null,
                    navigationRevision = revision,
                ),
                readingHistory = if (entry == null) current.readingHistory else ReadingHistory.remember(current.readingHistory, entry),
                undoJump = entry,
                lookup = null,
                backStack = if (current.current is Screen.Reader) current.backStack.dropLast(1) + Screen.Reader(bookId)
                    else current.backStack + Screen.Reader(bookId),
            )
        }
        requestSave()
        requestSync()
        refreshAi()
    }

    private fun undoReadingJump() {
        val st = _state.value
        val entry = st.undoJump?.takeIf { st.reader?.bookId == it.position.bookId && st.current is Screen.Reader } ?: return
        jumpReader(entry.position.bookId, entry.position.spineIndex, entry.position.charOffset,
            entry.reason, mode = entry.mode, record = false)
        _state.update { it.copy(undoJump = null) }
    }

    private fun restoreReadingHistory(id: Long) {
        val st = _state.value
        val entry = st.readingHistory.firstOrNull { it.id == id && it.position.bookId == st.reader?.bookId } ?: return
        jumpReader(entry.position.bookId, entry.position.spineIndex, entry.position.charOffset,
            ReadingJumpReason.HISTORY, mode = entry.mode)
    }

    private fun goToNibble(nib: Nibble?) {
        val r = _state.value.reader ?: return
        if (nib == null) return
        stopNarrationForNavigation()
        writePositionAt(r.bookId, nib.spineIndex, nib.startChar, PositionSource.NIBBLE)
        val revision = ++navigationSeq
        _state.update { it.copy(reader = it.reader?.copy(currentBeat = 0, spokenChar = null, audio = NarratorState.IDLE, navigationRevision = revision)) }
        refreshAi()
    }

    /** Select the sentence actually touched; stale callbacks cannot change another page. */
    private fun selectBeat(event: Event.SelectBeat) {
        val s = _state.value
        val r = s.reader ?: return
        if (s.current !is Screen.Reader || r.bookId != event.bookId || r.mode != ReaderMode.NIBBLES ||
            r.navigationRevision != event.navigationRevision || r.audio != NarratorState.IDLE ||
            r.controlsOpen || r.historyOpen || s.lookup != null) return
        val nib = s.currentNibble()?.takeIf { it.index == event.nibbleIndex } ?: return
        val index = nib.beats.indexOfFirst { event.charOffset in it }.takeIf { it >= 0 } ?: return
        val offset = nib.beats[index].first
        if (r.currentBeat == index && s.position(r.bookId)?.charOffset == offset) return
        writePositionAt(r.bookId, nib.spineIndex, offset, PositionSource.NIBBLE)
        _state.update { it.copy(reader = it.reader?.copy(currentBeat = index, gloss = null)) }
        refreshAi()
    }

    private fun advanceBeat() {
        val s = _state.value
        val r = s.reader ?: return
        val nib = s.currentNibble() ?: return
        val nextBeat = (r.currentBeat + 1).coerceAtMost(nib.beats.lastIndex)
        val offset = nib.beats.getOrNull(nextBeat)?.first ?: return
        writePositionAt(r.bookId, nib.spineIndex, offset, PositionSource.NIBBLE)
        _state.update { it.copy(reader = it.reader?.copy(currentBeat = nextBeat)) }
    }

    /** Next nibble — a clear page turn. Crosses into the next chapter; reward at book end. */
    private fun advanceNibble() {
        val s = _state.value
        val cur = s.currentNibble() ?: return
        val next = s.nibbles(s.reader?.bookId).firstOrNull { it.index == cur.index + 1 }
        if (next == null) {
            endSession(finishedNibble = true)
        } else goToNibble(next)
    }

    private fun prevNibble() {
        val s = _state.value
        val cur = s.currentNibble() ?: return
        goToNibble(s.nibbles(s.reader?.bookId).firstOrNull { it.index == cur.index - 1 })
    }

    /** Jump a whole chapter forward/back to the first nibble of that chapter. */
    private fun changeChapter(delta: Int) {
        val s = _state.value
        val r = s.reader ?: return
        val book = s.bookOf(r.bookId) ?: return
        val pos = s.position(r.bookId) ?: return
        val ordinal = book.spine.indexOfFirst { it.index == pos.spineIndex }
        val target = book.spine.getOrNull(ordinal + delta) ?: return
        val firstNib = s.nibbles(r.bookId).firstOrNull { it.spineIndex == target.index }
        stopNarrationForNavigation()
        writePositionAt(r.bookId, target.index, firstNib?.startChar ?: 0, PositionSource.CHAPTER)
        val revision = ++navigationSeq
        _state.update { it.copy(reader = it.reader?.copy(currentBeat = 0, spokenChar = null, audio = NarratorState.IDLE, navigationRevision = revision)) }
        refreshAi()
    }

    /** Jump straight to a chapter picked from the reader's chapter list. */
    private fun goToChapter(spineIndex: Int) {
        val s = _state.value
        val r = s.reader ?: return
        val firstNib = s.nibbles(r.bookId).firstOrNull { it.spineIndex == spineIndex } ?: return
        jumpReader(r.bookId, spineIndex, firstNib.startChar, ReadingJumpReason.CHAPTER)
    }

    private fun handoffToAudio() {
        val s = _state.value
        val r = s.reader ?: return
        val book = s.bookOf(r.bookId) ?: return
        val pos = s.position(r.bookId) ?: return
        val text = book.spine.firstOrNull { it.index == pos.spineIndex }?.plainText ?: return
        _state.update { it.copy(reader = it.reader?.copy(mode = ReaderMode.NIBBLES, controlsOpen = false)) }
        val requestId = "$narrationOwner:${++narrationSeq}"
        activeNarrationRequest = requestId
        narrator.setNowPlaying(book.shortTitle, book.id)
        narrator.speak(text, pos.charOffset, rate = s.audioRate, requestId = requestId)
    }

    /** Re-speak the current chapter from a given char at the current rate. */
    private fun speakFrom(charOffset: Int) {
        val s = _state.value
        val r = s.reader ?: return
        val book = s.bookOf(r.bookId) ?: return
        val pos = s.position(r.bookId) ?: return
        val text = book.spine.firstOrNull { it.index == pos.spineIndex }?.plainText ?: return
        val requestId = "$narrationOwner:${++narrationSeq}"
        activeNarrationRequest = requestId
        narrator.setNowPlaying(book.shortTitle, book.id)
        narrator.speak(text, charOffset.coerceIn(0, text.length), rate = s.audioRate, requestId = requestId)
    }

    private fun audioPlayPause() {
        when (_state.value.reader?.audio ?: NarratorState.IDLE) {
            NarratorState.SPEAKING -> narrator.pause()
            // Resume by re-speaking from the spoken char — picks up a rate changed while paused.
            NarratorState.PAUSED -> speakFrom(_state.value.reader?.spokenChar ?: narrator.spokenChar.value)
            NarratorState.IDLE -> handoffToAudio()
        }
    }

    private val AUDIO_RATES = listOf(0.8f, 1f, 1.25f, 1.5f, 2f)

    /** Cycle narration speed; if the voice is mid-sentence, re-speak at the new rate. */
    private fun cycleAudioRate() {
        val s = _state.value
        val idx = AUDIO_RATES.indexOfFirst { it >= s.audioRate - 0.01f }.coerceAtLeast(0)
        val next = AUDIO_RATES[(idx + 1) % AUDIO_RATES.size]
        _state.update { it.copy(audioRate = next) }
        requestSave()
        if (_state.value.reader?.audio == NarratorState.SPEAKING) {
            speakFrom(s.reader?.spokenChar ?: narrator.spokenChar.value)
        }
    }

    /** Hands-free "back a bit" — restart the sentence the voice is on. */
    private fun restartSentence() {
        val s = _state.value
        val nib = s.currentNibble() ?: return
        val spoken = s.reader?.spokenChar ?: nib.startChar
        val beatStart = nib.beats.lastOrNull { it.first <= spoken }?.first ?: nib.startChar
        speakFrom(beatStart)
    }

    /** Sleep timer: after N minutes the narration pauses where it is (§8 — one position). */
    private fun setSleepTimer(minutes: Int?) {
        sleepJob?.cancel()
        sleepJob = null
        _state.update { it.copy(reader = it.reader?.copy(sleepMinutes = minutes)) }
        if (minutes != null) {
            sleepJob = scope.launch {
                delay(minutes * 60_000L)
                if (_state.value.reader?.audio == NarratorState.SPEAKING) narrator.pause()
                _state.update { it.copy(reader = it.reader?.copy(sleepMinutes = null)) }
            }
        }
    }

    private fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        _state.update { it.copy(reader = it.reader?.copy(sleepMinutes = null)) }
    }

    /** Heart on the current beat: save it, or un-save it if it's already kept. */
    private fun toggleSaveCurrentLine() {
        val s = _state.value
        val r = s.reader ?: return
        val book = s.bookOf(r.bookId) ?: return
        val nib = s.currentNibble() ?: return
        val beat = nib.beats.getOrNull(r.currentBeat.coerceIn(0, nib.beats.lastIndex)) ?: return
        val chapter = book.spine.firstOrNull { it.index == nib.spineIndex } ?: return
        val len = chapter.plainText.length
        val start = beat.first.coerceIn(0, len)
        val end = (beat.last + 1).coerceIn(0, len)
        val existing = s.savedLines.firstOrNull {
            it.bookId == r.bookId && it.spineIndex == nib.spineIndex && it.startChar == start
        }
        _state.update { st ->
            if (existing != null) st.copy(savedLines = st.savedLines.filter { it.id != existing.id })
            else st.copy(
                savedLines = st.savedLines + com.nibble.app.core.domain.SavedLine(
                    id = ++lineSeq, bookId = r.bookId, spineIndex = nib.spineIndex,
                    startChar = start, endChar = end,
                    text = chapter.plainText.substring(start, end).trim(),
                    savedAt = Time.nowMillis(),
                ),
            )
        }
        requestSave()
        requestSync()
    }

    /**
     * "Like" a free-form selection from the Drive-style selection menu. Keyed, like beat
     * saves, by (book, chapter, start) so liking the same span again un-likes it.
     */
    private fun saveSelection(e: Event.SaveSelection) {
        val text = e.text.trim()
        if (text.isEmpty()) return
        val start = minOf(e.startChar, e.endChar)
        val end = maxOf(e.startChar, e.endChar)
        _state.update { st ->
            val existing = st.savedLines.firstOrNull {
                it.bookId == e.bookId && it.spineIndex == e.spineIndex && it.startChar == start
            }
            if (existing != null) st.copy(savedLines = st.savedLines.filter { it.id != existing.id })
            else st.copy(
                savedLines = st.savedLines + com.nibble.app.core.domain.SavedLine(
                    id = ++lineSeq, bookId = e.bookId, spineIndex = e.spineIndex,
                    startChar = start, endChar = end, text = text, savedAt = Time.nowMillis(),
                ),
            )
        }
        requestSave()
        requestSync()
    }

    /** The native PDF viewer (a separate Activity) reports its accrued reading time on
     *  close; record it as a session so PDF reading feeds the same streak/stats as the
     *  nibble reader. Short glances (< 15s) are dropped, matching [endSession]. */
    private fun recordPdfSession(e: Event.RecordPdfSession) {
        if (e.activeSeconds < 15) return
        if (_state.value.bookOf(e.bookId) == null) return
        val id = ++sessionSeq
        val session = Session(id, e.bookId, Time.nowMillis(), e.activeSeconds, 0, ReaderMode.NIBBLES)
        _state.update { it.copy(sessions = it.sessions + session) }
        maybeRecalibrate()
        requestSave()
        requestSync()
    }

    /** Save a quote liked in the native PDF viewer. Keyed by (book, text) so the same
     *  passage isn't duplicated; the page is kept as a locator. */
    private fun savePdfQuote(e: Event.SavePdfQuote) {
        val text = e.text.trim()
        if (text.isEmpty()) return
        if (_state.value.bookOf(e.bookId) == null) return
        _state.update { st ->
            if (st.savedLines.any { it.bookId == e.bookId && it.text == text }) st
            else st.copy(
                savedLines = st.savedLines + com.nibble.app.core.domain.SavedLine(
                    id = ++lineSeq, bookId = e.bookId, spineIndex = 0,
                    startChar = e.page, endChar = e.page, text = text, savedAt = Time.nowMillis(),
                ),
            )
        }
        requestSave()
        requestSync()
    }

    // ---- Dictionary (offline word lookup) ----

    private var defineJob: Job? = null
    private var definitionRequest = 0L

    private fun dismissDefinition() {
        definitionRequest++
        defineJob?.cancel()
        defineJob = null
        _state.update { it.copy(lookup = null) }
    }

    /** Lookup and word selection are transient; they never write reading progress. */
    private fun defineWord(event: Event.DefineWord) {
        val s = _state.value
        val reader = s.reader?.takeIf { s.current is Screen.Reader } ?: return
        if (event.navigationRevision != null && event.navigationRevision != reader.navigationRevision) return
        val norm = com.nibble.app.core.dict.normalizeWord(event.word)
        if (norm.isBlank() || com.nibble.app.core.text.wordAt(norm, 0)?.endExclusive != norm.length) return
        val selection = event.selection
        if (selection != null) {
            val text = s.bookOf(reader.bookId)?.spine?.firstOrNull { it.index == selection.spineIndex }?.plainText ?: return
            if (selection.bookId != reader.bookId || selection.spineIndex != s.position(reader.bookId)?.spineIndex ||
                selection.startChar < 0 || selection.endChar > text.length || selection.endChar <= selection.startChar ||
                com.nibble.app.core.dict.normalizeWord(text.substring(selection.startChar, selection.endChar)) != norm) return
        }
        defineJob?.cancel()
        val request = ++definitionRequest
        val pending = com.nibble.app.core.dict.WordLookup(norm, loading = true, selection = selection)
        _state.update { it.copy(lookup = pending) }
        defineJob = scope.launch {
            val result = try {
                val entry = dictionary.define(norm)
                pending.copy(loading = false, entry = entry, notFound = entry == null || entry.senses.isEmpty())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                pending.copy(loading = false, failed = true)
            }
            _state.update { current ->
                if (request == definitionRequest && current.lookup == pending && current.current is Screen.Reader &&
                    current.reader?.bookId == reader.bookId && current.reader.navigationRevision == reader.navigationRevision) {
                    current.copy(lookup = result)
                } else current
            }
        }
    }

    // ---- Google Drive sync (§ deferred sync layer, now real) ----

    private val oauth = com.nibble.app.core.drive.GoogleOAuth()
    private val driveClient = com.nibble.app.core.drive.DriveClient { freshDriveToken() }
    private var pendingVerifier: String? = null
    /** True when the in-flight Google consent is a full sign-in (identity + Drive),
     *  false when it's only "Connect Drive" for an already-signed-in email/password user. */
    private var pendingGoogleSignIn = false
    private var syncJob: Job? = null
    private var autoSyncJob: Job? = null
    /** A syncable change landed while a sync was in flight — run one more after it. */
    private var dirtyDuringSync = false

    /**
     * Background push after a syncable change (import, saved line, finished book, progress).
     * Debounced so a burst — rapid line saves, reading — collapses into a single sync.
     * No-op when Drive isn't connected; local Room save still happens via [requestSave].
     */
    private fun requestSync() {
        if (_state.value.drive == null) return
        if (syncJob?.isActive == true) { dirtyDuringSync = true; return }
        autoSyncJob?.cancel()
        autoSyncJob = scope.launch {
            delay(4000)
            syncNow()
        }
    }

    /** Valid access token, refreshing (and persisting) when within a minute of expiry. */
    private suspend fun freshDriveToken(): String? {
        val tokens = _state.value.drive ?: return null
        if (tokens.expiresAtMillis > Time.nowMillis() + 60_000) return tokens.accessToken
        val fresh = oauth.refresh(tokens).getOrElse { throw it }
        _state.update { it.copy(drive = fresh) }
        requestSave()
        return fresh.accessToken
    }

    /** "Connect Drive" from You — the user already has an account; only link storage. */
    private fun connectDrive() {
        pendingGoogleSignIn = false
        val pa = oauth.beginAuth()
        pendingVerifier = pa.verifier
        _state.update { it.copy(driveError = null, driveNotice = null) }
        openUrl(pa.url)
    }

    /** "Continue with Google" from the sign-in gate — one consent does identity AND Drive. */
    private fun startGoogleSignIn() {
        pendingGoogleSignIn = true
        val pa = oauth.beginAuth()
        pendingVerifier = pa.verifier
        _state.update { it.copy(authBusy = true, authError = null, authNotice = null, driveError = null) }
        openUrl(pa.url)
    }

    private fun driveAuthCode(code: String?) {
        val verifier = pendingVerifier
        val isSignIn = pendingGoogleSignIn
        if (code == null || verifier == null) {
            _state.update {
                it.copy(
                    driveBusy = false, authBusy = false,
                    driveError = if (isSignIn) null else textResource(Res.string.state_drive_not_connected),
                    authError = if (isSignIn) textResource(Res.string.state_google_cancelled) else null,
                )
            }
            return
        }
        pendingVerifier = null
        pendingGoogleSignIn = false
        _state.update { it.copy(driveBusy = true, authBusy = isSignIn, driveError = null, authError = null) }
        scope.launch {
            oauth.exchangeCode(code, verifier).fold(
                onSuccess = { ga ->
                    // The same consent connected Drive.
                    _state.update { it.copy(drive = ga.tokens, driveBusy = false) }
                    requestSave()
                    // ...and, for the gate flow, established the identity via Firebase.
                    if (isSignIn) {
                        if (ga.idToken == null) {
                            _state.update { it.copy(authBusy = false, authError = textResource(Res.string.state_google_identity_missing)) }
                        } else {
                            auth.signInWithGoogle(ga.idToken).fold(
                                onSuccess = { acc -> _state.update { it.copy(account = acc, authBusy = false) }; requestSave() },
                                onFailure = { e -> _state.update { it.copy(authBusy = false, authError = e.asUiText(textResource(Res.string.state_google_failed))) } },
                            )
                        }
                    }
                    syncNow()   // pulls an existing library down
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            driveBusy = false, authBusy = false,
                            driveError = if (isSignIn) null else (e.asUiText(textResource(Res.string.state_drive_signin_failed))),
                            authError = if (isSignIn) (e.asUiText(textResource(Res.string.state_google_failed))) else null,
                        )
                    }
                },
            )
        }
    }

    private fun disconnectDrive() {
        val tokens = _state.value.drive ?: return
        scope.launch { oauth.revoke(tokens) }   // best-effort
        _state.update { it.copy(drive = null, driveError = null, driveNotice = null, lastSyncMillis = 0, syncedBookIds = emptySet(), syncPhaseLabel = null, syncingBookId = null) }
        requestSave()
    }

    /** The mutable reading state as a sync snapshot (ids travel but aren't identity). */
    private fun localSnapshot(): com.nibble.app.core.drive.SyncSnapshot {
        val s = _state.value
        return com.nibble.app.core.drive.SyncSnapshot(
            positions = s.positions,
            sessions = s.sessions,
            savedLines = s.savedLines,
            finishedBookIds = s.finishedBookIds,
        )
    }

    /** Adopt a merged snapshot: ids are reassigned locally (per-device counters collide). */
    private fun applySnapshot(merged: com.nibble.app.core.drive.SyncSnapshot) {
        _state.update { st ->
            st.copy(
                positions = merged.positions,
                sessions = merged.sessions.map { it.copy(id = ++sessionSeq) },
                savedLines = merged.savedLines.map { it.copy(id = ++lineSeq) },
                finishedBookIds = merged.finishedBookIds,
            )
        }
        requestSave()
    }

    /**
     * Pull → merge → adopt → push. Books travel as their original EPUBs: locals missing
     * remotely are uploaded; remotes missing locally are downloaded and ingested through
     * the same parser as a manual import (identical bytes → identical nibbles → positions
     * stay canonical across devices, §7).
     */
    private fun syncNow() {
        val s = _state.value
        if (s.drive == null || syncJob?.isActive == true) return
        _state.update { it.copy(driveBusy = true, driveError = null, driveNotice = null, syncPhaseLabel = textResource(Res.string.state_checking_drive)) }
        onSyncEvent(com.nibble.app.core.drive.SyncEvent.Started)
        syncJob = scope.launch {
            runCatching {
                val files = driveClient.list().getOrThrow()
                val sync = com.nibble.app.core.drive.SyncMerge

                // 1. Reading state: merge both sides.
                val remoteSnap = files.firstOrNull { it.name == sync.FILE_NAME }
                    ?.let { driveClient.download(it.id).getOrThrow() }
                    ?.let { runCatching { json.decodeFromString<com.nibble.app.core.drive.SyncSnapshot>(it.decodeToString()) }.getOrNull() }
                    ?: com.nibble.app.core.drive.SyncSnapshot()
                val merged = sync.merge(localSnapshot(), remoteSnap)
                applySnapshot(merged)

                val remoteNames = files.map { it.name }.toMutableSet()

                // 2. Books up: imported EPUBs Drive doesn't have yet (one event each).
                var uploaded = 0
                for (b in _state.value.books.filter { it.source == com.nibble.app.core.domain.BookSource.IMPORT }) {
                    if (sync.epubName(b.id) !in remoteNames) {
                        persistence.loadEpubCopy(b.id)?.let { bytes ->
                            _state.update { it.copy(syncingBookId = b.id, syncPhaseLabel = textResource(Res.string.state_uploading, b.shortTitle)) }
                            onSyncEvent(com.nibble.app.core.drive.SyncEvent.Uploading(b.shortTitle))
                            driveClient.upload(sync.epubName(b.id), "application/epub+zip", bytes).getOrThrow()
                            remoteNames += sync.epubName(b.id)
                            uploaded++
                        }
                    }
                }
                _state.update { it.copy(syncingBookId = null) }

                // 3. Books down: remote EPUBs this device doesn't have (Android only for now).
                var downloaded = 0
                if (epubFromBytes != null) {
                    val localIds = _state.value.books.map { it.id }.toSet()
                    for (f in files.filter { sync.isEpubName(it.name) && sync.bookIdOf(it.name) !in localIds }) {
                        val bytes = driveClient.download(f.id).getOrThrow()
                        val book = runCatching { epubFromBytes.invoke(bytes) }.getOrNull() ?: continue
                        _state.update { it.copy(syncPhaseLabel = textResource(Res.string.state_downloading, book.shortTitle)) }
                        onSyncEvent(com.nibble.app.core.drive.SyncEvent.Downloading(book.shortTitle))
                        persistence.saveEpubCopy(book.id, bytes)
                        importBook(book, autoSync = false)   // already in Drive; don't re-sync
                        downloaded++
                    }
                }

                // 4. Push the merged state (delete-and-recreate; no PATCH needed).
                _state.update { it.copy(syncPhaseLabel = textResource(Res.string.state_saving_position)) }
                files.firstOrNull { it.name == sync.FILE_NAME }?.let { driveClient.delete(it.id).getOrThrow() }
                val snapshotBytes = json.encodeToString(localSnapshot()).encodeToByteArray()
                driveClient.upload(sync.FILE_NAME, "application/json", snapshotBytes).getOrThrow()

                // Every imported book now backed by an EPUB in Drive is "synced".
                val syncedIds = _state.value.books
                    .filter { it.source == com.nibble.app.core.domain.BookSource.IMPORT && sync.epubName(it.id) in remoteNames }
                    .map { it.id }.toSet()
                Triple(uploaded, downloaded, _state.value.savedLines.size) to syncedIds
            }.fold(
                onSuccess = { (counts, syncedIds) ->
                    val (up, down, lines) = counts
                    _state.update {
                        it.copy(
                            driveBusy = false,
                            lastSyncMillis = Time.nowMillis(),
                            syncPhaseLabel = null,
                            syncingBookId = null,
                            syncedBookIds = syncedIds,
                            driveNotice = UiText.Joined(
                                buildList {
                                    add(textResource(Res.string.state_synced))
                                    if (up > 0) add(pluralResource(Res.plurals.state_books_uploaded, up, up))
                                    if (down > 0) add(pluralResource(Res.plurals.state_books_downloaded, down, down))
                                    add(pluralResource(Res.plurals.state_lines_kept, lines, lines))
                                },
                                Res.string.state_sync_separator,
                            ),
                        )
                    }
                    onSyncEvent(com.nibble.app.core.drive.SyncEvent.Finished(up, down, lines))
                    requestSave()
                },
                onFailure = { e ->
                    val msg = e.asUiText(textResource(Res.string.state_sync_failed))
                    _state.update { it.copy(driveBusy = false, syncPhaseLabel = null, syncingBookId = null, driveError = msg) }
                    onSyncEvent(com.nibble.app.core.drive.SyncEvent.Failed(msg))
                },
            )
            // Changes that landed while this sync ran get pushed in a quick follow-up.
            if (dirtyDuringSync) {
                dirtyDuringSync = false
                autoSyncJob = scope.launch { delay(1500); syncNow() }
            }
        }
    }

    /**
     * Shared sign-in/sign-up path: validate locally, call the service, and either land
     * the account (popping the auth screen) or surface a PLAIN error verbatim (§11).
     */
    private fun credentialFlow(
        email: String,
        password: String,
        call: suspend (String, String) -> Result<com.nibble.app.core.auth.Account>,
    ) {
        if (_state.value.authBusy) return
        if (email.isBlank() || password.isBlank()) {
            _state.update { it.copy(authError = textResource(Res.string.state_credentials_required), authNotice = null) }
            return
        }
        _state.update { it.copy(authBusy = true, authError = null, authNotice = null) }
        scope.launch {
            val result = call(email, password)
            _state.update { st ->
                result.fold(
                    onSuccess = { acc ->
                        st.copy(
                            authBusy = false,
                            account = acc,
                            backStack = if (st.current == Screen.Auth) st.backStack.dropLast(1) else st.backStack,
                        )
                    },
                    onFailure = { e ->
                        st.copy(authBusy = false, authError = e.asUiText(textResource(Res.string.state_auth_failed)))
                    },
                )
            }
            if (result.isSuccess) requestSave()
        }
    }

    private fun sendPasswordReset(email: String) {
        if (_state.value.authBusy) return
        if (email.isBlank()) {
            _state.update { it.copy(authError = textResource(Res.string.state_email_required), authNotice = null) }
            return
        }
        _state.update { it.copy(authBusy = true, authError = null, authNotice = null) }
        scope.launch {
            val result = auth.sendPasswordReset(email)
            _state.update { st ->
                result.fold(
                    onSuccess = { st.copy(authBusy = false, authNotice = textResource(Res.string.state_reset_sent)) },
                    onFailure = { e -> st.copy(authBusy = false, authError = e.asUiText(textResource(Res.string.state_reset_failed))) },
                )
            }
        }
    }

    /** Remove an imported book and everything that pointed into it. */
    private fun removeBook(id: String) {
        if (_state.value.bookOf(id)?.source == com.nibble.app.core.domain.BookSource.IMPORT) {
            runCatching { persistence.deleteBookImages(id) }
            runCatching { persistence.deleteEpubCopy(id) }
            scope.launch { runCatching { persistence.deleteImportedBook(id) } }
        }
        _state.update { st ->
            val book = st.bookOf(id) ?: return@update st
            if (book.source != com.nibble.app.core.domain.BookSource.IMPORT) return@update st
            val remaining = st.books.filter { it.id != id }
            st.copy(
                books = remaining,
                nibblesByBook = st.nibblesByBook - id,
                positions = st.positions - id,
                savedLines = st.savedLines.filter { it.bookId != id },
                readingHistory = st.readingHistory.filterNot { it.position.bookId == id },
                undoJump = st.undoJump?.takeUnless { it.position.bookId == id },
                finishedBookIds = st.finishedBookIds - id,
                selectedBookId = if (st.selectedBookId == id) remaining.firstOrNull()?.id else st.selectedBookId,
            )
        }
        requestSave()
    }

    /** End the reading session: record it and show the "Nibble down" summary (reward). */
    private fun endSession(finishedNibble: Boolean = false) {
        val s = _state.value
        val r = s.reader ?: return
        if (s.current !is Screen.Reader) return
        stopNarrationForNavigation()
        val nib = s.currentNibble()
        val next = if (finishedNibble && nib != null) s.nibbles(r.bookId).getOrNull(nib.index + 1) else null
        val finishedBook = finishedNibble && nib != null && next == null
        val words = nib?.wordCount ?: 0
        val seconds = r.sessionSeconds.coerceAtLeast(1)   // real elapsed reading time
        val id = ++sessionSeq
        // Rotate the witty lines so the reward never repeats the same roast twice running.
        val praiseIdx = bumpWit("reward.praise")
        val declineIdx = bumpWit("reward.decline")
        val session = Session(id, r.bookId, Time.nowMillis(), seconds, words, r.mode)
        _state.update {
            it.copy(
                sessions = it.sessions + session,
                lastSessionId = id,
                rewardPraiseIndex = praiseIdx,
                declineIndex = declineIdx,
                reader = it.reader?.copy(audio = NarratorState.IDLE, rewardNibble = nib, historyOpen = false),
                undoJump = null,
                positions = if (next == null) it.positions else it.positions + (
                    r.bookId to ReadingPosition(r.bookId, next.spineIndex, next.startChar, Time.nowMillis(), PositionSource.NIBBLE)
                ),
                finishedBookIds = if (finishedBook) it.finishedBookIds + r.bookId else it.finishedBookIds,
                backStack = it.backStack + Screen.Reward(id),
            )
        }
        maybeRecalibrate()
        requestSave()
        requestSync()   // progress, the new session, and any finished book → back up
    }

    /** Re-chunk books when the measured reading rate drifts >15% (§6). Position is by
     *  charOffset, so re-segmenting alone preserves where the reader is. */
    private fun maybeRecalibrate() {
        val s = _state.value
        val rate = com.nibble.app.core.domain.ReadingRate.estimate(s.sessions)
        if (com.nibble.app.core.domain.ReadingRate.shouldResegment(rate, s.wpm)) {
            val map = HashMap<String, List<Nibble>>()
            for (b in s.books) map[b.id] = NibbleEngine.segmentBook(b, rate)
            _state.update { it.copy(wpm = rate, nibblesByBook = map) }
        }
    }

    /** Record accrued reading time when leaving the reader without an explicit finish. */
    private fun flushSession() {
        val r = _state.value.reader ?: return
        if (r.sessionSeconds < 20) return
        val id = ++sessionSeq
        val session = Session(id, r.bookId, Time.nowMillis(), r.sessionSeconds, 0, r.mode)
        _state.update { it.copy(sessions = it.sessions + session) }
        requestSave()
    }

    /** "One more?" — pop the reward and resume reading right where you are, fresh timer. */
    private fun oneMore() {
        _state.update {
            it.copy(
                backStack = if (it.current is Screen.Reward) it.backStack.dropLast(1) else it.backStack,
                reader = it.reader?.copy(sessionSeconds = 0, currentBeat = 0, spokenChar = null, rewardNibble = null),
            )
        }
        refreshAi()
        if (_state.value.reader == null) {
            // Safety: if we lost the reader, reopen the book at its saved position.
            _state.value.positions.keys.firstOrNull()?.let { openReader(it) }
        }
    }

    /** [autoSync] is false when called from the sync DOWNLOAD path (the book is already remote). */
    private fun importBook(book: Book, autoSync: Boolean = true) {
        _state.update { st ->
            val nibs = NibbleEngine.segmentBook(book, st.wpm)
            st.copy(
                books = st.books.filter { it.id != book.id } + book,
                nibblesByBook = st.nibblesByBook + (book.id to nibs),
                importError = null,
            )
        }
        // The one place a book's text is written; the hot save path never carries it again.
        scope.launch { runCatching { persistence.saveImportedBook(book) } }
        requestSave()
        if (autoSync) requestSync()   // a freshly imported book backs itself up
    }

    /**
     * Regenerate on-device text for the current nibble: the "Who?" gloss for a character
     * introduced earlier, and a "previously" recap when resuming mid-book. Both grounded
     * strictly in text before the reader's position (spoiler-safe, §12). Cached per bucket.
     */
    private fun refreshAi() {
        val s = _state.value
        val r = s.reader ?: return
        val book = s.bookOf(r.bookId) ?: return
        val pos = s.position(r.bookId) ?: return
        val chapter = book.spine.firstOrNull { it.index == pos.spineIndex } ?: return
        val nib = s.currentNibble() ?: return
        val len = chapter.plainText.length
        val nibbleText = chapter.plainText.substring(nib.startChar.coerceIn(0, len), nib.endChar.coerceIn(0, len))
        val grounding = chapter.plainText.substring(0, pos.charOffset.coerceIn(0, len))
        scope.launch {
            val name = com.nibble.app.core.domain.HeuristicModel.prominentName(nibbleText, grounding)
            val glossKey = "gloss:${r.bookId}:${pos.spineIndex}:$name"
            val gloss = if (name == null) null
            else aiCache[glossKey] ?: ai.generate(com.nibble.app.core.domain.AiTask.WhoGloss(name), grounding)
                .getOrNull()?.also { aiCache[glossKey] = it }
            val resuming = nib.index > 0 && grounding.length > 600
            val recapKey = "recap:${r.bookId}:${pos.spineIndex}:${pos.charOffset / 2000}"
            val recap = if (!resuming) null
            else aiCache[recapKey] ?: ai.generate(com.nibble.app.core.domain.AiTask.Recap(), grounding)
                .getOrNull()?.also { aiCache[recapKey] = it }
            _state.update { st ->
                if (st.reader?.bookId == r.bookId && st.reader.navigationRevision == r.navigationRevision &&
                    st.position(r.bookId)?.let { it.spineIndex == pos.spineIndex && it.charOffset == pos.charOffset } == true) {
                    st.copy(reader = st.reader.copy(gloss = gloss, recap = recap))
                } else st
            }
            if (gloss != null || recap != null) requestSave()   // persist the generated text (§12)
        }
    }

    private fun requestSave() {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(500)   // debounce (§7: debounce while reading)
            flush()
        }
    }

    /** Fire-and-forget write, for callers without a coroutine. */
    fun saveNow() {
        scope.launch { flush() }
    }

    /** The actual write — suspend so the platform can block on it when backgrounding. */
    suspend fun flush() {
        val s = _state.value
        if (s.booting) return
        val ps = PersistedState(
            onboarded = s.onboarded,
            tier = s.tier,
            theme = s.theme,
            voice = s.voice,
            textScale = s.textScale,
            readerInk = s.readerInk,
            nagEnabled = s.nagEnabled,
            wpm = s.wpm,
            // Imported books are written ONCE at import (their text never re-serializes here).
            importedBooks = emptyList(),
            positions = s.positions,
            sessions = s.sessions,
            readingHistory = s.readingHistory,
            wittyRotation = s.wittyRotation,
            lastNudgeMillis = s.lastNudgeMillis,
            nudgesToday = s.nudgesToday,
            nudgeDayEpoch = s.nudgeDayEpoch,
            aiCache = aiCache.entries.toList().takeLast(80).associate { it.key to it.value },
            savedLines = s.savedLines,
            finishedBookIds = s.finishedBookIds,
            dailyGoalMinutes = s.dailyGoalMinutes,
            audioRate = s.audioRate,
            account = s.account,
            drive = s.drive,
            lastSyncMillis = s.lastSyncMillis,
            syncedBookIds = s.syncedBookIds,
        )
        runCatching { persistence.save(ps) }
        // Shared widget snapshot, written on every position change (§9).
        s.dripSnapshot()?.let { d ->
            runCatching {
                val wd = WidgetData(d.bookId, d.shortTitle, d.chapterLabel.resolveText(), d.excerpt.resolveText(), (d.secondsLeft + 59) / 60)
                persistence.saveWidget(json.encodeToString(wd))
            }
        }
    }
}
