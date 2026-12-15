package com.nibble.app.core.data

import com.nibble.app.core.audio.Narrator
import com.nibble.app.core.audio.NarratorState
import com.nibble.app.core.audio.NarrationPlayback
import com.nibble.app.core.audio.NoopNarrator
import com.nibble.app.core.auth.NoopAuthService
import com.nibble.app.core.domain.Book
import com.nibble.app.core.domain.BookSource
import com.nibble.app.core.domain.PositionSource
import com.nibble.app.core.domain.ReaderMode
import com.nibble.app.core.domain.ReadingHistory
import com.nibble.app.core.domain.ReadingHistoryEntry
import com.nibble.app.core.domain.ReadingJumpReason
import com.nibble.app.core.domain.ReadingPosition
import com.nibble.app.core.domain.SpineItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ReadingHistoryTest {
    private val prose = ("A quiet traveller walked along the road. Another traveller followed at a distance.\n\n").repeat(200)
    private val book = Book(
        "history-book", "History Book", "History", "Author", BookSource.IMPORT,
        0, 0, 0, "", listOf(SpineItem(0, "One", prose), SpineItem(1, "Two", prose)),
    )

    private class AsyncNarrator : Narrator {
        override val state = MutableStateFlow(NarratorState.IDLE)
        override val spokenChar = MutableStateFlow(0)
        override val playback = MutableStateFlow(NarrationPlayback(null, NarratorState.IDLE))
        var stops = 0
        var acknowledgeImmediately = true
        var activeRequestId: String? = null
        private var requestedId: String? = null
        private var requestedOffset = 0

        override fun speak(text: String, fromChar: Int, rate: Float, requestId: String) {
            requestedId = requestId
            requestedOffset = fromChar
            if (acknowledgeImmediately) acknowledge()
        }
        fun acknowledge() {
            activeRequestId = requestedId
            state.value = NarratorState.SPEAKING
            emit(requestedOffset)
        }
        fun emit(offset: Int, requestId: String? = activeRequestId) {
            spokenChar.value = offset
            playback.value = NarrationPlayback(requestId, state.value, offset)
        }
        fun publishState(value: NarratorState) {
            state.value = value
            playback.value = NarrationPlayback(activeRequestId, value, spokenChar.value)
        }
        // Deliberately retain the old request/state, like a service awaiting STOP/SPEAK.
        override fun stop() { stops++ }
        override fun pause() { publishState(NarratorState.PAUSED) }
        override fun resume() { publishState(NarratorState.SPEAKING) }
        override fun release() {}
    }

    private class MemoryPersistence(var snapshot: PersistedState) : Persistence {
        override suspend fun load(): PersistedState = snapshot
        override suspend fun save(state: PersistedState) {
            snapshot = state.copy(importedBooks = snapshot.importedBooks)
        }
        override suspend fun saveImportedBook(book: Book) {
            snapshot = snapshot.copy(importedBooks = snapshot.importedBooks.filterNot { it.id == book.id } + book)
        }
        override suspend fun deleteImportedBook(bookId: String) {
            snapshot = snapshot.copy(importedBooks = snapshot.importedBooks.filterNot { it.id == bookId })
        }
    }

    @Test
    fun searchJumpAndUndoRestoreTheExactPositionModeAndSessionTime() = runTest {
        val store = NibbleStore(backgroundScope, NoopNarrator())
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        store.onEvent(Event.TapAdvanceBeat)
        store.onEvent(Event.SetMode(ReaderMode.FEED))
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        val origin = store.state.value.position(book.id)!!
        val seconds = store.state.value.reader!!.sessionSeconds

        store.onEvent(Event.OpenReaderAt(book.id, 1, 120))
        val jumped = store.state.value
        assertEquals(1, jumped.readingHistory.size)
        assertEquals(origin, jumped.undoJump!!.position)
        assertEquals(ReaderMode.FEED, jumped.undoJump!!.mode)
        assertEquals(ReadingJumpReason.SEARCH_RESULT, jumped.undoJump!!.reason)
        assertEquals(seconds, jumped.reader!!.sessionSeconds)
        assertEquals(1, jumped.position(book.id)!!.spineIndex)

        store.onEvent(Event.UndoReadingJump)
        val restored = store.state.value
        assertEquals(origin.spineIndex, restored.position(book.id)!!.spineIndex)
        assertEquals(origin.charOffset, restored.position(book.id)!!.charOffset)
        assertEquals(ReaderMode.FEED, restored.reader!!.mode)
        assertEquals(seconds, restored.reader!!.sessionSeconds)
        assertTrue(restored.reader!!.navigationRevision > jumped.reader!!.navigationRevision)
        assertNull(restored.undoJump)
        assertEquals(1, restored.readingHistory.size)
        assertTrue(restored.sessions.isEmpty())
    }

    @Test
    fun deliberateJumpsCarryReasonsButOrdinaryReadingDoesNotCreateHistory() = runTest {
        val store = NibbleStore(backgroundScope, NoopNarrator())
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        store.onEvent(Event.TapAdvanceBeat)
        store.onEvent(Event.NextNibble)
        store.onEvent(Event.PrevNibble)
        store.onEvent(Event.NextChapter)
        store.onEvent(Event.PrevChapter)
        store.onEvent(Event.SetMode(ReaderMode.CHAPTER))
        store.onEvent(Event.ScrollTo(150, store.state.value.reader!!.navigationRevision))
        assertTrue(store.state.value.readingHistory.isEmpty())

        store.onEvent(Event.OpenReaderAt(book.id, 0, 300, ReadingJumpReason.SAVED_LINE))
        assertEquals(ReadingJumpReason.SAVED_LINE, store.state.value.readingHistory.last().reason)
        assertEquals(150, store.state.value.readingHistory.last().position.charOffset)
        store.onEvent(Event.GoToChapter(1))
        assertEquals(ReadingJumpReason.CHAPTER, store.state.value.readingHistory.last().reason)
        val savedLineOrigin = store.state.value.readingHistory.first()
        store.onEvent(Event.RestoreReadingHistory(savedLineOrigin.id))
        assertEquals(150, store.state.value.position(book.id)!!.charOffset)
        assertEquals(ReadingJumpReason.HISTORY, store.state.value.readingHistory.last().reason)
    }

    @Test
    fun identicalAndInvalidJumpsDoNotStopAudioOrMutateProgressAndHistory() = runTest {
        val narrator = AsyncNarrator()
        val store = NibbleStore(backgroundScope, narrator)
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        store.onEvent(Event.HandoffToAudio)
        runCurrent()
        val before = store.state.value
        val stops = narrator.stops

        store.onEvent(Event.OpenReaderAt(book.id, 99, 20))
        store.onEvent(Event.GoToChapter(99))
        store.onEvent(Event.OpenReaderAt("missing-book", 0, 0))
        store.onEvent(Event.OpenReaderAt(book.id, 0, 0))
        store.onEvent(Event.OpenReaderAt(book.id, 0, -30))

        assertEquals(before.positions, store.state.value.positions)
        assertEquals(before.reader, store.state.value.reader)
        assertEquals(before.readingHistory, store.state.value.readingHistory)
        assertEquals(before.undoJump, store.state.value.undoJump)
        assertEquals(stops, narrator.stops)
    }

    @Test
    fun oldScrollCollectorsCannotOverwriteSameChapterJumpOrUndo() = runTest {
        val store = NibbleStore(backgroundScope, NoopNarrator())
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        store.onEvent(Event.SetMode(ReaderMode.CHAPTER))
        val initialRevision = store.state.value.reader!!.navigationRevision
        store.onEvent(Event.ScrollTo(200, initialRevision))
        store.onEvent(Event.OpenReaderAt(book.id, 0, 500))
        val jumpRevision = store.state.value.reader!!.navigationRevision

        store.onEvent(Event.ScrollTo(10, initialRevision))
        assertEquals(500, store.state.value.position(book.id)!!.charOffset)
        store.onEvent(Event.ScrollTo(600, jumpRevision))
        assertEquals(600, store.state.value.position(book.id)!!.charOffset)
        assertEquals(1, store.state.value.readingHistory.size)
        store.onEvent(Event.UndoReadingJump)
        store.onEvent(Event.ScrollTo(900, jumpRevision))
        assertEquals(200, store.state.value.position(book.id)!!.charOffset)
    }

    @Test
    fun lateAudioCallbacksAreIgnoredWhileNavigatingAndAudioCanBeRestarted() = runTest {
        val narrator = AsyncNarrator()
        val store = NibbleStore(backgroundScope, narrator)
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        store.onEvent(Event.HandoffToAudio)
        runCurrent()
        narrator.emit(80)
        runCurrent()
        assertEquals(80, store.state.value.position(book.id)!!.charOffset)

        store.onEvent(Event.OpenReaderAt(book.id, 1, 20))
        narrator.emit(90)
        narrator.publishState(NarratorState.PAUSED)
        runCurrent()
        assertEquals(20, store.state.value.position(book.id)!!.charOffset)
        assertEquals(1, store.state.value.position(book.id)!!.spineIndex)
        assertEquals(NarratorState.IDLE, store.state.value.reader!!.audio)

        store.onEvent(Event.UndoReadingJump)
        assertEquals(80, store.state.value.position(book.id)!!.charOffset)
        assertEquals(0, store.state.value.position(book.id)!!.spineIndex)
        store.onEvent(Event.HandoffToAudio)
        runCurrent()
        narrator.emit(100)
        runCurrent()
        assertEquals(100, store.state.value.position(book.id)!!.charOffset)
        assertEquals(NarratorState.SPEAKING, store.state.value.reader!!.audio)
    }

    @Test
    fun restartDoesNotAcceptOldAudioBeforeOrAfterTheNewRequestIsAcknowledged() = runTest {
        val narrator = AsyncNarrator()
        val store = NibbleStore(backgroundScope, narrator)
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        store.onEvent(Event.HandoffToAudio)
        runCurrent()
        narrator.emit(80)
        runCurrent()
        val oldRequest = narrator.activeRequestId

        store.onEvent(Event.OpenReaderAt(book.id, 1, 300))
        narrator.acknowledgeImmediately = false
        store.onEvent(Event.HandoffToAudio)
        narrator.emit(90, oldRequest)
        runCurrent()
        assertEquals(300, store.state.value.position(book.id)!!.charOffset)
        assertEquals(NarratorState.IDLE, store.state.value.reader!!.audio)

        narrator.acknowledge()
        runCurrent()
        narrator.emit(95, oldRequest)
        runCurrent()
        assertEquals(300, store.state.value.position(book.id)!!.charOffset)
        narrator.emit(320)
        runCurrent()
        assertEquals(320, store.state.value.position(book.id)!!.charOffset)
        assertEquals(NarratorState.SPEAKING, store.state.value.reader!!.audio)
    }

    @Test
    fun openingAnotherBookRecordsTimeForIdenticalAndDifferentDestinationBookmarks() = runTest {
        val second = book.copy(id = "second-history-book")
        for (offset in listOf(0, 150)) {
            val store = NibbleStore(backgroundScope, NoopNarrator())
            store.onEvent(Event.ImportBook(book))
            store.onEvent(Event.ImportBook(second))
            store.onEvent(Event.OpenReader(book.id))
            runCurrent()
            advanceTimeBy(20_000)
            runCurrent()

            store.onEvent(Event.OpenReaderAt(second.id, 0, offset))

            assertEquals(second.id, store.state.value.reader!!.bookId)
            assertEquals(Screen.Reader(second.id), store.state.value.current)
            assertEquals(2, store.state.value.backStack.size)
            assertEquals(1, store.state.value.sessions.size)
            assertEquals(book.id, store.state.value.sessions.single().bookId)
            assertTrue(store.state.value.sessions.single().activeSeconds >= 20)

            store.onEvent(Event.OpenReader(book.id))
            assertEquals(book.id, store.state.value.reader!!.bookId)
            assertEquals(Screen.Reader(book.id), store.state.value.current)
            assertEquals(2, store.state.value.backStack.size)
        }
    }

    @Test
    fun historyIsBoundedAndClearAffectsOnlyTheCurrentBook() = runTest {
        val store = NibbleStore(backgroundScope, NoopNarrator())
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        for (offset in 1..70) store.onEvent(Event.OpenReaderAt(book.id, 0, offset))
        val history = store.state.value.readingHistory
        assertEquals(ReadingHistory.MAX_ENTRIES, history.size)
        assertEquals(20, history.first().position.charOffset)
        assertEquals(69, history.last().position.charOffset)
        assertEquals(history.size, history.map { it.id }.distinct().size)

        val second = book.copy(id = "another-book")
        store.onEvent(Event.ImportBook(second))
        store.onEvent(Event.OpenReaderAt(second.id, 0, 50))
        store.onEvent(Event.ClearReadingHistory)
        assertTrue(store.state.value.readingHistory.all { it.position.bookId == book.id })
        assertNull(store.state.value.undoJump)
        assertEquals(ReadingHistory.MAX_ENTRIES - 1, store.state.value.readingHistory.size)
    }

    @Test
    fun historyRoundTripsRestartsUsesFreshIdsAndClearAndDeleteStayCleared() = runTest {
        val old = ReadingHistoryEntry(
            42, ReadingPosition(book.id, 0, 25, 1, PositionSource.NIBBLE),
            ReaderMode.CHAPTER, ReadingJumpReason.CHAPTER, 1,
        )
        val persistence = MemoryPersistence(PersistedState(
            onboarded = true, importedBooks = listOf(book),
            positions = mapOf(book.id to ReadingPosition(book.id, 0, 350, 2, PositionSource.NIBBLE)),
            readingHistory = listOf(old),
        ))
        val store = NibbleStore(backgroundScope, NoopNarrator(), persistence, auth = NoopAuthService())
        store.bootstrap()
        store.onEvent(Event.OpenReader(book.id))
        store.onEvent(Event.RestoreReadingHistory(42))
        assertEquals(43L, store.state.value.readingHistory.last().id)
        assertEquals(25, store.state.value.position(book.id)!!.charOffset)
        assertTrue(store.state.value.position(book.id)!!.updatedAt > old.position.updatedAt)
        assertEquals(ReaderMode.CHAPTER, store.state.value.reader!!.mode)
        store.flush()
        assertEquals(store.state.value.readingHistory, persistence.snapshot.readingHistory)

        val restarted = NibbleStore(backgroundScope, NoopNarrator(), persistence, auth = NoopAuthService())
        restarted.bootstrap()
        assertEquals(store.state.value.readingHistory, restarted.state.value.readingHistory)
        assertNull(restarted.state.value.undoJump)
        restarted.onEvent(Event.OpenReader(book.id))
        restarted.onEvent(Event.ClearReadingHistory)
        restarted.flush()
        assertTrue(persistence.snapshot.readingHistory.isEmpty())

        restarted.onEvent(Event.OpenReaderAt(book.id, 1, 70))
        restarted.onEvent(Event.CloseReader)
        restarted.onEvent(Event.RemoveBook(book.id))
        runCurrent()
        restarted.flush()
        assertTrue(persistence.snapshot.readingHistory.isEmpty())
        assertFalse(persistence.snapshot.importedBooks.any { it.id == book.id })
    }

    @Test
    fun backClosesHistoryWithoutLeavingTheReaderAndHistoryTimeIsNotReadingTime() = runTest {
        val store = NibbleStore(backgroundScope, NoopNarrator())
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        store.onEvent(Event.OpenReadingHistory)
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(0, store.state.value.reader!!.sessionSeconds)

        store.onEvent(Event.SystemBack)

        assertIs<Screen.Reader>(store.state.value.current)
        assertFalse(store.state.value.reader!!.historyOpen)
        assertTrue(store.state.value.sessions.isEmpty())
    }

    @Test
    fun revisitingAPlaceReplacesItsHistoryEntryButKeepsDistinctReaderModes() {
        val position = ReadingPosition(book.id, 0, 200, 1, PositionSource.NIBBLE)
        val first = ReadingHistoryEntry(1, position, ReaderMode.NIBBLES, ReadingJumpReason.SEARCH_RESULT, 1)
        val latest = first.copy(id = 2, position = position.copy(updatedAt = 100, source = PositionSource.AUDIO))
        val deduplicated = ReadingHistory.remember(listOf(first), latest)
        assertEquals(listOf(latest), deduplicated)
        val chapter = latest.copy(id = 3, mode = ReaderMode.CHAPTER)
        assertEquals(listOf(latest, chapter), ReadingHistory.remember(deduplicated, chapter))
    }

    @Test
    fun historySnapshotsAreSerializableAndLegacySnapshotsDefaultToEmpty() {
        val entry = ReadingHistoryEntry(
            1, ReadingPosition(book.id, 1, 300, 10, PositionSource.CHAPTER),
            ReaderMode.CHAPTER, ReadingJumpReason.SEARCH_RESULT, 10,
        )
        val state = PersistedState(readingHistory = listOf(entry))
        assertEquals(state, Json.decodeFromString<PersistedState>(Json.encodeToString(PersistedState.serializer(), state)))
        assertTrue(Json.decodeFromString<PersistedState>("{}").readingHistory.isEmpty())
    }
}
