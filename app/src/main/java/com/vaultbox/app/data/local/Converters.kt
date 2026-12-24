package com.vaultbox.app.data.local

import androidx.room.TypeConverter
import com.vaultbox.app.domain.model.IdeaStatus
import com.vaultbox.app.domain.model.PreviewStatus
import com.vaultbox.app.domain.model.AttachmentType

class Converters {
    @TypeConverter fun statusToString(value: IdeaStatus): String = value.name
    @TypeConverter fun stringToStatus(value: String): IdeaStatus =
        runCatching { IdeaStatus.valueOf(value) }.getOrDefault(IdeaStatus.NEW)

    @TypeConverter fun previewToString(value: PreviewStatus): String = value.name
    @TypeConverter fun stringToPreview(value: String): PreviewStatus =
        runCatching { PreviewStatus.valueOf(value) }.getOrDefault(PreviewStatus.PENDING)

    @TypeConverter fun attachmentToString(value: AttachmentType): String = value.name
    @TypeConverter fun stringToAttachment(value: String): AttachmentType =
        runCatching { AttachmentType.valueOf(value) }.getOrDefault(AttachmentType.FILE)
}
