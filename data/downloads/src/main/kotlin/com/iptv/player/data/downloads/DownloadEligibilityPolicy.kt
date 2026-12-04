package com.iptv.player.data.downloads

import com.iptv.player.core.common.UrlValidator
import com.iptv.player.domain.model.ContentType
import com.iptv.player.domain.model.DownloadEligibilityStatus
import com.iptv.player.domain.model.DownloadPolicyResult
import com.iptv.player.domain.model.Playlist

data class DownloadEligibilityRequest(
    val contentType: ContentType,
    val playlist: Playlist?,
    val streamUrl: String,
    val isDrmProtected: Boolean = false,
    val isProviderRestricted: Boolean = false,
    val hasSufficientStorage: Boolean = true,
    val wifiOnlyRequired: Boolean = false,
    val isOnUnmeteredNetwork: Boolean = true,
)

class DownloadEligibilityPolicy {
    fun evaluate(request: DownloadEligibilityRequest): DownloadPolicyResult {
        if (request.contentType == ContentType.LIVE) {
            return DownloadPolicyResult(
                status = DownloadEligibilityStatus.NOT_ON_DEMAND,
                reason = "Live TV streams cannot be downloaded.",
            )
        }
        val playlist = request.playlist
        if (playlist == null || !playlist.allowVodDownloads) {
            return DownloadPolicyResult(
                status = DownloadEligibilityStatus.PERMISSION_UNKNOWN,
                reason = "Authorize offline VOD downloads for this playlist on the Home tab first.",
            )
        }
        if (request.isDrmProtected) {
            return DownloadPolicyResult(
                status = DownloadEligibilityStatus.DRM_UNSUPPORTED,
                reason = "DRM-protected content cannot be downloaded.",
            )
        }
        if (request.isProviderRestricted) {
            return DownloadPolicyResult(
                status = DownloadEligibilityStatus.PROVIDER_RESTRICTED,
                reason = "Provider restricts offline downloads for this item.",
            )
        }
        if (!UrlValidator.isSafeNetworkUrl(request.streamUrl)) {
            return DownloadPolicyResult(
                status = DownloadEligibilityStatus.FORMAT_UNSUPPORTED,
                reason = "Unsupported or unsafe stream URL.",
            )
        }
        if (!request.hasSufficientStorage) {
            return DownloadPolicyResult(
                status = DownloadEligibilityStatus.INSUFFICIENT_STORAGE,
                reason = "Not enough storage space or offline quota reached.",
            )
        }
        if (request.wifiOnlyRequired && !request.isOnUnmeteredNetwork) {
            return DownloadPolicyResult(
                status = DownloadEligibilityStatus.NETWORK_POLICY_BLOCKED,
                reason = "Wi-Fi-only download setting is enabled.",
            )
        }
        return DownloadPolicyResult(
            status = DownloadEligibilityStatus.ELIGIBLE,
            reason = "Eligible for offline download.",
        )
    }
}
