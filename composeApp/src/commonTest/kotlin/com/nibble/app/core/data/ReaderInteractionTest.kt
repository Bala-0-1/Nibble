package com.nibble.app.core.data

import com.nibble.app.core.audio.NoopNarrator
import com.nibble.app.core.dict.Dictionary
import com.nibble.app.core.dict.WordEntry
import com.nibble.app.core.dict.WordSelection
import com.nibble.app.core.dict.WordSense
import com.nibble.app.core.domain.Book
import com.nibble.app.core.domain.BookSource
import com.nibble.app.core.domain.ReaderMode
import com.nibble.app.core.domain.SpineItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderInteractionTest {
    private val text = ("  A quiet traveller walked along the road. A patient reader waited by the door. " +
        "The afternoon sunlight filled the garden.\n\n").repeat(150)
    private val book = Book(
        id = "reader-interaction", title = "Reading", shortTitle = "Reading", author = "Author",
        source = BookSource.IMPORT, coverGround = 0, coverAccent = 0, onCover = 0, blurb = "",
        spine = listOf(SpineItem(0, "One", text)),
    )
    private val word = "traveller"
    private val start = text.indexOf(word)
    private val selection = WordSelection(book.id, 0, start, start + word.length)
    private fun entry(definition: String) = WordEntry(word, listOf(WordSense("noun", definition)))

    @Test
    fun tappingSelectsTheTouchedSentenceInEitherDirectionAndKeepsSavedLinesAligned() = runTest {
        val store = NibbleStore(backgroundScope, NoopNarrator())
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        val nib = store.state.value.currentNibble()!!
        val revision = store.state.value.reader!!.navigationRevision

        store.onEvent(Event.SelectBeat(book.id, nib.index, nib.beats[3].first + 5, revision))
        assertEquals(3, store.state.value.reader!!.currentBeat)
        assertEquals(nib.beats[3].first, store.state.value.position(book.id)!!.charOffset)
        store.onEvent(Event.SaveCurrentLine)
        assertEquals(nib.beats[3].first, store.state.value.savedLines.single().startChar)

        store.onEvent(Event.SelectBeat(book.id, nib.index, start, revision))
        assertEquals(0, store.state.value.reader!!.currentBeat)
        assertEquals(nib.beats.first().first, store.state.value.position(book.id)!!.charOffset)
        val position = store.state.value.position(book.id)
        store.onEvent(Event.SelectBeat(book.id, nib.index, start, revision))
        assertEquals(position, store.state.value.position(book.id))
        assertTrue(store.state.value.readingHistory.isEmpty())
    }

    @Test
    fun staleOrOutOfPageTapsCannotChangeTheBookmark() = runTest {
        val store = NibbleStore(backgroundScope, NoopNarrator())
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        val nib = store.state.value.currentNibble()!!
        val revision = store.state.value.reader!!.navigationRevision
        val before = store.state.value.position(book.id)
        listOf(
            Event.SelectBeat("another-book", nib.index, start, revision),
            Event.SelectBeat(book.id, nib.index + 1, start, revision),
            Event.SelectBeat(book.id, nib.index, -1, revision),
            Event.SelectBeat(book.id, nib.index, nib.endChar, revision),
            Event.SelectBeat(book.id, nib.index, start, revision - 1),
        ).forEach(store::onEvent)
        assertEquals(before, store.state.value.position(book.id))

        store.onEvent(Event.NextNibble)
        val next = store.state.value.position(book.id)
        store.onEvent(Event.SelectBeat(book.id, nib.index, start, revision))
        assertEquals(next, store.state.value.position(book.id))
    }

    @Test
    fun definitionSelectionDoesNotMoveProgressAndDismissalRestoresReadingInEveryTextMode() = runTest {
        val dictionary = object : Dictionary {
            override suspend fun define(word: String) = entry("A person who travels.")
        }
        val store = NibbleStore(backgroundScope, NoopNarrator(), dictionary = dictionary)
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        for (mode in ReaderMode.entries) {
            store.onEvent(Event.SetMode(mode))
            val reader = store.state.value.reader!!
            val position = store.state.value.position(book.id)
            store.onEvent(Event.DefineWord(word, selection, reader.navigationRevision))
            assertTrue(store.state.value.lookup!!.loading)
            assertEquals(selection, store.state.value.lookup!!.selection)
            runCurrent()
            assertEquals("A person who travels.", store.state.value.lookup!!.entry!!.senses.single().definition)
            store.onEvent(Event.ScrollTo(80, reader.navigationRevision))
            advanceTimeBy(2_000)
            runCurrent()
            assertEquals(position, store.state.value.position(book.id))
            assertEquals(reader.currentBeat, store.state.value.reader!!.currentBeat)
            assertEquals(reader.sessionSeconds, store.state.value.reader!!.sessionSeconds)

            store.onEvent(Event.DismissDefinition)
            assertNull(store.state.value.lookup)
            assertEquals(mode, store.state.value.reader!!.mode)
            assertEquals(position, store.state.value.position(book.id))
        }
    }

    @Test
    fun lookupFailuresCanRetryAndMissingOrEmptyEntriesAreDistinctFromFailure() = runTest {
        var response = 0
        val dictionary = object : Dictionary {
            override suspend fun define(word: String): WordEntry? = when (response) {
                0 -> throw IllegalStateException("Unavailable")
                1 -> entry("Recovered definition")
                2 -> null
                else -> WordEntry(word, emptyList())
            }
        }
        val store = NibbleStore(backgroundScope, NoopNarrator(), dictionary = dictionary)
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        store.onEvent(Event.DefineWord(word, selection))
        runCurrent()
        assertTrue(store.state.value.lookup!!.failed)
        assertFalse(store.state.value.lookup!!.notFound)

        response = 1
        store.onEvent(Event.DefineWord(word, selection))
        runCurrent()
        assertFalse(store.state.value.lookup!!.failed)
        assertEquals("Recovered definition", store.state.value.lookup!!.entry!!.senses.single().definition)
        for (missing in listOf(2, 3)) {
            response = missing
            store.onEvent(Event.DefineWord(word, selection))
            runCurrent()
            assertTrue(store.state.value.lookup!!.notFound)
            assertFalse(store.state.value.lookup!!.failed)
        }
    }

    @Test
    fun dismissedSameWordRequestsCannotOverwriteANewLookupEvenIfTheProviderIgnoresCancellation() = runTest {
        val replies = mutableListOf<Continuation<WordEntry?>>()
        val dictionary = object : Dictionary {
            override suspend fun define(word: String): WordEntry? = suspendCoroutine { replies += it }
        }
        val store = NibbleStore(backgroundScope, NoopNarrator(), dictionary = dictionary)
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        store.onEvent(Event.DefineWord(word, selection))
        runCurrent()
        store.onEvent(Event.DismissDefinition)
        store.onEvent(Event.DefineWord(word, selection))
        runCurrent()

        replies[0].resume(entry("Stale"))
        runCurrent()
        assertTrue(store.state.value.lookup!!.loading)
        replies[1].resume(entry("Current"))
        runCurrent()
        assertEquals("Current", store.state.value.lookup!!.entry!!.senses.single().definition)
        assertEquals(selection, store.state.value.lookup!!.selection)
    }

    @Test
    fun supplementaryUnicodeWordsStillOpenTheDefinitionSheet() = runTest {
        val store = NibbleStore(backgroundScope, NoopNarrator())
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        store.onEvent(Event.DefineWord("𐐀𐐨"))
        assertTrue(store.state.value.lookup!!.loading)
        assertEquals("𐐀𐐨".lowercase(), store.state.value.lookup!!.query)
    }

    @Test
    fun navigationClearsSelectionAndRejectsStaleLongPressCallbacks() = runTest {
        val store = NibbleStore(backgroundScope, NoopNarrator())
        store.onEvent(Event.ImportBook(book))
        store.onEvent(Event.OpenReader(book.id))
        val revision = store.state.value.reader!!.navigationRevision
        store.onEvent(Event.DefineWord(word, selection, revision))
        store.onEvent(Event.NextNibble)
        assertNull(store.state.value.lookup)
        store.onEvent(Event.DefineWord(word, selection, revision))
        assertNull(store.state.value.lookup)
        store.onEvent(Event.DefineWord(word, selection.copy(bookId = "another-book")))
        assertNull(store.state.value.lookup)
    }
}
