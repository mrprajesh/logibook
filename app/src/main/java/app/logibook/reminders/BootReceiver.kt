package app.logibook.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.logibook.LogiBookApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Alarms are cleared on reboot and app update; put pending reminders back. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                (context.applicationContext as LogiBookApp).reminders.rescheduleAll()
            } finally {
                pending.finish()
            }
        }
    }
}
