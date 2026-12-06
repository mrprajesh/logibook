package app.logibook.voice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface VoiceState {
    data object Idle : VoiceState
    data class Recording(val level: Float) : VoiceState
    data object Transcribing : VoiceState
    data class Error(val message: String) : VoiceState
}

/** Record-then-transcribe flow shared by the Diary and Timer screens. */
class VoiceInput(
    private val scope: CoroutineScope,
    private val engine: WhisperEngine,
    private val models: ModelStore,
) {
    private val recorder = AudioRecorder()
    private var job: Job? = null
    private val _state = MutableStateFlow<VoiceState>(VoiceState.Idle)
    val state: StateFlow<VoiceState> = _state.asStateFlow()

    /**
     * Tap once to start, again to stop. With [autoStop] recording also ends after a short pause,
     * which suits one-line commands; dictation leaves it off.
     */
    fun toggle(autoStop: Boolean, prompt: String? = null, onText: (String) -> Unit) {
        when (_state.value) {
            is VoiceState.Recording -> recorder.requestStop()
            VoiceState.Transcribing -> Unit
            else -> start(autoStop, prompt, onText)
        }
    }

    fun cancel() {
        job?.cancel()
        _state.value = VoiceState.Idle
    }

    fun clearError() {
        if (_state.value is VoiceState.Error) _state.value = VoiceState.Idle
    }

    private fun start(autoStop: Boolean, prompt: String?, onText: (String) -> Unit) {
        if (models.active() == null) {
            _state.value = VoiceState.Error("No voice model yet. Open Settings → Voice model to add one.")
            return
        }
        job = scope.launch {
            _state.value = VoiceState.Recording(0f)
            val audio = recorder.record(
                maxMs = if (autoStop) 15_000 else 5 * 60_000,
                stopOnSilenceMs = if (autoStop) 1_500 else 0,
            ) { level -> _state.value = VoiceState.Recording(level) }
            if (audio.size < AudioRecorder.RATE / 2) {
                _state.value = VoiceState.Idle
                return@launch
            }
            _state.value = VoiceState.Transcribing
            val text = runCatching { engine.transcribe(audio, prompt) }
            text.onSuccess {
                _state.value = VoiceState.Idle
                if (!it.isNullOrBlank()) onText(it) else _state.value = VoiceState.Error("Didn't catch that, try again")
            }.onFailure { _state.value = VoiceState.Error(it.message ?: "Transcription failed") }
        }
    }
}
