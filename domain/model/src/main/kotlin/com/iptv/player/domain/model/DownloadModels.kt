package com.iptv.player.domain.model

enum class DownloadEligibilityStatus {
    ELIGIBLE,
    NOT_ON_DEMAND,
    PROVIDER_RESTRICTED,
    DRM_UNSUPPORTED,
    FORMAT_UNSUPPORTED,
    PERMISSION_UNKNOWN,
    INSUFFICIENT_STORAGE,
    NETWORK_POLICY_BLOCKED,
}

data class DownloadPolicyResult(
    val status: DownloadEligibilityStatus,
    val reason: String,
) {
    val isEligible: Boolean get() = status == DownloadEligibilityStatus.ELIGIBLE
}

enum class DownloadMediaType {
    MOVIE,
    EPISODE,
}

enum class DownloadPathType {
    MEDIA3_ADAPTIVE,
    PROGRESSIVE_FILE,
}

enum class DownloadState {
    QUEUED,
    WAITING_FOR_WIFI,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    REMOVED,
}

data class DownloadItem(
    val id: String,
    val contentId: String,
    val playlistId: String,
    val title: String,
    val mediaType: DownloadMediaType,
    val downloadType: DownloadPathType,
    val state: DownloadState,
    val bytesDownloaded: Long,
    val totalBytes: Long?,
    val localReference: String?,
    val createdAtUtcMs: Long,
    val updatedAtUtcMs: Long,
    val failureCode: String? = null,
) {
    val progressFraction: Float?
        get() = totalBytes?.takeIf { it > 0L }?.let { total ->
            (bytesDownloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
}

data class OfflineMediaReference(
    val downloadId: String,
    val media3DownloadId: String?,
    val localFileUri: String?,
    val durationMs: Long?,
    val mimeType: String?,
    val completedAtUtcMs: Long,
)
