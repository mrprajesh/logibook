package app.logibook.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.NoiseSuppressor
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
    suspend fun record(
        maxMs: Long,
        stopOnSilenceMs: Long,
        startTimeoutMs: Long,
        gain: Float = 1f,
        suppressNoise: Boolean = false,
        onLevel: (Float) -> Unit,
    ): FloatArray =
        withContext(Dispatchers.IO) {
            stopRequested = false
            val minBuf = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            // With noise suppression the phone's voice-call path (with its own noise filtering) is used.
            val source = if (suppressNoise) MediaRecorder.AudioSource.VOICE_COMMUNICATION else MediaRecorder.AudioSource.VOICE_RECOGNITION
            val rec = AudioRecord(
                source, RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, RATE / 5 * 2),
            )
            val out = FloatArrayBuilder(RATE * 10)
            val chunk = ShortArray(RATE / 10) // 100 ms
            var heardSpeech = false
            var silentMs = 0L
            val suppressor = if (suppressNoise && NoiseSuppressor.isAvailable()) {
                runCatching { NoiseSuppressor.create(rec.audioSessionId)?.apply { enabled = true } }.getOrNull()
            } else null
            val frame = FloatArray(chunk.size)
            try {
                rec.startRecording()
                while (coroutineContext.isActive && !stopRequested && out.size < maxMs * RATE / 1000) {
                    val n = rec.read(chunk, 0, chunk.size)
                    if (n <= 0) continue
                    var sum = 0.0
                    for (i in 0 until n) {
                        val f = (chunk[i] / 32768f * gain).coerceIn(-1f, 1f)
                        frame[i] = f
                        sum += f * f
                    }
                    val rms = sqrt(sum / n).toFloat()
                    // Noise gate: quiet frames between words become silence, so whisper doesn't
                    // turn background hiss into words.
                    val gated = suppressNoise && rms < NOISE_GATE_RMS
                    for (i in 0 until n) out.add(if (gated) 0f else frame[i])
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
                suppressor?.release()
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
        private const val NOISE_GATE_RMS = 0.008f
    }
}
