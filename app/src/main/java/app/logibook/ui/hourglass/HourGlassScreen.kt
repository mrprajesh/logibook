package app.logibook.ui.hourglass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.logibook.ui.common.Bar
import app.logibook.ui.common.BarChart
import app.logibook.ui.common.ChartPalette
import app.logibook.ui.common.DonutChart
import app.logibook.ui.common.LabelResolver
import app.logibook.ui.common.LocalLogiColors
import app.logibook.ui.common.MetaStyle
import app.logibook.ui.common.OtherColor
import app.logibook.ui.common.Slice
import app.logibook.ui.common.formatDuration
import app.logibook.ui.common.rememberLabelResolver
import app.logibook.usage.AppTotal
import app.logibook.usage.Period
import app.logibook.usage.PeriodSummary
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private fun star(text: String, simulated: Boolean) = if (simulated) "$text*" else text

@Composable
fun HourGlassScreen(vm: HourGlassViewModel, onGrantAccess: () -> Unit) {
    val hasAccess by vm.hasAccess.collectAsState()
    if (!hasAccess) {
        PermissionCard(onGrantAccess)
        return
    }
    val summary by vm.summary.collectAsState()
    val period by vm.period.collectAsState()
    val simulate by vm.simulate.collectAsState()
    val refreshing by vm.refreshing.collectAsState()
    val labels = rememberLabelResolver()
    val s = summary
    // New scroll position whenever a different period's data arrives (avoids key anchoring).
    val listState = remember(s?.period, s?.start) { LazyListState() }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { PeriodSelector(period, vm::setPeriod) }
        item {
            NavRow(
                title = s?.let { periodTitle(it) } ?: "",
                canForward = vm.canGoForward(),
                refreshing = refreshing,
                onBack = { vm.shift(-1) },
                onForward = { vm.shift(1) },
                onRefresh = vm::refresh,
            )
        }
        if (s == null) return@LazyColumn
        item { Headline(s) }
        item { TopTenCard(s, labels) }
        if (s.period != Period.DAY) item { DailyBarsCard(s) }
        item { SimulationRow(s, simulate, vm::setSimulate) }
        item { Text("All apps", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp)) }
        val max = s.apps.firstOrNull()?.totalMs ?: 1L
        items(s.apps, key = { it.packageName }) { AppRow(it, labels.label(it.packageName), max) }
        if (s.apps.isEmpty()) item { Text("No usage recorded for this period.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodSelector(selected: Period, onSelect: (Period) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        Period.entries.forEachIndexed { i, p ->
            SegmentedButton(
                selected = p == selected,
                onClick = { onSelect(p) },
                shape = SegmentedButtonDefaults.itemShape(i, Period.entries.size),
            ) { Text(p.label) }
        }
    }
}

@Composable
private fun NavRow(
    title: String, canForward: Boolean, refreshing: Boolean,
    onBack: () -> Unit, onForward: () -> Unit, onRefresh: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous", Modifier.size(28.dp))
        }
        Text(
            title, Modifier.weight(1f), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
        )
        IconButton(onClick = onRefresh, enabled = !refreshing) { Icon(Icons.Rounded.Refresh, "Refresh") }
        FilledTonalIconButton(onClick = onForward, enabled = canForward) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next", Modifier.size(28.dp))
        }
    }
}

private val DAY_FMT = DateTimeFormatter.ofPattern("EEE, d MMM")
private val SHORT_FMT = DateTimeFormatter.ofPattern("d MMM")
private val MONTH_FMT = DateTimeFormatter.ofPattern("MMMM yyyy")

private fun periodTitle(s: PeriodSummary): String {
    val today = LocalDate.now()
    return when (s.period) {
        Period.DAY -> when (s.start) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> s.start.format(DAY_FMT)
        }
        Period.WEEK -> if (today in s.start..s.end) "This week" else "${s.start.format(SHORT_FMT)} – ${s.end.format(SHORT_FMT)}"
        Period.MONTH -> s.start.format(MONTH_FMT)
    }
}

