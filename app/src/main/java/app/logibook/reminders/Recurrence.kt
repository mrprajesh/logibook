package app.logibook.reminders

import app.logibook.data.RepeatKind
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.MonthDay

/** When a repeating reminder rings next, and how to describe its schedule. */
object Recurrence {

    fun bit(day: DayOfWeek): Int = 1 shl (day.value - 1)

    fun days(mask: Int): List<DayOfWeek> = DayOfWeek.entries.filter { mask and bit(it) != 0 }

    /**
     * First occurrence strictly after [after]. [anchor] gives the time of day, and for
     * [RepeatKind.YEARLY] the month and day (29 Feb falls on 28 Feb in other years).
     */
    fun next(kind: RepeatKind, mask: Int, anchor: LocalDateTime, after: LocalDateTime): LocalDateTime {
        val time = anchor.toLocalTime()
        fun firstMatching(ok: (DayOfWeek) -> Boolean): LocalDateTime {
            var d = after.toLocalDate()
            repeat(8) {
                val dt = d.atTime(time)
                if (dt.isAfter(after) && ok(d.dayOfWeek)) return dt
                d = d.plusDays(1)
            }
            return anchor
        }
        return when (kind) {
            RepeatKind.NONE -> anchor
            RepeatKind.DAILY -> firstMatching { true }
            RepeatKind.WEEKDAYS -> firstMatching { it.value <= 5 }
            RepeatKind.WEEKLY -> if (mask == 0) anchor else firstMatching { mask and bit(it) != 0 }
            RepeatKind.YEARLY -> {
                val md = MonthDay.from(anchor)
                (after.year..after.year + 1).map { md.atYear(it).atTime(time) }.first { it.isAfter(after) }
            }
        }
    }

    fun describe(kind: RepeatKind, mask: Int): String = when (kind) {
        RepeatKind.NONE -> ""
        RepeatKind.DAILY -> "Every day"
        RepeatKind.WEEKDAYS -> "Weekdays"
        RepeatKind.WEEKLY -> "Every " + days(mask).joinToString(", ") { it.name.take(3).lowercase().replaceFirstChar(Char::uppercase) }
        RepeatKind.YEARLY -> "Every year"
    }
}
