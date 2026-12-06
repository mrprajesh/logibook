package app.logibook.ui.timer

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.logibook.LogiBookApp
import app.logibook.data.ReminderEntity
import app.logibook.data.ReminderKind
import app.logibook.reminders.ReminderParser
import app.logibook.voice.VoiceInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

class TimerViewModel(app: Application) : AndroidViewModel(app) {

    private val logi = app as LogiBookApp
    private val repo = logi.reminders
    val voice = VoiceInput(app, viewModelScope, logi.whisper, logi.models)

    val active: StateFlow<List<ReminderEntity>> = repo.observeActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** What was heard and what it became, shown under the mic. */
    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    fun listen() = voice.toggle(autoStop = true, prompt = PROMPT, onText = ::addFromText)

    fun addFromText(text: String) {
        val parsed = ReminderParser.parse(text, ZonedDateTime.now())
        if (parsed == null) {
            _feedback.value = "Heard “$text”, but no time in it. Try “remind me to call amma in 10 minutes”."
            return
        }
        viewModelScope.launch {
            repo.add(parsed.label, parsed.kind, parsed.triggerAt)
            _feedback.value = "Heard “$text”"
        }
    }

    fun quick(minutes: Long, label: String, kind: ReminderKind) {
        viewModelScope.launch {
            repo.add(label, kind, System.currentTimeMillis() + minutes * 60_000)
            _feedback.value = null
        }
    }

    override fun onCleared() = voice.release()

    fun cancel(id: Long) {
        viewModelScope.launch { repo.cancel(id) }
    }

    fun stop(id: Long) {
        viewModelScope.launch { repo.stop(id) }
    }

    private companion object {
        /** Biases whisper towards the phrasing we parse. */
        const val PROMPT = "Set a timer for 10 minutes. Remind me to call Amma at 6:30 pm. Pomodoro."
    }
}
