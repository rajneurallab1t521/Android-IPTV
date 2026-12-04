package com.iptv.player.core.database.repository

import com.iptv.player.core.database.dao.CatalogueDao
import com.iptv.player.core.database.dao.DownloadDao
import com.iptv.player.core.database.dao.EpgDao
import com.iptv.player.core.database.dao.PlaylistDao
import com.iptv.player.core.database.dao.UserActivityDao
import com.iptv.player.core.database.mapper.toDomain
import com.iptv.player.core.database.mapper.toEntity
import com.iptv.player.domain.model.Category
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ContentType
import com.iptv.player.domain.model.DownloadItem
import com.iptv.player.domain.model.DownloadState
import com.iptv.player.domain.model.EpgChannel
import com.iptv.player.domain.model.EpgProgram
import com.iptv.player.domain.model.Episode
import com.iptv.player.domain.model.Favorite
import com.iptv.player.domain.model.Movie
import com.iptv.player.domain.model.PlaybackHistory
import com.iptv.player.domain.model.Playlist
import com.iptv.player.domain.model.PlaylistStatus
import com.iptv.player.domain.model.Series
import com.iptv.player.domain.model.WatchProgress
import com.iptv.player.domain.repository.CatalogueRepository
import com.iptv.player.domain.repository.DownloadRepository
import com.iptv.player.domain.repository.EpgRepository
import com.iptv.player.domain.repository.PlaylistRepository
import com.iptv.player.domain.repository.UserActivityRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomPlaylistRepository @Inject constructor(
    private val playlistDao: PlaylistDao,
) : PlaylistRepository {
    override fun observePlaylists(): Flow<List<Playlist>> =
        playlistDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getPlaylist(playlistId: String): Playlist? =
        playlistDao.getById(playlistId)?.toDomain()

    override suspend fun upsertPlaylist(playlist: Playlist) =
        playlistDao.upsert(playlist.toEntity())

    override suspend fun updateStatus(playlistId: String, status: PlaylistStatus, refreshedAtUtcMs: Long?) =
        playlistDao.updateStatus(
            playlistId = playlistId,
            status = status.name,
            refreshedAtUtcMs = refreshedAtUtcMs,
            updatedAtUtcMs = System.currentTimeMillis(),
        )

    override suspend fun updateVodDownloadAuthorization(playlistId: String, authorized: Boolean) =
        playlistDao.updateVodDownloadAuthorization(
            playlistId = playlistId,
            authorized = authorized,
            updatedAtUtcMs = System.currentTimeMillis(),
        )

    override suspend fun deletePlaylist(playlistId: String) =
        playlistDao.deleteById(playlistId)
}

class RoomCatalogueRepository @Inject constructor(
    private val catalogueDao: CatalogueDao,
) : CatalogueRepository {
    override fun observeCategories(playlistId: String, type: ContentType): Flow<List<Category>> =
        catalogueDao.observeCategories(playlistId, type.name).map { list -> list.map { it.toDomain() } }

    override fun observeChannels(playlistId: String, categoryId: String?): Flow<List<Channel>> =
        catalogueDao.observeChannels(playlistId, categoryId).map { list -> list.map { it.toDomain() } }

    override fun observeMovies(playlistId: String, categoryId: String?): Flow<List<Movie>> =
        catalogueDao.observeMovies(playlistId, categoryId).map { list -> list.map { it.toDomain() } }

    override fun observeSeries(playlistId: String, categoryId: String?): Flow<List<Series>> =
        catalogueDao.observeSeries(playlistId, categoryId).map { list -> list.map { it.toDomain() } }

    override fun observeEpisodes(seriesId: String): Flow<List<Episode>> =
        catalogueDao.observeEpisodes(seriesId).map { list -> list.map { it.toDomain() } }

    override suspend fun replacePlaylistCatalogue(
        playlistId: String,
        categories: List<Category>,
        channels: List<Channel>,
        movies: List<Movie>,
        series: List<Series>,
        episodes: List<Episode>,
    ) {
        catalogueDao.replacePlaylistCatalogue(
            playlistId = playlistId,
            categories = categories.map { it.toEntity() },
            channels = channels.map { it.toEntity() },
            movies = movies.map { it.toEntity() },
            series = series.map { it.toEntity() },
            episodes = episodes.map { it.toEntity() },
        )
    }

    override suspend fun searchChannels(query: String): List<Channel> =
        catalogueDao.searchChannels(query).map { it.toDomain() }

    override suspend fun searchMovies(query: String): List<Movie> =
        catalogueDao.searchMovies(query).map { it.toDomain() }

    override suspend fun searchSeries(query: String): List<Series> =
        catalogueDao.searchSeries(query).map { it.toDomain() }
}

