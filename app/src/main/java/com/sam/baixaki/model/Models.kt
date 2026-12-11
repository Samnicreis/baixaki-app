package com.sam.baixaki.model

enum class MediaKind {
    SINGLE_VIDEO,
    PLAYLIST_COLLECTION
}

data class QualityOption(
    val id: String,
    val label: String,
    val subtitle: String,
    val height: Int?,
    val isAudioOnly: Boolean = false
)

data class TrackSpec(
    val title: String,
    val artist: String,
    val durationSec: Int = 0,
    val directVideoUrl: String? = null,
    val coverUrl: String? = null,
    val spotifyUri: String? = null
)

data class AnalyzedMedia(
    val originalUrl: String,
    val kind: MediaKind,
    val sourceName: String,
    val title: String,
    val author: String,
    val durationSec: Int = 0,
    val thumbnailUrl: String? = null,
    val qualities: List<QualityOption> = emptyList(),
    val tracks: List<TrackSpec> = emptyList(),
    val relatedPlaylistUrl: String? = null
)

enum class DownloadStatus {
    QUEUED,
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELED
}

data class DownloadTaskItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val formatBadge: String,
    val progress: Float = 0f,
    val statusText: String = "Na fila...",
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val savedUriString: String? = null,
    val savedDisplayPath: String? = null,
    val mimeType: String = "*/*",
    val createdAt: Long = System.currentTimeMillis(),
    val sourceUrl: String? = null,
    val retryHeight: Int? = null,
    val retryAudioOnly: Boolean = false,
    val retryIsPlaylist: Boolean = false,
    val retryAsZip: Boolean = false
)
