package com.iptv.player.domain.repository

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
import kotlinx.coroutines.flow.Flow

interface PlaylistRepository {
    fun observePlaylists(): Flow<List<Playlist>>
    suspend fun getPlaylist(playlistId: String): Playlist?
    suspend fun upsertPlaylist(playlist: Playlist)
    suspend fun updateStatus(playlistId: String, status: PlaylistStatus, refreshedAtUtcMs: Long?)
    suspend fun updateVodDownloadAuthorization(playlistId: String, authorized: Boolean)
    suspend fun deletePlaylist(playlistId: String)
}

interface CatalogueRepository {
    fun observeCategories(playlistId: String, type: ContentType): Flow<List<Category>>
    fun observeChannels(playlistId: String, categoryId: String? = null): Flow<List<Channel>>
    fun observeMovies(playlistId: String, categoryId: String? = null): Flow<List<Movie>>
    fun observeSeries(playlistId: String, categoryId: String? = null): Flow<List<Series>>
    fun observeEpisodes(seriesId: String): Flow<List<Episode>>
    suspend fun replacePlaylistCatalogue(
        playlistId: String,
        categories: List<Category>,
        channels: List<Channel>,
        movies: List<Movie>,
        series: List<Series>,
        episodes: List<Episode>,
    )
    suspend fun searchChannels(query: String): List<Channel>
    suspend fun searchMovies(query: String): List<Movie>
    suspend fun searchSeries(query: String): List<Series>
}

interface EpgRepository {
    fun observeProgramsForChannel(channelId: String, fromUtcMs: Long, toUtcMs: Long): Flow<List<EpgProgram>>
    suspend fun replaceEpgData(channels: List<EpgChannel>, programs: List<EpgProgram>)
    suspend fun purgeProgramsBefore(cutoffUtcMs: Long)
}

interface UserActivityRepository {
    fun observeFavorites(playlistId: String? = null): Flow<List<Favorite>>
    suspend fun toggleFavorite(favorite: Favorite)
    fun observeWatchProgress(contentId: String): Flow<WatchProgress?>
    suspend fun saveWatchProgress(progress: WatchProgress)
    fun observeHistory(limit: Int = 50): Flow<List<PlaybackHistory>>
    suspend fun recordHistory(entry: PlaybackHistory)
    suspend fun clearHistory()
}

interface DownloadRepository {
    fun observeDownloads(): Flow<List<DownloadItem>>
    suspend fun getDownload(downloadId: String): DownloadItem?
    suspend fun upsertDownload(item: DownloadItem)
    suspend fun updateDownloadState(
        downloadId: String,
        state: DownloadState,
        bytesDownloaded: Long,
        totalBytes: Long?,
        failureCode: String?,
    )
    suspend fun deleteDownload(downloadId: String)
}
