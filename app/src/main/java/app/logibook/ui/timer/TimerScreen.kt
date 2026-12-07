package app.logibook.ui.timer

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.logibook.data.ReminderEntity
import app.logibook.data.ReminderKind
import app.logibook.data.ReminderState
import app.logibook.data.RepeatKind
import app.logibook.reminders.ParsedReminder
import app.logibook.reminders.Recurrence
import app.logibook.reminders.ReminderFormat
import app.logibook.ui.common.BigMicButton
import app.logibook.ui.common.LocalLogiColors
import app.logibook.ui.common.MetaStyle
import app.logibook.ui.common.Serif
import app.logibook.ui.common.VoiceStatus
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val HOUR_MS = 60 * 60 * 1000L
private val MONTH_FMT = DateTimeFormatter.ofPattern("MMMM yyyy")

private fun localOf(r: ReminderEntity): LocalDateTime =
    r.localTime?.let(LocalDateTime::parse) ?: Instant.ofEpochMilli(r.triggerAt).atZone(ZoneId.systemDefault()).toLocalDateTime()

@Composable
fun TimerScreen(vm: TimerViewModel, requestMic: (() -> Unit) -> Unit) {
    val active by vm.active.collectAsState()
    val voiceState by vm.voice.state.collectAsState()
    val feedback by vm.feedback.collectAsState()
    val draft by vm.draft.collectAsState()
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000 - value % 1000)
        }
    }
    var typed by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<ReminderEntity?>(null) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { BigMicButton(voiceState, onClick = { requestMic(vm::listen) }, size = 136.dp, label = "Speak a timer or reminder") }
        item {
            VoiceStatus(voiceState, "Tap and say “timer 10 minutes”, “remind me tomorrow 6 pm to call amma” or “amma birthday on 15 March”")
            feedback?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = LocalLogiColors.current.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
            }
        }
        draft?.let { d -> item(key = "draft") { ConfirmCard(d, onSave = vm::confirmDraft, onCancel = vm::cancelDraft) } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { vm.quick(25, "Pomodoro focus", ReminderKind.POMODORO) }, label = { Text("Pomodoro 25") })
                AssistChip(onClick = { vm.quick(5, "Break", ReminderKind.TIMER) }, label = { Text("5 min") })
                AssistChip(onClick = { vm.quick(10, "Timer", ReminderKind.TIMER) }, label = { Text("10 min") })
            }
        }
        item {
            OutlinedTextField(
                value = typed, onValueChange = { typed = it }, singleLine = true,
                placeholder = { Text("Or type it: dentist on 2 March at 4 pm") },
                shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (typed.isNotBlank()) { vm.addFromText(typed); typed = "" } }),
                trailingIcon = {
                    IconButton(onClick = { vm.addFromText(typed); typed = "" }, enabled = typed.isNotBlank()) {
                        Icon(Icons.AutoMirrored.Rounded.Send, "Add")
                    }
                },
            )
        }
        val ringing = active.filter { it.state == ReminderState.RINGING.name }
        items(ringing, key = { "r${it.id}" }) { RingingCard(it) }

        val upcoming = active.filter { it.state == ReminderState.PENDING.name }
        item {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(if (upcoming.isEmpty()) "Nothing scheduled" else "Next up", style = MaterialTheme.typography.titleMedium)
                if (upcoming.isNotEmpty()) Text("Long-press a reminder to edit or delete it", style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(upcoming.take(3), key = { it.id }) { r ->
            ReminderMenu(r, onEdit = { editing = r }, onDelete = { vm.cancel(r.id) }) { open -> UpcomingCard(r, now, open) }
        }
        val later = upcoming.drop(3)
        if (later.isNotEmpty()) {
            item { Text("Scheduled", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) }
            later.groupBy { localOf(it).format(MONTH_FMT) }.forEach { (month, list) ->
                item(key = "m-$month") { Text(month.uppercase(), style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) }
                items(list, key = { it.id }) { r ->
                    ReminderMenu(r, onEdit = { editing = r }, onDelete = { vm.cancel(r.id) }) { open -> AgendaRow(r, open) }
                }
            }
        }
    }
    editing?.let { r ->
        EditDialog(r, onDismiss = { editing = null }) { title, at, repeat, days ->
            vm.edit(r, title, at, repeat, days)
            editing = null
        }
    }
}

