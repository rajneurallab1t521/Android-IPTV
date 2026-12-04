package com.iptv.player.domain.model

enum class PlaylistSourceType {
    M3U,
    XTREAM,
}

enum class PlaylistStatus {
    CONNECTED,
    REFRESHING,
    NEEDS_ATTENTION,
    UNAVAILABLE,
}

/**
 * Opaque reference to a secret stored in the Android Keystore-backed credential store.
 * Never holds raw passwords, tokens, or credential-bearing URLs.
 */
@JvmInline
value class PlaylistCredentialReference(val referenceId: String)

data class Playlist(
    val id: String,
    val displayName: String,
    val sourceType: PlaylistSourceType,
    val credentialReference: PlaylistCredentialReference,
    val createdAtUtcMs: Long,
    val updatedAtUtcMs: Long,
    val lastRefreshAtUtcMs: Long?,
    val status: PlaylistStatus,
    val sortOrder: Int = 0,
    val isDefault: Boolean = false,
    val allowVodDownloads: Boolean = false,
)
