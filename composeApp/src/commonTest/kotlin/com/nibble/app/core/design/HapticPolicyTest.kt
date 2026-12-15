package com.nibble.app.core.design

import com.nibble.app.core.audio.NarratorState
import com.nibble.app.core.data.AppState
import com.nibble.app.core.data.Event
import com.nibble.app.core.data.ReaderUi
import com.nibble.app.core.data.Screen
import com.nibble.app.core.data.Tab
import com.nibble.app.core.dict.WordLookup
import com.nibble.app.core.domain.PositionSource
import com.nibble.app.core.domain.ReaderMode
import com.nibble.app.core.domain.ReadingPosition
import com.nibble.app.core.domain.SavedLine
import com.nibble.app.core.domain.ThemeChoice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HapticPolicyTest {
    private val position = ReadingPosition("book", 0, 0, 1, PositionSource.NIBBLE)
    private val reading = AppState(
        booting = false,
        reader = ReaderUi("book"),
        positions = mapOf("book" to position),
        backStack = listOf(Screen.Home, Screen.Reader("book")),
    )
    private val line = SavedLine(1, "book", 0, 0, 20, "A saved sentence.", 1)

    @Test
    fun repeatedSelectionsAndIgnoredSentenceTapsStayQuiet() {
        assertNull(eventHaptic(Event.SelectTab(Tab.TODAY), reading, reading))
        assertNull(eventHaptic(Event.SetMode(ReaderMode.NIBBLES), reading, reading))
        assertNull(eventHaptic(Event.SetTheme(ThemeChoice.SYSTEM), reading, reading))
        assertNull(eventHaptic(Event.SelectBeat("old-book", 0, 20, -1), reading, reading))
        assertNull(eventHaptic(Event.NextChapter, reading, reading))
        // Repeating Next sentence at the final beat can refresh metadata without moving.
        val refreshed = reading.copy(positions = mapOf("book" to position.copy(updatedAt = 2, source = PositionSource.CHAPTER)))
        assertNull(eventHaptic(Event.TapAdvanceBeat, reading, refreshed))
        assertNull(eventHaptic(Event.SelectBeat("book", 0, 0, 0), reading, refreshed))
    }

    @Test
    fun acceptedSelectionsUseALightTick() {
        assertEquals(HapticCue.SELECTION, eventHaptic(
            Event.SetMode(ReaderMode.CHAPTER), reading,
            reading.copy(reader = reading.reader!!.copy(mode = ReaderMode.CHAPTER)),
        ))
        assertEquals(HapticCue.SELECTION, eventHaptic(
            Event.SelectTab(Tab.SHELF), reading, reading.copy(tab = Tab.SHELF),
        ))
    }

    @Test
    fun savingUnSavingAndConfirmedDeletionHaveDistinctAcceptedFeedback() {
        val saved = reading.copy(savedLines = listOf(line))
        assertEquals(HapticCue.CONFIRM, eventHaptic(Event.SaveCurrentLine, reading, saved))
        assertEquals(HapticCue.TOGGLE_OFF, eventHaptic(Event.SaveCurrentLine, saved, reading))
        assertEquals(HapticCue.CONFIRM, eventHaptic(Event.DeleteSavedLine(line.id), saved, reading))
        assertNull(eventHaptic(Event.DeleteSavedLine(999), saved, saved))
    }

    @Test
    fun pageTurnsAndFinishingASessionAreDifferentCues() {
        val advanced = reading.copy(positions = mapOf("book" to position.copy(charOffset = 200, updatedAt = 2)))
        assertEquals(HapticCue.SELECTION, eventHaptic(Event.NextNibble, reading, advanced))
        val reward = advanced.copy(backStack = advanced.backStack + Screen.Reward(1))
        assertEquals(HapticCue.CONFIRM, eventHaptic(Event.NextNibble, reading, reward))
        assertEquals(HapticCue.CONFIRM, eventHaptic(Event.CloseReader, reading, reward))
    }

    @Test
    fun longPressFeedbackRequiresAnAcceptedLookup() {
        val opened = reading.copy(lookup = WordLookup("word", loading = true))
        assertEquals(HapticCue.LONG_PRESS, eventHaptic(Event.DefineWord("word"), reading, opened))
        assertNull(eventHaptic(Event.DefineWord("!"), reading, reading))
        assertNull(eventHaptic(Event.DefineWord("word"), opened, opened))
        assertNull(eventHaptic(Event.DismissDefinition, opened, reading))
    }

    @Test
    fun reminderAndSleepTimerFeedbackReflectTheNewState() {
        val disabled = reading.copy(nagEnabled = false)
        assertEquals(HapticCue.TOGGLE_OFF, eventHaptic(Event.ToggleNag, reading, disabled))
        assertEquals(HapticCue.TOGGLE_ON, eventHaptic(Event.ToggleNag, disabled, reading))
        val timer = reading.copy(reader = reading.reader!!.copy(sleepMinutes = 10))
        assertEquals(HapticCue.TOGGLE_ON, eventHaptic(Event.SetSleepTimer(10), reading, timer))
        assertEquals(HapticCue.TOGGLE_OFF, eventHaptic(Event.SetSleepTimer(null), timer, reading))
        assertNull(eventHaptic(Event.SetSleepTimer(null), reading, reading))
    }

    @Test
    fun scrollingContinuousSliderUpdatesAndBackgroundEventsNeverBuzz() {
        val moved = reading.copy(positions = mapOf("book" to position.copy(charOffset = 50)))
        assertNull(eventHaptic(Event.ScrollTo(50, 0), reading, moved))
        assertNull(eventHaptic(Event.SetTextScale(1.2f), reading, reading.copy(textScale = 1.2f)))
        assertNull(eventHaptic(Event.ImportBook(
            com.nibble.app.core.domain.Book("new", "New", "New", "Author",
                com.nibble.app.core.domain.BookSource.IMPORT, 0, 0, 0, "", emptyList()),
        ), reading, moved))
        assertNull(eventHaptic(Event.ClearAuthMessages, reading, reading))
        assertNull(eventHaptic(Event.SystemBack, reading, reading.copy(backStack = listOf(Screen.Home))))
    }

    @Test
    fun pausedAudioControlsStillRespondButUnavailableReaderActionsDoNot() {
        val paused = reading.copy(reader = reading.reader!!.copy(audio = NarratorState.PAUSED))
        assertEquals(HapticCue.TAP, eventHaptic(Event.AudioPlayPause, paused, paused))
        assertEquals(HapticCue.SELECTION, eventHaptic(Event.RestartSentence, paused, paused))
        val home = AppState(backStack = listOf(Screen.Home))
        assertNull(eventHaptic(Event.AudioPlayPause, home, home))
        assertNull(eventHaptic(Event.HandoffToAudio, home, home))
        assertNull(eventHaptic(Event.SyncNow, home, home))
    }

    @Test
    fun compoundActionsEmitOneCueAndTheNextDeliberateActionCanEmitAgain() {
        var clock = 0L
        val played = mutableListOf<HapticCue>()
        val emitter = HapticEmitter(played::add) { clock }
        emitter.emit(HapticCue.TAP) // Open book.
        emitter.emit(HapticCue.TAP) // Start narration in the same click.
        clock = 20
        emitter.emit(HapticCue.SELECTION)
        assertEquals(listOf(HapticCue.TAP), played)
        clock = 100
        emitter.emit(HapticCue.CONFIRM)
        assertEquals(listOf(HapticCue.TAP, HapticCue.CONFIRM), played)
    }
}
