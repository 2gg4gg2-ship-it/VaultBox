package com.vaultbox.domain.model

enum class SourceType { YOUTUBE, TIKTOK, INSTAGRAM, TELEGRAM, TWITTER_X, REDDIT, WEB, IMAGE, TEXT, OTHER }

enum class IdeaStatus { NEW, IN_PROGRESS, DONE, REJECTED }

enum class PreviewStatus { PENDING, OK, FAILED }

enum class AttachmentType { IMAGE, VIDEO, AUDIO_NOTE, FILE }

object SystemIds {
    const val INBOX_PROJECT_ID = 1L
    const val INBOX_UID = "inbox"
    const val INBOX_NAME = "__inbox__"
}
