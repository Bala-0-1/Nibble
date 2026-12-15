package com.nibble.app.core.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat

@Composable
internal actual fun rememberPlatformHapticFeedback(): (HapticCue) -> Unit {
    val view = LocalView.current
    return remember(view) {
        { cue: HapticCue ->
            val feedback = when (cue) {
                HapticCue.TAP -> HapticFeedbackConstantsCompat.VIRTUAL_KEY
                HapticCue.SELECTION -> HapticFeedbackConstantsCompat.SEGMENT_TICK
                HapticCue.TOGGLE_ON -> HapticFeedbackConstantsCompat.TOGGLE_ON
                HapticCue.TOGGLE_OFF -> HapticFeedbackConstantsCompat.TOGGLE_OFF
                HapticCue.CONFIRM -> HapticFeedbackConstantsCompat.CONFIRM
                HapticCue.REJECT -> HapticFeedbackConstantsCompat.REJECT
                HapticCue.LONG_PRESS -> HapticFeedbackConstantsCompat.LONG_PRESS
            }
            // Compat supplies older-API fallbacks; default flags preserve system/view preferences.
            ViewCompat.performHapticFeedback(view, feedback)
        }
    }
}
