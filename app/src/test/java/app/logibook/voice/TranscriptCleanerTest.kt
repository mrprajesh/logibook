package app.logibook.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class TranscriptCleanerTest {
    private val fillers = VoiceSettings.DEFAULT_FILLERS
    private fun clean(s: String, dict: Map<String, String> = emptyMap()) = TranscriptCleaner.clean(s, fillers, dict)

    @Test
    fun dropsLeadingFillerAndRecapitalises() {
        assertEquals("I need to buy milk.", clean("Um, I need to buy milk."))
    }

    @Test
    fun dropsDrawnOutAndMidSentenceFillers() {
        assertEquals("Call amma about the bill.", clean("Ummm call amma, uh, about the bill."))
    }

    @Test
    fun keepsWordsThatOnlyContainFillers() {
        assertEquals("Hummus and umbrella, huge help.", clean("Hummus and umbrella, huge help."))
    }

    @Test
    fun appliesDictionaryCaseInsensitive() {
        assertEquals("Remind Amma about LogiBook.", clean("Remind ama about log a book.", mapOf("ama" to "Amma", "log a book" to "LogiBook")))
    }

    @Test
    fun dictionaryMatchesWholeWordsOnly() {
        assertEquals("Amazing.", clean("Amazing.", mapOf("ama" to "Amma")))
    }

    @Test
    fun customFillersWork() {
        assertEquals("It works.", TranscriptCleaner.clean("Like, it works.", listOf("like"), emptyMap()))
    }

    @Test
    fun onlyFillersLeavesNothing() {
        assertEquals("", clean("Hmm. Uh."))
    }
}
