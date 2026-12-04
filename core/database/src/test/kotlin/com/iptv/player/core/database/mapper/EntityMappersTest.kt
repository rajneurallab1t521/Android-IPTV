package com.iptv.player.core.database.mapper

import com.iptv.player.domain.model.DownloadEligibilityStatus
import com.iptv.player.domain.model.DownloadPolicyResult
import com.iptv.player.domain.model.Movie
import com.iptv.player.domain.model.Playlist
import com.iptv.player.domain.model.PlaylistCredentialReference
import com.iptv.player.domain.model.PlaylistSourceType
import com.iptv.player.domain.model.PlaylistStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class EntityMappersTest {
    @Test
    fun `playlist roundtrip preserves all fields and credential reference`() {
        val original = Playlist(
            id = "pl-1",
            displayName = "My Playlist",
            sourceType = PlaylistSourceType.XTREAM,
            credentialReference = PlaylistCredentialReference("cred-ref-1"),
            createdAtUtcMs = 1000L,
            updatedAtUtcMs = 2000L,
            lastRefreshAtUtcMs = 1500L,
            status = PlaylistStatus.CONNECTED,
            sortOrder = 2,
            isDefault = true,
        )
        assertEquals(original, original.toEntity().toDomain())
    }

    @Test
    fun `movie roundtrip preserves download eligibility`() {
        val original = Movie(
            id = "mov-1",
            playlistId = "pl-1",
            providerId = "101",
            name = "Sample VOD",
            streamUrlReference = "vod/101.mp4",
            posterUrl = "https://example.com/poster.jpg",
            categoryId = "cat-1",
            plot = "A sample movie",
            releaseYear = 2025,
            genre = "Sci-Fi",
            durationMinutes = 120,
            downloadEligibility = DownloadPolicyResult(
                status = DownloadEligibilityStatus.PROVIDER_RESTRICTED,
                reason = "Provider forbids offline copies",
            ),
        )
        assertEquals(original, original.toEntity().toDomain())
    }
}
