package com.vaultbox.app.core.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchTextTest {

    @Test
    fun `normalizes case and yo`() {
        assertEquals("ежик в тумане", SearchText.normalize("Ёжик в тумане"))
        assertEquals("идея для кайремы", SearchText.normalize("ИДЕЯ   для  КАЙРЕМЫ"))
    }

    @Test
    fun `builds prefix fts query`() {
        assertEquals("\"ежик\"* \"туман\"*", SearchText.toFtsQuery("Ёжик туман"))
    }

    @Test
    fun `returns null for blank query`() {
        assertNull(SearchText.toFtsQuery("   "))
        assertNull(SearchText.toFtsQuery(null))
    }
}
