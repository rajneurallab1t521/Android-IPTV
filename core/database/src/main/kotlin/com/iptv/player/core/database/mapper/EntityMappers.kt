package com.iptv.player.core.database.mapper

import com.iptv.player.core.database.entity.CategoryEntity
import com.iptv.player.core.database.entity.ChannelEntity
import com.iptv.player.core.database.entity.DownloadItemEntity
import com.iptv.player.core.database.entity.EpgChannelEntity
import com.iptv.player.core.database.entity.EpgProgramEntity
import com.iptv.player.core.database.entity.EpisodeEntity
import com.iptv.player.core.database.entity.FavoriteEntity
import com.iptv.player.core.database.entity.MovieEntity
import com.iptv.player.core.database.entity.PlaybackHistoryEntity
import com.iptv.player.core.database.entity.PlaylistEntity
import com.iptv.player.core.database.entity.SeriesEntity
import com.iptv.player.core.database.entity.WatchProgressEntity
import com.iptv.player.domain.model.Category
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ContentType
import com.iptv.player.domain.model.DownloadEligibilityStatus
import com.iptv.player.domain.model.DownloadItem
import com.iptv.player.domain.model.DownloadMediaType
import com.iptv.player.domain.model.DownloadPathType
import com.iptv.player.domain.model.DownloadPolicyResult
import com.iptv.player.domain.model.DownloadState
import com.iptv.player.domain.model.EpgChannel
import com.iptv.player.domain.model.EpgProgram
import com.iptv.player.domain.model.Episode
import com.iptv.player.domain.model.Favorite
import com.iptv.player.domain.model.Movie
import com.iptv.player.domain.model.PlaybackHistory
import com.iptv.player.domain.model.PlaybackResult
import com.iptv.player.domain.model.Playlist
import com.iptv.player.domain.model.PlaylistCredentialReference
import com.iptv.player.domain.model.PlaylistSourceType
import com.iptv.player.domain.model.PlaylistStatus
import com.iptv.player.domain.model.Series
import com.iptv.player.domain.model.WatchProgress

fun PlaylistEntity.toDomain(): Playlist = Playlist(
    id = id,
    displayName = displayName,
    sourceType = PlaylistSourceType.valueOf(sourceType),
    credentialReference = PlaylistCredentialReference(credentialReferenceId),
    createdAtUtcMs = createdAtUtcMs,
    updatedAtUtcMs = updatedAtUtcMs,
    lastRefreshAtUtcMs = lastRefreshAtUtcMs,
    status = PlaylistStatus.valueOf(status),
    sortOrder = sortOrder,
    isDefault = isDefault,
    allowVodDownloads = allowVodDownloads,
)

fun Playlist.toEntity(): PlaylistEntity = PlaylistEntity(
    id = id,
    displayName = displayName,
    sourceType = sourceType.name,
    credentialReferenceId = credentialReference.referenceId,
    createdAtUtcMs = createdAtUtcMs,
    updatedAtUtcMs = updatedAtUtcMs,
    lastRefreshAtUtcMs = lastRefreshAtUtcMs,
    status = status.name,
    sortOrder = sortOrder,
    isDefault = isDefault,
    allowVodDownloads = allowVodDownloads,
)

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    playlistId = playlistId,
    type = ContentType.valueOf(type),
    name = name,
    sortOrder = sortOrder,
)

fun Category.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    playlistId = playlistId,
    type = type.name,
    name = name,
    sortOrder = sortOrder,
)

fun ChannelEntity.toDomain(): Channel = Channel(
    id = id,
    playlistId = playlistId,
    providerId = providerId,
    name = name,
    streamUrlReference = streamUrlReference,
    logoUrl = logoUrl,
    groupId = groupId,
    tvgId = tvgId,
    channelNumber = channelNumber,
)

fun Channel.toEntity(): ChannelEntity = ChannelEntity(
    id = id,
    playlistId = playlistId,
    providerId = providerId,
    name = name,
    streamUrlReference = streamUrlReference,
    logoUrl = logoUrl,
    groupId = groupId,
    tvgId = tvgId,
    channelNumber = channelNumber,
)

fun MovieEntity.toDomain(): Movie = Movie(
    id = id,
    playlistId = playlistId,
    providerId = providerId,
    name = name,
    streamUrlReference = streamUrlReference,
    posterUrl = posterUrl,
    categoryId = categoryId,
    plot = plot,
    releaseYear = releaseYear,
    genre = genre,
    durationMinutes = durationMinutes,
    downloadEligibility = DownloadPolicyResult(
        status = DownloadEligibilityStatus.valueOf(downloadEligibilityStatus),
        reason = downloadEligibilityReason,
    ),
)

