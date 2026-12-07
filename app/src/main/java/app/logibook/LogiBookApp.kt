package app.logibook

import android.app.Application
import app.logibook.data.AppDatabase
import app.logibook.diary.DiaryRepository
import app.logibook.reminders.AlarmNotifications
import app.logibook.reminders.ReminderRepository
import app.logibook.usage.UsageEventReader
import app.logibook.usage.UsageRepository
import app.logibook.voice.ModelStore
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

    override fun onCreate() {
        super.onCreate()
        WorkScheduler.schedule(this)
        AlarmNotifications.ensureChannels(this)
        // Force-stop clears alarms; re-register on every start (cheap, idempotent).
        appScope.launch { reminders.rescheduleAll() }
    }
}
