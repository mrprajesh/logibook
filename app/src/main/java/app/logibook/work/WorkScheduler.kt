package app.logibook.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Background schedule. No network constraints are set because no work touches the network.
 * WorkManager persists these across reboots on its own.
 */
object WorkScheduler {
    private const val INGEST_WORK = "usage_ingest"
    private const val ROLLUP_WORK = "daily_rollup"
    private const val INGEST_NOW_WORK = "usage_ingest_now"
    private val ROLLUP_TIME: LocalTime = LocalTime.of(0, 20)

    fun schedule(context: Context) {
        val wm = WorkManager.getInstance(context)

        wm.enqueueUniquePeriodicWork(
            INGEST_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<UsageIngestWorker>(1, TimeUnit.HOURS).build(),
        )

        wm.enqueueUniquePeriodicWork(
            ROLLUP_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<DailyRollupWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(delayUntil(ROLLUP_TIME).toMillis(), TimeUnit.MILLISECONDS)
                .build(),
        )
    }

    fun ingestNow(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            INGEST_NOW_WORK,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<UsageIngestWorker>().build(),
        )
    }

    private fun delayUntil(time: LocalTime): Duration {
        val now = ZonedDateTime.now()
        var next = now.with(time)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next)
    }
}
