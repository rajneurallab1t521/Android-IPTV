package com.iptv.player.playback.media3

import androidx.media3.common.PlaybackException

sealed interface PlaybackUiState {
    data object Idle : PlaybackUiState
    data object Buffering : PlaybackUiState
    data object Playing : PlaybackUiState
    data object Paused : PlaybackUiState
    data object Ended : PlaybackUiState
    data class Failed(val message: String) : PlaybackUiState
}

object PlaybackErrorClassifier {
    fun classify(errorCode: Int): String = when (errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
            "Network connection failed or timed out."
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
            "Stream unavailable or access denied by provider."
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
            "Stream not found on provider."
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED ->
            "Unsupported media format or codec on this device."
        PlaybackException.ERROR_CODE_DRM_PROVISIONING_FAILED,
        PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED,
        PlaybackException.ERROR_CODE_DRM_SCHEME_UNSUPPORTED ->
            "DRM-protected stream is not supported."
        else -> "Unable to play stream (error $errorCode)."
    }
}
