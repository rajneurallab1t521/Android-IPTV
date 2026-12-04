package com.iptv.player.domain.repository

import kotlinx.coroutines.flow.Flow

enum class ThemePreference {
    SYSTEM,
    DARK,
    LIGHT,
}

enum class DownloadStorageLocation {
    APP_INTERNAL,
    APP_EXTERNAL,
    CUSTOM_SAF_FOLDER,
}

data class AppPreferences(
    val theme: ThemePreference = ThemePreference.DARK,
    val wifiOnlyDownloads: Boolean = true,
    val askBeforeMobileDataDownload: Boolean = true,
    val maxConcurrentDownloads: Int = 1,
    val offlineStorageQuotaMb: Long = 4096L,
    val autoDeleteWatchedDownloads: Boolean = false,
    val seekIncrementSeconds: Int = 10,
    val downloadStorageLocation: DownloadStorageLocation = DownloadStorageLocation.APP_INTERNAL,
    val customDownloadTreeUri: String? = null,
)

interface PreferencesRepository {
    fun observePreferences(): Flow<AppPreferences>
    suspend fun updateTheme(theme: ThemePreference)
    suspend fun setWifiOnlyDownloads(enabled: Boolean)
    suspend fun setAskBeforeMobileDataDownload(enabled: Boolean)
    suspend fun setMaxConcurrentDownloads(count: Int)
    suspend fun setOfflineStorageQuotaMb(quotaMb: Long)
    suspend fun setAutoDeleteWatchedDownloads(enabled: Boolean)
    suspend fun setSeekIncrementSeconds(seconds: Int)
    suspend fun setDownloadStorageLocation(location: DownloadStorageLocation, customTreeUri: String? = null)
}
