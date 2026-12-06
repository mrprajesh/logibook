package app.logibook.reminders

import android.content.Context
import app.logibook.data.ReminderDao
import app.logibook.data.ReminderEntity
import app.logibook.data.ReminderKind
import app.logibook.data.ReminderState

class ReminderRepository(private val context: Context, private val dao: ReminderDao) {

    fun observeActive() = dao.observeActive()

    suspend fun add(text: String, kind: ReminderKind, triggerAt: Long): ReminderEntity {
        val r = ReminderEntity(
            text = text, kind = kind.name, triggerAt = triggerAt,
            createdAt = System.currentTimeMillis(), state = ReminderState.PENDING.name,
        )
        val saved = r.copy(id = dao.insert(r))
        AlarmScheduler.schedule(context, saved)
        return saved
    }

    suspend fun cancel(id: Long) {
        AlarmScheduler.cancel(context, id)
        AlarmNotifications.dismiss(context, id)
        dao.delete(id)
    }

    /** Called when the alarm fires. Returns the reminder if it should ring. */
    suspend fun markRinging(id: Long): ReminderEntity? {
        val r = dao.get(id) ?: return null
        if (r.state != ReminderState.PENDING.name) return null
        return r.copy(state = ReminderState.RINGING.name).also { dao.update(it) }
    }

    suspend fun stop(id: Long) {
        AlarmNotifications.dismiss(context, id)
        val r = dao.get(id) ?: return
        dao.update(r.copy(state = ReminderState.DONE.name))
    }

    suspend fun snooze(id: Long, minutes: Long = 5) {
        AlarmNotifications.dismiss(context, id)
        val r = dao.get(id) ?: return
        val again = r.copy(state = ReminderState.PENDING.name, triggerAt = System.currentTimeMillis() + minutes * 60_000)
        dao.update(again)
        AlarmScheduler.schedule(context, again)
    }

    suspend fun get(id: Long) = dao.get(id)

    /** Alarms don't survive reboots or force-stops; re-register everything still pending. */
    suspend fun rescheduleAll() {
        val now = System.currentTimeMillis()
        dao.getPending().forEach { r ->
            AlarmScheduler.schedule(context, if (r.triggerAt < now) r.copy(triggerAt = now + 3_000) else r)
        }
    }
}

object ReminderFormat {
    fun kindLabel(kind: String): String = when (kind) {
        ReminderKind.TIMER.name -> "Timer"
        ReminderKind.POMODORO.name -> "Pomodoro"
        else -> "Reminder"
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