fun Movie.toEntity(): MovieEntity = MovieEntity(
    id = id,
    playlistId = playlistId,
    providerId = providerId,
    name = name,
    streamUrlReference = streamUrlReference,
    posterUrl = posterUrl,
    categoryId = categoryId,
    plot = plot,
    releaseYear = releaseYear,
    genre = genre,
    durationMinutes = durationMinutes,
    downloadEligibilityStatus = downloadEligibility.status.name,
    downloadEligibilityReason = downloadEligibility.reason,
)

fun SeriesEntity.toDomain(): Series = Series(
    id = id,
    playlistId = playlistId,
    providerId = providerId,
    name = name,
    posterUrl = posterUrl,
    categoryId = categoryId,
    plot = plot,
    releaseYear = releaseYear,
    genre = genre,
)

fun Series.toEntity(): SeriesEntity = SeriesEntity(
    id = id,
    playlistId = playlistId,
    providerId = providerId,
    name = name,
    posterUrl = posterUrl,
    categoryId = categoryId,
    plot = plot,
    releaseYear = releaseYear,
    genre = genre,
)

fun EpisodeEntity.toDomain(): Episode = Episode(
    id = id,
    seriesId = seriesId,
    playlistId = playlistId,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    title = title,
    streamUrlReference = streamUrlReference,
    posterUrl = posterUrl,
    durationMinutes = durationMinutes,
    downloadEligibility = DownloadPolicyResult(
        status = DownloadEligibilityStatus.valueOf(downloadEligibilityStatus),
        reason = downloadEligibilityReason,
    ),
)

fun Episode.toEntity(): EpisodeEntity = EpisodeEntity(
    id = id,
    seriesId = seriesId,
    playlistId = playlistId,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    title = title,
    streamUrlReference = streamUrlReference,
    posterUrl = posterUrl,
    durationMinutes = durationMinutes,
    downloadEligibilityStatus = downloadEligibility.status.name,
    downloadEligibilityReason = downloadEligibility.reason,
)

fun EpgChannel.toEntity(): EpgChannelEntity = EpgChannelEntity(id, displayName, iconUrl)
fun EpgProgramEntity.toDomain(): EpgProgram = EpgProgram(id, channelId, startUtcMs, endUtcMs, title, description)
fun EpgProgram.toEntity(): EpgProgramEntity = EpgProgramEntity(id, channelId, startUtcMs, endUtcMs, title, description)

fun FavoriteEntity.toDomain(): Favorite = Favorite(id, ContentType.valueOf(contentType), contentId, playlistId, createdAtUtcMs)
fun Favorite.toEntity(): FavoriteEntity = FavoriteEntity(id, contentType.name, contentId, playlistId, createdAtUtcMs)

fun WatchProgressEntity.toDomain(): WatchProgress = WatchProgress(contentId, ContentType.valueOf(contentType), positionMs, durationMs, updatedAtUtcMs)
fun WatchProgress.toEntity(): WatchProgressEntity = WatchProgressEntity(contentId, contentType.name, positionMs, durationMs, updatedAtUtcMs)

fun PlaybackHistoryEntity.toDomain(): PlaybackHistory = PlaybackHistory(id, contentId, ContentType.valueOf(contentType), startedAtUtcMs, endedAtUtcMs, PlaybackResult.valueOf(result))
fun PlaybackHistory.toEntity(): PlaybackHistoryEntity = PlaybackHistoryEntity(id, contentId, contentType.name, startedAtUtcMs, endedAtUtcMs, result.name)

fun DownloadItemEntity.toDomain(): DownloadItem = DownloadItem(
    id = id,
    contentId = contentId,
    playlistId = playlistId,
    title = title,
    mediaType = DownloadMediaType.valueOf(mediaType),
    downloadType = DownloadPathType.valueOf(downloadType),
    state = DownloadState.valueOf(state),
    bytesDownloaded = bytesDownloaded,
    totalBytes = totalBytes,
    localReference = localReference,
    createdAtUtcMs = createdAtUtcMs,
    updatedAtUtcMs = updatedAtUtcMs,
    failureCode = failureCode,
)

fun DownloadItem.toEntity(): DownloadItemEntity = DownloadItemEntity(
    id = id,
    contentId = contentId,
    playlistId = playlistId,
    title = title,
    mediaType = mediaType.name,
    downloadType = downloadType.name,
    state = state.name,
    bytesDownloaded = bytesDownloaded,
    totalBytes = totalBytes,
    localReference = localReference,
    createdAtUtcMs = createdAtUtcMs,
    updatedAtUtcMs = updatedAtUtcMs,
    failureCode = failureCode,
)
