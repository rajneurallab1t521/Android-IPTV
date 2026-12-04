package com.iptv.player.feature.playlist

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.player.core.common.UrlValidator
import com.iptv.player.data.m3u.M3uImportResult
import com.iptv.player.data.m3u.M3uPlaylistImporter
import com.iptv.player.data.xtream.XtreamImportResult
import com.iptv.player.data.xtream.XtreamPlaylistImporter
import com.iptv.player.domain.model.Playlist
import com.iptv.player.domain.model.PlaylistSourceType
import com.iptv.player.domain.repository.CredentialStore
import com.iptv.player.domain.repository.PlaylistRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AddSourceTab {
    M3U_URL,
    M3U_LOCAL,
    XTREAM,
}

data class PlaylistFormState(
    val isAddDialogOpen: Boolean = false,
    val selectedTab: AddSourceTab = AddSourceTab.M3U_URL,
    val displayName: String = "",
    val m3uUrl: String = "",
    val xtreamServerUrl: String = "",
    val xtreamUsername: String = "",
    val xtreamPassword: String = "",
    val isSubmitting: Boolean = false,
    val showHttpWarning: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

data class PlaylistUiState(
    val playlists: List<Playlist> = emptyList(),
    val form: PlaylistFormState = PlaylistFormState(),
    val pendingDownloadAuthPlaylist: Playlist? = null,
)

@HiltViewModel
class PlaylistViewModel @Inject constructor(
    private val playlistRepository: PlaylistRepository,
    private val credentialStore: CredentialStore,
    private val m3uImporter: M3uPlaylistImporter,
    private val xtreamImporter: XtreamPlaylistImporter,
) : ViewModel() {

    private val formState = MutableStateFlow(PlaylistFormState())
    private val pendingDownloadAuthPlaylist = MutableStateFlow<Playlist?>(null)

    val uiState: StateFlow<PlaylistUiState> = combine(
        playlistRepository.observePlaylists(),
        formState,
        pendingDownloadAuthPlaylist,
    ) { playlists, form, pendingAuth ->
        PlaylistUiState(
            playlists = playlists,
            form = form,
            pendingDownloadAuthPlaylist = pendingAuth,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PlaylistUiState(),
    )

    fun openAddPlaylist() {
        formState.update { it.copy(isAddDialogOpen = true, errorMessage = null, statusMessage = null) }
    }

    fun closeAddPlaylist() {
        formState.update {
            PlaylistFormState(isAddDialogOpen = false, statusMessage = it.statusMessage)
        }
    }

    fun selectTab(tab: AddSourceTab) {
        formState.update { it.copy(selectedTab = tab, errorMessage = null, showHttpWarning = false) }
    }

    fun updateDisplayName(value: String) = formState.update { it.copy(displayName = value, errorMessage = null) }
    fun updateM3uUrl(value: String) = formState.update { it.copy(m3uUrl = value, errorMessage = null) }
    fun updateXtreamServerUrl(value: String) = formState.update { it.copy(xtreamServerUrl = value, errorMessage = null) }
    fun updateXtreamUsername(value: String) = formState.update { it.copy(xtreamUsername = value, errorMessage = null) }
    fun updateXtreamPassword(value: String) = formState.update { it.copy(xtreamPassword = value, errorMessage = null) }

    fun dismissHttpWarning() = formState.update { it.copy(showHttpWarning = false) }
    fun dismissMessage() = formState.update { it.copy(statusMessage = null, errorMessage = null) }

    fun submitRemoteSource(allowInsecureHttp: Boolean = false) {
        val current = formState.value
        val targetUrl = when (current.selectedTab) {
            AddSourceTab.M3U_URL -> current.m3uUrl.trim()
            AddSourceTab.XTREAM -> current.xtreamServerUrl.trim()
            AddSourceTab.M3U_LOCAL -> return
        }

        if (!UrlValidator.isSafeNetworkUrl(targetUrl)) {
            formState.update { it.copy(errorMessage = "Enter a valid http:// or https:// URL") }
            return
        }

        if (!allowInsecureHttp && !UrlValidator.isHttps(targetUrl)) {
            formState.update { it.copy(showHttpWarning = true) }
            return
        }

        formState.update { it.copy(isSubmitting = true, showHttpWarning = false, errorMessage = null) }

        viewModelScope.launch {
            when (current.selectedTab) {
                AddSourceTab.M3U_URL -> {
                    when (val res = m3uImporter.importRemoteUrl(current.displayName, targetUrl)) {
                        is M3uImportResult.Success -> formState.value = PlaylistFormState(
                            statusMessage = "Connected \"${res.playlist.displayName}\" (${res.channelCount} channels)",
                        )
                        is M3uImportResult.Failure -> formState.update {
                            it.copy(isSubmitting = false, errorMessage = res.error.message)
                        }
                    }
                }
                AddSourceTab.XTREAM -> {
                    when (
                        val res = xtreamImporter.connectAndImport(
                            displayName = current.displayName,
                            serverUrl = targetUrl,
                            username = current.xtreamUsername.trim(),
                            password = current.xtreamPassword,
                        )
                    ) {
                        is XtreamImportResult.Success -> formState.value = PlaylistFormState(
                            statusMessage = "Connected \"${res.playlist.displayName}\" (${res.channelCount} live, ${res.movieCount} movies, ${res.seriesCount} series)",
                        )
                        is XtreamImportResult.Failure -> formState.update {
                            it.copy(isSubmitting = false, errorMessage = res.error.message)
                        }
                    }
                }
                AddSourceTab.M3U_LOCAL -> Unit
            }
        }
    }

    fun importLocalFile(uri: Uri) {
        val displayName = formState.value.displayName
        formState.update { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            when (val res = m3uImporter.importLocalUri(displayName, uri)) {
                is M3uImportResult.Success -> formState.value = PlaylistFormState(
                    statusMessage = "Imported \"${res.playlist.displayName}\" (${res.channelCount} channels)",
                )
                is M3uImportResult.Failure -> formState.update {
                    it.copy(isSubmitting = false, errorMessage = res.error.message)
                }
            }
        }
    }

    fun refreshPlaylist(playlist: Playlist) {
        viewModelScope.launch {
            val message = when (playlist.sourceType) {
                PlaylistSourceType.M3U -> when (val res = m3uImporter.refreshRemotePlaylist(playlist.id)) {
                    is M3uImportResult.Success -> "Refreshed \"${playlist.displayName}\" (${res.channelCount} channels)"
                    is M3uImportResult.Failure -> "Refresh failed: ${res.error.message}"
                }
                PlaylistSourceType.XTREAM -> when (val res = xtreamImporter.refreshPlaylist(playlist.id)) {
                    is XtreamImportResult.Success -> {
                        val warn = res.vodWarning?.let { " • VOD: $it" }.orEmpty()
                        "Refreshed \"${playlist.displayName}\" (${res.channelCount} live, ${res.movieCount} movies, ${res.seriesCount} series)$warn"
                    }
                    is XtreamImportResult.Failure -> "Refresh failed: ${res.error.message}"
                }
            }
            formState.update { it.copy(statusMessage = message) }
        }
    }

    fun requestToggleVodDownloadAuth(playlist: Playlist) {
        if (playlist.allowVodDownloads) {
            viewModelScope.launch {
                playlistRepository.updateVodDownloadAuthorization(playlist.id, false)
                formState.update { it.copy(statusMessage = "Offline VOD downloads disabled for \"${playlist.displayName}\"") }
            }
        } else {
            pendingDownloadAuthPlaylist.value = playlist
        }
    }

    fun confirmVodDownloadAuth() {
        val target = pendingDownloadAuthPlaylist.value ?: return
        pendingDownloadAuthPlaylist.value = null
        viewModelScope.launch {
            playlistRepository.updateVodDownloadAuthorization(target.id, true)
            formState.update { it.copy(statusMessage = "Offline VOD downloads authorized for \"${target.displayName}\"") }
        }
    }

    fun dismissVodDownloadAuth() {
        pendingDownloadAuthPlaylist.value = null
    }

    fun deletePlaylist(playlist: Playlist) {
        viewModelScope.launch {
            playlistRepository.deletePlaylist(playlist.id)
            credentialStore.delete(playlist.credentialReference)
            formState.update { it.copy(statusMessage = "Removed \"${playlist.displayName}\"") }
        }
    }
}
