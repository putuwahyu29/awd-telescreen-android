package com.awd.telescreen.data

enum class ChatKind { SAVED, CHANNEL, GROUP, PRIVATE, OTHER }

data class ChatItem(
    val id: Long,
    val title: String,
    val kind: ChatKind,
    val order: Long,
    val isPinned: Boolean,
    val unreadCount: Int,
    val lastMessageDate: Int,
    val photoFileId: Int?,
    val miniThumbnail: ByteArray?,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ChatItem) return false
        return id == other.id && title == other.title && kind == other.kind &&
            order == other.order && isPinned == other.isPinned &&
            unreadCount == other.unreadCount && lastMessageDate == other.lastMessageDate &&
            photoFileId == other.photoFileId && isFavorite == other.isFavorite &&
            isHidden == other.isHidden
    }

    override fun hashCode(): Int = 31 * id.hashCode() + title.hashCode()
}

/** Kualitas alternatif dari Telegram (alternativeVideos) untuk mode hemat data. */
data class QualityOption(
    val fileId: Int,
    val width: Int,
    val height: Int,
    val sizeBytes: Long
)

data class VideoItem(
    val chatId: Long,
    val messageId: Long,
    val chatTitle: String,
    val title: String,
    val caption: String,
    val fileName: String,
    val mimeType: String,
    val durationSeconds: Int,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val dateEpochSeconds: Int,
    val fileId: Int,
    val thumbnailFileId: Int?,
    val miniThumbnail: ByteArray?,
    val supportsStreaming: Boolean,
    val isDocument: Boolean,
    val alternatives: List<QualityOption> = emptyList()
) {
    val key: String get() = "$chatId:$messageId"

    /** File yang dipakai memutar: kualitas terendah bila hemat data & ada alternatif lebih kecil. */
    fun playbackFile(dataSaver: Boolean): QualityOption {
        if (!dataSaver || alternatives.isEmpty()) {
            return QualityOption(fileId, width, height, sizeBytes)
        }
        val smaller = alternatives.filter { it.height in 1 until maxOf(height, 1) }
            .minByOrNull { it.height }
        return smaller ?: QualityOption(fileId, width, height, sizeBytes)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VideoItem) return false
        return chatId == other.chatId && messageId == other.messageId && fileId == other.fileId &&
            title == other.title && sizeBytes == other.sizeBytes
    }

    override fun hashCode(): Int = 31 * chatId.hashCode() + messageId.hashCode()
}

data class PhotoItem(
    val chatId: Long,
    val messageId: Long,
    val chatTitle: String,
    val caption: String,
    val dateEpochSeconds: Int,
    val fileId: Int,
    val thumbnailFileId: Int?,
    val miniThumbnail: ByteArray?,
    val width: Int,
    val height: Int,
    val sizeBytes: Long
) {
    val key: String get() = "$chatId:$messageId"
    override fun equals(other: Any?): Boolean =
        other is PhotoItem && chatId == other.chatId && messageId == other.messageId
    override fun hashCode(): Int = 31 * chatId.hashCode() + messageId.hashCode()
}

data class AudioItem(
    val chatId: Long,
    val messageId: Long,
    val chatTitle: String,
    val title: String,
    val performer: String,
    val durationSeconds: Int,
    val dateEpochSeconds: Int,
    val fileId: Int,
    val sizeBytes: Long,
    val mimeType: String,
    val thumbnailFileId: Int?,
    val miniThumbnail: ByteArray?
) {
    val key: String get() = "$chatId:$messageId"
    override fun equals(other: Any?): Boolean =
        other is AudioItem && chatId == other.chatId && messageId == other.messageId
    override fun hashCode(): Int = 31 * chatId.hashCode() + messageId.hashCode()
}

data class WatchProgress(
    val chatId: Long,
    val messageId: Long,
    val chatTitle: String,
    val title: String,
    val fileId: Int,
    val durationSeconds: Int,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val fileName: String,
    val supportsStreaming: Boolean,
    val isDocument: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long
) {
    val key: String get() = "$chatId:$messageId"
    val fraction: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    fun toVideoItem(): VideoItem = VideoItem(
        chatId = chatId, messageId = messageId, chatTitle = chatTitle, title = title,
        caption = "", fileName = fileName, mimeType = mimeType,
        durationSeconds = durationSeconds, width = width, height = height,
        sizeBytes = sizeBytes, dateEpochSeconds = 0, fileId = fileId,
        thumbnailFileId = null, miniThumbnail = null,
        supportsStreaming = supportsStreaming, isDocument = isDocument
    )

    companion object {
        fun from(video: VideoItem, positionMs: Long, durationMs: Long): WatchProgress =
            WatchProgress(
                chatId = video.chatId, messageId = video.messageId, chatTitle = video.chatTitle,
                title = video.title, fileId = video.fileId,
                durationSeconds = video.durationSeconds, sizeBytes = video.sizeBytes,
                width = video.width, height = video.height, mimeType = video.mimeType,
                fileName = video.fileName, supportsStreaming = video.supportsStreaming,
                isDocument = video.isDocument, positionMs = positionMs,
                durationMs = durationMs, updatedAtMs = System.currentTimeMillis()
            )
    }
}

data class AccountInfo(
    val userId: Long,
    val firstName: String,
    val lastName: String,
    val username: String,
    val phoneNumber: String
) {
    val displayName: String
        get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")
            .ifBlank { username.ifBlank { "Telegram" } }
}

enum class DownloadStatus { QUEUED, DOWNLOADING, DONE, FAILED, CANCELLED }

data class DownloadEntry(
    val video: VideoItem,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val downloadedBytes: Long = 0,
    val localPath: String = ""
) {
    val key: String get() = video.key
    val percent: Int
        get() = if (video.sizeBytes > 0)
            ((downloadedBytes.coerceIn(0, video.sizeBytes) * 100) / video.sizeBytes).toInt()
        else if (status == DownloadStatus.DONE) 100 else 0
}

data class ProxyInfo(
    val id: Int,
    val server: String,
    val port: Int,
    val typeLabel: String,
    val isEnabled: Boolean
)

data class SessionInfo(
    val id: Long,
    val isCurrent: Boolean,
    val appName: String,
    val deviceModel: String,
    val platform: String,
    val location: String,
    val lastActiveDate: Int
)

/** Preferensi pemutar per video (kecepatan + trek). */
data class PlayerPrefs(
    val speed: Float = 1f,
    val audioLanguage: String = "",
    val subtitleLanguage: String = "",
    val subtitlesOff: Boolean = false
)
