package com.nibble.app.core.design

import com.nibble.app.core.audio.NarratorState
import com.nibble.app.core.data.AppState
import com.nibble.app.core.data.Event
import com.nibble.app.core.data.Screen

/**
 * Feedback follows accepted UI actions, using the store's actual before/after snapshots.
 * Platform intents, scrolling, typing, timer ticks and background completions bypass this policy.
 */
internal fun eventHaptic(event: Event, before: AppState, after: AppState): HapticCue? {
    val reader = before.reader
    val reading = before.current is Screen.Reader && reader != null
    val previousPosition = before.position(reader?.bookId)
    val nextPosition = after.position(after.reader?.bookId)
    val positionChanged = previousPosition?.bookId != nextPosition?.bookId ||
        previousPosition?.spineIndex != nextPosition?.spineIndex || previousPosition?.charOffset != nextPosition?.charOffset
    val navigationChanged = before.backStack != after.backStack
    fun whenChanged(changed: Boolean, cue: HapticCue) = cue.takeIf { changed }

    return when (event) {
        is Event.SelectTier -> whenChanged(before.tier != after.tier, HapticCue.SELECTION)
        is Event.SelectBook -> whenChanged(before.selectedBookId != after.selectedBookId, HapticCue.SELECTION)
        is Event.SelectTab -> whenChanged(before.tab != after.tab, HapticCue.SELECTION)
        is Event.SetMode -> whenChanged(reader?.mode != after.reader?.mode, HapticCue.SELECTION)
        is Event.SetTheme -> whenChanged(before.theme != after.theme, HapticCue.SELECTION)
        is Event.SetVoice -> whenChanged(before.voice != after.voice, HapticCue.SELECTION)
        is Event.SetDailyGoal -> whenChanged(before.dailyGoalMinutes != after.dailyGoalMinutes, HapticCue.SELECTION)

        Event.ToggleNag -> whenChanged(before.nagEnabled != after.nagEnabled,
            if (after.nagEnabled) HapticCue.TOGGLE_ON else HapticCue.TOGGLE_OFF)
        Event.SaveCurrentLine -> whenChanged(before.savedLines != after.savedLines,
            if (after.savedLines.size > before.savedLines.size) HapticCue.CONFIRM else HapticCue.TOGGLE_OFF)
        is Event.DeleteSavedLine -> whenChanged(before.savedLines != after.savedLines, HapticCue.CONFIRM)
        is Event.RemoveBook -> whenChanged(before.books != after.books, HapticCue.CONFIRM)
        Event.ClearReadingHistory -> whenChanged(before.readingHistory != after.readingHistory, HapticCue.CONFIRM)
        Event.UndoReadingJump -> whenChanged(positionChanged || reader?.mode != after.reader?.mode, HapticCue.CONFIRM)

        Event.NextNibble, Event.PrevNibble, Event.NextChapter, Event.PrevChapter,
        is Event.GoToChapter, is Event.OpenReaderAt, is Event.RestoreReadingHistory -> when {
            before.current !is Screen.Reward && after.current is Screen.Reward -> HapticCue.CONFIRM
            positionChanged || navigationChanged || reader?.mode != after.reader?.mode -> HapticCue.SELECTION
            else -> null
        }
        is Event.SelectBeat, Event.TapAdvanceBeat ->
            whenChanged(positionChanged || reader?.currentBeat != after.reader?.currentBeat, HapticCue.SELECTION)

        is Event.DefineWord -> whenChanged(before.lookup != after.lookup && after.lookup != null, HapticCue.LONG_PRESS)
        Event.OpenControls -> whenChanged(reader?.controlsOpen != true && after.reader?.controlsOpen == true, HapticCue.TAP)
        Event.OpenReadingHistory -> whenChanged(reader?.historyOpen != true && after.reader?.historyOpen == true, HapticCue.TAP)
        is Event.OpenReader, Event.OpenSavedLines, Event.OpenAuth, Event.Back, Event.SkipDiagnosis, Event.OneMore, Event.DeclineMore ->
            whenChanged(navigationChanged, HapticCue.TAP)
        Event.Diagnose, Event.StartWithBook ->
            whenChanged(navigationChanged || before.onboarded != after.onboarded, HapticCue.CONFIRM)
        Event.CloseReader, Event.FinishNibble -> when {
            before.current !is Screen.Reward && after.current is Screen.Reward -> HapticCue.CONFIRM
            navigationChanged -> HapticCue.TAP
            else -> null
        }

        Event.HandoffToAudio ->
            HapticCue.TAP.takeIf { reading && before.position(reader?.bookId) != null }
        Event.AudioPlayPause ->
            HapticCue.TAP.takeIf { reading && before.position(reader?.bookId) != null }
        Event.AudioBackToText ->
            HapticCue.TAP.takeIf { reading && reader?.audio != NarratorState.IDLE }
        Event.RestartSentence ->
            HapticCue.SELECTION.takeIf { reading && reader?.audio != NarratorState.IDLE }
        Event.CycleAudioRate -> whenChanged(before.audioRate != after.audioRate, HapticCue.SELECTION)
        is Event.SetSleepTimer -> whenChanged(reader?.sleepMinutes != after.reader?.sleepMinutes,
            if (after.reader?.sleepMinutes == null) HapticCue.TOGGLE_OFF else HapticCue.TOGGLE_ON)

        is Event.SignIn, is Event.SignUp, is Event.SendPasswordReset ->
            HapticCue.TAP.takeIf { before.authConfigured && !before.authBusy }
        Event.SignInWithGoogle ->
            HapticCue.TAP.takeIf { before.authConfigured && before.driveConfigured && !before.authBusy }
        Event.ConnectDrive -> HapticCue.TAP.takeIf { before.driveConfigured && before.drive == null }
        Event.SyncNow -> HapticCue.TAP.takeIf { before.drive != null && !before.driveBusy }
        Event.SignOut -> whenChanged(before.account != null && after.account == null, HapticCue.CONFIRM)
        Event.DisconnectDrive -> whenChanged(before.drive != null && after.drive == null, HapticCue.CONFIRM)

        // Text-size feedback happens once when the slider gesture finishes.
        // System back and dismissing surfaces use the platform's existing behavior.
        else -> null
    }
}
