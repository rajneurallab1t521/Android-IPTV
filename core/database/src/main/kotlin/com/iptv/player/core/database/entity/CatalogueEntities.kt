package com.iptv.player.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val sourceType: String,
    val credentialReferenceId: String,
    val createdAtUtcMs: Long,
    val updatedAtUtcMs: Long,
    val lastRefreshAtUtcMs: Long?,
    val status: String,
    val sortOrder: Int,
    val isDefault: Boolean,
    val allowVodDownloads: Boolean = false,
)

@Entity(
    tableName = "categories",
    indices = [Index("playlistId"), Index(value = ["playlistId", "type"])],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val playlistId: String,
    val type: String,
    val name: String,
    val sortOrder: Int,
)

@Entity(
    tableName = "channels",
    indices = [Index("playlistId"), Index("groupId"), Index("name")],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ChannelEntity(
    @PrimaryKey val id: String,
    val playlistId: String,
    val providerId: String?,
    val name: String,
    val streamUrlReference: String,
    val logoUrl: String?,
    val groupId: String?,
    val tvgId: String?,
    val channelNumber: Int?,
)

@Entity(
    tableName = "movies",
    indices = [Index("playlistId"), Index("categoryId"), Index("name")],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class MovieEntity(
    @PrimaryKey val id: String,
    val playlistId: String,
    val providerId: String?,
    val name: String,
    val streamUrlReference: String,
    val posterUrl: String?,
    val categoryId: String?,
    val plot: String?,
    val releaseYear: Int?,
    val genre: String?,
    val durationMinutes: Int?,
    val downloadEligibilityStatus: String,
    val downloadEligibilityReason: String,
)

@Entity(
    tableName = "series",
    indices = [Index("playlistId"), Index("categoryId"), Index("name")],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SeriesEntity(
    @PrimaryKey val id: String,
    val playlistId: String,
    val providerId: String?,
    val name: String,
    val posterUrl: String?,
    val categoryId: String?,
    val plot: String?,
    val releaseYear: Int?,
    val genre: String?,
)

@Entity(
    tableName = "episodes",
    indices = [Index("playlistId"), Index("seriesId")],
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class EpisodeEntity(
    @PrimaryKey val id: String,
    val seriesId: String,
    val playlistId: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val streamUrlReference: String,
    val posterUrl: String?,
    val durationMinutes: Int?,
    val downloadEligibilityStatus: String,
    val downloadEligibilityReason: String,
)
