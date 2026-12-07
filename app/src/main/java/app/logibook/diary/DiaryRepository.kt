package app.logibook.diary

import android.content.Context
import app.logibook.data.DiaryDao
import app.logibook.data.DiaryEntryEntity

/** Label management and backup/restore for the Voice Diary. */
class DiaryRepository(context: Context, private val dao: DiaryDao) {

    private val prefs = context.getSharedPreferences("diary", Context.MODE_PRIVATE)

    data class LabelInfo(val name: String, val mine: Int, val auto: Int, val custom: Boolean) {
        val total get() = mine + auto
        val isMine get() = mine > 0 || custom
    }

    /** Labels you added in Settings, before any note uses them. */
    var customLabels: Set<String>
        get() = prefs.getStringSet(KEY_CUSTOM, emptySet()).orEmpty()
        private set(v) = prefs.edit().putStringSet(KEY_CUSTOM, v).apply()

    /** Every label with its counts, most used first (same order as the web app). */
    fun labels(entries: List<DiaryEntryEntity>, custom: Set<String> = customLabels): List<LabelInfo> {
        val mine = HashMap<String, Int>()
        val auto = HashMap<String, Int>()
        entries.forEach { e ->
            DiaryText.splitLabels(e.userLabels).forEach { mine.merge(it, 1, Int::plus) }
            DiaryText.splitLabels(e.autoLabels).forEach { auto.merge(it, 1, Int::plus) }
        }
        return (mine.keys + auto.keys + custom).map { LabelInfo(it, mine[it] ?: 0, auto[it] ?: 0, it in custom) }
            .sortedWith(compareByDescending<LabelInfo> { it.total }.thenBy { it.name })
    }

    /** Returns an error message, or null on success. */
    suspend fun addLabel(raw: String): String? {
        val name = DiaryText.norm(raw)
        if (name.isEmpty()) return "Type a label first"
        if (labels(dao.getAll()).any { it.name == name }) return "That label already exists"
        customLabels = customLabels + name
        return null
    }

    /** Renames a label on every note. Returns an error message, or null on success. */
    suspend fun renameLabel(from: String, raw: String): String? {
        val to = DiaryText.norm(raw)
        if (to.isEmpty()) return "Label needs a name"
        if (to == from) return null
        val all = dao.getAll()
        if (labels(all).any { it.name == to }) return "That label already exists"
        fun fix(stored: String) = DiaryText.joinLabels(DiaryText.splitLabels(stored).map { if (it == from) to else it }.distinct())
        dao.updateAll(all.filter { from in DiaryText.splitLabels(it.userLabels) || from in DiaryText.splitLabels(it.autoLabels) }
            .map { it.copy(userLabels = fix(it.userLabels), autoLabels = fix(it.autoLabels)) })
        if (from in customLabels) customLabels = customLabels - from + to
        return null
    }

    /** Removes a label from all notes; the notes themselves stay. */
    suspend fun deleteLabel(name: String) {
        fun strip(stored: String) = DiaryText.joinLabels(DiaryText.splitLabels(stored).filter { it != name })
        dao.updateAll(dao.getAll().filter { name in DiaryText.splitLabels(it.userLabels) || name in DiaryText.splitLabels(it.autoLabels) }
            .map { it.copy(userLabels = strip(it.userLabels), autoLabels = strip(it.autoLabels)) })
        customLabels = customLabels - name
    }

    /** Exports every note and marks them as synced now. */
    suspend fun exportJson(): String {
        val now = java.time.Instant.now()
        val all = dao.getAll()
        val json = DiaryBackup.export(all, now)
        dao.updateAll(all.map { it.copy(syncedAt = now.toEpochMilli()) })
        return json
    }

    data class RestoreResult(val added: Int, val replaced: Int)

    /** Adds notes that aren't on the phone yet; with [overwrite], also replaces matching ones. */
    suspend fun restore(raw: String, overwrite: Boolean): RestoreResult {
        val incoming = DiaryBackup.parse(raw)
        val existing = dao.getAll().associateBy { DiaryBackup.backupId(it) }
        val toAdd = ArrayList<DiaryEntryEntity>()
        val toReplace = ArrayList<DiaryEntryEntity>()
        incoming.distinctBy { it.id }.forEach { (id, entry) ->
            val current = existing[id]
            when {
                current == null -> toAdd += entry
                overwrite -> toReplace += entry.copy(id = current.id, extId = current.extId ?: entry.extId)
            }
        }
        if (toAdd.isNotEmpty()) dao.insertAll(toAdd)
        if (toReplace.isNotEmpty()) dao.updateAll(toReplace)
        return RestoreResult(toAdd.size, toReplace.size)
    }

    private companion object {
        const val KEY_CUSTOM = "custom_labels"
    }
}
