package app.logibook.ui

import android.content.Context
import kotlin.math.pow

/**
 * Orders the bottom tabs by how often each is opened. Counts fade (half-life [HALF_LIFE_DAYS]) so
 * the order follows recent habits, and a tab only moves ahead of its neighbour once it is opened
 * clearly more often ([MARGIN]), so the bar doesn't flip-flop. The order is worked out once per app
 * start and never changes while the app is open.
 */
object TabRanking {
    const val HALF_LIFE_DAYS = 14.0
    const val MARGIN = 1.2

    fun decayed(score: Double, elapsedMs: Long): Double =
        score * 0.5.pow(elapsedMs / (HALF_LIFE_DAYS * 86_400_000))

    /** Starting from [previous], swaps neighbours while the lower one leads by more than [MARGIN]. */
    fun reorder(previous: List<String>, scores: Map<String, Double>): List<String> {
        val order = previous.toMutableList()
        var changed = true
        while (changed) {
            changed = false
            for (i in 0 until order.size - 1) {
                val a = scores[order[i]] ?: 0.0
                val b = scores[order[i + 1]] ?: 0.0
                if (b > a * MARGIN && b - a >= 1.0) {
                    order[i] = order[i + 1].also { order[i + 1] = order[i] }
                    changed = true
                }
            }
        }
        return order
    }
}

class TabOrder(context: Context, private val defaults: List<String>) {
    private val prefs = context.getSharedPreferences("tabs", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, true)
        set(v) = prefs.edit().putBoolean(KEY_ENABLED, v).apply()

    private fun saved(): List<String> =
        prefs.getString(KEY_ORDER, null)?.split(',')?.filter { it in defaults }?.takeIf { it.toSet() == defaults.toSet() } ?: defaults

    private fun scores(now: Long): Map<String, Double> {
        val elapsed = now - prefs.getLong(KEY_UPDATED, now)
        return defaults.associateWith { TabRanking.decayed(prefs.getFloat("count_$it", 0f).toDouble(), elapsed) }
    }

    /** The order to use for this app start. */
    fun orderForLaunch(now: Long = System.currentTimeMillis()): List<String> {
        if (!enabled) return defaults
        val order = TabRanking.reorder(saved(), scores(now))
        prefs.edit().putString(KEY_ORDER, order.joinToString(",")).apply()
        return order
    }

    /** Records that [tab] was opened. */
    fun record(tab: String, now: Long = System.currentTimeMillis()) {
        val s = scores(now)
        prefs.edit().apply {
            defaults.forEach { putFloat("count_$it", ((s[it] ?: 0.0) + if (it == tab) 1.0 else 0.0).toFloat()) }
            putLong(KEY_UPDATED, now)
        }.apply()
    }

    fun reset() {
        prefs.edit().clear().putBoolean(KEY_ENABLED, enabled).apply()
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_ORDER = "order"
        const val KEY_UPDATED = "updated"
    }
}
