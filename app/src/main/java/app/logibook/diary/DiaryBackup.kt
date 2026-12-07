package app.logibook.diary

import app.logibook.data.DiaryEntryEntity
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * Backups in the Voice Diary web app's format, so they move both ways between the two apps:
 * `{"app":"voice-diary","version":1,"exported":"…","notes":[{id, created, updated?, title, text,
 * userLabels, autoLabels, keywords, urls}]}`. Restore also accepts a bare array of notes and text
 * wrapped in the emailed "BEGIN/END VOICE DIARY BACKUP" lines.
 */
object DiaryBackup {

    /** Backup id of a note: the web app's id if it came from there, else one derived from ours. */
    fun backupId(e: DiaryEntryEntity): String = e.extId ?: "lb-${e.id}"

    fun export(entries: List<DiaryEntryEntity>, now: Instant = Instant.now()): String {
        val notes = JSONArray()
        entries.forEach { e ->
            notes.put(
                JSONObject()
                    .put("id", backupId(e))
                    .put("created", e.createdAt)
                    .apply { e.updatedAt?.let { put("updated", it) } }
                    .put("title", e.title)
                    .put("text", e.text)
                    .put("userLabels", JSONArray(DiaryText.splitLabels(e.userLabels)))
                    .put("autoLabels", JSONArray(DiaryText.splitLabels(e.autoLabels)))
                    .put("keywords", JSONArray(DiaryText.keywords(e.text)))
                    .put("urls", JSONArray(Regex("""https?://\S+""").findAll(e.text).map { it.value }.toList()))
            )
        }
        return JSONObject()
            .put("app", "voice-diary")
            .put("version", 1)
            .put("exported", now.toString())
            .put("notes", notes)
            .toString()
    }

    /** A note read from a backup, before it is matched against what's already on the phone. */
    data class Incoming(val id: String, val entry: DiaryEntryEntity)

    /** Parses backup text. Throws [IllegalArgumentException] if it isn't a Voice Diary backup. */
    fun parse(raw: String, now: Long = System.currentTimeMillis()): List<Incoming> {
        var text = raw.trim()
        Regex("""BEGIN VOICE DIARY BACKUP -+\s*([\s\S]*?)\s*-+\s*END VOICE DIARY BACKUP""").find(text)?.let {
            text = it.groupValues[1]
        }
        val array = runCatching {
            if (text.startsWith("[")) JSONArray(text) else JSONObject(text).getJSONArray("notes")
        }.getOrElse { throw IllegalArgumentException("That doesn't look like a Voice Diary backup") }

        return (0 until array.length()).mapNotNull { i ->
            val n = array.optJSONObject(i) ?: return@mapNotNull null
            val id = n.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            if (!n.has("text") || n.isNull("text")) return@mapNotNull null
            val body = n.optString("text")
            fun labels(key: String) = n.optJSONArray(key)?.let { a ->
                (0 until a.length()).map { DiaryText.norm(a.optString(it)) }.filter { it.isNotEmpty() }.distinct()
            }.orEmpty()
            Incoming(
                id,
                DiaryEntryEntity(
                    createdAt = n.optLong("created", now),
                    updatedAt = if (n.has("updated") && !n.isNull("updated")) n.optLong("updated") else null,
                    title = n.optString("title").ifBlank { DiaryText.makeTitle(body) },
                    text = body,
                    userLabels = DiaryText.joinLabels(labels("userLabels")),
                    autoLabels = DiaryText.joinLabels(labels("autoLabels")),
                    extId = id,
                ),
            )
        }
    }
}
