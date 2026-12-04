package com.iptv.player.domain.model

enum class ContentType {
    LIVE,
    MOVIE,
    SERIES,
}

data class Category(
    val id: String,
    val playlistId: String,
    val type: ContentType,
    val name: String,
    val sortOrder: Int = 0,
)

data class Channel(
    val id: String,
    val playlistId: String,
    val providerId: String?,
    val name: String,
    val streamUrlReference: String,
    val logoUrl: String?,
    val groupId: String?,
    val tvgId: String?,
    val channelNumber: Int? = null,
)

data class Movie(
    val id: String,
    val playlistId: String,
    val providerId: String?,
    val name: String,
    val streamUrlReference: String,
    val posterUrl: String?,
    val categoryId: String?,
    val plot: String? = null,
    val releaseYear: Int? = null,
    val genre: String? = null,
    val durationMinutes: Int? = null,
    val downloadEligibility: DownloadPolicyResult = DownloadPolicyResult(
        status = DownloadEligibilityStatus.PERMISSION_UNKNOWN,
        reason = "Provider download permission has not been verified",
    ),
)

data class Series(
    val id: String,
    val playlistId: String,
    val providerId: String?,
    val name: String,
    val posterUrl: String?,
    val categoryId: String?,
    val plot: String? = null,
    val releaseYear: Int? = null,
    val genre: String? = null,
)

data class Episode(
    val id: String,
    val seriesId: String,
    val playlistId: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val streamUrlReference: String,
    val posterUrl: String? = null,
    val durationMinutes: Int? = null,
    val downloadEligibility: DownloadPolicyResult = DownloadPolicyResult(
        status = DownloadEligibilityStatus.PERMISSION_UNKNOWN,
        reason = "Provider download permission has not been verified",
    ),
)
