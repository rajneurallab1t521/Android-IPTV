package com.iptv.player.core.common

/**
 * Validates user-supplied URLs to reject dangerous or unsupported schemes
 * before any network or playback action occurs.
 */
object UrlValidator {
    private val ALLOWED_NETWORK_SCHEMES = setOf("http", "https")

    fun isSafeNetworkUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        val schemeEnd = trimmed.indexOf("://")
        if (schemeEnd <= 0) return false
        val scheme = trimmed.substring(0, schemeEnd).lowercase()
        return scheme in ALLOWED_NETWORK_SCHEMES
    }

    fun isHttps(rawUrl: String): Boolean =
        rawUrl.trim().lowercase().startsWith("https://")
}
