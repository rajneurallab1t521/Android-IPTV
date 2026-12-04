package com.iptv.player.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.player.domain.repository.AppPreferences
import com.iptv.player.domain.repository.DownloadStorageLocation
import com.iptv.player.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = preferencesRepository.observePreferences()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AppPreferences(),
        )

    fun setSeekIncrementSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setSeekIncrementSeconds(seconds) }
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setWifiOnlyDownloads(enabled) }
    }

    fun setOfflineStorageQuotaMb(quotaMb: Long) {
        viewModelScope.launch { preferencesRepository.setOfflineStorageQuotaMb(quotaMb) }
    }

    fun setDownloadStorageLocation(location: DownloadStorageLocation, customTreeUri: String? = null) {
        viewModelScope.launch { preferencesRepository.setDownloadStorageLocation(location, customTreeUri) }
    }
}
