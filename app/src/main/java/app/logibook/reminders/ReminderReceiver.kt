package app.logibook.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.logibook.LogiBookApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1)
        val repo = (context.applicationContext as LogiBookApp).reminders
        val pending = goAsync()
        scope.launch {
            try {
                when (intent.action) {
                    ACTION_FIRE -> repo.markRinging(id)?.let { AlarmNotifications.showRinging(context, it) }
                    ACTION_STOP -> repo.stop(id)
                    ACTION_SNOOZE -> repo.snooze(id)
                    Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> repo.rescheduleAll()
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "app.logibook.action.FIRE"
        const val ACTION_STOP = "app.logibook.action.STOP"
        const val ACTION_SNOOZE = "app.logibook.action.SNOOZE"
        const val EXTRA_ID = "id"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
