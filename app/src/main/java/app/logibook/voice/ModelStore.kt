package app.logibook.voice

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

/**
 * Whisper models live in the app's private internal storage (files/models). Only LogiBook can
 * create or write there; files arrive by import from the phone, never over the network.
 */
class ModelStore(private val context: Context) {

    data class Model(val file: File) {
        val name: String get() = file.name.removePrefix("ggml-").removeSuffix(".bin")
        val sizeMb: Long get() = file.length() / (1024 * 1024)
    }

    /** Official whisper.cpp English models; downloaded by the browser, never by LogiBook. */
    data class CatalogModel(val id: String, val sizeMb: Int, val note: String) {
        val fileName: String get() = "ggml-$id.bin"
        val url: String get() = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/$fileName"
    }

    val catalog = listOf(
        CatalogModel("tiny.en", 75, "fastest, more mistakes"),
        CatalogModel("base.en", 142, "recommended"),
        CatalogModel("small.en", 466, "most accurate, slower"),
    )

    fun isInstalled(c: CatalogModel): Boolean = File(dir, c.fileName).exists()

    private val prefs = context.getSharedPreferences("voice", Context.MODE_PRIVATE)

    val dir: File get() = File(context.filesDir, "models").apply { mkdirs() }

    fun list(): List<Model> = dir.listFiles { f -> f.isFile && f.name.endsWith(".bin") }
        .orEmpty().sortedBy { it.length() }.map(::Model)

    /** The chosen model, or the only/first installed one. */
    fun active(): Model? {
        val all = list()
        return all.firstOrNull { it.file.name == prefs.getString(KEY_ACTIVE, null) } ?: all.firstOrNull()
    }

    /** Skip Android speech and always transcribe on the phone with whisper. */
    var whisperOnly: Boolean
        get() = prefs.getBoolean(KEY_WHISPER_ONLY, false)
        set(v) = prefs.edit().putBoolean(KEY_WHISPER_ONLY, v).apply()

    fun setActive(model: Model) = prefs.edit().putString(KEY_ACTIVE, model.file.name).apply()

    fun delete(model: Model) {
        model.file.delete()
        if (prefs.getString(KEY_ACTIVE, null) == model.file.name) prefs.edit().remove(KEY_ACTIVE).apply()
    }

    /** Copies a picked file in. Rejects anything that isn't a ggml whisper model. */
    fun import(uri: Uri): Result<Model> = runCatching {
        check(dir.canWrite()) { "Can't write to the model folder" }
        val name = displayName(uri)?.takeIf { it.endsWith(".bin") }
            ?: error("Pick a whisper model file (ggml-*.bin)")
        val target = File(dir, name)
        val tmp = File(dir, "$name.part")
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Can't open that file" }
            tmp.outputStream().use { input.copyTo(it, bufferSize = 1 shl 20) }
        }
        if (!hasGgmlMagic(tmp)) {
            tmp.delete()
            error("That file isn't a whisper ggml model")
        }
        tmp.renameTo(target)
        Model(target)
    }

    private fun displayName(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    private fun hasGgmlMagic(f: File): Boolean = f.inputStream().use { s ->
        val b = ByteArray(4)
        s.read(b) == 4 && String(b, Charsets.US_ASCII) == "lmgg"
    }

    private companion object {
        const val KEY_ACTIVE = "active_model"
        const val KEY_WHISPER_ONLY = "whisper_only"
    }
}
