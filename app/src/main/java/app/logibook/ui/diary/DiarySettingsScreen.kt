package app.logibook.ui.diary

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.logibook.LogiBookApp
import app.logibook.diary.DiaryRepository
import app.logibook.ui.common.LocalLogiColors
import app.logibook.ui.common.MetaStyle
import app.logibook.ui.common.Mono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Voice Diary settings: exactly Labels, Statistics and Backup, as in the web app. */
enum class DiaryPage(val title: String) { MENU("Diary settings"), LABELS("Labels"), STATISTICS("Statistics"), BACKUP("Backup") }

@Composable
fun DiarySettingsScreen(vm: DiaryViewModel, page: DiaryPage, onPage: (DiaryPage) -> Unit) {
    if (page != DiaryPage.MENU) BackHandler { onPage(DiaryPage.MENU) }
    when (page) {
        DiaryPage.MENU -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(DiaryPage.LABELS, DiaryPage.STATISTICS, DiaryPage.BACKUP).forEach { p ->
                Surface(
                    onClick = { onPage(p) }, shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest, border = BorderStroke(1.dp, LocalLogiColors.current.rule),
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.title, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                    }
                }
            }
        }
        DiaryPage.LABELS -> LabelsPage(vm)
        DiaryPage.STATISTICS -> StatisticsPage(vm)
        DiaryPage.BACKUP -> BackupPage(vm)
    }
}

