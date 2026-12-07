package app.logibook.diary

import app.logibook.data.DiaryEntryEntity
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class DiaryBackupTest {

    private val note = DiaryEntryEntity(
        id = 7, createdAt = 1_700_000_000_000, updatedAt = null,
        title = "Shader review", text = "Shader review with team https://x.dev/a",
        userLabels = "work", autoLabels = "link review",
    )

    @Test
    fun exportMatchesWebFormat() {
        val json = JSONObject(DiaryBackup.export(listOf(note), Instant.parse("2026-12-07T00:00:00Z")))
        assertEquals("voice-diary", json.getString("app"))
        assertEquals(1, json.getInt("version"))
        val n = json.getJSONArray("notes").getJSONObject(0)
        assertEquals("lb-7", n.getString("id"))
        assertEquals(1_700_000_000_000, n.getLong("created"))
        assertEquals("work", n.getJSONArray("userLabels").getString(0))
        assertEquals("https://x.dev/a", n.getJSONArray("urls").getString(0))
        assertEquals(true, n.isNull("updated"))
        assertEquals(Instant.parse("2026-12-07T00:00:00Z").toEpochMilli(), n.getLong("synced"))
    }

    @Test
    fun roundTripKeepsContent() {
        val back = DiaryBackup.parse(DiaryBackup.export(listOf(note))).single()
        assertEquals("lb-7", back.id)
        assertEquals(note.text, back.entry.text)
        assertEquals(note.title, back.entry.title)
        assertEquals("work", back.entry.userLabels)
        assertEquals("link review", back.entry.autoLabels)
        assertNull(back.entry.updatedAt)
        assertEquals(true, back.entry.syncedAt != null)
    }

    @Test
    fun acceptsWebBackupWrappedInEmailLines() {
        val web = """{"app":"voice-diary","version":1,"notes":[{"id":"m3x9ab","created":1760000000000,"text":"Call Amma about the EMI","userLabels":["Family"],"autoLabels":["todo"]}]}"""
        val email = "Voice Diary backup\n\n----- BEGIN VOICE DIARY BACKUP -----\n$web\n----- END VOICE DIARY BACKUP -----\n"
        val n = DiaryBackup.parse(email).single()
        assertEquals("m3x9ab", n.id)
        assertEquals("m3x9ab", n.entry.extId)
        assertEquals("family", n.entry.userLabels)
        assertEquals("Call amma emi", n.entry.title)
    }

    @Test
    fun keepsAllThreeDates() {
        val n = DiaryBackup.parse("""[{"id":"a","text":"x","created":1,"updated":2,"synced":3}]""").single().entry
        assertEquals(1L, n.createdAt)
        assertEquals(2L, n.updatedAt)
        assertEquals(3L, n.syncedAt)
    }

    @Test
    fun skipsNotesWithoutIdOrText() {
        assertEquals(1, DiaryBackup.parse("""[{"id":"a","text":"ok"},{"text":"no id"},{"id":"b"}]""").size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonBackups() {
        DiaryBackup.parse("hello")
    }
}
