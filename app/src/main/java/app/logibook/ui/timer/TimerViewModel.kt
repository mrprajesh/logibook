package app.logibook.ui.timer

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.logibook.LogiBookApp
import app.logibook.data.ReminderEntity
import app.logibook.data.ReminderKind
import app.logibook.data.RepeatKind
import app.logibook.reminders.ParsedReminder
import app.logibook.reminders.Recurrence
import app.logibook.reminders.ReminderParser
import app.logibook.voice.VoiceInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class TimerViewModel(app: Application) : AndroidViewModel(app) {

    private val logi = app as LogiBookApp
    private val repo = logi.reminders
    val voice = VoiceInput(app, viewModelScope, logi.whisper, logi.models, logi.voiceSettings)

    val active: StateFlow<List<ReminderEntity>> = repo.observeActive()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** What was heard and what it became, shown under the mic. */
    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    /** A reminder waiting for confirmation (far away, repeating, or missing a title or day). */
    private val _draft = MutableStateFlow<ParsedReminder?>(null)
    val draft: StateFlow<ParsedReminder?> = _draft.asStateFlow()

    fun listen() = voice.toggle(autoStop = true, prompt = PROMPT, onText = ::addFromText)

    fun addFromText(text: String) {
        val parsed = ReminderParser.parse(text, ZonedDateTime.now())
        when {
            parsed == null -> _feedback.value = "Heard “$text”, but no time in it. Try “remind me to call amma tomorrow at 6 pm”."
            parsed.inPast -> _feedback.value = "Heard “$text”, but that time has already passed."
            needsConfirm(parsed) -> {
                _draft.value = parsed
                _feedback.value = "Heard “$text”"
            }
            else -> {
                save(parsed)
                _feedback.value = "Heard “$text”"
            }
        }
    }

    private fun needsConfirm(p: ParsedReminder) =
        p.label.isBlank() || p.needsDay != null || p.repeat != RepeatKind.NONE ||
            p.triggerAt - System.currentTimeMillis() > DAY_MS

    /** Confirms the draft, with the title and day the card asked for when they were missing. */
    fun confirmDraft(title: String, day: LocalDate?) {
        val d = _draft.value ?: return
        var local = d.local
        if (d.needsDay != null) {
            val picked = day ?: return
            local = picked.atTime(d.local!!.toLocalTime())
        }
        val trigger = local?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli() ?: d.triggerAt
        save(d.copy(label = title.trim().ifEmpty { "Reminder" }, local = local, needsDay = null, triggerAt = trigger))
        _draft.value = null
    }

    fun cancelDraft() {
        _draft.value = null
    }

    private fun save(p: ParsedReminder) = viewModelScope.launch {
        repo.add(p.label, p.kind, p.triggerAt, p.repeat, p.repeatDays, p.local)
    }

    fun quick(minutes: Long, label: String, kind: ReminderKind) {
        viewModelScope.launch {
            repo.add(label, kind, System.currentTimeMillis() + minutes * 60_000)
            _feedback.value = null
        }
    }

    /** Saves an edit from the long-press menu. */
    fun edit(r: ReminderEntity, title: String, at: LocalDateTime, repeat: RepeatKind, days: Int) {
        val first = if (repeat == RepeatKind.NONE) at else Recurrence.next(repeat, days, at, LocalDateTime.now().minusSeconds(1).let { now ->
            // Keep a future start date the user picked; otherwise the next occurrence from now.
            if (at.isAfter(now)) at.minusSeconds(1) else now
        })
        viewModelScope.launch {
            repo.update(
                r.copy(
                    text = title.trim().ifEmpty { r.text },
                    localTime = first.toString(),
                    triggerAt = first.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    repeat = repeat.name,
                    repeatDays = days,
                    kind = if (r.kind == ReminderKind.TIMER.name) ReminderKind.REMINDER.name else r.kind,
                )
            )
        }
    }

    override fun onCleared() = voice.release()

    fun cancel(id: Long) {
        viewModelScope.launch { repo.cancel(id) }
    }

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
        /** Biases whisper towards the phrasing we parse. */
        const val PROMPT = "Set a timer for 10 minutes. Remind me to call Amma tomorrow at 6:30 pm. Every Monday. Pomodoro."
    }
}
