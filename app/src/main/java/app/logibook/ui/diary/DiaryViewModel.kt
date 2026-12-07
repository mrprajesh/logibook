package app.logibook.ui.diary

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.logibook.LogiBookApp
import app.logibook.data.DiaryEntryEntity
import app.logibook.diary.DiaryText
import app.logibook.voice.VoiceInput
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A note plus the derived fields search needs. */
data class Note(
    val entity: DiaryEntryEntity,
    val userLabels: List<String>,
    val autoLabels: List<String>,
    val keywords: List<String>,
    val urls: List<String>,
) {
    val id get() = entity.id
}

class DiaryViewModel(app: Application) : AndroidViewModel(app) {

    private val logi = app as LogiBookApp
    private val dao = logi.database.diaryDao()
    val voice = VoiceInput(app, viewModelScope, logi.whisper, logi.models, logi.voiceSettings)

    val notes: StateFlow<List<Note>> = dao.observeAll().map { list ->
        list.map { e ->
            Note(
                entity = e,
                userLabels = DiaryText.splitLabels(e.userLabels),
                autoLabels = DiaryText.splitLabels(e.autoLabels),
                keywords = DiaryText.keywords(e.text),
                urls = Regex("""https?://\S+""").findAll(e.text).map { it.value }.toList(),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(rawText: String, title: String) {
        val p = DiaryText.parse(rawText)
        if (p.text.isBlank()) return
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            dao.insert(
                DiaryEntryEntity(
                    createdAt = now, updatedAt = null,
                    title = title.trim().ifEmpty { p.title }, text = p.text,
                    userLabels = DiaryText.joinLabels(p.userLabels), autoLabels = DiaryText.joinLabels(p.autoLabels),
                )
            )
        }
    }

    fun update(note: Note, rawText: String, title: String) {
        val p = DiaryText.parse(rawText)
        if (p.text.isBlank()) return
        viewModelScope.launch {
            dao.update(
                note.entity.copy(
                    updatedAt = System.currentTimeMillis(),
                    title = title.trim().ifEmpty { p.title }, text = p.text,
                    userLabels = DiaryText.joinLabels(p.userLabels), autoLabels = DiaryText.joinLabels(p.autoLabels),
                )
            )
        }
    }

    override fun onCleared() = voice.release()

    fun delete(note: Note) {
        viewModelScope.launch { dao.delete(note.entity) }
    }

    /**
     * Dictation result handling. Saying "save note" at the end saves straight away.
     * Returns the new draft text and whether the save command was spoken.
     */
    fun applyDictation(draft: String, heard: String): Pair<String, Boolean> {
        val save = Regex("""[\s,.]*\bsave (?:the )?(?:note|entry)[\s.!]*$""", RegexOption.IGNORE_CASE)
        val wantsSave = save.containsMatchIn(heard)
        val clean = heard.replace(save, "").trim()
        val joined = listOf(draft.trimEnd(), clean).filter { it.isNotEmpty() }.joinToString(" ")
        return joined to wantsSave
    }
}
