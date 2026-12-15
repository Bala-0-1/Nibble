package com.nibble.app.core.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlin.time.TimeSource

/**
 * A compound action can dispatch multiple events (open a book, then start narration).
 * One shared gate prevents stacked feedback, including rapid slider/accessibility callbacks.
 */
internal class HapticEmitter(
    private val play: (HapticCue) -> Unit,
    private val nowMillis: () -> Long,
) {
    private var lastEmission: Long? = null

    fun emit(cue: HapticCue) {
        val now = nowMillis()
        if (lastEmission?.let { now - it < MINIMUM_INTERVAL_MILLIS } == true) return
        lastEmission = now
        play(cue)
    }

    private companion object {
        const val MINIMUM_INTERVAL_MILLIS = 80L
    }
}

@Composable
internal fun rememberAppHapticFeedback(): (HapticCue) -> Unit {
    val platform = rememberPlatformHapticFeedback()
    val latestPlatform by rememberUpdatedState(platform)
    val origin = remember { TimeSource.Monotonic.markNow() }
    val emitter = remember {
        HapticEmitter(
            play = { latestPlatform(it) },
            nowMillis = { origin.elapsedNow().inWholeMilliseconds },
        )
    }
    return remember(emitter) { emitter::emit }
}
