package com.iptv.player.data.m3u

import android.content.Context
import android.net.Uri
import com.iptv.player.core.common.AppError
import com.iptv.player.core.common.UrlValidator
import com.iptv.player.core.network.awaitCancellable
import com.iptv.player.domain.model.Playlist
import com.iptv.player.domain.model.PlaylistCredentialReference
import com.iptv.player.domain.model.PlaylistSourceType
import com.iptv.player.domain.model.PlaylistStatus
import com.iptv.player.domain.repository.CatalogueRepository
import com.iptv.player.domain.repository.CredentialStore
import com.iptv.player.domain.repository.PlaylistRepository
import com.iptv.player.domain.repository.ProviderCredentials
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface M3uImportResult {
    data class Success(
        val playlist: Playlist,
        val channelCount: Int,
        val categoryCount: Int,
        val epgUrl: String?,
        val skippedUnsafeUrls: Int,
    ) : M3uImportResult

    data class Failure(val error: AppError) : M3uImportResult
}

class M3uPlaylistImporter(
    private val httpClient: OkHttpClient,
    private val parser: M3uParser,
    private val playlistRepository: PlaylistRepository,
    private val catalogueRepository: CatalogueRepository,
    private val credentialStore: CredentialStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clockMs: () -> Long = System::currentTimeMillis,
    private val openLocalUri: (Uri) -> InputStream? = { null },
) {
    @Inject
    constructor(
        httpClient: OkHttpClient,
        parser: M3uParser,
        playlistRepository: PlaylistRepository,
        catalogueRepository: CatalogueRepository,
        credentialStore: CredentialStore,
        @ApplicationContext context: Context,
    ) : this(
        httpClient = httpClient,
        parser = parser,
        playlistRepository = playlistRepository,
        catalogueRepository = catalogueRepository,
        credentialStore = credentialStore,
        ioDispatcher = Dispatchers.IO,
        clockMs = System::currentTimeMillis,
        openLocalUri = { uri -> context.contentResolver.openInputStream(uri) },
    )

    suspend fun importRemoteUrl(
        displayName: String,
        rawUrl: String,
    ): M3uImportResult {
        val trimmedUrl = rawUrl.trim()
        if (!UrlValidator.isSafeNetworkUrl(trimmedUrl)) {
            return M3uImportResult.Failure(AppError.InvalidPlaylistUrl())
        }

        val playlistId = "m3u_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val credRef = PlaylistCredentialReference("cred_$playlistId")
        val now = clockMs()

        return when (val parseOutcome = fetchAndParseRemote(playlistId, trimmedUrl)) {
            is M3uParseOutcome.Failure -> M3uImportResult.Failure(parseOutcome.error)
            is M3uParseOutcome.Success -> {
                val result = parseOutcome.result
                val playlist = Playlist(
                    id = playlistId,
                    displayName = displayName.trim().ifEmpty { "M3U Playlist" },
                    sourceType = PlaylistSourceType.M3U,
                    credentialReference = credRef,
                    createdAtUtcMs = now,
                    updatedAtUtcMs = now,
                    lastRefreshAtUtcMs = now,
                    status = PlaylistStatus.CONNECTED,
                )
                credentialStore.save(credRef, ProviderCredentials.M3uUrl(trimmedUrl))
                playlistRepository.upsertPlaylist(playlist)
                catalogueRepository.replacePlaylistCatalogue(
                    playlistId = playlistId,
                    categories = result.categories,
                    channels = result.channels,
                    movies = emptyList(),
                    series = emptyList(),
                    episodes = emptyList(),
                )
                M3uImportResult.Success(
                    playlist = playlist,
                    channelCount = result.channels.size,
                    categoryCount = result.categories.size,
                    epgUrl = result.epgUrl,
                    skippedUnsafeUrls = result.skippedUnsafeUrls,
                )
            }
        }
    }

    suspend fun importLocalUri(
        displayName: String,
        uri: Uri,
    ): M3uImportResult = withContext(ioDispatcher) {
        val playlistId = "m3u_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val credRef = PlaylistCredentialReference("cred_$playlistId")
        val now = clockMs()

        val stream = openLocalUri(uri)
            ?: return@withContext M3uImportResult.Failure(AppError.PlaylistNotFound("Unable to open selected file"))

        val parseOutcome = stream.use { parser.parse(playlistId, it) }
        when (parseOutcome) {
            is M3uParseOutcome.Failure -> M3uImportResult.Failure(parseOutcome.error)
            is M3uParseOutcome.Success -> {
                val result = parseOutcome.result
                val playlist = Playlist(
                    id = playlistId,
                    displayName = displayName.trim().ifEmpty { "Local M3U" },
                    sourceType = PlaylistSourceType.M3U,
                    credentialReference = credRef,
                    createdAtUtcMs = now,
                    updatedAtUtcMs = now,
                    lastRefreshAtUtcMs = now,
                    status = PlaylistStatus.CONNECTED,
                )
                credentialStore.save(credRef, ProviderCredentials.M3uLocal(uri.lastPathSegment ?: "local.m3u"))
                playlistRepository.upsertPlaylist(playlist)
                catalogueRepository.replacePlaylistCatalogue(
                    playlistId = playlistId,
                    categories = result.categories,
                    channels = result.channels,
                    movies = emptyList(),
                    series = emptyList(),
                    episodes = emptyList(),
                )
                M3uImportResult.Success(
                    playlist = playlist,
                    channelCount = result.channels.size,
                    categoryCount = result.categories.size,
                    epgUrl = result.epgUrl,
                    skippedUnsafeUrls = result.skippedUnsafeUrls,
                )
            }
        }
    }

    /**
     * Refreshes a remote M3U playlist. If fetching or parsing fails, the last known-good
     * catalogue is preserved and the playlist status is updated to NEEDS_ATTENTION/UNAVAILABLE.
     */
    suspend fun refreshRemotePlaylist(playlistId: String): M3uImportResult {
        val existing = playlistRepository.getPlaylist(playlistId)
            ?: return M3uImportResult.Failure(AppError.PlaylistNotFound())

        val creds = credentialStore.load(existing.credentialReference)
        if (creds !is ProviderCredentials.M3uUrl) {
            playlistRepository.updateStatus(playlistId, PlaylistStatus.NEEDS_ATTENTION, null)
            return M3uImportResult.Failure(AppError.PlaylistNotFound("Local file playlists must be re-imported manually"))
        }

        playlistRepository.updateStatus(playlistId, PlaylistStatus.REFRESHING, null)

        return when (val outcome = fetchAndParseRemote(playlistId, creds.url)) {
            is M3uParseOutcome.Failure -> {
                val newStatus = if (outcome.error is AppError.ProviderUnavailable || outcome.error is AppError.NetworkTimeout) {
                    PlaylistStatus.UNAVAILABLE
                } else {
                    PlaylistStatus.NEEDS_ATTENTION
                }
                playlistRepository.updateStatus(playlistId, newStatus, null)
                M3uImportResult.Failure(outcome.error)
            }
            is M3uParseOutcome.Success -> {
                val now = clockMs()
                val result = outcome.result
                catalogueRepository.replacePlaylistCatalogue(
                    playlistId = playlistId,
                    categories = result.categories,
                    channels = result.channels,
                    movies = emptyList(),
                    series = emptyList(),
                    episodes = emptyList(),
                )
                playlistRepository.updateStatus(playlistId, PlaylistStatus.CONNECTED, now)
                M3uImportResult.Success(
                    playlist = existing.copy(status = PlaylistStatus.CONNECTED, lastRefreshAtUtcMs = now, updatedAtUtcMs = now),
                    channelCount = result.channels.size,
                    categoryCount = result.categories.size,
                    epgUrl = result.epgUrl,
                    skippedUnsafeUrls = result.skippedUnsafeUrls,
                )
            }
        }
    }

    private suspend fun fetchAndParseRemote(playlistId: String, url: String): M3uParseOutcome =
        withContext(ioDispatcher) {
            val request = Request.Builder().url(url).get().build()
            try {
                httpClient.newCall(request).awaitCancellable().use { response ->
                    when {
                        response.code == 401 || response.code == 403 ->
                            M3uParseOutcome.Failure(AppError.AuthenticationFailed())
                        response.code == 404 ->
                            M3uParseOutcome.Failure(AppError.PlaylistNotFound())
                        response.code == 429 ->
                            M3uParseOutcome.Failure(AppError.RateLimited())
                        !response.isSuccessful ->
                            M3uParseOutcome.Failure(AppError.ProviderUnavailable("HTTP ${response.code}"))
                        else -> {
                            val body = response.body
                                ?: return@withContext M3uParseOutcome.Failure(AppError.EmptyPlaylist())
                            val contentLength = body.contentLength()
                            if (contentLength > MAX_REMOTE_BYTES) {
                                return@withContext M3uParseOutcome.Failure(
                                    AppError.ParsingLimitExceeded("Remote M3U exceeds $MAX_REMOTE_BYTES bytes"),
                                )
                            }
                            parser.parse(playlistId, body.byteStream())
                        }
                    }
                }
            } catch (_: SocketTimeoutException) {
                M3uParseOutcome.Failure(AppError.NetworkTimeout())
            } catch (e: IOException) {
                M3uParseOutcome.Failure(AppError.ProviderUnavailable(e.message ?: "Network error"))
            }
        }

    companion object {
        private const val MAX_REMOTE_BYTES = 25L * 1024L * 1024L
    }
}
