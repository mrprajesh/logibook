package app.logibook.ui.diary

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.logibook.diary.DiaryText
import app.logibook.diary.Dictation
import app.logibook.ui.common.BigMicButton
import app.logibook.ui.common.LocalLogiColors
import app.logibook.ui.common.MetaStyle
import app.logibook.ui.common.Mono
import app.logibook.ui.common.Serif
import app.logibook.ui.common.VoiceStatus
import app.logibook.voice.VoiceState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Space taken above and below the results (bars, search box, chips), and one note card's height. */
private const val SEARCH_CHROME_DP = 320
private const val NOTE_CARD_DP = 140

private val FULL_FMT = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a")
private val DAY_FMT = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
private fun zoned(ts: Long) = Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault())
private fun fullDate(ts: Long) = zoned(ts).format(FULL_FMT)
private fun dayLabel(day: LocalDate): String {
    val today = LocalDate.now()
    return when (day) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> day.format(DAY_FMT)
    }
}

/**
 * Voice Diary: big mic to capture, search to find. [requestMic] runs the action once the
 * microphone permission is granted.
 */
@Composable
fun DiaryScreen(vm: DiaryViewModel, requestMic: (() -> Unit) -> Unit) {
    val notes by vm.notes.collectAsState()
    val voiceState by vm.voice.state.collectAsState()
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var bestMatch by rememberSaveable { mutableStateOf(true) }
    var captureOpen by rememberSaveable { mutableStateOf(false) }
    var startRecordingOnOpen by remember { mutableStateOf(false) }
    var viewId by rememberSaveable { mutableLongStateOf(-1L) }
    var editing by rememberSaveable { mutableStateOf(false) }

    val viewed = notes.firstOrNull { it.id == viewId }
    if (viewed != null) {
        BackHandler { viewId = -1; editing = false; vm.voice.cancel() }
        FullNote(
            note = viewed, editing = editing, voiceState = voiceState,
            onBack = { viewId = -1; editing = false; vm.voice.cancel() },
            onEdit = { editing = true },
            onCancelEdit = { editing = false; vm.voice.cancel() },
            onSave = { title, text -> vm.update(viewed, text, title); editing = false },
            onDelete = { vm.delete(viewed); viewId = -1 },
            onDictate = { insert -> requestMic { vm.voice.toggle(autoStop = false) { heard -> insert(vm.applyDictation("", heard).first) } } },
        )
        return
    }
    if (searching) BackHandler { searching = false; query = "" }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(
            "${notes.size} notes", style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp), textAlign = TextAlign.End,
        )
        if (!searching) {
            DiaryHome(
                hasNotes = notes.isNotEmpty(),
                voiceState = voiceState,
                onNewNote = { requestMic { startRecordingOnOpen = true; captureOpen = true } },
                onSearch = { searching = true },
            )
        } else {
            SearchResults(
                notes = notes, query = query, onQuery = { query = it },
                bestMatch = bestMatch, onBestMatch = { bestMatch = it },
                onBack = { searching = false; query = "" },
                onOpen = { viewId = it.id; editing = false },
                onEdit = { viewId = it.id; editing = true },
                onDelete = vm::delete,
            )
        }
    }

    if (captureOpen) {
        CaptureSheet(
            vm = vm,
            voiceState = voiceState,
            autoStart = startRecordingOnOpen,
            onStarted = { startRecordingOnOpen = false },
            requestMic = requestMic,
            onDismiss = { captureOpen = false; vm.voice.cancel() },
        )
    }
}

