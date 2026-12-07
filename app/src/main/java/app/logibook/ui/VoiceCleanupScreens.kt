package app.logibook.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.logibook.LogiBookApp
import app.logibook.ui.common.LocalLogiColors
import app.logibook.ui.common.MetaStyle
import app.logibook.ui.common.Mono
import app.logibook.voice.VoiceInput
import app.logibook.voice.VoiceSettings
import app.logibook.voice.VoiceState
import kotlin.math.roundToInt

enum class SettingsPage(val title: String) { MAIN("Settings"), FILLERS("Filler words"), DICTIONARY("Personal dictionary") }

private val voiceCardColors @Composable get() = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)

/** Entry card on the main Settings page. */
@Composable
fun VoiceCleanupCard(voice: VoiceSettings, onPage: (SettingsPage) -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = voiceCardColors) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Voice clean-up", style = MaterialTheme.typography.titleLarge)
            Text("Applied to everything you dictate, with Android speech or whisper.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            NavRow("Filler words", "${voice.fillers.size} words removed, like um, uh, hmm") { onPage(SettingsPage.FILLERS) }
            HorizontalDivider()
            NavRow("Personal dictionary", "${voice.dictionary.size} corrections for misheard words") { onPage(SettingsPage.DICTIONARY) }
        }
    }
}

@Composable
private fun NavRow(title: String, detail: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
    }
}

/** Mic gain and noise suppression; only whisper uses LogiBook's own recording. */
@Composable
fun MicrophoneCard(voice: VoiceSettings) {
    var gain by remember { mutableStateOf(voice.micGain) }
    var ns by remember { mutableStateOf(voice.noiseSuppression) }
    Card(Modifier.fillMaxWidth(), colors = voiceCardColors) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Microphone (whisper)", style = MaterialTheme.typography.titleLarge)
            Text("Used when whisper transcribes. Android speech records with Google's own settings.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Mic volume")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    value = gain, onValueChange = { gain = it }, onValueChangeFinished = { voice.micGain = gain },
                    valueRange = 0.5f..3f, steps = 9, modifier = Modifier.weight(1f),
                )
                Text("${(gain * 100).roundToInt()}%", fontFamily = Mono, modifier = Modifier.width(56.dp).padding(start = 8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Noise suppression")
                    Text("Filters background noise and silences the gaps between words, so noise isn't turned into text.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = ns, onCheckedChange = { ns = it; voice.noiseSuppression = it })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FillersPage(voice: VoiceSettings) {
    var words by remember { mutableStateOf(voice.fillers) }
    var add by remember { mutableStateOf("") }
    fun saveWords(w: List<String>) { voice.fillers = w; words = voice.fillers }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("These words are removed from everything you dictate. Drawn-out versions count too: “umm” also removes “ummmm”.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = add, onValueChange = { add = it }, singleLine = true, placeholder = { Text("Add a word, e.g. like") },
                shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Button(onClick = { if (add.isNotBlank()) { saveWords(words + add); add = "" } }) { Text("Add") }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            words.forEach { w ->
                InputChip(
                    selected = false, onClick = {}, label = { Text(w, fontFamily = Mono) },
                    trailingIcon = { Icon(Icons.Rounded.Close, "Remove $w", Modifier.size(18.dp).clickable { saveWords(words - w) }) },
                )
            }
        }
        if (words.isEmpty()) Text("No filler words: everything you say is kept.", style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { saveWords(VoiceSettings.DEFAULT_FILLERS) }) { Text("Reset to defaults") }
    }
}

@Composable
fun DictionaryPage(voice: VoiceSettings, requestMic: (() -> Unit) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as LogiBookApp
    val scope = rememberCoroutineScope()
    val input = remember { VoiceInput(context.applicationContext, scope, app.whisper, app.models, voice) }
    DisposableEffect(Unit) { onDispose { input.release() } }
    val state by input.state.collectAsState()
    var entries by remember { mutableStateOf(voice.dictionary) }
    var heard by remember { mutableStateOf("") }
    var should by remember { mutableStateOf("") }
    var editingKey by remember { mutableStateOf<String?>(null) }
    fun store(map: Map<String, String>) { voice.dictionary = map; entries = voice.dictionary }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("When a word keeps coming out wrong, teach it here. Every transcript replaces what was heard with what it should be, and these words are given to the recognizer as hints.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest), border = BorderStroke(1.dp, LocalLogiColors.current.rule)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (editingKey == null) "Teach a word" else "Edit correction", fontWeight = FontWeight.Medium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val recording = state is VoiceState.Recording
                    FilledIconButton(
                        onClick = { requestMic { input.toggle(autoStop = true, raw = true) { heard = it.trim().trimEnd('.', '!', '?') } } },
                        modifier = Modifier.size(48.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = if (recording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary),
                    ) {
                        if (state == VoiceState.Transcribing) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                        else Icon(if (recording) Icons.Rounded.Stop else Icons.Rounded.Mic, "Say the word")
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        when (val s = state) {
                            is VoiceState.Recording -> s.partial.ifBlank { "Listening… say the word" }
                            VoiceState.Transcribing -> "Working it out…"
                            is VoiceState.Error -> s.message
                            VoiceState.Idle -> "Tap the mic and say the word that gets misheard"
                        },
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(value = heard, onValueChange = { heard = it }, singleLine = true, label = { Text("Heard as") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = should, onValueChange = { should = it }, singleLine = true, label = { Text("Should be") }, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (editingKey != null) TextButton(onClick = { editingKey = null; heard = ""; should = "" }) { Text("Cancel") }
                    Button(
                        onClick = {
                            val next = LinkedHashMap(entries)
                            editingKey?.let { next.remove(it) }
                            next[heard.trim().lowercase()] = should.trim()
                            store(next)
                            editingKey = null; heard = ""; should = ""
                        },
                        enabled = heard.isNotBlank() && should.isNotBlank(),
                    ) { Text("Save") }
                }
            }
        }
        Text("${entries.size} corrections · tap one to edit", style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        entries.forEach { (h, s) ->
            Row(
                Modifier.fillMaxWidth().clickable { editingKey = h; heard = h; should = s }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(h, fontFamily = Mono, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text("→", modifier = Modifier.padding(horizontal = 8.dp))
                Text(s, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                IconButton(onClick = { store(entries - h) }) { Icon(Icons.Rounded.Delete, "Delete $h") }
            }
        }
    }
}
