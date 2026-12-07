package app.logibook.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import android.graphics.Color
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import app.logibook.LogiBookApp
import app.logibook.ui.common.LogiBookTheme
import app.logibook.ui.common.isDark
import app.logibook.ui.common.Serif
import app.logibook.ui.diary.DiaryPage
import app.logibook.ui.diary.DiaryScreen
import app.logibook.ui.diary.DiarySettingsScreen
import app.logibook.ui.diary.DiaryViewModel
import app.logibook.ui.hourglass.HourGlassScreen
import app.logibook.ui.hourglass.HourGlassViewModel
import app.logibook.ui.timer.TimerScreen
import app.logibook.ui.timer.TimerViewModel
import kotlinx.coroutines.launch

private enum class Tab(val key: String, val title: String, val icon: ImageVector) {
    HOURGLASS("hourglass", "HourGlass", Icons.Rounded.HourglassTop),
    DIARY("diary", "Voice Diary", Icons.Rounded.AutoStories),
    TIMER("timer", "Timer", Icons.Rounded.Alarm),
}

private val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

class MainActivity : ComponentActivity() {

    private val hourglass: HourGlassViewModel by viewModels()
    private val diary: DiaryViewModel by viewModels()
    private val timer: TimerViewModel by viewModels()

    private var afterMicGranted: (() -> Unit)? = null
    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) afterMicGranted?.invoke()
        afterMicGranted = null
    }
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as LogiBookApp
        setContent {
            val mode by app.theme.collectAsState()
            val dark = mode.isDark()
            // Status and navigation bar icons follow the chosen theme, not just the phone's.
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
                )
                onDispose {}
            }
            LogiBookTheme(mode) { Root() }
        }
    }

    override fun onResume() {
        super.onResume()
        hourglass.onResume()
    }

    private fun requestMic(action: () -> Unit) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            action()
        } else {
            afterMicGranted = action
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun openUsageAccessSettings() {
        try {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:$packageName")))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
    }

    @Composable
    private fun Root() {
        val app = application as LogiBookApp
        val tabs = remember { app.launchTabs.mapNotNull { k -> Tab.entries.firstOrNull { it.key == k } } }
        var tab by rememberSaveable { mutableIntStateOf(0) }
        var settings by rememberSaveable { mutableStateOf(false) }
        var diaryPage by rememberSaveable { mutableStateOf(DiaryPage.MENU) }
        var settingsPage by rememberSaveable { mutableStateOf(SettingsPage.MAIN) }
        val current = tabs[tab]
        LaunchedEffect(current) { app.tabOrder.record(current.key) }
        val diarySettings = settings && current == Tab.DIARY
        fun back() {
            when {
                diarySettings && diaryPage != DiaryPage.MENU -> diaryPage = DiaryPage.MENU
                !diarySettings && settingsPage != SettingsPage.MAIN -> settingsPage = SettingsPage.MAIN
                else -> settings = false
            }
        }
        if (settings) BackHandler { back() }
        LaunchedEffect(current) { if (current == Tab.TIMER) ensureNotificationPermission() }

        Scaffold(
            topBar = {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding()
                        .padding(start = 16.dp, end = 4.dp, top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (settings) {
                        IconButton(onClick = ::back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    }
                    Text(
                        when {
                            diarySettings -> diaryPage.title
                            settings -> settingsPage.title
                            else -> current.title
                        },
                        fontFamily = Serif, fontWeight = FontWeight.SemiBold, fontSize = 26.sp,
                        modifier = Modifier.weight(1f),
                    )
                    if (!settings) {
                        IconButton(onClick = { settings = true; diaryPage = DiaryPage.MENU; settingsPage = SettingsPage.MAIN }) {
                            Icon(Icons.Rounded.Settings, "Settings", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            },
            bottomBar = {
                if (!settings) NavigationBar {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = i == tab, onClick = { tab = i },
                            icon = { Icon(t.icon, null) }, label = { Text(t.title.substringAfterLast(' ')) },
                        )
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                if (diarySettings) {
                    DiarySettingsScreen(diary, diaryPage) { diaryPage = it }
                } else if (settings) {
                    SettingsScreen(
                        app.models, app.tabOrder, app.voiceSettings, app.theme.collectAsState().value, app::setTheme,
                        settingsPage, { settingsPage = it }, ::requestMic,
                        onModelChanged = { lifecycleScope.launch { app.whisper.unload() } },
                    )
                } else when (current) {
                    Tab.HOURGLASS -> HourGlassScreen(hourglass, ::openUsageAccessSettings)
                    Tab.DIARY -> DiaryScreen(diary, ::requestMic)
                    Tab.TIMER -> TimerScreen(timer, ::requestMic)
                }
            }
        }
    }
}
