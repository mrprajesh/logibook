package app.logibook

import app.logibook.ui.TabRanking
import org.junit.Assert.assertEquals
import org.junit.Test

class TabRankingTest {
    private val default = listOf("hourglass", "diary", "timer")

    @Test
    fun mostUsedComesFirst() {
        assertEquals(listOf("timer", "diary", "hourglass"), TabRanking.reorder(default, mapOf("hourglass" to 2.0, "diary" to 10.0, "timer" to 30.0)))
    }

    @Test
    fun closeScoresDontSwap() {
        // diary only 10% ahead of hourglass: keep the current order.
        assertEquals(default, TabRanking.reorder(default, mapOf("hourglass" to 10.0, "diary" to 11.0, "timer" to 1.0)))
    }

    @Test
    fun noUsageKeepsDefault() {
        assertEquals(default, TabRanking.reorder(default, emptyMap()))
    }

    @Test
    fun countsHalveEveryTwoWeeks() {
        assertEquals(5.0, TabRanking.decayed(10.0, 14L * 86_400_000), 1e-9)
    }
}
