package com.nibble.app.core.audio

import kotlinx.coroutines.flow.MutableStateFlow

/** Shared state between the foreground [NarrationService] and the app's [AndroidNarrator]. */
object NarrationBus {
    val playback = MutableStateFlow(NarrationPlayback(null, NarratorState.IDLE))
    val state = MutableStateFlow(NarratorState.IDLE)
    val spokenChar = MutableStateFlow(0)

    /** Publish one authoritative event, then mirror it to the legacy UI flows. */
    fun publish(value: NarrationPlayback) {
        playback.value = value
        state.value = value.state
        value.charOffset?.let { spokenChar.value = it }
    }
}
