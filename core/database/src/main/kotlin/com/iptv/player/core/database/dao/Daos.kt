package com.iptv.player.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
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
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY sortOrder ASC, createdAtUtcMs ASC")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :playlistId")
    suspend fun getById(playlistId: String): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PlaylistEntity)

    @Query("UPDATE playlists SET status = :status, lastRefreshAtUtcMs = COALESCE(:refreshedAtUtcMs, lastRefreshAtUtcMs), updatedAtUtcMs = :updatedAtUtcMs WHERE id = :playlistId")
    suspend fun updateStatus(playlistId: String, status: String, refreshedAtUtcMs: Long?, updatedAtUtcMs: Long)

    @Query("UPDATE playlists SET allowVodDownloads = :authorized, updatedAtUtcMs = :updatedAtUtcMs WHERE id = :playlistId")
    suspend fun updateVodDownloadAuthorization(playlistId: String, authorized: Boolean, updatedAtUtcMs: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deleteById(playlistId: String)
}

@Dao
interface CatalogueDao {
    @Query("SELECT * FROM categories WHERE playlistId = :playlistId AND type = :type ORDER BY sortOrder ASC, name ASC")
    fun observeCategories(playlistId: String, type: String): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM channels WHERE playlistId = :playlistId AND (:categoryId IS NULL OR groupId = :categoryId) ORDER BY channelNumber ASC, name ASC")
    fun observeChannels(playlistId: String, categoryId: String?): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM movies WHERE playlistId = :playlistId AND (:categoryId IS NULL OR categoryId = :categoryId) ORDER BY name ASC")
    fun observeMovies(playlistId: String, categoryId: String?): Flow<List<MovieEntity>>

    @Query("SELECT * FROM series WHERE playlistId = :playlistId AND (:categoryId IS NULL OR categoryId = :categoryId) ORDER BY name ASC")
    fun observeSeries(playlistId: String, categoryId: String?): Flow<List<SeriesEntity>>

    @Query("SELECT * FROM episodes WHERE seriesId = :seriesId ORDER BY seasonNumber ASC, episodeNumber ASC")
    fun observeEpisodes(seriesId: String): Flow<List<EpisodeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(items: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(items: List<ChannelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovies(items: List<MovieEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSeries(items: List<SeriesEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpisodes(items: List<EpisodeEntity>)

    @Query("DELETE FROM categories WHERE playlistId = :playlistId")
    suspend fun deleteCategoriesForPlaylist(playlistId: String)

    @Query("DELETE FROM channels WHERE playlistId = :playlistId")
    suspend fun deleteChannelsForPlaylist(playlistId: String)

    @Query("DELETE FROM movies WHERE playlistId = :playlistId")
    suspend fun deleteMoviesForPlaylist(playlistId: String)

    @Query("DELETE FROM series WHERE playlistId = :playlistId")
    suspend fun deleteSeriesForPlaylist(playlistId: String)

    @Query("DELETE FROM episodes WHERE playlistId = :playlistId")
    suspend fun deleteEpisodesForPlaylist(playlistId: String)

    @Transaction
    suspend fun replacePlaylistCatalogue(
        playlistId: String,
        categories: List<CategoryEntity>,
        channels: List<ChannelEntity>,
        movies: List<MovieEntity>,
        series: List<SeriesEntity>,
        episodes: List<EpisodeEntity>,
    ) {
        deleteEpisodesForPlaylist(playlistId)
        deleteSeriesForPlaylist(playlistId)
        deleteMoviesForPlaylist(playlistId)
        deleteChannelsForPlaylist(playlistId)
        deleteCategoriesForPlaylist(playlistId)
        if (categories.isNotEmpty()) insertCategories(categories)
        if (channels.isNotEmpty()) insertChannels(channels)
        if (movies.isNotEmpty()) insertMovies(movies)
        if (series.isNotEmpty()) insertSeries(series)
        if (episodes.isNotEmpty()) insertEpisodes(episodes)
    }

    @Query("SELECT * FROM channels WHERE name LIKE '%' || :query || '%' LIMIT 100")
    suspend fun searchChannels(query: String): List<ChannelEntity>

    @Query("SELECT * FROM movies WHERE name LIKE '%' || :query || '%' LIMIT 100")
    suspend fun searchMovies(query: String): List<MovieEntity>

    @Query("SELECT * FROM series WHERE name LIKE '%' || :query || '%' LIMIT 100")
    suspend fun searchSeries(query: String): List<SeriesEntity>
}

@Dao
interface EpgDao {
    @Query("SELECT * FROM epg_programs WHERE channelId = :channelId AND endUtcMs >= :fromUtcMs AND startUtcMs <= :toUtcMs ORDER BY startUtcMs ASC")
    fun observePrograms(channelId: String, fromUtcMs: Long, toUtcMs: Long): Flow<List<EpgProgramEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<EpgChannelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrograms(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_channels")
    suspend fun clearChannels()

    @Query("DELETE FROM epg_programs")
    suspend fun clearPrograms()

    @Query("DELETE FROM epg_programs WHERE endUtcMs < :cutoffUtcMs")
    suspend fun purgeProgramsBefore(cutoffUtcMs: Long)

    @Transaction
    suspend fun replaceAll(channels: List<EpgChannelEntity>, programs: List<EpgProgramEntity>) {
        clearPrograms()
        clearChannels()
        if (channels.isNotEmpty()) insertChannels(channels)
        if (programs.isNotEmpty()) insertPrograms(programs)
    }
}

@Dao
interface UserActivityDao {
    @Query("SELECT * FROM favorites WHERE (:playlistId IS NULL OR playlistId = :playlistId) ORDER BY createdAtUtcMs DESC")
    fun observeFavorites(playlistId: String?): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites WHERE contentType = :contentType AND contentId = :contentId LIMIT 1")
    suspend fun findFavorite(contentType: String, contentId: String): FavoriteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE id = :id")
    suspend fun deleteFavoriteById(id: String)

    @Query("SELECT * FROM watch_progress WHERE contentId = :contentId")
    fun observeWatchProgress(contentId: String): Flow<WatchProgressEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchProgress(entity: WatchProgressEntity)

    @Query("SELECT * FROM playback_history ORDER BY startedAtUtcMs DESC LIMIT :limit")
    fun observeHistory(limit: Int): Flow<List<PlaybackHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entity: PlaybackHistoryEntity)

    @Query("DELETE FROM playback_history")
    suspend fun clearHistory()
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM download_items ORDER BY createdAtUtcMs DESC")
    fun observeAll(): Flow<List<DownloadItemEntity>>

    @Query("SELECT * FROM download_items WHERE id = :downloadId")
    suspend fun getById(downloadId: String): DownloadItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadItemEntity)

    @Query("UPDATE download_items SET state = :state, bytesDownloaded = :bytesDownloaded, totalBytes = :totalBytes, failureCode = :failureCode, updatedAtUtcMs = :updatedAtUtcMs WHERE id = :downloadId")
    suspend fun updateState(
        downloadId: String,
        state: String,
        bytesDownloaded: Long,
        totalBytes: Long?,
        failureCode: String?,
        updatedAtUtcMs: Long,
    )

    @Query("DELETE FROM download_items WHERE id = :downloadId")
    suspend fun deleteById(downloadId: String)
}
