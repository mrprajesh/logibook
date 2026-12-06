package app.logibook.voice

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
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
 * phone is offline, the recognizer is missing, or it fails. "Whisper only" in Settings skips
 * Android speech entirely. Must be used from the main thread.
 */
class VoiceInput(
    private val context: Context,
    private val scope: CoroutineScope,
    private val engine: WhisperEngine,
    private val models: ModelStore,
) {
    private val recorder = AudioRecorder()
    private var job: Job? = null
    private var recognizer: SpeechRecognizer? = null
    private var stopRequested = false
    private val _state = MutableStateFlow<VoiceState>(VoiceState.Idle)
    val state: StateFlow<VoiceState> = _state.asStateFlow()

    /**
     * Tap once to start, again to stop. [autoStop] ends after one utterance (commands);
     * without it dictation keeps going, delivering each sentence to [onText], until stopped.
     */
    fun toggle(autoStop: Boolean, prompt: String? = null, onText: (String) -> Unit) {
        when (val s = _state.value) {
            is VoiceState.Recording -> stop(s.engine)
            VoiceState.Transcribing -> Unit
            else -> {
                stopRequested = false
                val native = nativeAvailable()
                val online = online()
                Log.i(TAG, "start: whisperOnly=${models.whisperOnly} nativeAvailable=$native online=$online")
                if (!models.whisperOnly && native && online) {
                    startNative(autoStop, prompt, onText)
                } else {
                    startWhisper(autoStop, prompt, onText, note = null)
                }
            }
        }
    }

    fun cancel() {
        stopRequested = true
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
        if (current == SpeechEngine.ANDROID) recognizer?.stopListening() else recorder.requestStop()
    }

    // --- Android speech ------------------------------------------------------------------------

    private fun nativeAvailable() = SpeechRecognizer.isRecognitionAvailable(context)

    private fun online(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun startNative(autoStop: Boolean, prompt: String?, onText: (String) -> Unit) {
        val r = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { recognizer = it }
        var heardAnything = false
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)

        fun again() = r.startListening(intent)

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
                val s = _state.value as? VoiceState.Recording ?: return
                _state.value = s.copy(partial = text)
            }

            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isNotBlank()) {
                    heardAnything = true
                    onText(text)
                }
                if (!autoStop && !stopRequested) again() else _state.value = VoiceState.Idle
            }

            override fun onError(error: Int) {
                Log.i(TAG, "android speech error ${errorName(error)}")
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> when {
                        !autoStop && !stopRequested -> again()
                        heardAnything || stopRequested -> _state.value = VoiceState.Idle
                        else -> _state.value = VoiceState.Error("Didn't catch that, try again")
                    }
                    // Normal after stopListening()/cancel() on some phones.
                    SpeechRecognizer.ERROR_CLIENT -> if (stopRequested) _state.value = VoiceState.Idle else fallBack(error)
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
        again()
    }

    private companion object {
        const val TAG = "VoiceInput"
    }

    private fun errorName(code: Int) = when (code) {
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "network"
        SpeechRecognizer.ERROR_SERVER, SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> "server"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "busy"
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
                maxMs = if (autoStop) 15_000 else 5 * 60_000,
                stopOnSilenceMs = if (autoStop) 1_500 else 0,
            ) { level ->
                val s = _state.value as? VoiceState.Recording
                _state.value = s?.copy(level = level) ?: VoiceState.Recording(level, SpeechEngine.WHISPER, note = note)
            }
            if (audio.size < AudioRecorder.RATE / 2) {
                _state.value = VoiceState.Idle
                return@launch
            }
            _state.value = VoiceState.Transcribing
            runCatching { engine.transcribe(audio, prompt) }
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
