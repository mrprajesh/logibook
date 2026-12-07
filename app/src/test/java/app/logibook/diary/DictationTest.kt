package app.logibook.diary

import org.junit.Assert.assertEquals
import org.junit.Test

class DictationTest {

    @Test
    fun insertsBetweenSentencesAtCursor() {
        val text = "First sentence. Third sentence."
        val at = text.indexOf("Third")
        val r = Dictation.insert(text, at, at, "Second sentence.")
        assertEquals("First sentence. Second sentence. Third sentence.", r.text)
        assertEquals("First sentence. Second sentence.".length, r.cursor)
    }

    @Test
    fun appendsAtEndWithSpace() {
        assertEquals(Dictation.Result("Hello world", 11), Dictation.insert("Hello", 5, 5, "world"))
    }

    @Test
    fun replacesSelection() {
        assertEquals("Call amma today", Dictation.insert("Call ravi today", 5, 9, "amma").text)
    }

    @Test
    fun noExtraSpaceBeforePunctuation() {
        assertEquals("Buy milk.", Dictation.insert("Buy.", 3, 3, "milk").text)
    }

    @Test
    fun emptyTextJustTakesTheWords() {
        assertEquals(Dictation.Result("Hi there", 8), Dictation.insert("", 0, 0, " Hi there "))
    }
}
