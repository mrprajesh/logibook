package app.logibook.voice

import android.content.Context
import org.json.JSONObject

/** Voice clean-up and microphone options from Settings → Voice, stored on the phone. */
class VoiceSettings(context: Context) {
    private val prefs = context.getSharedPreferences("voice", Context.MODE_PRIVATE)

    /** Words dropped from transcripts (both engines). */
    var fillers: List<String>
        get() = prefs.getString(KEY_FILLERS, null)?.split('\n')?.filter { it.isNotBlank() } ?: DEFAULT_FILLERS
        set(v) = prefs.edit().putString(KEY_FILLERS, v.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().joinToString("\n")).apply()

    /** Heard → should be, applied to every transcript (both engines); insertion order kept. */
    var dictionary: Map<String, String>
        get() = prefs.getString(KEY_DICT, null)?.let { raw ->
            val o = JSONObject(raw)
            o.keys().asSequence().associateWith { o.getString(it) }
        } ?: emptyMap()
        set(v) = prefs.edit().putString(KEY_DICT, JSONObject(v.filterKeys { it.isNotBlank() }).toString()).apply()

    /** Software gain for whisper recordings, 0.5–3.0. */
    var micGain: Float
        get() = prefs.getFloat(KEY_GAIN, 1f)
        set(v) = prefs.edit().putFloat(KEY_GAIN, v.coerceIn(0.5f, 3f)).apply()

    /** Android's noise suppressor plus a noise gate for whisper recordings. */
    var noiseSuppression: Boolean
        get() = prefs.getBoolean(KEY_NS, true)
        set(v) = prefs.edit().putBoolean(KEY_NS, v).apply()

    fun clean(text: String) = TranscriptCleaner.clean(text, fillers, dictionary)

    companion object {
        private const val KEY_FILLERS = "fillers"
        private const val KEY_DICT = "dictionary"
        private const val KEY_GAIN = "mic_gain"
        private const val KEY_NS = "noise_suppression"
        val DEFAULT_FILLERS = listOf("um", "umm", "uh", "uhh", "hmm", "hm", "huh", "er", "erm", "ah")
    }
}

/** Removes filler words and applies the personal dictionary to a transcript. */
object TranscriptCleaner {

    fun clean(text: String, fillers: List<String>, dictionary: Map<String, String>): String {
        var t = " $text "
        fillers.filter { it.isNotBlank() }.sortedByDescending { it.length }.forEach { f ->
            // "umm" also catches "ummm": the last letter may be drawn out.
            val word = Regex.escape(f.dropLast(1)) + Regex.escape(f.takeLast(1)) + "+"
            // Take a comma before ("amma, uh, about") or after it, but keep full stops.
            t = t.replace(Regex("""(?i)(?:,\s*)?(?<![\p{L}\p{N}'])$word(?![\p{L}\p{N}'])[,…]*"""), " ")
        }
        dictionary.entries.sortedByDescending { it.key.length }.forEach { (heard, should) ->
            t = t.replace(Regex("""(?i)(?<![\p{L}\p{N}])${Regex.escape(heard.trim())}(?![\p{L}\p{N}])"""), Regex.escapeReplacement(should))
        }
        t = t.replace(Regex("""\s+([,.!?;:])"""), "$1")      // no space before punctuation
            .replace(Regex("""([.!?])(?:\s*[.,])+"""), "$1") // ". ." left where a filler sentence was
            .replace(Regex("""([,;:])\s*([,.!?])"""), "$2")  // ", ." left behind by a removed filler
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trimStart(',', ';', ':', '.', ' ')
        // Sentences that started with a filler get their capital back.
        t = Regex("""(^|[.!?]\s+)(\p{Ll})""").replace(t) { it.groupValues[1] + it.groupValues[2].uppercase() }
        return t
    }
}
