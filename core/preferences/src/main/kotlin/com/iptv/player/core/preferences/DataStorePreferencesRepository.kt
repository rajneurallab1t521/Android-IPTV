package com.iptv.player.core.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.iptv.player.domain.repository.AppPreferences
import com.iptv.player.domain.repository.DownloadStorageLocation
import com.iptv.player.domain.repository.PreferencesRepository
import com.iptv.player.domain.repository.ThemePreference
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DataStorePreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : PreferencesRepository {

    override fun observePreferences(): Flow<AppPreferences> = dataStore.data.map { prefs ->
        AppPreferences(
            theme = prefs[KEY_THEME]?.let { runCatching { ThemePreference.valueOf(it) }.getOrNull() }
                ?: ThemePreference.DARK,
            wifiOnlyDownloads = prefs[KEY_WIFI_ONLY] ?: true,
            askBeforeMobileDataDownload = prefs[KEY_ASK_MOBILE_DATA] ?: true,
            maxConcurrentDownloads = (prefs[KEY_MAX_CONCURRENT] ?: 1).coerceIn(1, 2),
            offlineStorageQuotaMb = (prefs[KEY_QUOTA_MB] ?: 4096L).coerceAtLeast(256L),
            autoDeleteWatchedDownloads = prefs[KEY_AUTO_DELETE_WATCHED] ?: false,
            seekIncrementSeconds = (prefs[KEY_SEEK_INCREMENT_SEC] ?: 10).takeIf { it in ALLOWED_SEEK_SECONDS } ?: 10,
            downloadStorageLocation = prefs[KEY_DOWNLOAD_LOCATION]?.let {
                runCatching { DownloadStorageLocation.valueOf(it) }.getOrNull()
            } ?: DownloadStorageLocation.APP_INTERNAL,
            customDownloadTreeUri = prefs[KEY_CUSTOM_DOWNLOAD_URI],
        )
    }

    override suspend fun updateTheme(theme: ThemePreference) {
        dataStore.edit { it[KEY_THEME] = theme.name }
    }

    override suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        dataStore.edit { it[KEY_WIFI_ONLY] = enabled }
    }

    override suspend fun setAskBeforeMobileDataDownload(enabled: Boolean) {
        dataStore.edit { it[KEY_ASK_MOBILE_DATA] = enabled }
    }

    override suspend fun setMaxConcurrentDownloads(count: Int) {
        dataStore.edit { it[KEY_MAX_CONCURRENT] = count.coerceIn(1, 2) }
    }

    override suspend fun setOfflineStorageQuotaMb(quotaMb: Long) {
        dataStore.edit { it[KEY_QUOTA_MB] = quotaMb.coerceAtLeast(256L) }
    }

    override suspend fun setAutoDeleteWatchedDownloads(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_DELETE_WATCHED] = enabled }
    }

    override suspend fun setSeekIncrementSeconds(seconds: Int) {
        val valid = if (seconds in ALLOWED_SEEK_SECONDS) seconds else 10
        dataStore.edit { it[KEY_SEEK_INCREMENT_SEC] = valid }
    }

    override suspend fun setDownloadStorageLocation(location: DownloadStorageLocation, customTreeUri: String?) {
        dataStore.edit {
            it[KEY_DOWNLOAD_LOCATION] = location.name
            if (customTreeUri != null) {
                it[KEY_CUSTOM_DOWNLOAD_URI] = customTreeUri
            } else if (location != DownloadStorageLocation.CUSTOM_SAF_FOLDER) {
                it.remove(KEY_CUSTOM_DOWNLOAD_URI)
            }
        }
    }

    private companion object {
        val ALLOWED_SEEK_SECONDS = setOf(10, 30, 60)
        val KEY_THEME = stringPreferencesKey("theme_preference")
        val KEY_WIFI_ONLY = booleanPreferencesKey("wifi_only_downloads")
        val KEY_ASK_MOBILE_DATA = booleanPreferencesKey("ask_mobile_data_download")
        val KEY_MAX_CONCURRENT = intPreferencesKey("max_concurrent_downloads")
        val KEY_QUOTA_MB = longPreferencesKey("offline_storage_quota_mb")
        val KEY_AUTO_DELETE_WATCHED = booleanPreferencesKey("auto_delete_watched_downloads")
        val KEY_SEEK_INCREMENT_SEC = intPreferencesKey("seek_increment_seconds")
        val KEY_DOWNLOAD_LOCATION = stringPreferencesKey("download_storage_location")
        val KEY_CUSTOM_DOWNLOAD_URI = stringPreferencesKey("custom_download_tree_uri")
    }
}
