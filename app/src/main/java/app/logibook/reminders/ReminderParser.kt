package app.logibook.reminders

import app.logibook.data.ReminderKind
import app.logibook.data.RepeatKind
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZonedDateTime
import kotlin.math.roundToLong

/**
 * @property label what to remind about; empty when none was said (the app then asks).
 * @property local wall-clock time for calendar reminders; null for countdown timers.
 * @property needsDay set when only a month was given ("October 2027"): the app asks for the day,
 *   and [triggerAt]/[local] hold the 1st of that month as a placeholder.
 * @property inPast the date and time given have already gone by.
 */
data class ParsedReminder(
    val label: String,
    val triggerAt: Long,
    val kind: ReminderKind,
    val repeat: RepeatKind = RepeatKind.NONE,
    val repeatDays: Int = 0,
    val local: LocalDateTime? = null,
    val needsDay: YearMonth? = null,
    val inPast: Boolean = false,
)

/**
 * Turns a spoken phrase into a timer or reminder, entirely offline. Understands countdowns
 * ("timer for 10 minutes", "call amma in half an hour", "pomodoro"), times ("at 6:30 pm"),
 * dates ("tomorrow 5 pm", "on Friday morning", "15th October 2027 at 6 am", "in 3 days",
 * "October 2027"), and repeats ("every day", "weekdays", "every Monday and Thursday",
 * "every year", or a birthday/anniversary on a date).
 */
object ReminderParser {

    private const val POMODORO_MINUTES = 25L

    /** A date with no time, e.g. a birthday. */
    val DEFAULT_DATE_TIME: LocalTime = LocalTime.of(6, 30)

    private val PART_OF_DAY = mapOf("morning" to 8, "afternoon" to 14, "evening" to 18, "night" to 21, "tonight" to 21)

