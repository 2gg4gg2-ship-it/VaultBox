package com.vaultbox.app.domain.model

enum class IdeaStatus { NEW, IN_PROGRESS, DONE, REJECTED }

enum class PreviewStatus { PENDING, OK, FAILED }

enum class AttachmentType { IMAGE, VIDEO, AUDIO_NOTE, FILE }

enum class SortOrder {
    NEWEST, OLDEST, PRIORITY, TITLE
}

enum class ThemeMode { SYSTEM, DARK, LIGHT, AMOLED }

enum class SaveBehavior { LAST_PROJECT, INBOX, ASK }

enum class AppLanguage { SYSTEM, RU, EN, UK }
