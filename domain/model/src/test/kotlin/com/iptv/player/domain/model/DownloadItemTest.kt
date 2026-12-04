package com.iptv.player.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadItemTest {
    @Test
    fun `progressFraction computes clamped fraction when totalBytes is positive`() {
        val item = DownloadItem(
            id = "dl-1",
            contentId = "movie-1",
            playlistId = "pl-1",
            title = "Sample Movie",
            mediaType = DownloadMediaType.MOVIE,
            downloadType = DownloadPathType.PROGRESSIVE_FILE,
            state = DownloadState.DOWNLOADING,
            bytesDownloaded = 500L,
            totalBytes = 1000L,
            localReference = null,
            createdAtUtcMs = 100L,
            updatedAtUtcMs = 200L,
        )

        assertEquals(0.5f, item.progressFraction!!, 0.0001f)
    }

    @Test
    fun `progressFraction is null when totalBytes is null or zero`() {
        val item = DownloadItem(
            id = "dl-2",
            contentId = "movie-2",
            playlistId = "pl-1",
            title = "Unknown Size Movie",
            mediaType = DownloadMediaType.MOVIE,
            downloadType = DownloadPathType.MEDIA3_ADAPTIVE,
            state = DownloadState.QUEUED,
            bytesDownloaded = 0L,
            totalBytes = null,
            localReference = null,
            createdAtUtcMs = 100L,
            updatedAtUtcMs = 100L,
        )

        assertNull(item.progressFraction)
    }
}