@Composable
private fun LabelChip(info: DiaryRepository.LabelInfo) {
    val logi = LocalLogiColors.current
    if (info.isMine) {
        Text(
            "#${info.name}", fontFamily = Mono, fontSize = 13.sp, color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.background(MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 1.dp),
        )
    } else {
        Text(
            info.name, fontFamily = Mono, fontSize = 13.sp, color = logi.auto,
            modifier = Modifier
                .drawBehind {
                    drawRoundRect(logi.auto, cornerRadius = CornerRadius(6.dp.toPx()), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))))
                }
                .padding(horizontal = 7.dp, vertical = 1.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LabelsPage(vm: DiaryViewModel) {
    val repo = (LocalContext.current.applicationContext as LogiBookApp).diary
    val notes by vm.notes.collectAsState()
    val scope = rememberCoroutineScope()
    var version by remember { mutableIntStateOf(0) } // custom labels live in prefs; bump to re-read
    val labels = remember(notes, version) { repo.labels(notes.map { it.entity }) }
    var query by rememberSaveable { mutableStateOf("") }
    var newLabel by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<String?>(null) }
    var editText by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    val shown = labels.filter { query.isBlank() || it.name.contains(query.trim().lowercase()) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("■ #yours: you added it   ┅ auto: the app suggested it. Long-press a label to edit or delete it.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newLabel, onValueChange = { newLabel = it }, singleLine = true,
                    placeholder = { Text("New label, e.g. work") }, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    scope.launch {
                        val err = repo.addLabel(newLabel)
                        message = err ?: "Label added"
                        if (err == null) { newLabel = ""; version++ }
                    }
                }) { Text("Add") }
            }
        }
        item {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("Search labels") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear") } },
                shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth(),
            )
        }
        message?.let { item { Text(it, style = MaterialTheme.typography.bodySmall) } }
        item { Text("${shown.size} of ${labels.size} labels", style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(shown, key = { it.name }) { info ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(if (selected == info.name) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.background)
                    // Design doc v2.3: long-press a label for Edit and Delete; a tap closes them.
                    .combinedClickable(
                        onClick = { if (selected != null) selected = null },
                        onLongClick = { selected = info.name; editing = null; confirmDelete = null },
                    )
                    .padding(vertical = 8.dp, horizontal = 6.dp)
            ) {
                when {
                    editing == info.name -> Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = editText, onValueChange = { editText = it }, singleLine = true, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            scope.launch {
                                val err = repo.renameLabel(info.name, editText)
                                message = err ?: "Label updated"
                                if (err == null) { editing = null; selected = null; version++ }
                            }
                        }) { Text("Save") }
                        TextButton(onClick = { editing = null }) { Text("Cancel") }
                    }
                    confirmDelete == info.name -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Remove “${info.name}” from all notes? The notes stay.", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = {
                            scope.launch { repo.deleteLabel(info.name); message = "Label removed from all notes"; confirmDelete = null; selected = null; version++ }
                        }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                        TextButton(onClick = { confirmDelete = null }) { Text("Keep") }
                    }
                    else -> Row(verticalAlignment = Alignment.CenterVertically) {
                        LabelChip(info)
                        Spacer(Modifier.width(10.dp))
                        Text("${info.mine} yours · ${info.auto} auto", style = MetaStyle.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        if (selected == info.name) {
                            TextButton(onClick = { editing = info.name; editText = info.name }) { Text("Edit") }
                            TextButton(onClick = { confirmDelete = info.name }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        if (labels.isEmpty()) item { Text("No labels yet. Add one above, or they appear when you save notes.", style = MaterialTheme.typography.bodySmall) }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun StatisticsPage(vm: DiaryViewModel) {
    val repo = (LocalContext.current.applicationContext as LogiBookApp).diary
    val notes by vm.notes.collectAsState()
    val labels = remember(notes) { repo.labels(notes.map { it.entity }) }
    val logi = LocalLogiColors.current
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox("Notes", notes.size.toString(), Modifier.weight(1f))
            StatBox("Labels", labels.size.toString(), Modifier.weight(1f))
        }
        Text("Top 5 labels, highest first", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val top = labels.take(5)
        val max = top.firstOrNull()?.total?.coerceAtLeast(1) ?: 1
        top.forEach { l ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(l.name, fontFamily = Mono, fontSize = 13.sp, modifier = Modifier.width(110.dp), maxLines = 1)
                Row(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(logi.rule)) {
                    if (l.mine > 0) Box(Modifier.fillMaxHeight().weight(l.mine.toFloat()).background(MaterialTheme.colorScheme.primary))
                    if (l.auto > 0) Box(Modifier.fillMaxHeight().weight(l.auto.toFloat()).background(logi.auto))
                    val rest = max - l.total
                    if (rest > 0) Spacer(Modifier.weight(rest.toFloat()))
                }
                Text("  ${l.total}", fontFamily = Mono, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (top.isEmpty()) Text("No labels yet.", style = MaterialTheme.typography.bodySmall)
        else Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(10.dp).height(10.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
            Text(" yours   ", style = MetaStyle)
            Box(Modifier.width(10.dp).height(10.dp).background(logi.auto, RoundedCornerShape(2.dp)))
            Text(" auto", style = MetaStyle)
        }
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(12.dp)) {
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(label.uppercase(), style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BackupPage(vm: DiaryViewModel) {
    val context = LocalContext.current
    val repo = (context.applicationContext as LogiBookApp).diary
    val notes by vm.notes.collectAsState()
    val scope = rememberCoroutineScope()
    var pasted by rememberSaveable { mutableStateOf("") }
    var overwrite by rememberSaveable { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun restore(text: String) = scope.launch {
        message = runCatching { repo.restore(text, overwrite) }.fold(
            { r -> if (r.added + r.replaced > 0) "Restored ${r.added} new, replaced ${r.replaced}" else "Nothing new to restore" },
            { it.message ?: "That doesn't look like a Voice Diary backup" },
        )
        if (message?.startsWith("Restored") == true) pasted = ""
    }

    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            message = runCatching {
                val json = repo.exportJson()
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)!!.use { it.write(json.toByteArray()) } }
            }.fold({ "Saved ${notes.size} notes" }, { "Couldn't save: ${it.message}" })
        }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = runCatching {
                withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }
            }.getOrElse { message = "Couldn't read that file"; return@launch }
            restore(text)
        }
    }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Notes live only on this phone. Save a backup file somewhere safe, or copy it. " +
                "Backups use the Voice Diary format, so they also restore in the web app.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { saveFile.launch("voice-diary-backup-${LocalDate.now()}.json") }) { Text("Save backup file") }
            OutlinedButton(onClick = {
                scope.launch {
                    val json = repo.exportJson()
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Voice Diary backup", json))
                    message = "Backup copied"
                }
            }) { Text("Copy backup") }
        }
        HorizontalDivider()
        OutlinedButton(onClick = { openFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) {
            Text("Restore from file")
        }
        Text("Or paste a backup here to restore it:", style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(
            value = pasted, onValueChange = { pasted = it }, placeholder = { Text("Paste backup text") },
            shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp, max = 220.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { overwrite = !overwrite }) {
            Checkbox(checked = overwrite, onCheckedChange = { overwrite = it })
            Text("Replace notes already on this phone with the copy in the backup", style = MaterialTheme.typography.bodySmall)
        }
        Button(onClick = { restore(pasted) }, enabled = pasted.isNotBlank()) { Text("Restore pasted backup") }
        message?.let { Text(it, fontWeight = FontWeight.Medium) }
    }
}
