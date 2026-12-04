package com.iptv.player.core.common

/**
 * Typed application error taxonomy for network, parsing, playback, and downloads.
 */
sealed interface AppError {
    val message: String

    data class InvalidPlaylistUrl(override val message: String = "Invalid playlist URL") : AppError
    data class PlaylistNotFound(override val message: String = "Playlist file or endpoint not found") : AppError
    data class UnsupportedPlaylistStructure(override val message: String = "Unsupported playlist format") : AppError
    data class EmptyPlaylist(override val message: String = "Playlist contains no playable items") : AppError
    data class AuthenticationFailed(override val message: String = "Authentication failed") : AppError
    data class ProviderUnavailable(override val message: String = "Provider is currently unavailable") : AppError
    data class RateLimited(override val message: String = "Too many requests to provider") : AppError
    data class NetworkTimeout(override val message: String = "Network request timed out") : AppError
    data class StreamUnavailable(override val message: String = "Stream is unavailable") : AppError
    data class UnsupportedMedia(override val message: String = "Unsupported media format or codec") : AppError
    data class ParsingLimitExceeded(override val message: String = "Playlist or document exceeded size limits") : AppError
    data class DownloadNotPermitted(override val message: String = "Offline download is not permitted for this item") : AppError
    data class DownloadUnsupported(override val message: String = "Offline download is not supported for this stream") : AppError
    data class InsufficientStorage(override val message: String = "Not enough storage space available") : AppError
    data class DownloadInterrupted(override val message: String = "Download was interrupted") : AppError
    data class ExportDestinationUnavailable(override val message: String = "Selected export destination is unavailable") : AppError
    data class Unexpected(override val message: String) : AppError
}
