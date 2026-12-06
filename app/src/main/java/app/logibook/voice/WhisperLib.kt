package app.logibook.voice

/** Native whisper.cpp, built from app/src/main/cpp. */
internal object WhisperLib {
    init {
        System.loadLibrary("logiwhisper")
    }

    external fun initContext(modelPath: String): Long
    external fun freeContext(ptr: Long)
    external fun transcribe(ptr: Long, audio: FloatArray, threads: Int, prompt: String?): String?
    external fun systemInfo(): String
}
