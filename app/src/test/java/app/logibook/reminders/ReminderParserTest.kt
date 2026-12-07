package app.logibook.reminders

import app.logibook.data.ReminderKind
import app.logibook.data.RepeatKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderParserTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    // Sunday 6 Dec 2026, 10:00
    private val now = ZonedDateTime.of(2026, 12, 6, 10, 0, 0, 0, zone)
    private val nowMs = now.toInstant().toEpochMilli()
    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int) = LocalDateTime.of(y, mo, d, h, mi)
    private fun ms(dt: LocalDateTime) = dt.atZone(zone).toInstant().toEpochMilli()
    private fun p(s: String) = ReminderParser.parse(s, now)!!

    // --- countdowns (unchanged behaviour) ---

    @Test
    fun simpleTimer() {
        assertEquals(ParsedReminder("Timer", nowMs + 10 * 60_000, ReminderKind.TIMER), p("Set a timer for 10 minutes"))
    }

    @Test
    fun relativeReminderWithWords() {
        assertEquals(ParsedReminder("Call amma", nowMs + 30 * 60_000, ReminderKind.REMINDER), p("remind me to call amma in half an hour"))
    }

    @Test
    fun spelledNumbersAndCompoundDuration() {
        val r = p("tea in one hour and twenty five minutes")
        assertEquals("Tea", r.label)
        assertEquals(nowMs + 85 * 60_000, r.triggerAt)
    }

    @Test
    fun pomodoroDefaultsTo25() {
        assertEquals(ParsedReminder("Pomodoro focus", nowMs + 25 * 60_000, ReminderKind.POMODORO), p("start a pomodoro"))
    }

    @Test
    fun noTimeMeansNoReminder() {
        assertNull(ReminderParser.parse("call amma", now))
    }

    // --- clock times ---

    @Test
    fun absoluteTimeWithPm() {
        val r = p("Remind me at 6:30 p.m. to take medicine")
        assertEquals("Take medicine", r.label)
        assertEquals(at(2026, 12, 6, 18, 30), r.local)
        assertEquals(ms(at(2026, 12, 6, 18, 30)), r.triggerAt)
    }

    @Test
    fun ambiguousHourPicksNextOccurrence() {
        assertEquals(at(2026, 12, 6, 21, 0), p("water plants at 9").local)
    }

    // --- dates ---

    @Test
    fun tomorrowWithBarePm() {
        val r = p("remind me tomorrow 5 pm to call amma")
        assertEquals("Call amma", r.label)
        assertEquals(at(2026, 12, 7, 17, 0), r.local)
    }

    @Test
    fun tomorrowMorning() {
        assertEquals(at(2026, 12, 7, 7, 0), p("tomorrow at 7 am wake up").local)
    }

    @Test
    fun weekdayWithPartOfDay() {
        val r = p("on friday evening dinner with ravi")
        assertEquals(at(2026, 12, 11, 18, 0), r.local)
        assertEquals("Dinner with ravi", r.label)
    }

    @Test
    fun fullDateWithYear() {
        val r = p("remind me on 15th October 2027 at 6 am passport renewal")
        assertEquals(at(2027, 10, 15, 6, 0), r.local)
        assertEquals("Passport renewal", r.label)
    }

    @Test
    fun monthFirstDate() {
        assertEquals(at(2027, 3, 2, 14, 0), p("march 2nd afternoon dentist").local)
    }

    @Test
    fun numericDate() {
        assertEquals(at(2027, 1, 25, 6, 30), p("25/01/2027 pay rent").local)
    }

    @Test
    fun inDays() {
        assertEquals(at(2026, 12, 9, 6, 30), p("in 3 days renew insurance").local)
    }

    @Test
    fun monthAndYearOnlyAsksForDayAndTitle() {
        val r = p("remind me on October 2027 morning 6 a.m.")
        assertEquals(YearMonth.of(2027, 10), r.needsDay)
        assertEquals("", r.label)
        assertEquals(6, r.local!!.hour)
    }

    @Test
    fun pastDateIsFlagged() {
        assertTrue(p("on 1/1/2026 old thing").inPast)
    }

    // --- repeats ---

    @Test
    fun everyDay() {
        val r = p("every day at 9 pm take tablet")
        assertEquals(RepeatKind.DAILY, r.repeat)
        assertEquals(at(2026, 12, 6, 21, 0), r.local)
        assertEquals("Take tablet", r.label)
    }

    @Test
    fun weekdaysSkipToMonday() {
        val r = p("weekdays 9 am standup")
        assertEquals(RepeatKind.WEEKDAYS, r.repeat)
        assertEquals(at(2026, 12, 7, 9, 0), r.local) // today is Sunday
    }

    @Test
    fun specificWeekdays() {
        val r = p("every monday and thursday at 7 am gym")
        assertEquals(RepeatKind.WEEKLY, r.repeat)
        assertEquals(Recurrence.bit(DayOfWeek.MONDAY) or Recurrence.bit(DayOfWeek.THURSDAY), r.repeatDays)
        assertEquals(at(2026, 12, 7, 7, 0), r.local)
        assertEquals("Gym", r.label)
    }

    @Test
    fun birthdayIsYearlyAt630() {
        val r = p("amma birthday on 15 march")
        assertEquals(RepeatKind.YEARLY, r.repeat)
        assertEquals(at(2027, 3, 15, 6, 30), r.local)
        assertEquals("Amma birthday", r.label)
    }

    @Test
    fun yearlyFromPastDateGoesToNextYear() {
        assertEquals(at(2027, 11, 20, 6, 30), p("every year on 20 november wedding anniversary").local)
    }

    @Test
    fun recurrenceHandlesLeapDay() {
        val next = Recurrence.next(RepeatKind.YEARLY, 0, at(2028, 2, 29, 6, 30), at(2028, 3, 1, 0, 0))
        assertEquals(at(2029, 2, 28, 6, 30), next)
    }
}
