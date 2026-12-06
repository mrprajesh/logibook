package app.logibook.reminders

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaPlayer
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.logibook.LogiBookApp
import app.logibook.data.ReminderEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Chimes for [CHIME_MS] when a reminder is due, at the reminder volume from Settings, then stops
 * by itself: no stop or snooze needed. The phone's alarm volume is restored afterwards and a
 * silent note is left in the notification shade.
 */
class AlarmSoundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val main = Handler(Looper.getMainLooper())
    private val ringing = linkedMapOf<Long, ReminderEntity>()
    private var player: MediaPlayer? = null
    private var previousVolume: Int? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getLongExtra(ReminderReceiver.EXTRA_ID, -1) ?: -1
        when (intent?.action) {
            ACTION_RING -> ring(id)
            ACTION_SILENCE -> finish(id, cancelled = true)
            else -> if (ringing.isEmpty()) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun ring(id: Long) {
        scope.launch {
            val reminder = (application as LogiBookApp).reminders.get(id) ?: return@launch stopIfIdle()
            val notification = AlarmNotifications.ringing(this@AlarmSoundService, reminder)
            if (ringing.isEmpty()) {
                ServiceCompat.startForeground(
                    this@AlarmSoundService, id.toInt(), notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                getSystemService(NotificationManager::class.java).notify(id.toInt(), notification)
            }
            ringing[id] = reminder
            startSound()
            main.removeCallbacksAndMessages(id)
            main.postDelayed({ finish(id, cancelled = false) }, id, CHIME_MS)
        }
    }

    private fun startSound() {
        if (player != null) return
        if (previousVolume == null) previousVolume = AlarmVolume.apply(this)
        player = runCatching { AlarmVolume.newPlayer(this).also { it.start() } }
            .onFailure { Log.w(TAG, "Can't play alarm sound", it) }
            .getOrNull()
    }

    private fun finish(id: Long, cancelled: Boolean) {
        main.removeCallbacksAndMessages(id)
        val reminder = ringing.remove(id)
        if (reminder != null && !cancelled) {
            scope.launch { (application as LogiBookApp).reminders.markDone(id) }
            // Swap the heads-up for the quiet note once the foreground slot is released.
            main.post { AlarmNotifications.showFired(this, reminder) }
        } else {
            AlarmNotifications.dismiss(this, id)
        }
        stopIfIdle()
    }

    private fun stopIfIdle() {
        if (ringing.isNotEmpty()) return
        player?.run { stop(); release() }
        player = null
        previousVolume?.let { AlarmVolume.restore(this, it) }
        previousVolume = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        player?.release()
        previousVolume?.let { AlarmVolume.restore(this, it) }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AlarmSoundService"
        private const val ACTION_RING = "app.logibook.action.RING"
        private const val ACTION_SILENCE = "app.logibook.action.SILENCE"
        const val CHIME_MS = 5_000L

        fun ring(context: Context, id: Long) = ContextCompat.startForegroundService(
            context, Intent(context, AlarmSoundService::class.java).setAction(ACTION_RING).putExtra(ReminderReceiver.EXTRA_ID, id),
        )

        /** Stops a chime early (reminder cancelled). Safe to call when nothing is ringing. */
        fun silence(context: Context, id: Long) {
            AlarmNotifications.dismiss(context, id)
            runCatching {
                context.startService(
                    Intent(context, AlarmSoundService::class.java).setAction(ACTION_SILENCE).putExtra(ReminderReceiver.EXTRA_ID, id),
                )
            }
        }
    }
}