/** Wraps a reminder so a long-press opens Edit / Delete; [content] gets the long-press handler. */
@Composable
private fun ReminderMenu(r: ReminderEntity, onEdit: () -> Unit, onDelete: () -> Unit, content: @Composable (open: () -> Unit) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    Box {
        content { menu = true }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; onEdit() })
            DropdownMenuItem(text = { Text("Delete", color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; confirm = true })
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Delete reminder?") },
            text = { Text(r.text) },
            confirmButton = { TextButton(onClick = { confirm = false; onDelete() }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Keep") } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UpcomingCard(r: ReminderEntity, now: Long, onLongPress: () -> Unit) {
    val remaining = r.triggerAt - now
    val total = (r.triggerAt - r.createdAt).coerceAtLeast(1)
    val repeat = Recurrence.describe(RepeatKind.valueOf(r.repeat), r.repeatDays)
    // Only timers under an hour tick; everything else (longer timers, dates, clock times) shows when it rings.
    val soon = r.localTime == null && remaining < HOUR_MS
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, LocalLogiColors.current.rule),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().combinedClickable(onClick = {}, onLongClick = onLongPress),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            if (soon) {
                Text(
                    ReminderFormat.countdown(remaining),
                    fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 34.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                // More than a day away: show when, not a countdown.
                Text(ReminderFormat.whenLabel(localOf(r)), fontFamily = Serif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = MaterialTheme.colorScheme.primary)
            }
            Text(r.text, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOf(
                    ReminderFormat.kindLabel(r.kind),
                    if (soon) "at " + localOf(r).format(DateTimeFormatter.ofPattern("h:mm a")) else ReminderFormat.inLabel(remaining),
                    repeat,
                ).filter { it.isNotEmpty() }.joinToString(" · "),
                style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (soon) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (1f - remaining.toFloat() / total).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(), drawStopIndicator = {},
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AgendaRow(r: ReminderEntity, onLongPress: () -> Unit) {
    val repeat = Recurrence.describe(RepeatKind.valueOf(r.repeat), r.repeatDays)
    Row(
        Modifier.fillMaxWidth().combinedClickable(onClick = {}, onLongClick = onLongPress).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (repeat.isEmpty()) Icons.Rounded.Event else Icons.Rounded.Repeat, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(r.text, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOf(ReminderFormat.whenLabel(localOf(r)), repeat).filter { it.isNotEmpty() }.joinToString(" · "),
                style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Shows just the title and the time; asks for a title or a day when they weren't said. */
@Composable
private fun ConfirmCard(d: ParsedReminder, onSave: (String, LocalDate?) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    var title by remember(d) { mutableStateOf(d.label) }
    var day by remember(d) { mutableStateOf<LocalDate?>(null) }
    val askTitle = d.label.isBlank()
    val time = d.local!!.toLocalTime()
    val shownAt = when {
        d.needsDay == null -> ReminderFormat.whenLabel(d.local!!)
        day != null -> ReminderFormat.whenLabel(day!!.atTime(time))
        else -> d.needsDay!!.format(MONTH_FMT) + " · " + time.format(DateTimeFormatter.ofPattern("h:mm a"))
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (askTitle) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it }, singleLine = true,
                    placeholder = { Text("What should I remind you about?") }, modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Text(d.label, fontFamily = Serif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
            }
            Text(
                listOf(shownAt, Recurrence.describe(d.repeat, d.repeatDays)).filter { it.isNotEmpty() }.joinToString(" · "),
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            if (d.needsDay != null && day == null) {
                OutlinedButton(onClick = {
                    val ym = d.needsDay!!
                    DatePickerDialog(context, { _, y, m, dd -> day = LocalDate.of(y, m + 1, dd) }, ym.year, ym.monthValue - 1, 1).apply {
                        datePicker.minDate = ym.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        datePicker.maxDate = ym.atEndOfMonth().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }.show()
                }) { Text("Pick the day in ${d.needsDay!!.format(DateTimeFormatter.ofPattern("MMMM"))}") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onCancel) { Text("Cancel") }
                Spacer(Modifier.size(8.dp))
                Button(
                    onClick = { onSave(title, day) },
                    enabled = title.isNotBlank() && (d.needsDay == null || day != null),
                ) { Text("Save") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditDialog(r: ReminderEntity, onDismiss: () -> Unit, onSave: (String, LocalDateTime, RepeatKind, Int) -> Unit) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(r.text) }
    var at by remember { mutableStateOf(localOf(r)) }
    var repeat by remember { mutableStateOf(RepeatKind.valueOf(r.repeat)) }
    var days by remember { mutableIntStateOf(r.repeatDays) }
    var repeatMenu by remember { mutableStateOf(false) }
    val repeatLabels = mapOf(
        RepeatKind.NONE to "Doesn't repeat", RepeatKind.DAILY to "Every day", RepeatKind.WEEKDAYS to "Weekdays",
        RepeatKind.WEEKLY to "On certain days", RepeatKind.YEARLY to "Every year",
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, singleLine = true, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        DatePickerDialog(context, { _, y, m, d -> at = at.withYear(y).withMonth(m + 1).withDayOfMonth(d) }, at.year, at.monthValue - 1, at.dayOfMonth).show()
                    }) { Text(at.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy"))) }
                    OutlinedButton(onClick = {
                        TimePickerDialog(context, { _, h, mi -> at = at.withHour(h).withMinute(mi) }, at.hour, at.minute, false).show()
                    }) { Text(at.format(DateTimeFormatter.ofPattern("h:mm a"))) }
                }
                Box {
                    OutlinedButton(onClick = { repeatMenu = true }) {
                        Icon(Icons.Rounded.Repeat, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text(repeatLabels.getValue(repeat))
                    }
                    DropdownMenu(expanded = repeatMenu, onDismissRequest = { repeatMenu = false }) {
                        repeatLabels.forEach { (k, label) -> DropdownMenuItem(text = { Text(label) }, onClick = { repeat = k; repeatMenu = false }) }
                    }
                }
                if (repeat == RepeatKind.WEEKLY) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DayOfWeek.entries.forEach { dow ->
                            val on = days and Recurrence.bit(dow) != 0
                            FilterChip(selected = on, onClick = { days = days xor Recurrence.bit(dow) }, label = { Text(dow.name.take(3).lowercase().replaceFirstChar(Char::uppercase)) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title, at, repeat, days) },
                enabled = title.isNotBlank() && (repeat != RepeatKind.WEEKLY || days != 0) && (repeat != RepeatKind.NONE || at.isAfter(LocalDateTime.now())),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun RingingCard(r: ReminderEntity) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Chiming now", style = MetaStyle, color = MaterialTheme.colorScheme.onErrorContainer)
            Text(r.text, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}