    private val UNITS = mapOf(
        "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
        "thirteen" to 13, "fourteen" to 14, "fifteen" to 15, "sixteen" to 16, "seventeen" to 17,
        "eighteen" to 18, "nineteen" to 19,
    )
    private val TENS = mapOf("twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60)

    private val MONTH_NAMES = listOf(
        "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december",
    )
    /** Full names everywhere; short forms ("15 oct") only next to a day number. */
    private val MONTHS: Map<String, Int> = MONTH_NAMES.withIndex().associate { (i, n) -> n to i + 1 } +
        listOf("jan", "feb", "mar", "apr", "jun", "jul", "aug", "sep", "sept", "oct", "nov", "dec")
            .associateWith { MONTH_NAMES.indexOfFirst { n -> n.startsWith(it.take(3)) } + 1 }
    private val MONTH_RE = MONTHS.keys.sortedByDescending { it.length }.joinToString("|")
    private val FULL_MONTH_RE = MONTH_NAMES.joinToString("|")

    /** Full weekday names only: short ones ("sat", "sun", "wed") are ordinary words too. */
    private val WEEKDAYS = DayOfWeek.entries.associateBy { it.name.lowercase() }
    private val DAY_RE = WEEKDAYS.keys.joinToString("|")
    private const val ORD = """(?:st|nd|rd|th)?"""

    private const val UNIT = """(hours?|hrs?|hr|h|minutes?|mins?|min|m|seconds?|secs?|sec|s)"""
    private val DURATION = Regex("""(\d+(?:\.\d+)?)\s*$UNIT\b""")
    private val DURATION_PHRASE = Regex("""(?:\b(?:in|for|after)\s+)?(?:\d+(?:\.\d+)?\s*$UNIT\b\s*(?:and\s+)?)+(?:from now)?""")
    private val AT_TIME = Regex("""\b(?:at|by)\s+(\d{1,2})(?:[:.](\d{2}))?\s*(am|pm)?\b""")
    private val BARE_TIME = Regex("""\b(\d{1,2})(?::(\d{2})\s*(am|pm)?|\s*(am|pm))\b""")
    private val NUM_THEN_PART = Regex("""\b(\d{1,2})(?:[:.](\d{2}))?\s+(?:in the\s+)?(morning|afternoon|evening|night)\b""")
    private val PART_THEN_NUM = Regex("""\b(morning|afternoon|evening|night|tonight)\s+(?:at\s+)?(\d{1,2})(?:[:.](\d{2}))?\b""")
    private val PART_WORD = Regex("""\b(?:in the |this |at )?(morning|afternoon|evening|night|tonight)\b""")

    fun parse(input: String, now: ZonedDateTime): ParsedReminder? {
        var t = normalize(input)
        val today = now.toLocalDate()
        val pomodoro = "pomodoro" in t

        fun take(re: Regex): MatchResult? = re.find(t)?.also { t = t.replaceRange(it.range, " ") }

        // --- Repeats ------------------------------------------------------------------------
        var repeat = RepeatKind.NONE
        var mask = 0
        when {
            take(Regex("""\b(?:every ?day|daily|each day)\b""")) != null -> repeat = RepeatKind.DAILY
            take(Regex("""\b(?:every (?:week ?day|working day)s?|on week ?days|week ?days)\b""")) != null -> repeat = RepeatKind.WEEKDAYS
            else -> {
                val list = """((?:$DAY_RE)s?(?:\s*(?:,|and|&)\s*(?:$DAY_RE)s?)*)"""
                val m = take(Regex("""\bevery\s+$list\b""")) ?: take(Regex("""\bon\s+((?:$DAY_RE)s(?:\s*(?:,|and|&)\s*(?:$DAY_RE)s?)*)\b"""))
                if (m != null) {
                    repeat = RepeatKind.WEEKLY
                    Regex(DAY_RE).findAll(m.groupValues[1]).forEach { mask = mask or Recurrence.bit(WEEKDAYS.getValue(it.value)) }
                } else if (take(Regex("""\b(?:every year|each year|yearly|annually)\b""")) != null) {
                    repeat = RepeatKind.YEARLY
                }
            }
        }
        val yearlyWord = Regex("""\b(?:birthday|anniversary)\b""").containsMatchIn(t)

        // --- Date ---------------------------------------------------------------------------
        var date: LocalDate? = null
        var needsDay: YearMonth? = null
        var explicitYear = false
        var tonight = false

        fun dayMonth(d: String, mon: String, y: String) {
            val year = y.toIntOrNull()
            explicitYear = year != null
            val candidate = runCatching { LocalDate.of(year ?: today.year, MONTHS.getValue(mon), d.toInt()) }.getOrNull() ?: return
            date = if (year == null && candidate.isBefore(today)) candidate.plusYears(1) else candidate
        }

        when {
            take(Regex("""\bday after tomorrow\b""")) != null -> date = today.plusDays(2)
            take(Regex("""\btomorrow\b""")) != null -> date = today.plusDays(1)
            Regex("""\btonight\b""").containsMatchIn(t) -> { date = today; tonight = true }
            take(Regex("""\btoday\b""")) != null -> date = today
        }
        if (date == null) take(Regex("""\bin\s+(\d+)\s+(days?|weeks?|months?|years?)\b"""))?.let {
            val n = it.groupValues[1].toLong()
            date = when (it.groupValues[2].first()) {
                'd' -> today.plusDays(n)
                'w' -> today.plusWeeks(n)
                'm' -> today.plusMonths(n)
                else -> today.plusYears(n)
            }
        }
        if (date == null && repeat != RepeatKind.WEEKLY) {
            take(Regex("""\b(?:on\s+)?(?:(next|this|coming)\s+)?($DAY_RE)\b"""))?.let {
                val dow = WEEKDAYS.getValue(it.groupValues[2])
                var d = today.plusDays(1)
                if (it.groupValues[1] == "this" && today.dayOfWeek == dow) d = today
                while (d.dayOfWeek != dow) d = d.plusDays(1)
                date = d
            }
        }
        if (date == null) {
            take(Regex("""\b(\d{1,2})[/-](\d{1,2})[/-](\d{4})\b"""))?.let {
                explicitYear = true
                date = runCatching { LocalDate.of(it.groupValues[3].toInt(), it.groupValues[2].toInt(), it.groupValues[1].toInt()) }.getOrNull()
            }
                ?: take(Regex("""\b(?:on\s+)?(?:the\s+)?(\d{1,2})$ORD\s+(?:of\s+)?($MONTH_RE)\b(?:,?\s*(\d{4})\b)?"""))?.let {
                    dayMonth(it.groupValues[1], it.groupValues[2], it.groupValues[3])
                }
                ?: take(Regex("""\b(?:on\s+)?($MONTH_RE)\s+(?:the\s+)?(\d{1,2})$ORD\b(?:,?\s*(\d{4})\b)?"""))?.let {
                    dayMonth(it.groupValues[2], it.groupValues[1], it.groupValues[3])
                }
                ?: take(Regex("""\b(?:in\s+|on\s+)?($MONTH_RE)\s+(\d{4})\b"""))?.let {
                    needsDay = YearMonth.of(it.groupValues[2].toInt(), MONTHS.getValue(it.groupValues[1]))
                    explicitYear = true
                }
                ?: take(Regex("""\b(?:in|on)\s+($FULL_MONTH_RE)\b"""))?.let {
                    val ym = YearMonth.of(today.year, MONTHS.getValue(it.groupValues[1]))
                    needsDay = if (ym.isBefore(YearMonth.from(today))) ym.plusYears(1) else ym
                }
        }

        // --- Time of day --------------------------------------------------------------------
        var hour: Int? = null
        var minute = 0
        var ampm = ""
        (take(AT_TIME) ?: take(BARE_TIME))?.let { m ->
            hour = m.groupValues[1].toInt()
            minute = m.groupValues[2].toIntOrNull() ?: 0
            ampm = m.groupValues.getOrNull(3).orEmpty().ifEmpty { m.groupValues.getOrNull(4).orEmpty() }
        }
        var part = PART_WORD.find(t)?.groupValues?.get(1) ?: if (tonight) "tonight" else null
        if (hour == null) {
            NUM_THEN_PART.find(t)?.let { hour = it.groupValues[1].toInt(); minute = it.groupValues[2].toIntOrNull() ?: 0; part = it.groupValues[3]; t = t.replaceRange(it.range, " ") }
                ?: PART_THEN_NUM.find(t)?.let { hour = it.groupValues[2].toInt(); minute = it.groupValues[3].toIntOrNull() ?: 0; part = it.groupValues[1]; t = t.replaceRange(it.range, " ") }
        }
        t = PART_WORD.replace(t, " ")
        hour?.let { h ->
            if (ampm.isEmpty() && part != null && part != "morning" && h in 1..11) { hour = h + 12; ampm = "pm" }
            if (ampm.isEmpty() && part == "morning") { ampm = "am" }
        }
        if (hour?.let { it > 23 } == true || minute > 59) return null

        val calendar = date != null || needsDay != null || repeat != RepeatKind.NONE
        val nowMs = now.toInstant().toEpochMilli()

        // --- Countdown timers ---------------------------------------------------------------
        if (!calendar && hour == null && part == null) {
            var seconds = 0.0
            DURATION.findAll(t).forEach { m ->
                seconds += m.groupValues[1].toDouble() * when (m.groupValues[2].first()) {
                    'h' -> 3600
                    'm' -> 60
                    else -> 1
                }
            }
            if (seconds == 0.0) {
                if (!pomodoro) return null
                seconds = POMODORO_MINUTES * 60.0
            }
            t = DURATION_PHRASE.replace(t, " ")
            val kind = if (pomodoro) ReminderKind.POMODORO else if ("remind" in t) ReminderKind.REMINDER else ReminderKind.TIMER
            return ParsedReminder(labelOr(t, kind), nowMs + (seconds * 1000).roundToLong(), kind)
        }

        // --- Clock and calendar reminders ---------------------------------------------------
        val time: LocalTime = when {
            hour != null -> LocalTime.of(clockHour(hour!!, ampm), minute)
            part != null -> LocalTime.of(PART_OF_DAY.getValue(part!!), 0)
            else -> DEFAULT_DATE_TIME
        }
        val nowLocal = now.toLocalDateTime()
        if (repeat == RepeatKind.NONE && yearlyWord && (date != null || needsDay != null) && !explicitYear) repeat = RepeatKind.YEARLY

        val local: LocalDateTime = when {
            needsDay != null -> needsDay!!.atDay(1).atTime(time)
            repeat != RepeatKind.NONE -> {
                val anchor = (date ?: today).atTime(time)
                // "every Monday from 15 Dec": start on that date; yearly always takes the next anniversary.
                val start = date?.atStartOfDay()?.minusSeconds(1)
                val after = if (start != null && repeat != RepeatKind.YEARLY && start.isAfter(nowLocal)) start else nowLocal
                Recurrence.next(repeat, mask, anchor, after)
            }
            date != null -> date!!.atTime(time)
            // Time only: the next time the clock shows it (an hour without am/pm may mean either).
            else -> nextClock(hour, minute, ampm, time, nowLocal)
        }
        val triggerAt = local.atZone(now.zone).toInstant().toEpochMilli()
        val kind = if (pomodoro) ReminderKind.POMODORO else ReminderKind.REMINDER
        return ParsedReminder(
            label = labelOr(t, kind),
            triggerAt = triggerAt,
            kind = kind,
            repeat = repeat,
            repeatDays = mask,
            local = local,
            needsDay = needsDay,
            inPast = needsDay == null && repeat == RepeatKind.NONE && !local.isAfter(nowLocal),
        )
    }

    private fun clockHour(h: Int, ampm: String) = when (ampm) {
        "pm" -> if (h < 12) h + 12 else h
        "am" -> if (h == 12) 0 else h
        else -> h
    }

    private fun nextClock(hour: Int?, minute: Int, ampm: String, time: LocalTime, now: LocalDateTime): LocalDateTime {
        val today = now.toLocalDate()
        if (hour != null && ampm.isEmpty() && hour in 1..12) {
            val options = listOf(LocalTime.of(hour % 12, minute), LocalTime.of(hour % 12 + 12, minute))
            options.map { today.atTime(it) }.firstOrNull { it.isAfter(now) }?.let { return it }
            return today.plusDays(1).atTime(options[0])
        }
        val dt = today.atTime(time)
        return if (dt.isAfter(now)) dt else dt.plusDays(1)
    }

    private fun normalize(input: String): String {
        var t = " " + input.lowercase() + " "
        t = t.replace("a.m.", "am").replace("p.m.", "pm").replace(Regex("""\bo'?\s?clock\b"""), " ")
        t = t.replace(Regex("""[,!?;"]"""), " ")
        t = t.replace(Regex("""\b(?:an|one) hour and a half\b|\bone and a half hours?\b"""), "90 minutes")
        t = t.replace(Regex("""\bhalf an hour\b|\bhalf hour\b"""), "30 minutes")
        t = t.replace(Regex("""\b(?:a )?quarter (?:of an )?hour\b"""), "15 minutes")
        t = t.replace(Regex("""\b(?:an|a) (hour|minute|second|day|week|month|year)\b"""), "1 $1")
        t = Regex("""\b(twenty|thirty|forty|fifty)[ -](one|two|three|four|five|six|seven|eight|nine)\b""").replace(t) {
            (TENS.getValue(it.groupValues[1]) + UNITS.getValue(it.groupValues[2])).toString()
        }
        val words = (UNITS.keys + TENS.keys).joinToString("|")
        t = Regex("""\b($words)\b""").replace(t) { (UNITS[it.value] ?: TENS.getValue(it.value)).toString() }
        t = t.replace(Regex("""\bnoon\b"""), "at 12 pm").replace(Regex("""\bmidnight\b"""), "at 12 am")
        return t.replace(Regex("""\s+"""), " ")
    }

    private fun labelOr(t: String, kind: ReminderKind): String {
        val isAlarm = Regex("""\balarm\b""").containsMatchIn(t)
        return cleanLabel(t).ifEmpty {
            when {
                kind == ReminderKind.POMODORO -> "Pomodoro focus"
                isAlarm -> "Alarm"
                kind == ReminderKind.TIMER -> "Timer"
                else -> "" // the app asks for a title
            }
        }
    }

    private fun cleanLabel(t: String): String {
        var s = " $t "
        listOf(
            """\b(?:hey|ok|okay|please)\b""",
            """\b(?:set|start|create|add|make)\s+(?:an?\s+|the\s+)?(?:timer|alarm|reminder|pomodoro)\b""",
            """\bremind me\b""",
            """\b(?:timer|alarm|reminder|pomodoro)\b""",
            """\bfrom now\b""",
        ).forEach { s = s.replace(Regex(it), " ") }
        s = s.replace(Regex("""\s+"""), " ").trim()
        // Drop dangling connectors left at either end, e.g. "to call amma on" -> "call amma".
        val connectors = "to|that|about|for|of|and|in|at|by|on|every|next|this|coming|the"
        val lead = Regex("""^(?:$connectors)\s+""")
        val trail = Regex("""\s+(?:$connectors)$""")
        while (lead.containsMatchIn(s) || trail.containsMatchIn(s)) s = s.replace(lead, "").replace(trail, "")
        if (s.matches(Regex(connectors))) s = ""
        return s.replaceFirstChar { it.uppercase() }
    }
}
