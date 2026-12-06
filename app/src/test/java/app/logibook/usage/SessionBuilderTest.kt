package app.logibook.usage

import app.logibook.usage.RawEvent.Type.BACKGROUND
import app.logibook.usage.RawEvent.Type.FOREGROUND
import app.logibook.usage.RawEvent.Type.SCREEN_OFF
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class SessionBuilderTest {

    private fun ev(pkg: String, t: Long, type: RawEvent.Type, cls: String = "Main") = RawEvent(pkg, cls, t, type)

    @Test
    fun switchingAppsClosesPreviousSession() {
        val r = SessionBuilder.build(
            listOf(ev("a", 0, FOREGROUND), ev("b", 10_000, FOREGROUND), ev("b", 25_000, BACKGROUND)),
            windowEnd = 60_000,
        )
        assertEquals(listOf(Session("a", 0, 10_000), Session("b", 10_000, 25_000)), r.closed)
        assertNull(r.open)
    }

    @Test
    fun activityHandOffWithinAppIsOneSession() {
        val r = SessionBuilder.build(
            listOf(
                ev("a", 0, FOREGROUND, "One"),
                ev("a", 5_000, FOREGROUND, "Two"), // resumed before One paused
                ev("a", 5_010, BACKGROUND, "One"),
                ev("a", 9_000, BACKGROUND, "Two"),
            ),
            windowEnd = 60_000,
        )
        assertEquals(listOf(Session("a", 0, 9_000)), r.closed)
    }

    @Test
    fun shortGapsAreMerged() {
        val r = SessionBuilder.build(
            listOf(
                ev("a", 0, FOREGROUND), ev("a", 4_000, BACKGROUND),
                ev("a", 4_500, FOREGROUND), ev("a", 8_000, BACKGROUND),
            ),
            windowEnd = 60_000,
        )
        assertEquals(listOf(Session("a", 0, 8_000)), r.closed)
    }

    @Test
    fun screenOffEndsSession() {
        val r = SessionBuilder.build(
            listOf(ev("a", 0, FOREGROUND), ev("android", 3_000, SCREEN_OFF)),
            windowEnd = 60_000,
        )
        assertEquals(listOf(Session("a", 0, 3_000)), r.closed)
        assertNull(r.open)
    }

    @Test
    fun appStillForegroundIsReportedOpen() {
        val r = SessionBuilder.build(listOf(ev("a", 1_000, FOREGROUND)), windowEnd = 30_000)
        assertEquals(emptyList<Session>(), r.closed)
        assertEquals(Session("a", 1_000, 30_000), r.open)
    }

    @Test
    fun splitsAtMidnight() {
        val zone = ZoneOffset.UTC
        val midnight = LocalDate.of(2026, 1, 2).atStartOfDay(zone).toInstant().toEpochMilli()
        val pieces = SessionBuilder.splitByDay(Session("a", midnight - 60_000, midnight + 120_000), zone)
        assertEquals(
            listOf(
                LocalDate.of(2026, 1, 1) to Session("a", midnight - 60_000, midnight),
                LocalDate.of(2026, 1, 2) to Session("a", midnight, midnight + 120_000),
            ),
            pieces,
        )
    }
}
