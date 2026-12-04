package com.iptv.player.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "epg_channels")
data class EpgChannelEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val iconUrl: String?,
)

@Entity(
    tableName = "epg_programs",
    indices = [Index(value = ["channelId", "startUtcMs", "endUtcMs"])],
)
data class EpgProgramEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val startUtcMs: Long,
    val endUtcMs: Long,
    val title: String,
    val description: String?,
)

@Entity(
    tableName = "favorites",
    indices = [Index("playlistId"), Index(value = ["contentType", "contentId"], unique = true)],
)
data class FavoriteEntity(
    @PrimaryKey val id: String,
    val contentType: String,
    val contentId: String,
    val playlistId: String,
    val createdAtUtcMs: Long,
)

@Entity(tableName = "watch_progress")
data class WatchProgressEntity(
    @PrimaryKey val contentId: String,
    val contentType: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtUtcMs: Long,
)

@Entity(
    tableName = "playback_history",
    indices = [Index("startedAtUtcMs")],
)
data class PlaybackHistoryEntity(
    @PrimaryKey val id: String,
    val contentId: String,
    val contentType: String,
    val startedAtUtcMs: Long,
    val endedAtUtcMs: Long?,
    val result: String,
)

@Entity(
    tableName = "download_items",
    indices = [Index("playlistId"), Index("state"), Index("contentId")],
)
data class DownloadItemEntity(
    @PrimaryKey val id: String,
    val contentId: String,
    val playlistId: String,
    val title: String,
    val mediaType: String,
    val downloadType: String,
    val state: String,
    val bytesDownloaded: Long,
    val totalBytes: Long?,
    val localReference: String?,
    val createdAtUtcMs: Long,
    val updatedAtUtcMs: Long,
    val failureCode: String?,
)
