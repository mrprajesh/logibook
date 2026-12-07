package app.logibook.diary

/** Inserting dictated words into text at the cursor, the way typing would. */
object Dictation {

    data class Result(val text: String, val cursor: Int)

    /**
     * Puts [spoken] in place of the selection [start]..[end] (a plain cursor when they're equal),
     * adding a space on either side where words would otherwise run together, and returns where the
     * cursor goes: straight after the inserted words.
     */
    fun insert(text: String, start: Int, end: Int, spoken: String): Result {
        val words = spoken.trim()
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)
        if (words.isEmpty()) return Result(text, e)
        val before = text.substring(0, s)
        val after = text.substring(e)
        val lead = if (before.isNotEmpty() && !before.last().isWhitespace()) " " else ""
        val trail = if (after.isNotEmpty() && !after.first().isWhitespace() && after.first() !in ".,!?;:") " " else ""
        val inserted = lead + words
        return Result(before + inserted + trail + after, before.length + inserted.length)
    }
}
