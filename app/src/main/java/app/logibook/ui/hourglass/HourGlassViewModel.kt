package app.logibook.ui.hourglass

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.logibook.LogiBookApp
import app.logibook.usage.Baseline
import app.logibook.usage.Period
import app.logibook.usage.PeriodAggregator
import app.logibook.usage.PeriodSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class HourGlassViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = (app as LogiBookApp).repository

    private val _hasAccess = MutableStateFlow(repo.hasUsageAccess)
    val hasAccess: StateFlow<Boolean> = _hasAccess.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _period = MutableStateFlow(Period.DAY)
    val period: StateFlow<Period> = _period.asStateFlow()

    private val _anchor = MutableStateFlow(LocalDate.now())
    val anchor: StateFlow<LocalDate> = _anchor.asStateFlow()

    private val _simulate = MutableStateFlow(true)
    val simulate: StateFlow<Boolean> = _simulate.asStateFlow()

    val summary: StateFlow<PeriodSummary?> = combine(_period, _anchor, _simulate, ::Triple)
        .flatMapLatest { (period, anchor, simulate) ->
            val today = LocalDate.now()
            val (start, end) = period.range(anchor)
            val baselineFrom = today.minusDays(BASELINE_DAYS)
            val from = minOf(start, baselineFrom)
            val to = maxOf(end, today)
            combine(repo.observeAppUsageBetween(from, to), repo.observeTotalsBetween(from, to)) { apps, totals ->
                val recent = baselineFrom.toString()
                val baseline = Baseline.from(apps.filter { it.day >= recent }, totals.filter { it.day >= recent }, today)
                PeriodAggregator.summarize(period, anchor, today, apps, totals, baseline, simulate)
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setPeriod(p: Period) {
        _period.value = p
    }

    fun setSimulate(on: Boolean) {
        _simulate.value = on
    }

    fun canGoForward(): Boolean = _period.value.range(_anchor.value).second.isBefore(LocalDate.now())

    fun shift(steps: Long) {
        val next = _period.value.shift(_anchor.value, steps)
        _anchor.value = minOf(next, LocalDate.now())
    }

    fun onResume() {
        _hasAccess.value = repo.hasUsageAccess
        if (_hasAccess.value) refresh()
    }

    fun refresh() {
        if (_refreshing.value) return
        viewModelScope.launch {
            _refreshing.value = true
            try {
                repo.ingest()
            } finally {
                _refreshing.value = false
            }
        }
    }

    private companion object {
        const val BASELINE_DAYS = 28L
    }
}
