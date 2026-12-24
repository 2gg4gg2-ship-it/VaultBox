package com.vaultbox.app.data.local.db

import androidx.room.TypeConverter
import com.vaultbox.app.core.url.SourceType
import com.vaultbox.app.data.local.entity.AttachmentType
import com.vaultbox.app.data.local.entity.IdeaStatus
import com.vaultbox.app.data.local.entity.PreviewStatus

class Converters {
    @TypeConverter fun fromSourceType(value: SourceType): String = value.name
    @TypeConverter fun toSourceType(value: String): SourceType = runCatching { SourceType.valueOf(value) }.getOrDefault(SourceType.OTHER)
    @TypeConverter fun fromIdeaStatus(value: IdeaStatus): String = value.name
    @TypeConverter fun toIdeaStatus(value: String): IdeaStatus = runCatching { IdeaStatus.valueOf(value) }.getOrDefault(IdeaStatus.NEW)
    @TypeConverter fun fromPreviewStatus(value: PreviewStatus): String = value.name
    @TypeConverter fun toPreviewStatus(value: String): PreviewStatus = runCatching { PreviewStatus.valueOf(value) }.getOrDefault(PreviewStatus.PENDING)
    @TypeConverter fun fromAttachmentType(value: AttachmentType): String = value.name
    @TypeConverter fun toAttachmentType(value: String): AttachmentType = runCatching { AttachmentType.valueOf(value) }.getOrDefault(AttachmentType.FILE)
}
