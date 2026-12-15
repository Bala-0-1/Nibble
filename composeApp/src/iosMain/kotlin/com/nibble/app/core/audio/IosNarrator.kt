package com.nibble.app.core.audio

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.useContents
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionModeSpokenAudio
import platform.AVFAudio.setActive
import platform.AVFAudio.AVSpeechBoundary.AVSpeechBoundaryImmediate
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechSynthesizerDelegateProtocol
import platform.AVFAudio.AVSpeechUtterance
import platform.Foundation.NSRange
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * iosMain narrator (§8): AVSpeechSynthesizer + delegate. willSpeakRangeOfSpeechString
 * gives an NSRange; we add the base offset so [spokenChar] is the absolute charOffset.
 * Both platforms report ranges in UTF-16 units, matching the parser's indices.
 */
@OptIn(ExperimentalForeignApi::class)
class IosNarrator : Narrator {

    private val _playback = MutableStateFlow(NarrationPlayback(null, NarratorState.IDLE))
    override val playback: StateFlow<NarrationPlayback> = _playback

    private val _state = MutableStateFlow(NarratorState.IDLE)
    override val state: StateFlow<NarratorState> = _state

    private val _spokenChar = MutableStateFlow(0)
    override val spokenChar: StateFlow<Int> = _spokenChar

    private data class ActiveSpeech(
        val generation: Long,
        val requestId: String,
        val utterance: AVSpeechUtterance,
        val baseOffset: Int,
    )

    private var speechGeneration = 0L
    private var currentRequestId: String? = null
    private var activeSpeech: ActiveSpeech? = null
    private val synth = AVSpeechSynthesizer()
    private var fullText: String = ""
    private var baseOffset: Int = 0
    private var rate: Float = 1f

    private val delegate = object : NSObject(), AVSpeechSynthesizerDelegateProtocol {
        override fun speechSynthesizer(
            synthesizer: AVSpeechSynthesizer,
            willSpeakRangeOfSpeechString: CValueRange,
            utterance: AVSpeechUtterance,
        ) {
            val loc = willSpeakRangeOfSpeechString.useContents { location.toInt() }
            onActiveUtterance(utterance) { speech ->
                publishPlayback(NarrationPlayback(speech.requestId, NarratorState.SPEAKING, speech.baseOffset + loc))
            }
        }

        @ObjCSignatureOverride
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didStartSpeechUtterance: AVSpeechUtterance) {
            onActiveUtterance(didStartSpeechUtterance) { speech ->
                publishPlayback(NarrationPlayback(speech.requestId, NarratorState.SPEAKING, _spokenChar.value))
            }
        }

        @ObjCSignatureOverride
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didFinishSpeechUtterance: AVSpeechUtterance) {
            onActiveUtterance(didFinishSpeechUtterance) { speech ->
                invalidateSpeech()
                publishPlayback(NarrationPlayback(speech.requestId, NarratorState.IDLE, _spokenChar.value))
            }
        }
    }

    /** Check and publish delegate updates on the same queue as the store's playback actions. */
    private fun onActiveUtterance(utterance: AVSpeechUtterance, action: (ActiveSpeech) -> Unit) {
        dispatch_async(dispatch_get_main_queue()) {
            val speech = activeSpeech ?: return@dispatch_async
            if (speech.generation != speechGeneration || speech.requestId != currentRequestId || speech.utterance !== utterance) return@dispatch_async
            action(speech)
        }
    }

    private fun publishPlayback(value: NarrationPlayback) {
        _playback.value = value
        _state.value = value.state
        value.charOffset?.let { _spokenChar.value = it }
    }

    private fun invalidateSpeech() {
        speechGeneration++
        activeSpeech = null
    }

    init {
        synth.delegate = delegate
        runCatching {
            val session = AVAudioSession.sharedInstance()
            session.setCategory(AVAudioSessionCategoryPlayback, AVAudioSessionModeSpokenAudio, 0uL, null)
            session.setActive(true, null)
        }
    }

    override fun speak(text: String, fromChar: Int, rate: Float, requestId: String) {
        currentRequestId = requestId
        fullText = text
        this.rate = rate
        startFrom(fromChar)
    }

    private fun startFrom(fromChar: Int) {
        val requestId = currentRequestId ?: return
        // Invalidate BEFORE stopping: the synthesizer can still report the old utterance.
        invalidateSpeech()
        synth.stopSpeakingAtBoundary(AVSpeechBoundaryImmediate)
        baseOffset = fromChar.coerceIn(0, fullText.length)
        val utterance = AVSpeechUtterance.speechUtteranceWithString(fullText.substring(baseOffset))
        utterance.rate = 0.5f * rate
        activeSpeech = ActiveSpeech(speechGeneration, requestId, utterance, baseOffset)
        publishPlayback(NarrationPlayback(requestId, NarratorState.SPEAKING, baseOffset))
        synth.speakUtterance(utterance)
    }

    override fun pause() {
        invalidateSpeech()
        synth.stopSpeakingAtBoundary(AVSpeechBoundaryImmediate)
        publishPlayback(NarrationPlayback(currentRequestId, NarratorState.PAUSED, _spokenChar.value))
    }

    override fun resume() {
        startFrom(_spokenChar.value)
    }

    override fun stop() {
        invalidateSpeech()
        synth.stopSpeakingAtBoundary(AVSpeechBoundaryImmediate)
        publishPlayback(NarrationPlayback(currentRequestId, NarratorState.IDLE, _spokenChar.value))
    }

    override fun release() {
        invalidateSpeech()
        synth.stopSpeakingAtBoundary(AVSpeechBoundaryImmediate)
        publishPlayback(NarrationPlayback(currentRequestId, NarratorState.IDLE, _spokenChar.value))
    }
}

/** Alias for the NSRange CValue delegate parameter. */
@OptIn(ExperimentalForeignApi::class)
private typealias CValueRange = kotlinx.cinterop.CValue<NSRange>
