package app.logibook.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.logibook.LogiBookApp

/** Runs shortly after local midnight: final ingest, finalize past days, prune raw sessions if a retention is configured. */
class DailyRollupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = try {
        (applicationContext as LogiBookApp).repository.rollup()
        Result.success()
    } catch (e: Exception) {
        Log.w(TAG, "Rollup failed", e)
        Result.retry()
    }

    private companion object {
        const val TAG = "DailyRollupWorker"
    }
}
