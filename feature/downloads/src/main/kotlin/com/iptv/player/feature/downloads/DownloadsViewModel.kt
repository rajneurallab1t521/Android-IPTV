package com.iptv.player.feature.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.player.data.downloads.DownloadCoordinator
import com.iptv.player.domain.model.DownloadItem
import com.iptv.player.domain.repository.AppPreferences
import com.iptv.player.domain.repository.DownloadRepository
import com.iptv.player.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

data class OfflinePlaybackTarget(
    val title: String,
    val localUri: String,
)

data class DownloadsUiState(
    val downloads: List<DownloadItem> = emptyList(),
    val preferences: AppPreferences = AppPreferences(),
    val usedBytes: Long = 0L,
    val activeOfflinePlayback: OfflinePlaybackTarget? = null,
)

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    downloadRepository: DownloadRepository,
    private val preferencesRepository: PreferencesRepository,
    private val downloadCoordinator: DownloadCoordinator,
    val httpClient: OkHttpClient,
) : ViewModel() {

    private val activeOfflinePlayback = MutableStateFlow<OfflinePlaybackTarget?>(null)

    val uiState: StateFlow<DownloadsUiState> = combine(
        downloadRepository.observeDownloads(),
        preferencesRepository.observePreferences(),
        activeOfflinePlayback,
    ) { items, prefs, playback ->
        DownloadsUiState(
            downloads = items,
            preferences = prefs,
            usedBytes = downloadCoordinator.totalUsedBytes(),
            activeOfflinePlayback = playback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DownloadsUiState(),
    )

    fun pause(downloadId: String) = downloadCoordinator.pauseDownload(downloadId)
    fun resume(downloadId: String) = downloadCoordinator.resumeDownload(downloadId)
    fun delete(downloadId: String) = downloadCoordinator.deleteDownload(downloadId)

    fun setWifiOnly(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setWifiOnlyDownloads(enabled) }
    }

    fun playOffline(item: DownloadItem) {
        val uri = downloadCoordinator.resolveOfflineUri(item) ?: return
        activeOfflinePlayback.value = OfflinePlaybackTarget(title = item.title, localUri = uri)
    }

    fun closeOfflinePlayback() {
        activeOfflinePlayback.value = null
    }
}
