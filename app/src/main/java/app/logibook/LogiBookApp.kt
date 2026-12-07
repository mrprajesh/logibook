package app.logibook

import android.app.Application
import app.logibook.data.AppDatabase
import app.logibook.diary.DiaryRepository
import app.logibook.reminders.AlarmNotifications
import app.logibook.reminders.ReminderRepository
import app.logibook.ui.TabOrder
import app.logibook.ui.common.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import app.logibook.usage.UsageEventReader
import app.logibook.usage.UsageRepository
import app.logibook.voice.ModelStore
import app.logibook.voice.VoiceSettings
import app.logibook.voice.WhisperEngine
import app.logibook.work.WorkScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LogiBookApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.create(this) }
    val repository: UsageRepository by lazy { UsageRepository(database, UsageEventReader(this)) }
    val reminders: ReminderRepository by lazy { ReminderRepository(this, database.reminderDao()) }
    val diary: DiaryRepository by lazy { DiaryRepository(this, database.diaryDao()) }
    val models: ModelStore by lazy { ModelStore(this) }
    val whisper: WhisperEngine by lazy { WhisperEngine(models) }
    val voiceSettings: VoiceSettings by lazy { VoiceSettings(this) }
    val tabOrder: TabOrder by lazy { TabOrder(this, listOf("hourglass", "diary", "timer")) }

    private val appearance by lazy { getSharedPreferences("appearance", MODE_PRIVATE) }
    private val _theme by lazy {
        MutableStateFlow(runCatching { ThemeMode.valueOf(appearance.getString("theme", null)!!) }.getOrDefault(ThemeMode.SYSTEM))
    }
    /** Theme chosen in Settings → Appearance; System follows the phone. */
    val theme: StateFlow<ThemeMode> get() = _theme.asStateFlow()

    fun setTheme(mode: ThemeMode) {
        appearance.edit().putString("theme", mode.name).apply()
        _theme.value = mode
    }

    /** Tab order for this run of the app: worked out once, so tabs never move while it's open. */
    val launchTabs: List<String> by lazy { tabOrder.orderForLaunch() }

    override fun onCreate() {
        super.onCreate()
        WorkScheduler.schedule(this)
        AlarmNotifications.ensureChannels(this)
        // Force-stop clears alarms; re-register on every start (cheap, idempotent).
        appScope.launch { reminders.rescheduleAll() }
    }
}
