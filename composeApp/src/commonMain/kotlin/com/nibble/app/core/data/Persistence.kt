package com.nibble.app.core.data

import com.nibble.app.core.auth.Account
import com.nibble.app.core.data.db.AiCacheEntity
import com.nibble.app.core.data.db.FinishedBookEntity
import com.nibble.app.core.data.db.ImportedBookEntity
import com.nibble.app.core.data.db.ImportedChapterEntity
import com.nibble.app.core.data.db.NibbleDb
import com.nibble.app.core.data.db.PositionEntity
import com.nibble.app.core.data.db.PrefsEntity
import com.nibble.app.core.data.db.SavedLineEntity
import com.nibble.app.core.data.db.SessionEntity
import com.nibble.app.core.domain.AttentionTier
import com.nibble.app.core.domain.Book
import com.nibble.app.core.domain.BookSource
import com.nibble.app.core.domain.ImageAnchor
import com.nibble.app.core.domain.PositionSource
import com.nibble.app.core.domain.ReaderMode
import com.nibble.app.core.domain.ReadingHistoryEntry
import com.nibble.app.core.domain.ReadingPosition
import com.nibble.app.core.domain.SavedLine
import com.nibble.app.core.domain.Session
import com.nibble.app.core.domain.SpineItem
import com.nibble.app.core.domain.ThemeChoice
import com.nibble.app.core.domain.Voice
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Platform-provided storage. Backed by Room ([RoomPersistence]); [PersistedState] remains
 * the carrier between the store and persistence (and the decode target for the one-time
 * migration from the pre-Room JSON snapshot).
 */
interface Persistence {
    /** Everything the store needs at bootstrap, imported books included. */
    suspend fun load(): PersistedState?
    /** The hot path: small rows only — imported-book text is NOT written here. */
    suspend fun save(state: PersistedState)
    /** Heavy rows, written once at import / removed on delete. */
    suspend fun saveImportedBook(book: Book) {}
    suspend fun deleteImportedBook(bookId: String) {}
    /** The ORIGINAL imported EPUB bytes, kept so Drive sync can upload them verbatim. */
    fun saveEpubCopy(bookId: String, bytes: ByteArray) {}
    fun loadEpubCopy(bookId: String): ByteArray? = null
    fun deleteEpubCopy(bookId: String) {}
    /** Write the shared widget snapshot (§9) so the widget never queries the DB. */
    fun saveWidget(json: String) {}
    /** Delete a removed import's extracted cover/illustrations. Default: nothing stored. */
    fun deleteBookImages(bookId: String) {}
}

class NoopPersistence : Persistence {
    private var mem: PersistedState? = null
    private val imports = LinkedHashMap<String, Book>()
    override suspend fun load(): PersistedState? = mem?.copy(importedBooks = imports.values.toList())
    override suspend fun save(state: PersistedState) { mem = state }
    override suspend fun saveImportedBook(book: Book) { imports[book.id] = book }
    override suspend fun deleteImportedBook(bookId: String) { imports.remove(bookId) }
}

/** The shared snapshot the home-screen widget renders from (§9). */
@Serializable
data class WidgetData(
    val bookId: String,
    val title: String,
    val chapter: String,
    val excerpt: String,
    val minutesLeft: Int,
)

/** The mutable state that survives restarts. Catalog books are re-ingested, not stored. */
@Serializable
data class PersistedState(
    val version: Int = 1,
    val onboarded: Boolean = false,
    val tier: AttentionTier? = null,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val voice: Voice = Voice.DRY,
    val textScale: Float = 1f,
    val nagEnabled: Boolean = true,
    val wpm: Int = 220,
    val importedBooks: List<Book> = emptyList(),
    val positions: Map<String, ReadingPosition> = emptyMap(),
    val sessions: List<Session> = emptyList(),
    val wittyRotation: Map<String, Int> = emptyMap(),
    val lastNudgeMillis: Long = 0L,
    val nudgesToday: Int = 0,
    val nudgeDayEpoch: Int = 0,
    val aiCache: Map<String, String> = emptyMap(),
    val savedLines: List<SavedLine> = emptyList(),
    val finishedBookIds: Set<String> = emptySet(),
    val dailyGoalMinutes: Int = 10,
    val audioRate: Float = 1f,
    val account: Account? = null,
    val drive: com.nibble.app.core.drive.DriveTokens? = null,
    val lastSyncMillis: Long = 0,
    val syncedBookIds: Set<String> = emptySet(),
    /** Navigation jumps stay on this device; they are not part of Drive sync. */
    val readingHistory: List<ReadingHistoryEntry> = emptyList(),
)

/**
 * Room-backed persistence. On first load with an empty DB it migrates the legacy JSON
 * snapshot (pre-Room builds) into tables, then archives the file — streaks survive.
 */
