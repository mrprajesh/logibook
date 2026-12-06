package app.logibook.diary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiaryTextTest {

    @Test
    fun hashtagsAndSpokenLabelsBecomeUserLabels() {
        val p = DiaryText.parse("Met the team about the shader review #work label urgent")
        assertEquals(listOf("work", "urgent"), p.userLabels)
        assertTrue("#work" !in p.text && "label urgent" !in p.text)
    }

    @Test
    fun rulesPickAutoLabels() {
        val p = DiaryText.parse("Need to call amma and pay the electricity bill")
        assertEquals(listOf("todo", "family", "money"), p.autoLabels)
    }

    @Test
    fun youtubeLinkIsVideoNotLink() {
        val p = DiaryText.parse("Watched https://youtube.com/watch?v=x about kernels")
        assertTrue("video" in p.autoLabels)
        assertTrue("link" !in p.autoLabels)
        assertEquals(listOf("https://youtube.com/watch?v=x"), p.urls)
    }

    @Test
    fun titleUsesRepeatedWordsInOrder() {
        assertEquals(
            "Garden tomatoes watering look",
            DiaryText.makeTitle("Garden tomatoes need watering. The garden tomatoes look great, watering daily."),
        )
        assertEquals("Untitled note", DiaryText.makeTitle("   "))
    }

    @Test
    fun scoreRanksUserLabelsAboveText() {
        val terms = DiaryText.queryTerms("work")
        val labelled = DiaryText.score(terms, "Day", "fine", listOf("work"), emptyList(), emptyList(), 0)
        val inText = DiaryText.score(terms, "Day", "went to work", emptyList(), emptyList(), emptyList(), 0)
        assertTrue(labelled > inText)
        assertEquals(0.0, DiaryText.score(terms, "Day", "nothing", emptyList(), emptyList(), emptyList(), 0), 0.0)
    }
}
