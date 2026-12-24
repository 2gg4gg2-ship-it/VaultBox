package com.vaultbox.app.core.url

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlParserTest {

    @Test
    fun `extracts url from share text with title`() {
        val text = "Смотри что нашёл https://youtu.be/dQw4w9WgXcQ?si=abc123 Отличная идея!"
        assertEquals(listOf("https://youtu.be/dQw4w9WgXcQ?si=abc123"), UrlParser.extractUrls(text))
    }

    @Test
    fun `extracts multiple urls`() {
        val text = "https://www.tiktok.com/@user/video/123 https://example.com/a?utm_source=x"
        assertEquals(2, UrlParser.extractUrls(text).size)
    }

    @Test
    fun `ignores text without links`() {
        assertTrue(UrlParser.extractUrls("Просто заметка без ссылок").isEmpty())
    }

    @Test
    fun `strips trailing punctuation`() {
        assertEquals(listOf("https://example.com/page"), UrlParser.extractUrls("Ссылка: https://example.com/page."))
    }

    @Test
    fun `detects source types by domain`() {
        assertEquals(SourceType.YOUTUBE, UrlParser.detectSource("https://youtube.com/watch?v=abc"))
        assertEquals(SourceType.YOUTUBE, UrlParser.detectSource("https://m.youtube.com/watch?v=abc"))
        assertEquals(SourceType.YOUTUBE, UrlParser.detectSource("https://music.youtube.com/watch?v=abc"))
        assertEquals(SourceType.YOUTUBE, UrlParser.detectSource("https://youtu.be/abc"))
        assertEquals(SourceType.TIKTOK, UrlParser.detectSource("https://vm.tiktok.com/abc"))
        assertEquals(SourceType.TIKTOK, UrlParser.detectSource("https://www.tiktok.com/@u/video/1"))
        assertEquals(SourceType.INSTAGRAM, UrlParser.detectSource("https://instagram.com/p/abc"))
        assertEquals(SourceType.TELEGRAM, UrlParser.detectSource("https://t.me/channel/1"))
        assertEquals(SourceType.TWITTER_X, UrlParser.detectSource("https://x.com/user/status/1"))
        assertEquals(SourceType.TWITTER_X, UrlParser.detectSource("https://twitter.com/user/status/1"))
        assertEquals(SourceType.REDDIT, UrlParser.detectSource("https://redd.it/abc"))
        assertEquals(SourceType.REDDIT, UrlParser.detectSource("https://www.reddit.com/r/x/comments/1"))
        assertEquals(SourceType.WEB, UrlParser.detectSource("https://example.com"))
    }

    @Test
    fun `normalizes youtube links to canonical form`() {
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            UrlParser.normalize("https://youtu.be/dQw4w9WgXcQ?si=abc123")
        )
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            UrlParser.normalize("https://www.youtube.com/watch?v=dQw4w9WgXcQ&utm_source=share&feature=share")
        )
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=42",
            UrlParser.normalize("https://m.youtube.com/watch?v=dQw4w9WgXcQ&t=42&utm_medium=social")
        )
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            UrlParser.normalize("https://www.youtube.com/shorts/dQw4w9WgXcQ")
        )
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            UrlParser.normalize("https://music.youtube.com/watch?v=dQw4w9WgXcQ")
        )
    }

    @Test
    fun `removes tracking params and trailing slash`() {
        assertEquals(
            "https://example.com/page?id=7",
            UrlParser.normalize("https://Example.com/page/?id=7&utm_source=tiktok&fbclid=xyz")
        )
        assertEquals(
            "https://example.com",
            UrlParser.normalize("http://example.com/")
        )
    }

    @Test
    fun `lowercases domain but keeps path case`() {
        assertEquals(
            "https://example.com/SomePath",
            UrlParser.normalize("https://EXAMPLE.com/SomePath")
        )
    }

    @Test
    fun `keeps cyrillic and emoji in path`() {
        val normalized = UrlParser.normalize("https://example.com/идея/🔥")
        assertTrue(normalized.startsWith("https://example.com/"))
    }

    @Test
    fun `youtube id extraction works for all forms`() {
        assertEquals("dQw4w9WgXcQ", UrlParser.youtubeId("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", UrlParser.youtubeId("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
    }

    @Test
    fun `blocks local and private hosts`() {
        assertFalse(UrlParser.isSafeRemoteUrl("http://localhost:8080/a"))
        assertFalse(UrlParser.isSafeRemoteUrl("http://127.0.0.1/a"))
        assertFalse(UrlParser.isSafeRemoteUrl("http://192.168.1.1/a"))
        assertFalse(UrlParser.isSafeRemoteUrl("http://10.0.0.5/a"))
        assertFalse(UrlParser.isSafeRemoteUrl("http://172.16.0.1/a"))
        assertFalse(UrlParser.isSafeRemoteUrl("http://device.local/a"))
        assertTrue(UrlParser.isSafeRemoteUrl("https://www.youtube.com/watch?v=abc"))
    }

    @Test
    fun `handles malformed input without throwing`() {
        assertEquals("https://", UrlParser.normalize("https://"))
        UrlParser.normalize("ht!tp://%%%")
        UrlParser.detectSource("")
    }
}
