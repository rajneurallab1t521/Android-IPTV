package com.iptv.player.data.xtream

import com.iptv.player.core.common.AppError
import com.iptv.player.core.common.UrlValidator
import com.iptv.player.domain.model.Category
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ContentType
import com.iptv.player.domain.model.Episode
import com.iptv.player.domain.model.Movie
import com.iptv.player.domain.model.Playlist
import com.iptv.player.domain.model.PlaylistCredentialReference
import com.iptv.player.domain.model.PlaylistSourceType
import com.iptv.player.domain.model.PlaylistStatus
import com.iptv.player.domain.model.Series
import com.iptv.player.domain.repository.CatalogueRepository
import com.iptv.player.domain.repository.CredentialStore
import com.iptv.player.domain.repository.PlaylistRepository
import com.iptv.player.domain.repository.ProviderCredentials
import java.util.UUID
import javax.inject.Inject

sealed interface XtreamImportResult {
    data class Success(
        val playlist: Playlist,
        val channelCount: Int,
        val movieCount: Int,
        val seriesCount: Int,
        val vodWarning: String? = null,
    ) : XtreamImportResult

    data class Failure(val error: AppError) : XtreamImportResult
}

class XtreamPlaylistImporter(
    private val apiClient: XtreamApiClient,
    private val playlistRepository: PlaylistRepository,
    private val catalogueRepository: CatalogueRepository,
    private val credentialStore: CredentialStore,
    private val clockMs: () -> Long = System::currentTimeMillis,
) {
    @Inject
    constructor(
        apiClient: XtreamApiClient,
        playlistRepository: PlaylistRepository,
        catalogueRepository: CatalogueRepository,
        credentialStore: CredentialStore,
    ) : this(apiClient, playlistRepository, catalogueRepository, credentialStore, System::currentTimeMillis)

    suspend fun connectAndImport(
        displayName: String,
        serverUrl: String,
        username: String,
        password: String,
    ): XtreamImportResult {
        val cleanUrl = serverUrl.trim()
        if (!UrlValidator.isSafeNetworkUrl(cleanUrl)) {
            return XtreamImportResult.Failure(AppError.InvalidPlaylistUrl())
        }
        if (username.isBlank() || password.isBlank()) {
            return XtreamImportResult.Failure(AppError.AuthenticationFailed("Username and password are required"))
        }

        val authResult = apiClient.authenticate(cleanUrl, username, password)
        if (authResult is XtreamApiResult.Failure) {
            return XtreamImportResult.Failure(authResult.error)
        }

        val playlistId = "xt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val credRef = PlaylistCredentialReference("cred_$playlistId")
        val now = clockMs()

        val synced = syncCatalogue(playlistId, cleanUrl, username, password)
        if (synced is XtreamApiResult.Failure) {
            return XtreamImportResult.Failure(synced.error)
        }
        val payload = (synced as XtreamApiResult.Success).value

        val playlist = Playlist(
            id = playlistId,
            displayName = displayName.trim().ifEmpty { "Xtream Account" },
            sourceType = PlaylistSourceType.XTREAM,
            credentialReference = credRef,
            createdAtUtcMs = now,
            updatedAtUtcMs = now,
            lastRefreshAtUtcMs = now,
            status = PlaylistStatus.CONNECTED,
        )

        credentialStore.save(credRef, ProviderCredentials.Xtream(cleanUrl, username, password))
        playlistRepository.upsertPlaylist(playlist)
        catalogueRepository.replacePlaylistCatalogue(
            playlistId = playlistId,
            categories = payload.categories,
            channels = payload.channels,
            movies = payload.movies,
            series = payload.series,
            episodes = emptyList(),
        )

        return XtreamImportResult.Success(
            playlist = playlist,
            channelCount = payload.channels.size,
            movieCount = payload.movies.size,
            seriesCount = payload.series.size,
            vodWarning = payload.vodWarning,
        )
    }

    suspend fun refreshPlaylist(playlistId: String): XtreamImportResult {
        val existing = playlistRepository.getPlaylist(playlistId)
            ?: return XtreamImportResult.Failure(AppError.PlaylistNotFound())

        val creds = credentialStore.load(existing.credentialReference) as? ProviderCredentials.Xtream
            ?: return XtreamImportResult.Failure(AppError.AuthenticationFailed("Missing Xtream credentials"))

        playlistRepository.updateStatus(playlistId, PlaylistStatus.REFRESHING, null)

        val authResult = apiClient.authenticate(creds.serverUrl, creds.username, creds.password)
        if (authResult is XtreamApiResult.Failure) {
            val status = if (authResult.error is AppError.AuthenticationFailed) {
                PlaylistStatus.NEEDS_ATTENTION
            } else {
                PlaylistStatus.UNAVAILABLE
            }
            playlistRepository.updateStatus(playlistId, status, null)
            return XtreamImportResult.Failure(authResult.error)
        }

        val synced = syncCatalogue(playlistId, creds.serverUrl, creds.username, creds.password)
        if (synced is XtreamApiResult.Failure) {
            playlistRepository.updateStatus(playlistId, PlaylistStatus.UNAVAILABLE, null)
            return XtreamImportResult.Failure(synced.error)
        }

        val payload = (synced as XtreamApiResult.Success).value
        val now = clockMs()
        catalogueRepository.replacePlaylistCatalogue(
            playlistId = playlistId,
            categories = payload.categories,
            channels = payload.channels,
            movies = payload.movies,
            series = payload.series,
            episodes = emptyList(),
        )
        playlistRepository.updateStatus(playlistId, PlaylistStatus.CONNECTED, now)
        return XtreamImportResult.Success(
            playlist = existing.copy(status = PlaylistStatus.CONNECTED, lastRefreshAtUtcMs = now, updatedAtUtcMs = now),
            channelCount = payload.channels.size,
            movieCount = payload.movies.size,
            seriesCount = payload.series.size,
            vodWarning = payload.vodWarning,
        )
    }

    private data class SyncedPayload(
        val categories: List<Category>,
        val channels: List<Channel>,
        val movies: List<Movie>,
        val series: List<Series>,
        val vodWarning: String? = null,
    )

    private suspend fun syncCatalogue(
        playlistId: String,
        serverUrl: String,
        username: String,
        password: String,
    ): XtreamApiResult<SyncedPayload> {
        val liveCats = (apiClient.fetchLiveCategories(serverUrl, username, password) as? XtreamApiResult.Success)?.value.orEmpty()
        val liveStreams = when (val res = apiClient.fetchLiveStreams(serverUrl, username, password)) {
            is XtreamApiResult.Success -> res.value
            is XtreamApiResult.Failure -> return res
        }

        val vodCats = (apiClient.fetchVodCategories(serverUrl, username, password) as? XtreamApiResult.Success)?.value.orEmpty()
        val vodResult = apiClient.fetchVodStreams(serverUrl, username, password)
        val vodStreams = (vodResult as? XtreamApiResult.Success)?.value.orEmpty()
        val vodWarning = (vodResult as? XtreamApiResult.Failure)?.error?.message

        val seriesCats = (apiClient.fetchSeriesCategories(serverUrl, username, password) as? XtreamApiResult.Success)?.value.orEmpty()
        val seriesList = (apiClient.fetchSeries(serverUrl, username, password) as? XtreamApiResult.Success)?.value.orEmpty()

        val categories = buildList {
            liveCats.forEachIndexed { idx, dto ->
                val rawId = dto.categoryId.asCleanString() ?: return@forEachIndexed
                add(Category("${playlistId}_live_cat_$rawId", playlistId, ContentType.LIVE, dto.categoryName.orEmpty().ifBlank { "Live" }, idx))
            }
            vodCats.forEachIndexed { idx, dto ->
                val rawId = dto.categoryId.asCleanString() ?: return@forEachIndexed
                add(Category("${playlistId}_vod_cat_$rawId", playlistId, ContentType.MOVIE, dto.categoryName.orEmpty().ifBlank { "Movies" }, idx))
            }
            seriesCats.forEachIndexed { idx, dto ->
                val rawId = dto.categoryId.asCleanString() ?: return@forEachIndexed
                add(Category("${playlistId}_ser_cat_$rawId", playlistId, ContentType.SERIES, dto.categoryName.orEmpty().ifBlank { "Series" }, idx))
            }
        }

        val channels = liveStreams.mapIndexedNotNull { idx, dto ->
            val streamId = dto.streamId.asCleanString() ?: return@mapIndexedNotNull null
            val streamUrl = apiClient.buildLiveStreamUrl(serverUrl, username, password, streamId) ?: return@mapIndexedNotNull null
            val catId = dto.categoryId.asCleanString()?.let { "${playlistId}_live_cat_$it" }
            Channel(
                id = "${playlistId}_live_${streamId}_$idx",
                playlistId = playlistId,
                providerId = streamId,
                name = dto.name.orEmpty().ifBlank { "Channel $streamId" },
                streamUrlReference = streamUrl,
                logoUrl = dto.streamIcon?.takeIf { UrlValidator.isSafeNetworkUrl(it) },
                groupId = catId,
                tvgId = dto.epgChannelId?.takeIf { it.isNotBlank() },
                channelNumber = dto.num.asFlexibleInt(),
            )
        }

        val movies = vodStreams.mapIndexedNotNull { idx, dto ->
            val streamId = dto.streamId.asCleanString() ?: return@mapIndexedNotNull null
            val streamUrl = apiClient.buildVodStreamUrl(serverUrl, username, password, streamId, dto.containerExtension)
                ?: return@mapIndexedNotNull null
            val catId = dto.categoryId.asCleanString()?.let { "${playlistId}_vod_cat_$it" }
            Movie(
                id = "${playlistId}_vod_${streamId}_$idx",
                playlistId = playlistId,
                providerId = streamId,
                name = dto.name.orEmpty().ifBlank { "Movie $streamId" },
                streamUrlReference = streamUrl,
                posterUrl = dto.streamIcon?.takeIf { UrlValidator.isSafeNetworkUrl(it) },
                categoryId = catId,
            )
        }

        val series = seriesList.mapIndexedNotNull { idx, dto ->
            val seriesId = dto.seriesId.asCleanString() ?: return@mapIndexedNotNull null
            val catId = dto.categoryId.asCleanString()?.let { "${playlistId}_ser_cat_$it" }
            Series(
                id = "${playlistId}_ser_${seriesId}_$idx",
                playlistId = playlistId,
                providerId = seriesId,
                name = dto.name.orEmpty().ifBlank { "Series $seriesId" },
                posterUrl = dto.cover?.takeIf { UrlValidator.isSafeNetworkUrl(it) },
                categoryId = catId,
                plot = dto.plot?.takeIf { it.isNotBlank() },
                releaseYear = dto.releaseDate?.take(4)?.toIntOrNull(),
                genre = dto.genre?.takeIf { it.isNotBlank() },
            )
        }

        return XtreamApiResult.Success(SyncedPayload(categories, channels, movies, series, vodWarning))
    }

    suspend fun fetchSeriesEpisodes(series: Series): XtreamApiResult<List<Episode>> {
        val playlist = playlistRepository.getPlaylist(series.playlistId)
            ?: return XtreamApiResult.Failure(AppError.PlaylistNotFound())
        val creds = credentialStore.load(playlist.credentialReference) as? ProviderCredentials.Xtream
            ?: return XtreamApiResult.Failure(AppError.AuthenticationFailed("Missing Xtream credentials"))
        val providerSeriesId = series.providerId
            ?: return XtreamApiResult.Failure(AppError.UnsupportedPlaylistStructure("Missing series ID"))

        return when (
            val res = apiClient.fetchSeriesInfo(creds.serverUrl, creds.username, creds.password, providerSeriesId)
        ) {
            is XtreamApiResult.Failure -> res
            is XtreamApiResult.Success -> {
                val episodes = res.value.episodes.entries.flatMap { (seasonKey, epList) ->
                    val seasonNum = seasonKey.toIntOrNull() ?: 1
                    epList.mapNotNull { dto ->
                        val epId = dto.id.asCleanString() ?: return@mapNotNull null
                        val streamUrl = apiClient.buildEpisodeStreamUrl(
                            creds.serverUrl,
                            creds.username,
                            creds.password,
                            epId,
                            dto.containerExtension,
                        ) ?: return@mapNotNull null
                        Episode(
                            id = "${series.id}_ep_$epId",
                            seriesId = series.id,
                            playlistId = series.playlistId,
                            seasonNumber = seasonNum,
                            episodeNumber = dto.episodeNum.asFlexibleInt() ?: 0,
                            title = dto.title?.takeIf { it.isNotBlank() }
                                ?: "Episode ${dto.episodeNum.asCleanString().orEmpty()}",
                            streamUrlReference = streamUrl,
                            posterUrl = dto.info?.movieImage?.takeIf { UrlValidator.isSafeNetworkUrl(it) },
                            durationMinutes = dto.info?.durationSecs.asFlexibleInt()?.div(60),
                        )
                    }
                }.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
                XtreamApiResult.Success(episodes)
            }
        }
    }
}
