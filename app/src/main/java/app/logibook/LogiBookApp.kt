package app.logibook

import android.app.Application
import app.logibook.data.AppDatabase
import app.logibook.usage.UsageEventReader
import app.logibook.usage.UsageRepository
import app.logibook.work.WorkScheduler

class LogiBookApp : Application() {

    val repository: UsageRepository by lazy {
        UsageRepository(AppDatabase.create(this), UsageEventReader(this))
    }

    override fun onCreate() {
        super.onCreate()
        WorkScheduler.schedule(this)
    }
}
