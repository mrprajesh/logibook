package app.logibook.reminders

import app.logibook.data.ReminderKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderParserTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 6, 10, 0, 0, 0, zone)
    private fun at(day: Int, h: Int, m: Int) = ZonedDateTime.of(2026, 12, day, h, m, 0, 0, zone).toInstant().toEpochMilli()
    private val nowMs = now.toInstant().toEpochMilli()

    @Test
    fun simpleTimer() {
        val r = ReminderParser.parse("Set a timer for 10 minutes", now)!!
        assertEquals(ParsedReminder("Timer", nowMs + 10 * 60_000, ReminderKind.TIMER), r)
    }

    @Test
    fun relativeReminderWithWords() {
        val r = ReminderParser.parse("remind me to call amma in half an hour", now)!!
        assertEquals(ParsedReminder("Call amma", nowMs + 30 * 60_000, ReminderKind.REMINDER), r)
    }

    @Test
    fun spelledNumbersAndCompoundDuration() {
        val r = ReminderParser.parse("tea in one hour and twenty five minutes", now)!!
        assertEquals("Tea", r.label)
        assertEquals(nowMs + 85 * 60_000, r.triggerAt)
    }

    @Test
    fun absoluteTimeWithPm() {
        val r = ReminderParser.parse("Remind me at 6:30 p.m. to take medicine", now)!!
        assertEquals(ParsedReminder("Take medicine", at(6, 18, 30), ReminderKind.REMINDER), r)
    }

    @Test
    fun ambiguousHourPicksNextOccurrence() {
        // 10:00 now; "at 9" means 21:00 today, not 09:00.
        assertEquals(at(6, 21, 0), ReminderParser.parse("water plants at 9", now)!!.triggerAt)
    }

    @Test
    fun tomorrowMorning() {
        val r = ReminderParser.parse("tomorrow at 7 am wake up", now)!!
        assertEquals(ParsedReminder("Wake up", at(7, 7, 0), ReminderKind.REMINDER), r)
    }

    @Test
    fun pomodoroDefaultsTo25() {
        val r = ReminderParser.parse("start a pomodoro", now)!!
        assertEquals(ParsedReminder("Pomodoro focus", nowMs + 25 * 60_000, ReminderKind.POMODORO), r)
    }

    @Test
    fun noTimeMeansNoReminder() {
        assertNull(ReminderParser.parse("call amma", now))
    }
}
