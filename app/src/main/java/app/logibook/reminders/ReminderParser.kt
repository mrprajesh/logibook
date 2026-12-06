package app.logibook.reminders

import app.logibook.data.ReminderKind
import java.time.ZonedDateTime
import kotlin.math.roundToLong

data class ParsedReminder(val label: String, val triggerAt: Long, val kind: ReminderKind)

/**
 * Turns a spoken phrase into a timer or reminder, entirely offline. Understands e.g.
 * "set a timer for 10 minutes", "remind me to call amma in half an hour",
 * "remind me at 6:30 pm to take medicine", "tomorrow at 7 wake up", "pomodoro".
 */
object ReminderParser {

    private const val POMODORO_MINUTES = 25L

    private val UNITS = mapOf(
        "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
        "thirteen" to 13, "fourteen" to 14, "fifteen" to 15, "sixteen" to 16, "seventeen" to 17,
        "eighteen" to 18, "nineteen" to 19,
    )
    private val TENS = mapOf("twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60)

    private const val UNIT = """(hours?|hrs?|hr|h|minutes?|mins?|min|m|seconds?|secs?|sec|s)"""
    private val DURATION = Regex("""(\d+(?:\.\d+)?)\s*$UNIT\b""")
    private val DURATION_PHRASE = Regex("""(?:\b(?:in|for|after)\s+)?(?:\d+(?:\.\d+)?\s*$UNIT\b\s*(?:and\s+)?)+(?:from now)?""")
    private val AT_TIME = Regex("""\b(?:at|by)\s+(\d{1,2})(?:[:.](\d{2}))?\s*(am|pm)?\b""")
    private val BARE_TIME = Regex("""\b(\d{1,2})(?::(\d{2})\s*(am|pm)?|\s*(am|pm))\b""")

    fun parse(input: String, now: ZonedDateTime): ParsedReminder? {
        var t = normalize(input)
        val pomodoro = "pomodoro" in t
        val tomorrow = Regex("""\btomorrow\b""").containsMatchIn(t)

        val time = AT_TIME.find(t)?.let { m ->
            Triple(m.groupValues[1].toInt(), m.groupValues[2].toIntOrNull() ?: 0, m.groupValues[3]) to m.range
        } ?: BARE_TIME.find(t)?.let { m ->
            val ampm = m.groupValues[3].ifEmpty { m.groupValues[4] }
            Triple(m.groupValues[1].toInt(), m.groupValues[2].toIntOrNull() ?: 0, ampm) to m.range
        }

        val triggerAt: Long
        if (time != null) {
            val (hms, range) = time
            triggerAt = resolveClock(hms.first, hms.second, hms.third, tomorrow, now) ?: return null
            t = t.removeRange(range)
        } else {
            var seconds = 0.0
            DURATION.findAll(t).forEach { m ->
                val n = m.groupValues[1].toDouble()
                seconds += n * when (m.groupValues[2].first()) {
                    'h' -> 3600
                    'm' -> 60
                    else -> 1
                }
            }
            if (seconds == 0.0) {
                if (!pomodoro) return null
                seconds = POMODORO_MINUTES * 60.0
            }
            triggerAt = now.toInstant().toEpochMilli() + (seconds * 1000).roundToLong()
            t = DURATION_PHRASE.replace(t, " ")
        }

        val kind = when {
            pomodoro -> ReminderKind.POMODORO
            time != null || "remind" in t -> ReminderKind.REMINDER
            else -> ReminderKind.TIMER
        }
        val isAlarm = Regex("""\balarm\b""").containsMatchIn(t)
        val label = cleanLabel(t).ifEmpty {
            when {
                kind == ReminderKind.POMODORO -> "Pomodoro focus"
                isAlarm -> "Alarm"
                kind == ReminderKind.REMINDER -> "Reminder"
                else -> "Timer"
            }
        }
        return ParsedReminder(label, triggerAt, kind)
    }

    private fun resolveClock(h: Int, m: Int, ampm: String, tomorrow: Boolean, now: ZonedDateTime): Long? {
        if (h > 23 || m > 59) return null
        val base = now.withSecond(0).withNano(0).let { if (tomorrow) it.plusDays(1) else it }
        fun at(hour: Int) = base.withHour(hour).withMinute(m)
        val candidate = when (ampm) {
            "pm" -> at(if (h < 12) h + 12 else h)
            "am" -> at(if (h == 12) 0 else h)
            // No am/pm: take the next future occurrence of h or h+12.
            else -> if (tomorrow || h > 12) {
                at(h)
            } else {
                listOf(at(h % 12), at(h % 12 + 12)).firstOrNull { it.isAfter(now) } ?: at(h % 12).plusDays(1)
            }
        }
        val fixed = if (!candidate.isAfter(now)) candidate.plusDays(1) else candidate
        return fixed.toInstant().toEpochMilli()
    }

    private fun normalize(input: String): String {
        var t = " " + input.lowercase() + " "
        t = t.replace("a.m.", "am").replace("p.m.", "pm")
        t = t.replace(Regex("""[,!?;"]"""), " ")
        t = t.replace(Regex("""\b(?:an|one) hour and a half\b|\bone and a half hours?\b"""), "90 minutes")
        t = t.replace(Regex("""\bhalf an hour\b|\bhalf hour\b"""), "30 minutes")
        t = t.replace(Regex("""\b(?:a )?quarter (?:of an )?hour\b"""), "15 minutes")
        t = t.replace(Regex("""\b(?:an|a) (hour|minute|second)\b"""), "1 $1")
        t = Regex("""\b(twenty|thirty|forty|fifty)[ -](one|two|three|four|five|six|seven|eight|nine)\b""").replace(t) {
            (TENS.getValue(it.groupValues[1]) + UNITS.getValue(it.groupValues[2])).toString()
        }
        val words = (UNITS.keys + TENS.keys).joinToString("|")
        t = Regex("""\b($words)\b""").replace(t) { (UNITS[it.value] ?: TENS.getValue(it.value)).toString() }
        t = t.replace(Regex("""\bnoon\b"""), "at 12 pm").replace(Regex("""\bmidnight\b"""), "at 12 am")
        return t.replace(Regex("""\s+"""), " ")
    }

    private fun cleanLabel(t: String): String {
        var s = " $t "
        listOf(
            """\b(?:hey|ok|okay|please)\b""",
            """\b(?:set|start|create|add|make)\s+(?:an?\s+|the\s+)?(?:timer|alarm|reminder|pomodoro)\b""",
            """\bremind me\b""",
            """\b(?:timer|alarm|reminder|pomodoro|tomorrow|today)\b""",
            """\bfrom now\b""",
        ).forEach { s = s.replace(Regex(it), " ") }
        s = s.replace(Regex("""\s+"""), " ").trim()
        // Drop dangling connectors left at either end, e.g. "to call amma" -> "call amma".
        val lead = Regex("""^(?:to|that|about|for|of|and|in|at|by)\s+""")
        val trail = Regex("""\s+(?:to|that|about|for|of|and|in|at|by)$""")
        while (lead.containsMatchIn(s) || trail.containsMatchIn(s)) s = s.replace(lead, "").replace(trail, "")
        if (s in setOf("to", "for", "in", "at", "and")) s = ""
        return s.replaceFirstChar { it.uppercase() }
    }
}
