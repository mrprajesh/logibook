package app.logibook.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.logibook.LogiBookApp

/** Periodically folds new usage events into the local database. */
class UsageIngestWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = try {
        val repo = (applicationContext as LogiBookApp).repository
        val rows = repo.ingest()
        Log.d(TAG, "Ingested $rows session rows")
        Result.success()
    } catch (e: Exception) {
        Log.w(TAG, "Ingest failed", e)
        Result.retry()
    }

    private companion object {
        const val TAG = "UsageIngestWorker"
    }
}
