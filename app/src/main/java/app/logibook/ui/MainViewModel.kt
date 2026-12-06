package app.logibook.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.logibook.LogiBookApp
import app.logibook.data.DailyAppUsageEntity
import app.logibook.data.DailyTotalEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = (app as LogiBookApp).repository

    private val _hasAccess = MutableStateFlow(repo.hasUsageAccess)
    val hasAccess: StateFlow<Boolean> = _hasAccess.asStateFlow()

    private val _selectedDay = MutableStateFlow(LocalDate.now())
    val selectedDay: StateFlow<LocalDate> = _selectedDay.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    /** Tagged with its day so the UI can tell a stale list (previous day) from the current one. */
    val dayApps: StateFlow<DayApps> = _selectedDay
        .flatMapLatest { day -> repo.observeAppUsageForDay(day).map { DayApps(day, it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DayApps(null, emptyList()))

    val dayTotal: StateFlow<DailyTotalEntity?> = _selectedDay
        .flatMapLatest { repo.observeTotalForDay(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val history: StateFlow<List<DailyTotalEntity>> = repo.observeRecentTotals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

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

    fun selectDay(day: LocalDate) {
        if (!day.isAfter(LocalDate.now())) _selectedDay.value = day
    }
}

data class DayApps(val day: LocalDate?, val apps: List<DailyAppUsageEntity>)
