package app.logibook.voice

import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads the active model lazily (on first use) and keeps it in memory. All native calls run on a
 * single background thread because a whisper context is not thread-safe.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WhisperEngine(private val models: ModelStore) {

    private val thread: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)
    private var ctx = 0L
    private var loadedPath: String? = null

    val loadedModelName: String? get() = loadedPath?.substringAfterLast('/')?.removePrefix("ggml-")?.removeSuffix(".bin")

    /** Returns null with no model installed; throws if the model can't be loaded. */
    suspend fun transcribe(audio: FloatArray, prompt: String? = null): String? = withContext(thread) {
        val model = models.active() ?: return@withContext null
        if (loadedPath != model.file.absolutePath) {
            unloadLocked()
            ctx = WhisperLib.initContext(model.file.absolutePath)
            check(ctx != 0L) { "Couldn't load ${model.name}" }
            loadedPath = model.file.absolutePath
        }
        val start = System.currentTimeMillis()
        val text = WhisperLib.transcribe(ctx, audio, THREADS, prompt)?.trim().orEmpty()
        Log.i(TAG, "${audio.size / AudioRecorder.RATE}s audio -> ${System.currentTimeMillis() - start} ms")
        cleanup(text)
    }

    suspend fun unload() = withContext(thread) { unloadLocked() }

    private fun unloadLocked() {
        if (ctx != 0L) WhisperLib.freeContext(ctx)
        ctx = 0L
        loadedPath = null
    }

    /** Whisper marks silence/noise with tokens like [BLANK_AUDIO] or (music); drop them. */
    private fun cleanup(text: String): String =
        text.replace(Regex("""\[[^\]]*]|\([^)]*\)"""), " ").replace(Regex("""\s+"""), " ").trim()

    private companion object {
        const val TAG = "WhisperEngine"
        val THREADS = Runtime.getRuntime().availableProcessors().coerceIn(2, 6)
    }
}