open class RoomPersistence(
    private val db: NibbleDb,
    private val legacyJson: () -> String? = { null },
    private val archiveLegacy: () -> Unit = {},
) : Persistence {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override suspend fun load(): PersistedState? {
        val dao = db.dao()
        val prefs = dao.prefs() ?: return migrateLegacy()
        val imported = dao.importedBooks().map { b ->
            Book(
                id = b.id, title = b.title, shortTitle = b.shortTitle, author = b.author,
                source = BookSource.IMPORT,
                coverGround = b.coverGround, coverAccent = b.coverAccent, onCover = b.onCover,
                blurb = b.blurb, coverPath = b.coverPath,
                spine = dao.chaptersOf(b.id).map { ch ->
                    SpineItem(
                        index = ch.idx, title = ch.title, plainText = ch.plainText,
                        images = decodeOr(ch.imagesJson, emptyList()),
                    )
                },
            )
        }
        return PersistedState(
            onboarded = prefs.onboarded,
            tier = prefs.tier?.let { enumOr<AttentionTier>(it, AttentionTier.DEEP_FRIED) },
            theme = enumOr(prefs.theme, ThemeChoice.SYSTEM),
            voice = enumOr(prefs.voice, Voice.DRY),
            textScale = prefs.textScale,
            nagEnabled = prefs.nagEnabled,
            wpm = prefs.wpm,
            importedBooks = imported,
            positions = dao.positions().associate {
                it.bookId to ReadingPosition(it.bookId, it.spineIndex, it.charOffset, it.updatedAt, enumOr(it.source, PositionSource.NIBBLE))
            },
            sessions = dao.sessions().map {
                Session(it.id, it.bookId, it.startedAt, it.activeSeconds, it.words, enumOr(it.mode, ReaderMode.NIBBLES))
            },
            wittyRotation = decodeOr(prefs.wittyRotationJson, emptyMap()),
            lastNudgeMillis = prefs.lastNudgeMillis,
            nudgesToday = prefs.nudgesToday,
            nudgeDayEpoch = prefs.nudgeDayEpoch,
            aiCache = dao.aiCache().associate { it.key to it.value },
            savedLines = dao.savedLines().map {
                SavedLine(it.id, it.bookId, it.spineIndex, it.startChar, it.endChar, it.text, it.savedAt)
            },
            finishedBookIds = dao.finishedBookIds().toSet(),
            dailyGoalMinutes = prefs.dailyGoalMinutes,
            audioRate = prefs.audioRate,
            account = prefs.accountJson?.let { decodeOr<Account?>(it, null) },
            drive = prefs.driveJson?.let { decodeOr<com.nibble.app.core.drive.DriveTokens?>(it, null) },
            lastSyncMillis = prefs.lastSyncMillis,
            syncedBookIds = decodeOr(prefs.syncedBookIdsJson, emptySet<String>()),
            readingHistory = decodeOr(prefs.readingHistoryJson, emptyList<ReadingHistoryEntry>()),
        )
    }

    override suspend fun save(state: PersistedState) {
        db.dao().saveSnapshot(
            prefs = PrefsEntity(
                id = 0,
                onboarded = state.onboarded,
                tier = state.tier?.name,
                theme = state.theme.name,
                voice = state.voice.name,
                textScale = state.textScale,
                nagEnabled = state.nagEnabled,
                wpm = state.wpm,
                wittyRotationJson = json.encodeToString(state.wittyRotation),
                lastNudgeMillis = state.lastNudgeMillis,
                nudgesToday = state.nudgesToday,
                nudgeDayEpoch = state.nudgeDayEpoch,
                dailyGoalMinutes = state.dailyGoalMinutes,
                audioRate = state.audioRate,
                accountJson = state.account?.let { json.encodeToString(it) },
                driveJson = state.drive?.let { json.encodeToString(it) },
                lastSyncMillis = state.lastSyncMillis,
                syncedBookIdsJson = json.encodeToString(state.syncedBookIds),
                readingHistoryJson = json.encodeToString(state.readingHistory),
            ),
            positions = state.positions.values.map {
                PositionEntity(it.bookId, it.spineIndex, it.charOffset, it.updatedAt, it.source.name)
            },
            sessions = state.sessions.map {
                SessionEntity(it.id, it.bookId, it.startedAt, it.activeSeconds, it.words, it.mode.name)
            },
            savedLines = state.savedLines.map {
                SavedLineEntity(it.id, it.bookId, it.spineIndex, it.startChar, it.endChar, it.text, it.savedAt)
            },
            finished = state.finishedBookIds.map { FinishedBookEntity(it) },
            aiCache = state.aiCache.map { (k, v) -> AiCacheEntity(k, v) },
        )
    }

    override suspend fun saveImportedBook(book: Book) {
        db.dao().saveImportedBook(
            book = ImportedBookEntity(
                id = book.id, title = book.title, shortTitle = book.shortTitle, author = book.author,
                coverGround = book.coverGround, coverAccent = book.coverAccent, onCover = book.onCover,
                blurb = book.blurb, coverPath = book.coverPath,
            ),
            chapters = book.spine.map { ch ->
                ImportedChapterEntity(book.id, ch.index, ch.title, ch.plainText, json.encodeToString(ch.images))
            },
        )
    }

    override suspend fun deleteImportedBook(bookId: String) {
        db.dao().removeImportedBook(bookId)
    }

    /** First run after the upgrade: decode the JSON era, write it into tables, archive. */
    private suspend fun migrateLegacy(): PersistedState? {
        val legacy = legacyJson() ?: return null
        val state = runCatching { json.decodeFromString<PersistedState>(legacy) }.getOrNull() ?: return null
        save(state)
        state.importedBooks.forEach { saveImportedBook(it) }
        runCatching { archiveLegacy() }
        return state
    }

    private inline fun <reified T> decodeOr(text: String, fallback: T): T =
        runCatching { json.decodeFromString<T>(text) }.getOrElse { fallback }

    private inline fun <reified T : Enum<T>> enumOr(name: String, fallback: T): T =
        runCatching { enumValueOf<T>(name) }.getOrElse { fallback }
}
