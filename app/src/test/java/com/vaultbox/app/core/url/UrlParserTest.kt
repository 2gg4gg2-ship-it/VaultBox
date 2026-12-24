package com.vaultbox.app.core.url

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlParserTest {

    @Test
    fun extractsSingleUrlFromShareText() {
        val text = "Смотри, какая идея! https://youtu.be/dQw4w9WgXcQ?si=abc123"
        val links = UrlParser.extractUrls(text)
        assertEquals(1, links.size)
        assertEquals("https://youtu.be/dQw4w9WgXcQ?si=abc123", links.first())
    }

    @Test
    fun extractsMultipleUrlsInOrder() {
        val text = "https://www.tiktok.com/@user/video/123 и https://example.com/page"
        val links = UrlParser.extractUrls(text)
        assertEquals(2, links.size)
        assertEquals("https://www.tiktok.com/@user/video/123", links[0])
        assertEquals("https://example.com/page", links[1])
    }

    @Test
    fun stripsTrailingPunctuation() {
        assertEquals(listOf("https://example.com/a"), UrlParser.extractUrls("Ссылка: https://example.com/a."))
    }

    @Test
    fun removesUrlsFromShareText() {
        val text = "Отличный ролик про Compose https://youtu.be/abc123"
        assertEquals("Отличный ролик про Compose", UrlParser.stripUrls(text))
    }

    @Test
    fun detectsYoutubeSources() {
        assertEquals(SourceType.YOUTUBE, UrlParser.detectSource("https://youtube.com/watch?v=abc"))
        assertEquals(SourceType.YOUTUBE, UrlParser.detectSource("https://m.youtube.com/watch?v=abc"))
        assertEquals(SourceType.YOUTUBE, UrlParser.detectSource("https://music.youtube.com/watch?v=abc"))
        assertEquals(SourceType.YOUTUBE, UrlParser.detectSource("https://youtu.be/abc"))
    }

    @Test
    fun detectsTikTokInstagramTelegramTwitterReddit() {
        assertEquals(SourceType.TIKTOK, UrlParser.detectSource("https://vm.tiktok.com/ZMabc/"))
        assertEquals(SourceType.TIKTOK, UrlParser.detectSource("https://www.tiktok.com/@u/video/1"))
        assertEquals(SourceType.INSTAGRAM, UrlParser.detectSource("https://www.instagram.com/reel/abc/"))
        assertEquals(SourceType.TELEGRAM, UrlParser.detectSource("https://t.me/channel/123"))
        assertEquals(SourceType.TWITTER_X, UrlParser.detectSource("https://x.com/user/status/1"))
        assertEquals(SourceType.TWITTER_X, UrlParser.detectSource("https://twitter.com/user/status/1"))
        assertEquals(SourceType.REDDIT, UrlParser.detectSource("https://www.reddit.com/r/android/comments/1/"))
        assertEquals(SourceType.REDDIT, UrlParser.detectSource("https://redd.it/abc"))
        assertEquals(SourceType.WEB, UrlParser.detectSource("https://habr.com/ru/articles/1/"))
    }

    @Test
    fun normalizesYoutubeWatchLinks() {
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            UrlParser.normalize("https://m.youtube.com/watch?v=dQw4w9WgXcQ&feature=share&si=xyz")
        )
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=42s",
            UrlParser.normalize("https://youtu.be/dQw4w9WgXcQ?t=42&si=abc")
        )
        assertEquals(
            "https://www.youtube.com/watch?v=abc123",
            UrlParser.normalize("https://www.youtube.com/shorts/abc123/")
        )
        assertEquals(
            "https://www.youtube.com/watch?v=abc123",
            UrlParser.normalize("https://www.youtube.com/embed/abc123")
        )
    }

    @Test
    fun removesTrackingParameters() {
        assertEquals(
            "https://example.com/page",
            UrlParser.normalize("https://www.example.com/page/?utm_source=tg&utm_medium=share&fbclid=1&id=7")
                .replace("?id=7", "")
        )
        assertEquals(
            "https://example.com/page?id=7",
            UrlParser.normalize("https://www.example.com/page/?utm_source=tg&id=7&igshid=abc")
        )
    }

    @Test
    fun lowercasesHostAndDropsTrailingSlash() {
        assertEquals("https://habr.com/ru/articles", UrlParser.normalize("https://HABR.com/ru/articles/"))
    }

    @Test
    fun handlesCyrillicAndEmojiInPath() {
        val url = "https://example.com/путь/идея-🔥"
        val links = UrlParser.extractUrls("Идея: $url")
        assertEquals(1, links.size)
        assertTrue(links.first().startsWith("https://example.com/"))
    }

    @Test
    fun trimsBracketsAndQuotes() {
        assertEquals("https://example.com/x", UrlParser.extractUrls("(https://example.com/x)")[0])
        assertEquals("https://example.com/x", UrlParser.extractUrls("«https://example.com/x»")[0])
    }

    @Test
    fun extractsYoutubeId() {
        assertEquals("dQw4w9WgXcQ", UrlParser.youtubeId("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals("abc", UrlParser.youtubeId("https://www.youtube.com/live/abc"))
        assertEquals(null, UrlParser.youtubeId("https://example.com"))
    }

    @Test
    fun blankTextGivesNoLinks() {
        assertTrue(UrlParser.extractUrls("   ").isEmpty())
        assertTrue(UrlParser.extractUrls("просто текст без ссылок").isEmpty())
    }
}
