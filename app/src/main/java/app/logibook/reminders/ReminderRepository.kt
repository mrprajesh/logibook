package app.logibook.reminders

import android.content.Context
import app.logibook.data.ReminderDao
import app.logibook.data.ReminderEntity
import app.logibook.data.ReminderKind
import app.logibook.data.ReminderState
import app.logibook.data.RepeatKind
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderRepository(private val context: Context, private val dao: ReminderDao) {

    fun observeActive() = dao.observeActive()

    suspend fun add(
        text: String,
        kind: ReminderKind,
        triggerAt: Long,
        repeat: RepeatKind = RepeatKind.NONE,
        repeatDays: Int = 0,
        local: LocalDateTime? = null,
    ): ReminderEntity {
        val r = ReminderEntity(
            text = text, kind = kind.name, triggerAt = triggerAt,
            createdAt = System.currentTimeMillis(), state = ReminderState.PENDING.name,
            repeat = repeat.name, repeatDays = repeatDays, localTime = local?.toString(),
        )
        val saved = r.copy(id = dao.insert(r))
        AlarmScheduler.schedule(context, saved)
        return saved
    }

    suspend fun cancel(id: Long) {
        AlarmScheduler.cancel(context, id)
        AlarmSoundService.silence(context, id)
        dao.delete(id)
    }

    /** Called when the alarm fires. Returns the reminder if it should ring. */
    suspend fun markRinging(id: Long): ReminderEntity? {
        val r = dao.get(id) ?: return null
        if (r.state != ReminderState.PENDING.name) return null
        return r.copy(state = ReminderState.RINGING.name).also { dao.update(it) }
    }

    /** Saves an edited reminder and re-arms its alarm. */
    suspend fun update(r: ReminderEntity) {
        AlarmScheduler.cancel(context, r.id)
        dao.update(r)
        if (r.state == ReminderState.PENDING.name) AlarmScheduler.schedule(context, r)
    }

    /** The chime finished: a repeating reminder moves to its next time, others are done. */
    suspend fun markDone(id: Long) {
        val r = dao.get(id) ?: return
        val repeat = RepeatKind.valueOf(r.repeat)
        val local = r.localTime?.let(LocalDateTime::parse)
        if (repeat == RepeatKind.NONE || local == null) {
            dao.update(r.copy(state = ReminderState.DONE.name))
            return
        }
        val next = Recurrence.next(repeat, r.repeatDays, local, LocalDateTime.now())
        update(r.copy(state = ReminderState.PENDING.name, localTime = next.toString(), triggerAt = epoch(next)))
    }

    suspend fun get(id: Long) = dao.get(id)

    /**
     * Alarms don't survive reboots or force-stops; re-register everything still pending. Calendar
     * reminders are recomputed from their wall-clock time, so a time-zone change keeps "6:30 AM".
     */
    suspend fun rescheduleAll() {
        val now = System.currentTimeMillis()
        val nowLocal = LocalDateTime.now()
        dao.getPending().forEach { r ->
            val local = r.localTime?.let(LocalDateTime::parse)
            var fixed = r
            if (local != null) {
                val repeat = RepeatKind.valueOf(r.repeat)
                val when_ = if (repeat != RepeatKind.NONE && !local.isAfter(nowLocal)) Recurrence.next(repeat, r.repeatDays, local, nowLocal) else local
                fixed = r.copy(localTime = when_.toString(), triggerAt = epoch(when_))
                if (fixed != r) dao.update(fixed)
            }
            AlarmScheduler.schedule(context, if (fixed.triggerAt < now) fixed.copy(triggerAt = now + 3_000) else fixed)
        }
    }

    private fun epoch(local: LocalDateTime) = local.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

object ReminderFormat {
    fun kindLabel(kind: String): String = when (kind) {
        ReminderKind.TIMER.name -> "Timer"
        ReminderKind.POMODORO.name -> "Pomodoro"
        else -> "Reminder"
    }

    private val TIME = java.time.format.DateTimeFormatter.ofPattern("h:mm a")
    private val DAY = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM")
    private val DAY_YEAR = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM yyyy")

    /** "Today · 6:30 PM", "Tomorrow · 7:00 AM", "Fri 15 Oct · 6:30 AM", "Fri 15 Oct 2027 · 6:30 AM". */
    fun whenLabel(at: LocalDateTime, today: java.time.LocalDate = java.time.LocalDate.now()): String {
        val d = at.toLocalDate()
        val day = when {
            d == today -> "Today"
            d == today.plusDays(1) -> "Tomorrow"
            d.year == today.year -> at.format(DAY)
            else -> at.format(DAY_YEAR)
        }
        return "$day · ${at.format(TIME)}"
    }

    /** "in 40 min", "in 22 h", "in 3 days", "in 5 weeks", "in 10 months". */
    fun inLabel(ms: Long): String {
        val days = ms / 86_400_000
        return when {
            ms < 3_600_000 -> "in ${(ms / 60_000).coerceAtLeast(1)} min"
            days < 1 -> "in ${ms / 3_600_000} h"
            days < 14 -> "in $days ${if (days == 1L) "day" else "days"}"
            days < 60 -> "in ${days / 7} weeks"
            days < 730 -> "in ${days / 30} months"
            else -> "in ${days / 365} years"
        }
    }

    /** 1:05:09 or 04:59 */
    fun countdown(ms: Long): String {
        val total = (ms.coerceAtLeast(0) + 999) / 1000
        val h = total / 3600
        val m = total % 3600 / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }
}