@Composable
private fun DiaryHome(hasNotes: Boolean, voiceState: VoiceState, onNewNote: () -> Unit, onSearch: () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BigMicButton(VoiceState.Idle, onClick = onNewNote, label = "New note")
        Text("New note", fontFamily = Serif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
        Spacer(Modifier.height(24.dp))
        OutlinedButton(
            onClick = onSearch,
            modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        ) {
            Icon(Icons.Rounded.Search, null)
            Spacer(Modifier.size(10.dp))
            Text("Search notes", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        }
        Spacer(Modifier.height(16.dp))
        Text(
            if (voiceState is VoiceState.Error) voiceState.message
            else if (hasNotes) "Tap the mic to write a note, or search to find one."
            else "Tap the mic and say what's on your mind.",
            style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
            color = if (voiceState is VoiceState.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(max = 260.dp),
        )
        Spacer(Modifier.height(32.dp))
        Text(
            buildAnnotatedString {
                append("Made with ")
                pushStyle(SpanStyle(color = androidx.compose.ui.graphics.Color(0xFFD64545))); append("♥"); pop()
                append(" Claude")
            },
            fontFamily = Mono, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SearchResults(
    notes: List<Note>, query: String, onQuery: (String) -> Unit,
    bestMatch: Boolean, onBestMatch: (Boolean) -> Unit,
    onBack: () -> Unit, onOpen: (Note) -> Unit, onEdit: (Note) -> Unit, onDelete: (Note) -> Unit,
) {
    val terms = remember(query) { DiaryText.queryTerms(query) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to home", tint = MaterialTheme.colorScheme.primary) }
        OutlinedTextField(
            value = query, onValueChange = onQuery, singleLine = true,
            placeholder = { Text("Search your notes") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { onQuery("") }) { Icon(Icons.Rounded.Close, "Clear search") } },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
        )
    }
    val scored = remember(notes, terms) {
        notes.map { n ->
            n to DiaryText.score(terms, n.entity.title, n.entity.text, n.userLabels, n.autoLabels, n.keywords, n.entity.createdAt)
        }.filter { it.second > 0 }
    }
    // With nothing typed, show as many recent notes as fit on screen (at least 3): ~3-4 on a phone, more on a tablet.
    val screenDp = LocalConfiguration.current.screenHeightDp
    val recentCount = ((screenDp - SEARCH_CHROME_DP) / NOTE_CARD_DP).coerceAtLeast(3)
    val shown = if (terms.isEmpty()) notes.sortedByDescending { it.entity.createdAt }.take(recentCount)
    else if (bestMatch) scored.sortedByDescending { it.second }.map { it.first }
    else scored.map { it.first }.sortedByDescending { it.entity.createdAt }

    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            when {
                notes.isEmpty() -> ""
                terms.isEmpty() -> "Last ${shown.size} ${if (shown.size == 1) "note" else "notes"}"
                shown.size == 1 -> "1 match"
                else -> "${shown.size} matches"
            },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        FilterChip(selected = bestMatch, onClick = { onBestMatch(true) }, label = { Text("Best match") })
        Spacer(Modifier.size(6.dp))
        FilterChip(selected = !bestMatch, onClick = { onBestMatch(false) }, label = { Text("By day") })
    }
    when {
        notes.isEmpty() -> EmptyText("No notes yet. Go back and tap the mic to add your first one.")
        shown.isEmpty() -> EmptyText("No matches. Try a shorter word or a label, like “work” or “video”.")
        else -> LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (terms.isNotEmpty() && bestMatch) {
                items(shown, key = { it.id }) { NoteCard(it, terms, onOpen, onEdit, onDelete) }
            } else {
                shown.groupBy { zoned(it.entity.createdAt).toLocalDate() }.forEach { (day, dayNotes) ->
                    item(key = "day-$day") {
                        Row(Modifier.padding(top = 10.dp, bottom = 2.dp)) {
                            Text(dayLabel(day).uppercase(), style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text("${dayNotes.size}", style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(dayNotes, key = { it.id }) { NoteCard(it, terms, onOpen, onEdit, onDelete) }
                }
            }
        }
    }
}

@Composable
private fun EmptyText(text: String) {
    Text(text, Modifier.fillMaxWidth().padding(top = 40.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun highlighted(text: String, terms: List<String>): AnnotatedString {
    val logi = LocalLogiColors.current
    return buildAnnotatedString {
        append(text)
        DiaryText.highlightRanges(text, terms).forEach {
            addStyle(SpanStyle(background = logi.highlight, color = logi.highlightInk), it.first, it.last + 1)
        }
    }
}

@Composable
private fun NoteCard(note: Note, terms: List<String>, onOpen: (Note) -> Unit, onEdit: (Note) -> Unit, onDelete: (Note) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    Card(
        onClick = { onOpen(note) },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, LocalLogiColors.current.rule),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Created ${fullDate(note.entity.createdAt)}", style = MetaStyle.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Box {
                    IconButton(onClick = { menu = true; confirm = false }) { Icon(Icons.Rounded.MoreVert, "More actions") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; onEdit(note) })
                        DropdownMenuItem(text = { Text("Delete note", color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; confirm = true })
                    }
                }
            }
            Column(Modifier.padding(end = 10.dp)) {
                Text(highlighted(note.entity.title, terms), fontFamily = Serif, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                note.entity.updatedAt?.let { Text("Updated ${fullDate(it)}", style = MetaStyle.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text(
                    highlighted(DiaryText.snippet(note.entity.text, terms), terms),
                    maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Labels(note.userLabels, note.autoLabels)
                if (confirm) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Delete this note?", Modifier.weight(1f))
                        TextButton(onClick = { confirm = false; onDelete(note) }) { Text("Yes, delete", color = MaterialTheme.colorScheme.error) }
                        TextButton(onClick = { confirm = false }) { Text("Keep") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Labels(user: List<String>, auto: List<String>) {
    if (user.isEmpty() && auto.isEmpty()) return
    val logi = LocalLogiColors.current
    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        user.forEach {
            Text(
                "#$it", fontFamily = Mono, fontSize = 12.sp, color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.background(MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 1.dp),
            )
        }
        auto.forEach {
            Text(
                it, fontFamily = Mono, fontSize = 12.sp, color = logi.auto,
                modifier = Modifier
                    .drawBehind {
                        drawRoundRect(
                            logi.auto, cornerRadius = CornerRadius(6.dp.toPx()),
                            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))),
                        )
                    }
                    .padding(horizontal = 7.dp, vertical = 1.dp),
            )
        }
    }
}

private enum class VoiceTarget { TITLE, BODY }

/** Puts dictated words at the field's cursor (or over its selection) and moves the cursor after them. */
private fun insertAtCursor(field: TextFieldValue, spoken: String): TextFieldValue {
    val r = Dictation.insert(field.text, field.selection.min, field.selection.max, spoken)
    return TextFieldValue(r.text, TextRange(r.cursor))
}

/**
 * New-note sheet. Opens listening, without the keyboard. Speech goes into the field marked
 * "voice goes here": Description by default; tap Title (or its mic) to speak the title, after which
 * voice moves on to Description. Save and Cancel sit at the top so the keyboard never hides them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CaptureSheet(
    vm: DiaryViewModel, voiceState: VoiceState, autoStart: Boolean, onStarted: () -> Unit,
    requestMic: (() -> Unit) -> Unit, onDismiss: () -> Unit,
) {
    // TextFieldValue keeps the cursor, so dictation lands where the cursor is, not just at the end.
    var titleField by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var bodyField by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    val title = titleField.text
    val text = bodyField.text
    var target by rememberSaveable { mutableStateOf(VoiceTarget.BODY) }
    val recording = voiceState is VoiceState.Recording
    fun save() {
        if (bodyField.text.isNotBlank()) {
            vm.add(bodyField.text, titleField.text)
            onDismiss()
        }
    }
    fun onHeard(heard: String) {
        val (spoken, wantsSave) = vm.applyDictation("", heard)
        if (target == VoiceTarget.TITLE) {
            titleField = insertAtCursor(titleField, spoken.trim().trimEnd('.')).let {
                it.copy(text = it.text.replaceFirstChar { c -> c.uppercase() })
            }
            target = VoiceTarget.BODY // title said; the rest goes to the note
        } else {
            bodyField = insertAtCursor(bodyField, spoken)
        }
        if (wantsSave) save()
    }
    fun dictate() = vm.voice.toggle(autoStop = false) { onHeard(it) }
    fun speakInto(t: VoiceTarget) {
        target = t
        if (!recording) requestMic { dictate() }
    }
    LaunchedEffect(autoStart) {
        if (autoStart) {
            onStarted()
            dictate()
        }
    }
    val preview = remember(text) { if (text.isBlank()) null else DiaryText.parse(text) }
    val voiceHere: @Composable () -> Unit = { Text("🎤 voice goes here", color = MaterialTheme.colorScheme.primary) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Text("New note", fontFamily = Serif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                Button(onClick = ::save, enabled = text.isNotBlank()) { Text("Save") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmallMic(voiceState) { requestMic { dictate() } }
                Spacer(Modifier.size(12.dp))
                VoiceStatus(voiceState, "Tap the mic and speak. Say “save note” to finish.", Modifier.weight(1f))
            }
            OutlinedTextField(
                value = titleField, onValueChange = { titleField = it }, singleLine = true,
                label = { Text("Title (optional)") },
                placeholder = { Text("Made from your words if blank") },
                trailingIcon = { IconButton(onClick = { speakInto(VoiceTarget.TITLE) }) { Icon(Icons.Rounded.Mic, "Speak the title") } },
                supportingText = if (target == VoiceTarget.TITLE) voiceHere else null,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) target = VoiceTarget.TITLE },
            )
            OutlinedTextField(
                value = bodyField, onValueChange = { bodyField = it },
                label = { Text("Note") },
                placeholder = { Text("Speak or type. Add labels with #hashtags, or say “label work”.") },
                trailingIcon = { IconButton(onClick = { speakInto(VoiceTarget.BODY) }) { Icon(Icons.Rounded.Mic, "Speak the note") } },
                supportingText = if (target == VoiceTarget.BODY) voiceHere else null,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp, max = 200.dp)
                    .onFocusChanged { if (it.isFocused) target = VoiceTarget.BODY },
            )
            preview?.let { p ->
                Text(
                    "Title: ${title.ifBlank { p.title }} · Labels: " +
                        (p.userLabels.map { "#$it" } + p.autoLabels).joinToString(", ").ifEmpty { "none" },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "Labels: type #work #ideas, or say “label work”. Leave them out and the app picks labels for you.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SmallMic(state: VoiceState, onClick: () -> Unit) {
    val recording = state is VoiceState.Recording
    FilledIconButton(
        onClick = onClick, modifier = Modifier.size(56.dp),
        colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
            containerColor = if (recording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        ),
    ) {
        if (state == VoiceState.Transcribing) {
            androidx.compose.material3.CircularProgressIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.5.dp)
        } else {
            Icon(if (recording) Icons.Rounded.Stop else Icons.Rounded.Mic, if (recording) "Stop recording" else "Dictate")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FullNote(
    note: Note, editing: Boolean, voiceState: VoiceState,
    onBack: () -> Unit, onEdit: () -> Unit, onCancelEdit: () -> Unit,
    onSave: (String, String) -> Unit, onDelete: () -> Unit,
    onDictate: (insert: (String) -> Unit) -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }
    var title by remember(note.id, editing) { mutableStateOf(note.entity.title) }
    var body by remember(note.id, editing) { mutableStateOf(TextFieldValue(note.entity.text, TextRange(note.entity.text.length))) }
    val text = body.text
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close note", tint = MaterialTheme.colorScheme.primary) }
            Text("Created ${fullDate(note.entity.createdAt)}", style = MetaStyle.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (editing) {
                Text("Edit note", fontFamily = Serif, fontWeight = FontWeight.SemiBold, fontSize = 30.sp)
                OutlinedTextField(value = title, onValueChange = { title = it }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = body, onValueChange = { body = it }, shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SmallMic(voiceState) { onDictate { spoken -> body = insertAtCursor(body, spoken) } }
                    Spacer(Modifier.size(12.dp))
                    VoiceStatus(voiceState, "Tap to dictate more", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { onSave(title, text) }, enabled = text.isNotBlank()) { Text("Save") }
                    OutlinedButton(onClick = onCancelEdit) { Text("Cancel") }
                }
            } else {
                Text(note.entity.title, fontFamily = Serif, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 36.sp)
                note.entity.updatedAt?.let { Text("Updated ${fullDate(it)}", style = MetaStyle.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                SelectionContainer { Text(note.entity.text, fontSize = 18.sp, lineHeight = 29.sp) }
                Labels(note.userLabels, note.autoLabels)
                note.urls.forEach { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (confirm) {
                        Text("Delete this note?", Modifier.weight(1f))
                        TextButton(onClick = onDelete) { Text("Yes, delete", color = MaterialTheme.colorScheme.error) }
                        TextButton(onClick = { confirm = false }) { Text("Keep") }
                    } else {
                        Spacer(Modifier.weight(1f))
                        Button(onClick = onEdit) { Text("Edit") }
                        Spacer(Modifier.size(10.dp))
                        Button(onClick = { confirm = true }, colors = ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color(0xFFC62828))) { Text("Delete") }
                    }
                }
            }
        }
    }
}
