package app.logibook.reminders

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import kotlin.math.roundToInt

/**
 * Reminder volume, as a percentage of the phone's alarm stream. While a reminder rings the alarm
 * stream is set to this level and put back afterwards.
 */
object AlarmVolume {
    private const val PREFS = "alarm"
    private const val KEY_PERCENT = "volume_percent"
    const val DEFAULT_PERCENT = 80

    fun percent(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_PERCENT, DEFAULT_PERCENT)

    fun setPercent(context: Context, value: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_PERCENT, value.coerceIn(0, 100)).apply()
    }

    /** Sets the alarm stream to [percent] and returns the previous index so it can be restored. */
    fun apply(context: Context, percent: Int = percent(context)): Int {
        val am = context.getSystemService(AudioManager::class.java)
        val previous = am.getStreamVolume(AudioManager.STREAM_ALARM)
        val min = am.getStreamMinVolume(AudioManager.STREAM_ALARM)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        val index = (min + (max - min) * percent / 100f).roundToInt().coerceIn(min, max)
        runCatching { am.setStreamVolume(AudioManager.STREAM_ALARM, index, 0) }
        return previous
    }

    fun restore(context: Context, previousIndex: Int) {
        runCatching {
            context.getSystemService(AudioManager::class.java).setStreamVolume(AudioManager.STREAM_ALARM, previousIndex, 0)
        }
    }

    /** The phone's default alarm sound (Osmium unless changed), looping on the alarm stream. */
    fun newPlayer(context: Context): MediaPlayer = MediaPlayer().apply {
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        val uri = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        setDataSource(context, uri)
        isLooping = true
        prepare()
    }
}
