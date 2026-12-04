package com.iptv.player.domain.model

data class EpgChannel(
    val id: String,
    val displayName: String,
    val iconUrl: String?,
)

data class EpgProgram(
    val id: String,
    val channelId: String,
    val startUtcMs: Long,
    val endUtcMs: Long,
    val title: String,
    val description: String?,
)

data class Favorite(
    val id: String,
    val contentType: ContentType,
    val contentId: String,
    val playlistId: String,
    val createdAtUtcMs: Long,
)

data class WatchProgress(
    val contentId: String,
    val contentType: ContentType,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtUtcMs: Long,
)

enum class PlaybackResult {
    COMPLETED,
    STOPPED,
    FAILED,
}

data class PlaybackHistory(
    val id: String,
    val contentId: String,
    val contentType: ContentType,
    val startedAtUtcMs: Long,
    val endedAtUtcMs: Long?,
    val result: PlaybackResult,
)
