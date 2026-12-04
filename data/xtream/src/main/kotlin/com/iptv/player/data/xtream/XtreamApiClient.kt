package com.iptv.player.data.xtream

import com.iptv.player.core.common.AppError
import com.iptv.player.core.common.LogRedactor
import com.iptv.player.core.common.UrlValidator
import com.iptv.player.core.network.awaitCancellable
import java.io.IOException
import java.net.SocketTimeoutException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.decodeFromStream
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface XtreamApiResult<out T> {
    data class Success<T>(val value: T) : XtreamApiResult<T>
    data class Failure(val error: AppError) : XtreamApiResult<Nothing>
}

class XtreamApiClient(
    private val httpClient: OkHttpClient,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    @Inject
    constructor(httpClient: OkHttpClient) : this(httpClient, Dispatchers.IO)

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    suspend fun authenticate(
        serverUrl: String,
        username: String,
        password: String,
    ): XtreamApiResult<XtreamAuthResponse> {
        val url = buildPlayerApiUrl(serverUrl, username, password, action = null)
            ?: return XtreamApiResult.Failure(AppError.InvalidPlaylistUrl())

        return when (val result = executeJson<XtreamAuthResponse>(url)) {
            is XtreamApiResult.Failure -> result
            is XtreamApiResult.Success -> {
                val authFlag = result.value.userInfo?.auth?.asFlexibleInt()
                if (authFlag == 1) {
                    result
                } else {
                    XtreamApiResult.Failure(AppError.AuthenticationFailed())
                }
            }
        }
    }

    suspend fun fetchLiveCategories(serverUrl: String, username: String, password: String): XtreamApiResult<List<XtreamCategoryDto>> =
        fetchList(serverUrl, username, password, "get_live_categories")

    suspend fun fetchLiveStreams(serverUrl: String, username: String, password: String): XtreamApiResult<List<XtreamLiveStreamDto>> =
        fetchList(serverUrl, username, password, "get_live_streams")

    suspend fun fetchVodCategories(serverUrl: String, username: String, password: String): XtreamApiResult<List<XtreamCategoryDto>> =
        fetchList(serverUrl, username, password, "get_vod_categories")

    suspend fun fetchVodStreams(serverUrl: String, username: String, password: String): XtreamApiResult<List<XtreamVodStreamDto>> =
        fetchList(serverUrl, username, password, "get_vod_streams")

    suspend fun fetchSeriesCategories(serverUrl: String, username: String, password: String): XtreamApiResult<List<XtreamCategoryDto>> =
        fetchList(serverUrl, username, password, "get_series_categories")

    suspend fun fetchSeries(serverUrl: String, username: String, password: String): XtreamApiResult<List<XtreamSeriesDto>> =
        fetchList(serverUrl, username, password, "get_series")

    suspend fun fetchSeriesInfo(
        serverUrl: String,
        username: String,
        password: String,
        seriesId: String,
    ): XtreamApiResult<XtreamSeriesInfoResponse> {
        val url = buildPlayerApiUrl(
            serverUrl = serverUrl,
            username = username,
            password = password,
            action = "get_series_info",
            extraParams = mapOf("series_id" to seriesId),
        ) ?: return XtreamApiResult.Failure(AppError.InvalidPlaylistUrl())
        return executeJson(url)
    }

    fun buildLiveStreamUrl(serverUrl: String, username: String, password: String, streamId: String): String? =
        buildBaseHttpUrl(serverUrl)?.newBuilder()
            ?.addPathSegment("live")
            ?.addPathSegment(username)
            ?.addPathSegment(password)
            ?.addPathSegment("$streamId.ts")
            ?.build()
            ?.toString()

    fun buildVodStreamUrl(
        serverUrl: String,
        username: String,
        password: String,
        streamId: String,
        extension: String?,
    ): String? {
        val safeExt = extension?.lowercase()?.takeIf { it.matches(SAFE_EXT_REGEX) } ?: "mp4"
        return buildBaseHttpUrl(serverUrl)?.newBuilder()
            ?.addPathSegment("movie")
            ?.addPathSegment(username)
            ?.addPathSegment(password)
            ?.addPathSegment("$streamId.$safeExt")
            ?.build()
            ?.toString()
    }

    fun buildEpisodeStreamUrl(
        serverUrl: String,
        username: String,
        password: String,
        episodeId: String,
        extension: String?,
    ): String? {
        val safeExt = extension?.lowercase()?.takeIf { it.matches(SAFE_EXT_REGEX) } ?: "mp4"
        return buildBaseHttpUrl(serverUrl)?.newBuilder()
            ?.addPathSegment("series")
            ?.addPathSegment(username)
            ?.addPathSegment(password)
            ?.addPathSegment("$episodeId.$safeExt")
            ?.build()
            ?.toString()
    }

    private suspend inline fun <reified T> fetchList(
        serverUrl: String,
        username: String,
        password: String,
        action: String,
    ): XtreamApiResult<List<T>> {
        val url = buildPlayerApiUrl(serverUrl, username, password, action)
            ?: return XtreamApiResult.Failure(AppError.InvalidPlaylistUrl())
        return when (val raw = executeJson<JsonElement>(url)) {
            is XtreamApiResult.Failure -> raw
            is XtreamApiResult.Success -> {
                val elements = when (val root = raw.value) {
                    is JsonArray -> root
                    is JsonObject -> root.values.toList()
                    else -> emptyList()
                }
                val decoded = elements.mapNotNull { el ->
                    runCatching { json.decodeFromJsonElement<T>(el) }.getOrNull()
                }
                XtreamApiResult.Success(decoded)
            }
        }
    }

    private fun buildBaseHttpUrl(serverUrl: String): HttpUrl? {
        val trimmed = serverUrl.trim()
        if (!UrlValidator.isSafeNetworkUrl(trimmed)) return null
        return trimmed.toHttpUrlOrNull()
    }

    private fun buildPlayerApiUrl(
        serverUrl: String,
        username: String,
        password: String,
        action: String?,
        extraParams: Map<String, String> = emptyMap(),
    ): HttpUrl? {
        val base = buildBaseHttpUrl(serverUrl) ?: return null
        val builder = base.newBuilder()
            .addPathSegment("player_api.php")
            .addQueryParameter("username", username)
            .addQueryParameter("password", password)
        if (action != null) {
            builder.addQueryParameter("action", action)
        }
        extraParams.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build()
    }

    @OptIn(ExperimentalSerializationApi::class)
    private suspend inline fun <reified T> executeJson(url: HttpUrl): XtreamApiResult<T> =
        withContext(ioDispatcher) {
            val request = Request.Builder().url(url).get().build()
            try {
                httpClient.newCall(request).awaitCancellable().use { response ->
                    when {
                        response.code == 401 || response.code == 403 ->
                            XtreamApiResult.Failure(AppError.AuthenticationFailed())
                        response.code == 404 ->
                            XtreamApiResult.Failure(AppError.PlaylistNotFound())
                        response.code == 429 ->
                            XtreamApiResult.Failure(AppError.RateLimited())
                        !response.isSuccessful ->
                            XtreamApiResult.Failure(AppError.ProviderUnavailable("HTTP ${response.code}"))
                        else -> {
                            val body = response.body
                                ?: return@withContext XtreamApiResult.Failure(AppError.EmptyPlaylist())
                            if (body.contentLength() > MAX_RESPONSE_BYTES) {
                                return@withContext XtreamApiResult.Failure(AppError.ParsingLimitExceeded())
                            }
                            XtreamApiResult.Success(json.decodeFromStream<T>(body.byteStream()))
                        }
                    }
                }
            } catch (_: SocketTimeoutException) {
                XtreamApiResult.Failure(AppError.NetworkTimeout())
            } catch (e: SerializationException) {
                XtreamApiResult.Failure(AppError.UnsupportedPlaylistStructure("Invalid provider JSON"))
            } catch (e: IOException) {
                val safeMsg = LogRedactor.redactUrl(e.message ?: "Network error")
                XtreamApiResult.Failure(AppError.ProviderUnavailable(safeMsg))
            }
        }

    companion object {
        private const val MAX_RESPONSE_BYTES = 64L * 1024L * 1024L
        private val SAFE_EXT_REGEX = Regex("^[a-z0-9]{1,8}$")
    }
}
