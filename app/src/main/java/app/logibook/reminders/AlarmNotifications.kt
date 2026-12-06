package app.logibook.reminders

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import app.logibook.R
import app.logibook.data.ReminderEntity

/**
 * The ringing notification. The channel itself is silent: [AlarmSoundService] plays the alarm
 * sound so it can use the volume chosen in Settings.
 */
object AlarmNotifications {
    private const val CHANNEL_ID = "alarms_v2"
    private const val OLD_CHANNEL_ID = "alarms"

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel(OLD_CHANNEL_ID) // had its own sound; channel sounds can't be changed
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(CHANNEL_ID, "Timers and reminders", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Shown while a timer or reminder rings"
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 400, 600)
            setBypassDnd(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
    }

    fun build(context: Context, reminder: ReminderEntity): Notification {
        ensureChannel(context)
        val id = reminder.id.toInt()
        val fullScreen = PendingIntent.getActivity(
            context, id,
            Intent(context, AlarmActivity::class.java).putExtra(ReminderReceiver.EXTRA_ID, reminder.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(reminder.text)
            .setContentText(ReminderFormat.kindLabel(reminder.kind) + " · tap to open")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreen)
            .setFullScreenIntent(fullScreen, true)
            .addAction(0, "Stop", action(context, ReminderReceiver.ACTION_STOP, reminder.id))
            .addAction(0, "Snooze 5 min", action(context, ReminderReceiver.ACTION_SNOOZE, reminder.id))
            .build()
    }

    fun dismiss(context: Context, id: Long) {
        context.getSystemService(NotificationManager::class.java).cancel(id.toInt())
    }

    private fun action(context: Context, action: String, id: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        (id * 10 + action.hashCode() % 10).toInt(),
        Intent(context, ReminderReceiver::class.java).setAction(action).putExtra(ReminderReceiver.EXTRA_ID, id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
