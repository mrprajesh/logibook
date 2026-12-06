package app.logibook.reminders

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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Plays the alarm sound while one or more reminders ring, at the reminder volume from Settings,
 * and restores the phone's alarm volume when the last one is stopped or snoozed.
 */
class AlarmSoundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val main = Handler(Looper.getMainLooper())
    private val ringing = linkedSetOf<Long>()
    private var player: MediaPlayer? = null
    private var previousVolume: Int? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getLongExtra(ReminderReceiver.EXTRA_ID, -1) ?: -1
        when (intent?.action) {
            ACTION_RING -> ring(id)
            ACTION_SILENCE -> silence(id)
            else -> if (ringing.isEmpty()) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun ring(id: Long) {
        scope.launch {
            val reminder = (application as LogiBookApp).reminders.get(id) ?: return@launch stopIfIdle()
            val notification = AlarmNotifications.build(this@AlarmSoundService, reminder)
            if (ringing.isEmpty()) {
                ServiceCompat.startForeground(
                    this@AlarmSoundService, id.toInt(), notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                getSystemService(android.app.NotificationManager::class.java).notify(id.toInt(), notification)
            }
            ringing += id
            startSound()
            // Don't ring forever if nobody is around. Token = id so a snoozed re-ring gets a fresh timer.
            main.removeCallbacksAndMessages(id)
            main.postDelayed({ silence(id) }, id, MAX_RING_MS)
        }
    }

    private fun startSound() {
        if (player != null) return
        if (previousVolume == null) previousVolume = AlarmVolume.apply(this)
        player = runCatching { AlarmVolume.newPlayer(this).also { it.start() } }
            .onFailure { Log.w(TAG, "Can't play alarm sound", it) }
            .getOrNull()
    }

    private fun silence(id: Long) {
        main.removeCallbacksAndMessages(id)
        ringing -= id
        AlarmNotifications.dismiss(this, id)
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
        main.removeCallbacksAndMessages(null)
        player?.release()
        previousVolume?.let { AlarmVolume.restore(this, it) }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AlarmSoundService"
        private const val ACTION_RING = "app.logibook.action.RING"
        private const val ACTION_SILENCE = "app.logibook.action.SILENCE"
        private const val MAX_RING_MS = 10 * 60_000L

        fun ring(context: Context, id: Long) = ContextCompat.startForegroundService(
            context, Intent(context, AlarmSoundService::class.java).setAction(ACTION_RING).putExtra(ReminderReceiver.EXTRA_ID, id),
        )

        /** Safe to call when nothing is ringing. */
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
