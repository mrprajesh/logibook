package app.logibook.ui

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.logibook.data.DailyAppUsageEntity
import app.logibook.data.DailyTotalEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap

@Composable
fun LogiBookRoot(vm: MainViewModel, onGrantAccess: () -> Unit) {
    val hasAccess by vm.hasAccess.collectAsState()
    Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (!hasAccess) PermissionScreen(onGrantAccess) else MainTabs(vm)
    }
}

@Composable
private fun PermissionScreen(onGrantAccess: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Usage access needed", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Text(
            "This app reads which app is in the foreground from Android's usage history. " +
                "Everything is stored in a database on this device only. The app has no internet " +
                "permission and backups are disabled.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onGrantAccess) { Text("Open usage access settings") }
    }
}

@Composable
private fun MainTabs(vm: MainViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Day") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("History") })
        }
        when (tab) {
            0 -> DayScreen(vm)
            else -> HistoryScreen(vm) { day ->
                vm.selectDay(day)
                tab = 0
            }
        }
    }
}

@Composable
private fun DayScreen(vm: MainViewModel) {
    val day by vm.selectedDay.collectAsState()
    val dayApps by vm.dayApps.collectAsState()
    val apps = if (dayApps.day == day) dayApps.apps else emptyList()
    val total by vm.dayTotal.collectAsState()
    val refreshing by vm.refreshing.collectAsState()
    val labels = rememberLabelResolver()
    val today = LocalDate.now()
    val maxMs = apps.maxOfOrNull { it.totalMs } ?: 1L

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.selectDay(day.minusDays(1)) }) { Text("‹") }
            Text(
                dayLabel(day, today),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
            )
            TextButton(onClick = { vm.selectDay(day.plusDays(1)) }, enabled = day.isBefore(today)) { Text("›") }
        }
        Text(formatDuration(total?.totalMs ?: 0), style = MaterialTheme.typography.displaySmall)
        Text(
            "${total?.appCount ?: 0} apps · ${total?.sessionCount ?: 0} sessions" +
                if (total?.finalized == true) " · final" else "",
            style = MaterialTheme.typography.bodySmall,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = vm::refresh, enabled = !refreshing) {
                Text(if (refreshing) "Refreshing…" else "Refresh")
            }
        }
        HorizontalDivider()
        if (apps.isEmpty() && dayApps.day == day) {
            Text("No usage recorded for this day.", Modifier.padding(top = 24.dp))
        }
        // Fresh scroll state once the new day's list arrives; reusing one would stay anchored to
        // whichever app key was first on the previous day.
        val listState = remember(dayApps.day) { LazyListState() }
        LazyColumn(Modifier.fillMaxSize(), state = listState) {
            items(apps, key = { it.packageName }) { app -> AppRow(app, labels.label(app.packageName), maxMs) }
        }
    }
}

@Composable
private fun AppRow(app: DailyAppUsageEntity, label: String, maxMs: Long) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Text(formatDuration(app.totalMs))
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { app.totalMs.toFloat() / maxMs },
            modifier = Modifier.fillMaxWidth(),
        )
        Text("${app.sessionCount} sessions", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun HistoryScreen(vm: MainViewModel, onDayClick: (LocalDate) -> Unit) {
    val history by vm.history.collectAsState()
    val today = LocalDate.now()
    val maxMs = history.maxOfOrNull { it.totalMs }?.coerceAtLeast(1L) ?: 1L
    if (history.isEmpty()) {
        Text("No history yet.", Modifier.padding(16.dp))
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        items(history, key = { it.day }) { row -> HistoryRow(row, today, maxMs, onDayClick) }
    }
}

@Composable
private fun HistoryRow(row: DailyTotalEntity, today: LocalDate, maxMs: Long, onDayClick: (LocalDate) -> Unit) {
    val day = LocalDate.parse(row.day)
    Column(Modifier.fillMaxWidth().clickable { onDayClick(day) }.padding(vertical = 10.dp)) {
        Row {
            Text(dayLabel(day, today), Modifier.weight(1f))
            Text(formatDuration(row.totalMs), fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(progress = { row.totalMs.toFloat() / maxMs }, modifier = Modifier.fillMaxWidth())
    }
}

private val DAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")

private fun dayLabel(day: LocalDate, today: LocalDate): String = when (day) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> day.format(DAY_FORMAT)
}

fun formatDuration(ms: Long): String {
    val minutes = ms / 60_000
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m"
        ms > 0 -> "<1m"
        else -> "0m"
    }
}

private class LabelResolver(private val context: Context) {
    private val cache = ConcurrentHashMap<String, String>()

    fun label(pkg: String): String = cache.getOrPut(pkg) {
        try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            pkg
        }
    }
}

@Composable
private fun rememberLabelResolver(): LabelResolver {
    val context = LocalContext.current.applicationContext
    return remember(context) { LabelResolver(context) }
}
