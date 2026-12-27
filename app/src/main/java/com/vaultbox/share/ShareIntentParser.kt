package com.vaultbox.share

import android.content.Intent
import com.vaultbox.domain.url.ParsedLink
import com.vaultbox.domain.url.UrlNormalizer

data class ShareDraft(
    val links: List<ParsedLink>,
    val suggestedTitle: String,
    val suggestedNote: String,
)

object ShareIntentParser {

    private const val TITLE_MAX_LENGTH = 120

    fun parse(intent: Intent?): ShareDraft? {
        if (intent == null || intent.action != Intent.ACTION_SEND) return null
        if (intent.type?.startsWith("text/") != true) return null

        val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty().trim()

        val rawUrls = UrlNormalizer.extractUrls(text)
        val links = rawUrls
            .mapNotNull { UrlNormalizer.normalize(it) }
            .distinctBy { it.normalizedUrl }

        val textWithoutUrls = rawUrls
            .fold(text) { acc, url -> acc.replace(url, " ") }
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")

        val title = subject.ifEmpty { textWithoutUrls.take(TITLE_MAX_LENGTH) }
        val note = if (subject.isNotEmpty() || textWithoutUrls.length > TITLE_MAX_LENGTH) {
            textWithoutUrls
        } else {
            ""
        }

        return ShareDraft(links = links, suggestedTitle = title, suggestedNote = note)
    }
}
