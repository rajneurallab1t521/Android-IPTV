package com.iptv.player.data.xtream

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

internal fun JsonPrimitive?.asCleanString(): String? =
    this?.content?.takeIf { it.isNotBlank() && it != "null" }

internal fun JsonPrimitive?.asFlexibleInt(): Int? =
    this?.intOrNull ?: this?.content?.toIntOrNull()

@Serializable
data class XtreamAuthResponse(
    @SerialName("user_info") val userInfo: XtreamUserInfo? = null,
    @SerialName("server_info") val serverInfo: XtreamServerInfo? = null,
)

@Serializable
data class XtreamUserInfo(
    val username: String? = null,
    val status: String? = null,
    val auth: JsonPrimitive? = null,
    @SerialName("exp_date") val expDate: JsonPrimitive? = null,
)

@Serializable
data class XtreamServerInfo(
    val url: String? = null,
    val port: JsonPrimitive? = null,
    @SerialName("https_port") val httpsPort: JsonPrimitive? = null,
    @SerialName("server_protocol") val serverProtocol: String? = null,
)

@Serializable
data class XtreamCategoryDto(
    @SerialName("category_id") val categoryId: JsonPrimitive? = null,
    @SerialName("category_name") val categoryName: String? = null,
)

@Serializable
data class XtreamLiveStreamDto(
    @SerialName("stream_id") val streamId: JsonPrimitive? = null,
    val num: JsonPrimitive? = null,
    val name: String? = null,
    @SerialName("stream_icon") val streamIcon: String? = null,
    @SerialName("epg_channel_id") val epgChannelId: String? = null,
    @SerialName("category_id") val categoryId: JsonPrimitive? = null,
)

@Serializable
data class XtreamVodStreamDto(
    @SerialName("stream_id") val streamId: JsonPrimitive? = null,
    val name: String? = null,
    @SerialName("stream_icon") val streamIcon: String? = null,
    @SerialName("category_id") val categoryId: JsonPrimitive? = null,
    @SerialName("container_extension") val containerExtension: String? = null,
)

@Serializable
data class XtreamSeriesDto(
    @SerialName("series_id") val seriesId: JsonPrimitive? = null,
    val name: String? = null,
    val cover: String? = null,
    val plot: String? = null,
    val genre: String? = null,
    val releaseDate: String? = null,
    @SerialName("category_id") val categoryId: JsonPrimitive? = null,
)

@Serializable
data class XtreamSeriesInfoResponse(
    val episodes: Map<String, List<XtreamEpisodeDto>> = emptyMap(),
)

@Serializable
data class XtreamEpisodeDto(
    val id: JsonPrimitive? = null,
    @SerialName("episode_num") val episodeNum: JsonPrimitive? = null,
    val title: String? = null,
    @SerialName("container_extension") val containerExtension: String? = null,
    val info: XtreamEpisodeInfoDto? = null,
)

@Serializable
data class XtreamEpisodeInfoDto(
    @SerialName("movie_image") val movieImage: String? = null,
    @SerialName("duration_secs") val durationSecs: JsonPrimitive? = null,
)
