package app.logibook.ui.timer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import app.logibook.reminders.ReminderFormat
import app.logibook.ui.common.BigMicButton
import app.logibook.ui.common.LocalLogiColors
import app.logibook.ui.common.MetaStyle
import app.logibook.ui.common.VoiceStatus
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun TimerScreen(vm: TimerViewModel, requestMic: (() -> Unit) -> Unit) {
    val active by vm.active.collectAsState()
    val voiceState by vm.voice.state.collectAsState()
    val feedback by vm.feedback.collectAsState()
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000 - value % 1000)
        }
    }
    var typed by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { BigMicButton(voiceState, onClick = { requestMic(vm::listen) }, size = 136.dp, label = "Speak a timer or reminder") }
        item {
            VoiceStatus(voiceState, "Tap and say “timer 10 minutes” or “remind me to call amma at 6 pm”")
            feedback?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = LocalLogiColors.current.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
            }
        }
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
                placeholder = { Text("Or type it: tea in 4 minutes") },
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
        items(ringing, key = { "r${it.id}" }) { RingingCard(it, onStop = { vm.stop(it.id) }) }

        val upcoming = active.filter { it.state == ReminderState.PENDING.name }
        item {
            Text(
                if (upcoming.isEmpty()) "Nothing scheduled" else "Next up",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
        items(upcoming.take(3), key = { it.id }) { UpcomingCard(it, now, onCancel = { vm.cancel(it.id) }) }
        if (upcoming.size > 3) {
            item {
                Text("+${upcoming.size - 3} more scheduled", style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

private val TIME_FMT = DateTimeFormatter.ofPattern("h:mm a")
private val DAY_TIME_FMT = DateTimeFormatter.ofPattern("EEE h:mm a")

@Composable
private fun UpcomingCard(r: ReminderEntity, now: Long, onCancel: () -> Unit) {
    val remaining = r.triggerAt - now
    val due = Instant.ofEpochMilli(r.triggerAt).atZone(ZoneId.systemDefault())
    val total = (r.triggerAt - r.createdAt).coerceAtLeast(1)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, LocalLogiColors.current.rule),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        ReminderFormat.countdown(remaining),
                        fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 34.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(r.text, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${ReminderFormat.kindLabel(r.kind)} · at " +
                            due.format(if (due.toLocalDate() == LocalDate.now()) TIME_FMT else DAY_TIME_FMT),
                        style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onCancel) { Icon(Icons.Rounded.Close, "Cancel ${r.text}") }
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (1f - remaining.toFloat() / total).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
                drawStopIndicator = {},
            )
        }
    }
}

@Composable
private fun RingingCard(r: ReminderEntity, onStop: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Ringing", style = MetaStyle, color = MaterialTheme.colorScheme.onErrorContainer)
                Text(r.text, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onErrorContainer)
            }
            Button(onClick = onStop) { Text("Stop") }
            Spacer(Modifier.size(4.dp))
        }
    }
}
