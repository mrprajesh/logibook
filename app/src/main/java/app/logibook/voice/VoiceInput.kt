package app.logibook.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SpeechEngine(val label: String) { ANDROID("Android speech"), WHISPER("whisper (offline)") }

sealed interface VoiceState {
    data object Idle : VoiceState
    data class Recording(val level: Float, val engine: SpeechEngine, val partial: String = "", val note: String? = null) : VoiceState
    data object Transcribing : VoiceState
    data class Error(val message: String) : VoiceState
}

/**
 * Voice input shared by the Diary and Timer screens. Uses Android's speech recognizer (the same
 * one as the keyboard mic: fast, live words) and falls back to on-device whisper.cpp when the
 * recognizer is missing or fails (for example with no network). "Whisper only" in Settings skips
 * Android speech entirely. Must be used from the main thread.
 */
class VoiceInput(
    private val context: Context,
    private val scope: CoroutineScope,
    private val engine: WhisperEngine,
    private val models: ModelStore,
    private val settings: VoiceSettings,
) {
    private val recorder = AudioRecorder()
    private var job: Job? = null
    private var recognizer: SpeechRecognizer? = null
    private var stopRequested = false
    private val main = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow<VoiceState>(VoiceState.Idle)
    val state: StateFlow<VoiceState> = _state.asStateFlow()

    /**
     * Tap once to start, again to stop. [autoStop] ends after one utterance (commands);
     * without it dictation keeps going, delivering each sentence to [onText], until stopped.
     */
    fun toggle(autoStop: Boolean, prompt: String? = null, raw: Boolean = false, onText: (String) -> Unit) {
        // Unless [raw] (used when teaching the dictionary), drop fillers and apply the dictionary.
        val deliver: (String) -> Unit = { heard ->
            val text = if (raw) heard.trim() else settings.clean(heard)
            if (text.isNotEmpty()) onText(text)
        }
        when (val s = _state.value) {
            is VoiceState.Recording -> stop(s.engine)
            VoiceState.Transcribing -> Unit
            else -> {
                stopRequested = false
                val native = nativeAvailable()
                Log.i(TAG, "start: whisperOnly=${models.whisperOnly} nativeAvailable=$native")
                // No online check: Android hides the network from apps without INTERNET, so it
                // always reads as offline. Android speech reports a network error when it truly
                // can't work, and we fall back to whisper then.
                if (!models.whisperOnly && native) {
                    startNative(autoStop, prompt, deliver)
                } else {
                    startWhisper(autoStop, prompt, deliver, note = null)
                }
            }
        }
    }

    fun cancel() {
        stopRequested = true
        main.removeCallbacksAndMessages(null)
        recognizer?.cancel()
        job?.cancel()
        _state.value = VoiceState.Idle
    }

    fun release() {
        cancel()
        recognizer?.destroy()
        recognizer = null
    }

    private fun stop(current: SpeechEngine) {
        stopRequested = true
        main.removeCallbacksAndMessages(null) // drop the silence timer so it can't hit a later session
        if (current == SpeechEngine.ANDROID) recognizer?.stopListening() else recorder.requestStop()
    }

    // --- Android speech ------------------------------------------------------------------------

    private fun nativeAvailable() = SpeechRecognizer.isRecognitionAvailable(context)

    private fun startNative(autoStop: Boolean, prompt: String?, onText: (String) -> Unit) {
        main.removeCallbacksAndMessages(null) // no timers left over from an earlier session
        val r = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { recognizer = it }
        var heardAnything = false
        // Google sometimes shows words live, then ends with "no match"; keep the last ones seen.
        var lastPartial = ""
        // A one-line command keeps listening (restarting after misses) until this time.
        val commandDeadline = System.currentTimeMillis() + COMMAND_WINDOW_MS
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            .apply {
                // Nudge the recognizer towards words from the personal dictionary.
                val hints = settings.dictionary.values.distinct()
                if (hints.isNotEmpty() && android.os.Build.VERSION.SDK_INT >= 33) {
                    putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(hints))
                }
                if (!autoStop) {
                    // Dictation: let natural pauses pass before a segment ends (honoured by Google's recognizer).
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 10_000L)
                } else {
                    // Commands: allow a short pause mid-phrase ("remind me… tomorrow at 6").
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                }
            }

        // Dictation stops after SILENCE_TIMEOUT_MS without any words, so it can't listen forever.
        val silence = Runnable {
            Log.i(TAG, "no words for ${SILENCE_TIMEOUT_MS / 1000}s, stopping")
            stopRequested = true
            r.stopListening()
            _state.value = VoiceState.Idle
        }
        fun heard() {
            if (autoStop) return
            main.removeCallbacks(silence)
            main.postDelayed(silence, SILENCE_TIMEOUT_MS)
        }

        // Restarting straight from a callback can make the service report "busy"; give it a beat.
        fun again() {
            main.postDelayed({ if (!stopRequested) r.startListening(intent) }, 250)
        }

        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.value = VoiceState.Recording(0f, SpeechEngine.ANDROID)
            }

            override fun onRmsChanged(rmsdB: Float) {
                val s = _state.value as? VoiceState.Recording ?: return
                _state.value = s.copy(level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
                if (text.isNotBlank()) {
                    lastPartial = text
                    heard()
                }
                val s = _state.value as? VoiceState.Recording ?: return
                _state.value = s.copy(partial = text)
            }

            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    .orEmpty().ifBlank { lastPartial }
                lastPartial = ""
                if (text.isNotBlank()) {
                    heardAnything = true
                    heard()
                    onText(text)
                }
                if (!autoStop && !stopRequested) again() else _state.value = VoiceState.Idle
            }

            override fun onError(error: Int) {
                Log.i(TAG, "android speech error ${errorName(error)}")
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        val salvaged = lastPartial
                        lastPartial = ""
                        if (salvaged.isNotBlank()) {
                            heardAnything = true
                            onText(salvaged)
                        }
                        when {
                            !autoStop && !stopRequested -> again()
                            heardAnything || stopRequested -> _state.value = VoiceState.Idle
                            // Nothing yet: keep listening for a while before giving up.
                            System.currentTimeMillis() < commandDeadline -> again()
                            else -> _state.value = VoiceState.Error("Didn't catch that, try again")
                        }
                    }
                    // Normal after stopListening()/cancel() on some phones.
                    SpeechRecognizer.ERROR_CLIENT -> if (stopRequested) _state.value = VoiceState.Idle else fallBack(error)
                    // Transient while a previous session winds down: retry instead of switching engines.
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> if (stopRequested) _state.value = VoiceState.Idle else {
                        r.cancel()
                        again()
                    }
                    else -> fallBack(error)
                }
            }

            private fun fallBack(error: Int) {
                r.cancel()
                if (stopRequested) {
                    _state.value = VoiceState.Idle
                    return
                }
                startWhisper(autoStop, prompt, onText, note = "Android speech failed (${errorName(error)}), using offline whisper. Speak again.")
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        _state.value = VoiceState.Recording(0f, SpeechEngine.ANDROID)
        heard() // start the silence clock
        r.startListening(intent)
    }

    private companion object {
        const val TAG = "VoiceInput"
        /** Dictation ends after this long without hearing any words. */
        const val SILENCE_TIMEOUT_MS = 30_000L
        /** A one-line command (Timer) keeps trying to hear you for this long. */
        const val COMMAND_WINDOW_MS = 12_000L
    }

    private fun errorName(code: Int) = when (code) {
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "network"
        SpeechRecognizer.ERROR_SERVER, SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> "server"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "busy"
        SpeechRecognizer.ERROR_NO_MATCH -> "no match"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "no speech"
        SpeechRecognizer.ERROR_CLIENT -> "client"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "permission"
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "language"
        else -> "error $code"
    }

    // --- whisper.cpp ---------------------------------------------------------------------------

    private fun startWhisper(autoStop: Boolean, prompt: String?, onText: (String) -> Unit, note: String?) {
        if (models.active() == null) {
            _state.value = VoiceState.Error(
                (note?.substringBefore(',')?.plus(". ") ?: "") + "No offline voice model yet. Open Settings → Voice model to add one."
            )
            return
        }
        job = scope.launch {
            _state.value = VoiceState.Recording(0f, SpeechEngine.WHISPER, note = note)
            val audio = recorder.record(
                gain = settings.micGain,
                suppressNoise = settings.noiseSuppression,
                maxMs = if (autoStop) 15_000 else 5 * 60_000,
                stopOnSilenceMs = if (autoStop) 1_500 else SILENCE_TIMEOUT_MS,
                startTimeoutMs = if (autoStop) 10_000 else SILENCE_TIMEOUT_MS,
            ) { level ->
                val s = _state.value as? VoiceState.Recording
                _state.value = s?.copy(level = level) ?: VoiceState.Recording(level, SpeechEngine.WHISPER, note = note)
            }
            if (audio.size < AudioRecorder.RATE / 2) {
                _state.value = VoiceState.Idle
                return@launch
            }
            _state.value = VoiceState.Transcribing
            val words = settings.dictionary.values.distinct()
            val fullPrompt = listOfNotNull(prompt, words.takeIf { it.isNotEmpty() }?.joinToString(", ", postfix = ".")).joinToString(" ").ifEmpty { null }
            runCatching { engine.transcribe(audio, fullPrompt) }
                .onSuccess {
                    if (!it.isNullOrBlank()) {
                        _state.value = VoiceState.Idle
                        onText(it)
                    } else {
                        _state.value = VoiceState.Error("Didn't catch that, try again")
                    }
                }
                .onFailure { _state.value = VoiceState.Error(it.message ?: "Transcription failed") }
        }
    }
}
