package com.iptv.player.playback.media3

import androidx.media3.common.PlaybackException
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackErrorClassifierTest {
    @Test
    fun `classifies network and codec errors into clear messages`() {
        val netMsg = PlaybackErrorClassifier.classify(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT)
        assertTrue(netMsg.contains("Network", ignoreCase = true))

        val codecMsg = PlaybackErrorClassifier.classify(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED)
        assertTrue(codecMsg.contains("Unsupported", ignoreCase = true))

        val drmMsg = PlaybackErrorClassifier.classify(PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED)
        assertTrue(drmMsg.contains("DRM", ignoreCase = true))
    }
}
