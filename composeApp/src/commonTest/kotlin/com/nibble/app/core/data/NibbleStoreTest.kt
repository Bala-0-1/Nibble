package com.nibble.app.core.data

import com.nibble.app.core.audio.NoopNarrator
import com.nibble.app.core.domain.Book
import com.nibble.app.core.domain.BookSource
import com.nibble.app.core.domain.ReaderMode
import com.nibble.app.core.domain.SpineItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class NibbleStoreTest {
    private val book = Book(
        id = "test-book", title = "Test Book", shortTitle = "Test",
        author = "Author", source = BookSource.IMPORT,
        coverGround = 0, coverAccent = 0, onCover = 0, blurb = "",
        spine = listOf(SpineItem(0, "One", ("A quiet traveller walked along the road.\n\n").repeat(200))),
    )

    @Test
    fun finishingANibbleKeepsItsSummaryAndResumesAtTheNextPosition() = runTest {
        val store = NibbleStore(backgroundScope, NoopNarrator())
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        runCurrent()
        advanceTimeBy(30_000)
        runCurrent()
        val first = store.state.value.currentNibble()!!
        val next = store.state.value.nibbles(book.id)[1]

        store.onEvent(Event.FinishNibble)

        assertIs<Screen.Reward>(store.state.value.current)
        assertEquals(first, store.state.value.reader?.rewardNibble)
        assertTrue(store.state.value.wpm > 220, "The summary must survive rate recalibration")
        assertEquals(next.startChar, store.state.value.position(book.id)?.charOffset)
        store.onEvent(Event.OneMore)
        assertIs<Screen.Reader>(store.state.value.current)
        assertNull(store.state.value.reader?.rewardNibble)
        assertEquals(next.startChar, store.state.value.position(book.id)?.charOffset)
    }

    @Test
    fun sentenceMarkerAndBookmarkStayTogetherAcrossModesAndResume() = runTest {
        val store = NibbleStore(backgroundScope, NoopNarrator())
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        val secondSentence = store.state.value.currentNibble()!!.beats[1].first
        store.onEvent(Event.TapAdvanceBeat)
        assertEquals(secondSentence, store.state.value.position(book.id)?.charOffset)

        store.onEvent(Event.SetMode(ReaderMode.CHAPTER))
        store.onEvent(Event.SetMode(ReaderMode.FEED))
        assertEquals(1, store.state.value.reader?.currentBeat)
        store.onEvent(Event.CloseReader)
        store.onEvent(Event.OpenReader(book.id))
        assertEquals(1, store.state.value.reader?.currentBeat)
    }

    @Test
    fun finishingTheFinalNibbleMarksTheBookFinished() = runTest {
        val store = NibbleStore(backgroundScope, NoopNarrator())
        store.onEvent(Event.ImportBook(book))
        val last = store.state.value.nibbles(book.id).last()
        store.onEvent(Event.OpenReaderAt(book.id, last.spineIndex, last.startChar))

        store.onEvent(Event.FinishNibble)

        assertTrue(store.state.value.isFinished(book.id))
        assertEquals(last, store.state.value.reader?.rewardNibble)
    }

    @Test
    fun leavingEarlyPreservesPositionAndRewardDoesNotCountAsReadingTime() = runTest {
        val store = NibbleStore(backgroundScope, NoopNarrator())
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        runCurrent()
        advanceTimeBy(16_000)
        runCurrent()
        val position = store.state.value.position(book.id)

        store.onEvent(Event.CloseReader)

        assertIs<Screen.Reward>(store.state.value.current)
        assertEquals(position, store.state.value.position(book.id))
        val seconds = store.state.value.reader?.sessionSeconds
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(seconds, store.state.value.reader?.sessionSeconds)
        assertEquals(1, store.state.value.sessions.size)
    }

    @Test
    fun backDismissesADefinitionBeforeClosingTheReader() = runTest {
        val store = NibbleStore(backgroundScope, NoopNarrator())
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        store.onEvent(Event.DefineWord("traveller"))

        store.onEvent(Event.SystemBack)

        assertNull(store.state.value.lookup)
        assertIs<Screen.Reader>(store.state.value.current)
        assertTrue(store.state.value.sessions.isEmpty())
    }
}
