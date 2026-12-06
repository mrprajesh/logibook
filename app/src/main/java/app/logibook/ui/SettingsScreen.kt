package app.logibook.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.logibook.BuildConfig
import app.logibook.ui.common.LocalLogiColors
import app.logibook.ui.common.MetaStyle
import app.logibook.ui.common.Mono
import app.logibook.ui.diary.Note
import app.logibook.voice.ModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(models: ModelStore, notes: List<Note>, onModelChanged: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        VoiceModelCard(models, onModelChanged)
        AlarmAccessCard()
        StatisticsCard(notes)
        AboutCard()
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable
private fun VoiceModelCard(models: ModelStore, onModelChanged: () -> Unit) {
    val scope = rememberCoroutineScope()
    var version by remember { mutableIntStateOf(0) } // bump to re-read the folder
    var status by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    val installed = remember(version) { models.list() }
    val active = remember(version) { models.active() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        importing = true
        status = "Importing…"
        scope.launch {
            val result = withContext(Dispatchers.IO) { models.import(uri) }
            importing = false
            status = result.fold({ "Imported ${it.name} (${it.sizeMb} MB)" }, { it.message })
            version++
            onModelChanged()
        }
    }
    SectionCard("Voice model") {
        Text(
            "Speech is transcribed on this phone by whisper.cpp. Pick which model to use; it loads the first time you tap a mic.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (installed.isEmpty()) Text("No model installed yet.", color = MaterialTheme.colorScheme.error)
        installed.forEach { m ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { models.setActive(m); version++; onModelChanged() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = m == active, onClick = { models.setActive(m); version++; onModelChanged() })
                Column(Modifier.weight(1f)) {
                    Text(m.name, fontWeight = FontWeight.Medium)
                    Text("${m.sizeMb} MB", style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { models.delete(m); version++; onModelChanged() }) { Icon(Icons.Rounded.Delete, "Delete ${m.name}") }
            }
        }
        if (importing) LinearProgressIndicator(Modifier.fillMaxWidth())
        status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !importing) { Text("Import model…") }
        Text(
            "Get a ggml model (tiny.en ≈ 75 MB, base.en ≈ 142 MB, small.en ≈ 466 MB) from the whisper.cpp model page on Hugging Face, " +
                "save it to the phone, then import it here. LogiBook itself never goes online.",
            style = MaterialTheme.typography.bodySmall, color = LocalLogiColors.current.muted,
        )
    }
}

@Composable
private fun AlarmAccessCard() {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT < 34) return
    val nm = context.getSystemService(android.app.NotificationManager::class.java)
    if (nm.canUseFullScreenIntent()) return
    SectionCard("Alarm screen") {
        Text("Allow LogiBook to show a full-screen alarm when a timer rings, even on the lock screen.", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = {
            context.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}")))
        }) { Text("Allow full-screen alarms") }
    }
}

@Composable
private fun StatisticsCard(notes: List<Note>) {
    val counts = remember(notes) {
        val map = LinkedHashMap<String, Pair<Int, Int>>()
        notes.forEach { n ->
            n.userLabels.forEach { map[it] = (map[it] ?: (0 to 0)).let { (m, a) -> m + 1 to a } }
            n.autoLabels.forEach { map[it] = (map[it] ?: (0 to 0)).let { (m, a) -> m to a + 1 } }
        }
        map.entries.sortedWith(compareByDescending<Map.Entry<String, Pair<Int, Int>>> { it.value.first + it.value.second }.thenBy { it.key })
    }
    SectionCard("Diary statistics") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Notes", notes.size.toString(), Modifier.weight(1f))
            Stat("Labels", counts.size.toString(), Modifier.weight(1f))
        }
        Text("Top 5 labels, highest first", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val top = counts.take(5)
        val max = top.firstOrNull()?.value?.let { it.first + it.second }?.coerceAtLeast(1) ?: 1
        val logi = LocalLogiColors.current
        top.forEach { (name, c) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, fontFamily = Mono, fontSize = 13.sp, modifier = Modifier.width(96.dp), maxLines = 1)
                Row(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(logi.rule)) {
                    if (c.first > 0) Box(Modifier.fillMaxHeight().weight(c.first.toFloat()).background(MaterialTheme.colorScheme.primary))
                    if (c.second > 0) Box(Modifier.fillMaxHeight().weight(c.second.toFloat()).background(logi.auto))
                    val rest = max - c.first - c.second
                    if (rest > 0) Spacer(Modifier.weight(rest.toFloat()))
                }
                Text("  ${c.first + c.second}", fontFamily = Mono, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (top.isEmpty()) Text("No labels yet.", style = MaterialTheme.typography.bodySmall)
        else Text("■ yours   ■ auto", style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.background).padding(12.dp)) {
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(label.uppercase(), style = MetaStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AboutCard() {
    val uri = LocalUriHandler.current
    SectionCard("About") {
        Text("LogiBook ${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.Medium)
        Text("HourGlass screen time, Voice Diary and voice timers. Everything stays on this phone.", style = MaterialTheme.typography.bodySmall)
        Text("Creator: Rajesh Pandian M")
        TextButton(onClick = { uri.openUri("https://mrprajesh.co.in") }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Text("mrprajesh.co.in", textDecoration = TextDecoration.Underline)
        }
        Text(
            buildAnnotatedString {
                append("Made with ")
                pushStyle(SpanStyle(color = Color(0xFFD64545))); append("♥"); pop()
                append(" Claude")
            },
            fontFamily = Mono, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