class RoomEpgRepository @Inject constructor(
    private val epgDao: EpgDao,
) : EpgRepository {
    override fun observeProgramsForChannel(channelId: String, fromUtcMs: Long, toUtcMs: Long): Flow<List<EpgProgram>> =
        epgDao.observePrograms(channelId, fromUtcMs, toUtcMs).map { list -> list.map { it.toDomain() } }

    override suspend fun replaceEpgData(channels: List<EpgChannel>, programs: List<EpgProgram>) =
        epgDao.replaceAll(channels.map { it.toEntity() }, programs.map { it.toEntity() })

    override suspend fun purgeProgramsBefore(cutoffUtcMs: Long) =
        epgDao.purgeProgramsBefore(cutoffUtcMs)
}

class RoomUserActivityRepository @Inject constructor(
    private val userActivityDao: UserActivityDao,
) : UserActivityRepository {
    override fun observeFavorites(playlistId: String?): Flow<List<Favorite>> =
        userActivityDao.observeFavorites(playlistId).map { list -> list.map { it.toDomain() } }

    override suspend fun toggleFavorite(favorite: Favorite) {
        val existing = userActivityDao.findFavorite(favorite.contentType.name, favorite.contentId)
        if (existing != null) {
            userActivityDao.deleteFavoriteById(existing.id)
        } else {
            userActivityDao.insertFavorite(favorite.toEntity())
        }
    }

    override fun observeWatchProgress(contentId: String): Flow<WatchProgress?> =
        userActivityDao.observeWatchProgress(contentId).map { it?.toDomain() }

    override suspend fun saveWatchProgress(progress: WatchProgress) =
        userActivityDao.upsertWatchProgress(progress.toEntity())

    override fun observeHistory(limit: Int): Flow<List<PlaybackHistory>> =
        userActivityDao.observeHistory(limit).map { list -> list.map { it.toDomain() } }

    override suspend fun recordHistory(entry: PlaybackHistory) =
        userActivityDao.insertHistory(entry.toEntity())

    override suspend fun clearHistory() =
        userActivityDao.clearHistory()
}

class RoomDownloadRepository @Inject constructor(
    private val downloadDao: DownloadDao,
) : DownloadRepository {
    override fun observeDownloads(): Flow<List<DownloadItem>> =
        downloadDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getDownload(downloadId: String): DownloadItem? =
        downloadDao.getById(downloadId)?.toDomain()

    override suspend fun upsertDownload(item: DownloadItem) =
        downloadDao.upsert(item.toEntity())

    override suspend fun updateDownloadState(
        downloadId: String,
        state: DownloadState,
        bytesDownloaded: Long,
        totalBytes: Long?,
        failureCode: String?,
    ) = downloadDao.updateState(
        downloadId = downloadId,
        state = state.name,
        bytesDownloaded = bytesDownloaded,
        totalBytes = totalBytes,
        failureCode = failureCode,
        updatedAtUtcMs = System.currentTimeMillis(),
    )

    override suspend fun deleteDownload(downloadId: String) =
        downloadDao.deleteById(downloadId)
}
