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
import app.logibook.ui.MainActivity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Notifications for reminders. While the 5-second chime plays a heads-up notification shows the
 * text; afterwards a silent "fired" note stays in the shade so a missed chime can still be seen.
 * The sound itself comes from [AlarmSoundService] so it can use the volume from Settings.
 */
object AlarmNotifications {
    private const val RINGING_CHANNEL = "ringing"
    private const val FIRED_CHANNEL = "fired"
    private val OLD_CHANNELS = listOf("alarms", "alarms_v2")
    private val TIME_FMT = DateTimeFormatter.ofPattern("h:mm a")

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        OLD_CHANNELS.forEach(nm::deleteNotificationChannel)
        if (nm.getNotificationChannel(RINGING_CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(RINGING_CHANNEL, "Reminder chime", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Shown for the few seconds a timer or reminder chimes"
                    setSound(null, null)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 500, 300, 500)
                    setBypassDnd(true)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
            )
        }
        if (nm.getNotificationChannel(FIRED_CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(FIRED_CHANNEL, "Past reminders", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "A quiet note that a timer or reminder went off"
                    setSound(null, null)
                    enableVibration(false)
                }
            )
        }
    }

    fun ringing(context: Context, reminder: ReminderEntity): Notification = base(context, reminder, RINGING_CHANNEL)
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setOngoing(true)
        .build()

    fun showFired(context: Context, reminder: ReminderEntity) {
        val n = base(context, reminder, FIRED_CHANNEL)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setWhen(reminder.triggerAt)
            .setShowWhen(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(reminder.id.toInt(), n)
    }

    fun dismiss(context: Context, id: Long) {
        context.getSystemService(NotificationManager::class.java).cancel(id.toInt())
    }

    private fun base(context: Context, reminder: ReminderEntity, channel: String): NotificationCompat.Builder {
        ensureChannels(context)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val at = Instant.ofEpochMilli(reminder.triggerAt).atZone(ZoneId.systemDefault()).format(TIME_FMT)
        return NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("⏰ ${reminder.text}")
            .setContentText("${ReminderFormat.kindLabel(reminder.kind)} · $at")
            .setContentIntent(open)
    }
}
