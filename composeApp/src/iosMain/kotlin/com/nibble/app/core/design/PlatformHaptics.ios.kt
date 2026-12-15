package com.nibble.app.core.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

@Composable
internal actual fun rememberPlatformHapticFeedback(): (HapticCue) -> Unit {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) {
        { cue: HapticCue ->
            feedback.performHapticFeedback(
                when (cue) {
                    HapticCue.TAP -> HapticFeedbackType.VirtualKey
                    HapticCue.SELECTION -> HapticFeedbackType.SegmentTick
                    HapticCue.TOGGLE_ON -> HapticFeedbackType.ToggleOn
                    HapticCue.TOGGLE_OFF -> HapticFeedbackType.ToggleOff
                    HapticCue.CONFIRM -> HapticFeedbackType.Confirm
                    HapticCue.REJECT -> HapticFeedbackType.Reject
                    HapticCue.LONG_PRESS -> HapticFeedbackType.LongPress
                },
            )
        }
    }
}