@Composable
private fun Headline(s: PeriodSummary) {
    val sim = s.hasSimulated
    Column {
        Text(star(formatDuration(s.totalMs), sim), style = MaterialTheme.typography.displaySmall)
        Text(
            if (s.period == Period.DAY) "screen time" else "screen time · ${formatDuration(s.totalMs / maxOf(1, s.realDays + s.simulatedDays))} a day",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("Unlocks", star(s.unlocks.toString(), sim), Modifier.weight(1f))
            StatCard("App opens", star(s.opens.toString(), sim), Modifier.weight(1f))
            StatCard("Apps used", s.apps.size.toString(), Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
        Column(Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall)
            Text(label.uppercase(), style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TopTenCard(s: PeriodSummary, labels: LabelResolver) {
    val top = s.apps.take(10)
    val otherMs = s.apps.drop(10).sumOf { it.totalMs }
    val slices = top.mapIndexed { i, a -> Slice(a.totalMs.toFloat(), ChartPalette[i]) } +
        listOfNotNull(if (otherMs > 0) Slice(otherMs.toFloat(), OtherColor) else null)
    val total = s.totalMs.coerceAtLeast(1)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
        Column(Modifier.padding(16.dp)) {
            Text("Top 10 apps", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                DonutChart(slices, animationKey = s.period to s.start, modifier = Modifier.size(140.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatDuration(s.totalMs), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "top 10: ${top.sumOf { it.totalMs } * 100 / total}%",
                            style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    top.forEachIndexed { i, a -> LegendRow(ChartPalette[i], labels.label(a.packageName), star(formatDuration(a.totalMs), a.simulated)) }
                    if (otherMs > 0) LegendRow(OtherColor, "Other", formatDuration(otherMs))
                }
            }
        }
    }
}

@Composable
private fun LegendRow(color: Color, name: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DailyBarsCard(s: PeriodSummary) {
    val primary = MaterialTheme.colorScheme.primary
    val todayColor = MaterialTheme.colorScheme.tertiary
    val today = LocalDate.now()
    val bars = s.days.map { d ->
        Bar(
            d.totalMs.toFloat(),
            if (d.day == today) todayColor else primary,
            alpha = if (d.simulated) 0.35f else 1f,
        )
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
        Column(Modifier.padding(16.dp)) {
            Text("Daily screen time", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            BarChart(bars, animationKey = s.period to s.start, modifier = Modifier.fillMaxWidth().height(120.dp))
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth()) {
                if (s.period == Period.WEEK) {
                    s.days.forEach { d ->
                        Text(
                            d.day.dayOfWeek.name.take(1), Modifier.weight(1f), textAlign = TextAlign.Center,
                            style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Text("1", style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    Text("15", style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    Text(s.end.dayOfMonth.toString(), style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (s.hasSimulated) {
                Text("Faded bars are simulated *", style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun SimulationRow(s: PeriodSummary, on: Boolean, onToggle: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Fill missing days with simulated data", style = MaterialTheme.typography.bodyMedium)
            val note = when {
                s.hasSimulated -> "* simulated for ${s.simulatedDays} of ${s.simulatedDays + s.realDays} days, from your typical day. Never saved."
                on -> "Every day here has real data."
                else -> "Off: only recorded data is shown."
            }
            Text(note, style = MaterialTheme.typography.bodySmall, color = LocalLogiColors.current.muted)
        }
        Switch(checked = on, onCheckedChange = onToggle)
    }
}

@Composable
private fun AppRow(app: AppTotal, label: String, maxMs: Long) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(star(formatDuration(app.totalMs), app.simulated))
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { app.totalMs.toFloat() / maxMs.coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth(),
            drawStopIndicator = {},
        )
        Text(star("opened ${app.opens}×", app.simulated), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PermissionCard(onGrantAccess: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Usage access needed", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Text(
            "HourGlass reads which app is in the foreground from Android's usage history. Everything stays " +
                "in a database on this phone; LogiBook has no internet permission.",
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onGrantAccess) { Text("Open usage access settings") }
    }
}
