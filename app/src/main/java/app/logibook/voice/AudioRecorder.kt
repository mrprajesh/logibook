package app.logibook.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.sqrt

/** Records 16 kHz mono audio in memory for whisper. Nothing is written to disk. */
class AudioRecorder {

    @Volatile private var stopRequested = false

    fun requestStop() {
        stopRequested = true
    }

    /**
     * Records until [requestStop], [maxMs], [stopOnSilenceMs] of silence after speech, or
     * [startTimeoutMs] with no speech at all. [onLevel] gets a 0..1 loudness for the mic animation.
     */
    @SuppressLint("MissingPermission") // Callers check RECORD_AUDIO first.
    suspend fun record(maxMs: Long, stopOnSilenceMs: Long, startTimeoutMs: Long, onLevel: (Float) -> Unit): FloatArray =
        withContext(Dispatchers.IO) {
            stopRequested = false
            val minBuf = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val rec = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, RATE / 5 * 2),
            )
            val out = FloatArrayBuilder(RATE * 10)
            val chunk = ShortArray(RATE / 10) // 100 ms
            var heardSpeech = false
            var silentMs = 0L
            try {
                rec.startRecording()
                while (coroutineContext.isActive && !stopRequested && out.size < maxMs * RATE / 1000) {
                    val n = rec.read(chunk, 0, chunk.size)
                    if (n <= 0) continue
                    var sum = 0.0
                    for (i in 0 until n) {
                        val f = chunk[i] / 32768f
                        out.add(f)
                        sum += f * f
                    }
                    val rms = sqrt(sum / n).toFloat()
                    onLevel((rms * 12).coerceIn(0f, 1f))
                    if (rms > SPEECH_RMS) {
                        heardSpeech = true
                        silentMs = 0
                    } else if (heardSpeech) {
                        silentMs += n * 1000L / RATE
                    }
                    if (stopOnSilenceMs > 0 && heardSpeech && silentMs >= stopOnSilenceMs) break
                    if (!heardSpeech && out.size >= startTimeoutMs * RATE / 1000) break
                }
            } finally {
                rec.stop()
                rec.release()
                onLevel(0f)
            }
            out.toArray()
        }

    private class FloatArrayBuilder(initial: Int) {
        private var data = FloatArray(initial)
        var size = 0
            private set

        fun add(v: Float) {
            if (size == data.size) data = data.copyOf(data.size * 2)
            data[size++] = v
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }

    companion object {
        const val RATE = 16_000
        private const val SPEECH_RMS = 0.02f
    }
}
