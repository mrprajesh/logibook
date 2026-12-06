package app.logibook.usage

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Platform-independent view of the UsageEvents we care about. */
data class RawEvent(
    val packageName: String,
    val className: String,
    val timestamp: Long,
    val type: Type,
) {
    enum class Type { FOREGROUND, BACKGROUND, SCREEN_OFF, SHUTDOWN, UNLOCK }
}

data class Session(val packageName: String, val start: Long, val end: Long) {
    val duration: Long get() = end - start
}

/**
 * @property closed sessions that ended inside the event window.
 * @property open the app still in the foreground at the end of the window, clipped to `windowEnd`.
 */
data class BuildResult(val closed: List<Session>, val open: Session?)

/**
 * Rebuilds foreground sessions from an ordered stream of usage events.
 *
 * A package stays in the foreground while at least one of its activities is resumed, so in-app
 * activity transitions don't break a session. Another app coming forward, the screen turning off,
 * the keyguard showing, or a shutdown all end the current session.
 */
object SessionBuilder {

    /** Same-app sessions separated by less than this are merged (activity hand-offs, brief dialogs). */
    const val MERGE_GAP_MS = 2_000L

    fun build(events: List<RawEvent>, windowEnd: Long): BuildResult {
        val closed = mutableListOf<Session>()
        val resumed = mutableSetOf<String>()
        var curPkg: String? = null
        var curStart = 0L

        fun close(at: Long) {
            val pkg = curPkg ?: return
            if (at > curStart) closed += Session(pkg, curStart, at)
            curPkg = null
            resumed.clear()
        }

        for (e in events.sortedBy { it.timestamp }) {
            when (e.type) {
                RawEvent.Type.FOREGROUND -> {
                    if (curPkg != e.packageName) {
                        close(e.timestamp)
                        curPkg = e.packageName
                        curStart = e.timestamp
                    }
                    resumed += e.className
                }
                RawEvent.Type.BACKGROUND -> if (curPkg == e.packageName) {
                    resumed -= e.className
                    if (resumed.isEmpty()) close(e.timestamp)
                }
                RawEvent.Type.SCREEN_OFF, RawEvent.Type.SHUTDOWN -> close(e.timestamp)
                RawEvent.Type.UNLOCK -> Unit
            }
        }

        val open = curPkg?.takeIf { windowEnd > curStart }?.let { Session(it, curStart, windowEnd) }
        val merged = merge(closed + listOfNotNull(open))
        // The open session is always last after merging, possibly absorbing a just-closed one.
        return if (open != null) {
            BuildResult(merged.dropLast(1), merged.last())
        } else {
            BuildResult(merged, null)
        }
    }

    private fun merge(sessions: List<Session>): List<Session> {
        val out = mutableListOf<Session>()
        for (s in sessions) {
            val last = out.lastOrNull()
            if (last != null && last.packageName == s.packageName && s.start - last.end < MERGE_GAP_MS) {
                out[out.lastIndex] = last.copy(end = maxOf(last.end, s.end))
            } else {
                out += s
            }
        }
        return out
    }

    /** Splits a session at local midnight boundaries so every piece belongs to exactly one day. */
    fun splitByDay(session: Session, zone: ZoneId): List<Pair<LocalDate, Session>> {
        val pieces = mutableListOf<Pair<LocalDate, Session>>()
        var start = session.start
        while (start < session.end) {
            val day = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
            val nextMidnight = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val end = minOf(session.end, nextMidnight)
            pieces += day to Session(session.packageName, start, end)
            start = end
        }
        return pieces
    }
}
