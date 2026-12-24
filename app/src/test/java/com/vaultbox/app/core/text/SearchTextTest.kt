package com.vaultbox.app.core.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTextTest {

    @Test
    fun normalizesCaseAndYo() {
        assertEquals("ежик", SearchText.normalize("Ёжик"))
        assertEquals("еще один тест", SearchText.normalize("ЕЩЁ Один ТЕСТ"))
    }

    @Test
    fun buildsFtsQueryWithPrefixes() {
        assertEquals("\"идея\"* AND \"для\"* AND \"часов\"*", SearchText.toFtsQuery("Идея для часов"))
    }

    @Test
    fun stripsPunctuationInFtsQuery() {
        assertEquals("\"vault\"* AND \"box\"*", SearchText.toFtsQuery("vault, box!"))
    }

    @Test
    fun blankQueryGivesEmptyFts() {
        assertEquals("", SearchText.toFtsQuery("   !!!  "))
    }

    @Test
    fun titleFromLongTextIsTruncated() {
        val text = "Очень длинный текст заметки, который точно не поместится в заголовок целиком"
        val title = SearchText.titleFromText(text, 30)
        assertTrue(title.length <= 31)
        assertTrue(title.endsWith("…"))
    }

    @Test
    fun titleFromShortTextIsUnchanged() {
        assertEquals("Короткая заметка", SearchText.titleFromText("  Короткая   заметка  "))
    }
}
