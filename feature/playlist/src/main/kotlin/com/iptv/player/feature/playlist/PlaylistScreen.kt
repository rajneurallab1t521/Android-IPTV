package com.iptv.player.feature.playlist

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptv.player.core.designsystem.components.OttEmptyState
import com.iptv.player.core.designsystem.theme.OttColors
import com.iptv.player.core.designsystem.theme.OttRadius
import com.iptv.player.core.designsystem.theme.OttSpacing
import com.iptv.player.domain.model.Playlist
import com.iptv.player.domain.model.PlaylistStatus

@Composable
fun PlaylistRoute(
    modifier: Modifier = Modifier,
    viewModel: PlaylistViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importLocalFile(uri)
        }
    }

    LaunchedEffect(state.form.statusMessage) {
        val msg = state.form.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissMessage()
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::openAddPlaylist) {
                Icon(Icons.Outlined.Add, contentDescription = "Add playlist")
            }
        },
    ) { padding ->
        if (state.playlists.isEmpty()) {
            OttEmptyState(
                title = "No playlists connected",
                subtitle = "Add an M3U/M3U8 playlist (URL or local file) or connect an Xtream Codes account.",
                actionLabel = "Add Playlist",
                onAction = viewModel::openAddPlaylist,
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(OttSpacing.md),
                verticalArrangement = Arrangement.spacedBy(OttSpacing.sm),
            ) {
                items(state.playlists, key = { it.id }) { playlist ->
                    PlaylistCard(
                        playlist = playlist,
                        onToggleDownloadAuth = { viewModel.requestToggleVodDownloadAuth(playlist) },
                        onRefresh = { viewModel.refreshPlaylist(playlist) },
                        onDelete = { viewModel.deletePlaylist(playlist) },
                    )
                }
            }
        }
    }

    if (state.form.isAddDialogOpen) {
        AddPlaylistDialog(
            form = state.form,
            onDismiss = viewModel::closeAddPlaylist,
            onSelectTab = viewModel::selectTab,
            onDisplayNameChange = viewModel::updateDisplayName,
            onM3uUrlChange = viewModel::updateM3uUrl,
            onXtreamServerChange = viewModel::updateXtreamServerUrl,
            onXtreamUserChange = viewModel::updateXtreamUsername,
            onXtreamPasswordChange = viewModel::updateXtreamPassword,
            onSubmitRemote = { viewModel.submitRemoteSource(allowInsecureHttp = false) },
            onPickLocalFile = {
                openDocumentLauncher.launch(arrayOf("audio/x-mpegurl", "application/vnd.apple.mpegurl", "*/*"))
            },
        )
    }

    state.pendingDownloadAuthPlaylist?.let { playlist ->
        AlertDialog(
            onDismissRequest = viewModel::dismissVodDownloadAuth,
            title = { Text("Authorize Offline VOD Downloads") },
            text = {
                Text(
                    "Confirm that you are authorized to access \"${playlist.displayName}\" and that your provider's terms permit offline copies of VOD Movies and Series episodes. Live TV and DRM-protected streams remain non-downloadable.",
                )
            },
            confirmButton = {
                Button(onClick = viewModel::confirmVodDownloadAuth) {
                    Text("I Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissVodDownloadAuth) {
                    Text("Cancel")
                }
            },
        )
    }

    if (state.form.showHttpWarning) {
        AlertDialog(
            onDismissRequest = viewModel::dismissHttpWarning,
            title = { Text("Unencrypted HTTP URL") },
            text = {
                Text(
                    "This URL uses unencrypted HTTP instead of HTTPS. Credentials and playlist data sent over HTTP are not encrypted in transit. Continue anyway?",
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.submitRemoteSource(allowInsecureHttp = true) }) {
                    Text("Connect Anyway")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissHttpWarning) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun PlaylistCard(
    playlist: Playlist,
    onToggleDownloadAuth: () -> Unit,
    onRefresh: () -> Unit,
    onDelete: () -> Unit,
) {
    val statusColor = when (playlist.status) {
        PlaylistStatus.CONNECTED -> OttColors.SuccessGreen
        PlaylistStatus.REFRESHING -> MaterialTheme.colorScheme.primary
        PlaylistStatus.NEEDS_ATTENTION -> OttColors.WarningAmber
        PlaylistStatus.UNAVAILABLE -> MaterialTheme.colorScheme.error
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(OttRadius.card),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(OttSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(OttSpacing.xs))
                Text(
                    text = "${playlist.sourceType.name} • ${playlist.status.name.replace('_', ' ')}",
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor,
                )
            }
            Row {
                IconButton(onClick = onToggleDownloadAuth) {
                    Icon(
                        imageVector = if (playlist.allowVodDownloads) Icons.Outlined.DownloadDone else Icons.Outlined.Download,
                        contentDescription = if (playlist.allowVodDownloads) "VOD downloads authorized" else "Authorize VOD downloads",
                        tint = if (playlist.allowVodDownloads) OttColors.SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh ${playlist.displayName}")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete ${playlist.displayName}")
                }
            }
        }
    }
}

@Composable
private fun AddPlaylistDialog(
    form: PlaylistFormState,
    onDismiss: () -> Unit,
    onSelectTab: (AddSourceTab) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onM3uUrlChange: (String) -> Unit,
    onXtreamServerChange: (String) -> Unit,
    onXtreamUserChange: (String) -> Unit,
    onXtreamPasswordChange: (String) -> Unit,
    onSubmitRemote: () -> Unit,
    onPickLocalFile: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!form.isSubmitting) onDismiss() },
        title = { Text("Add Playlist Source") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(OttSpacing.sm)) {
                TabRow(selectedTabIndex = form.selectedTab.ordinal) {
                    Tab(
                        selected = form.selectedTab == AddSourceTab.M3U_URL,
                        onClick = { onSelectTab(AddSourceTab.M3U_URL) },
                        text = { Text("M3U URL") },
                    )
                    Tab(
                        selected = form.selectedTab == AddSourceTab.M3U_LOCAL,
                        onClick = { onSelectTab(AddSourceTab.M3U_LOCAL) },
                        text = { Text("Local File") },
                    )
                    Tab(
                        selected = form.selectedTab == AddSourceTab.XTREAM,
                        onClick = { onSelectTab(AddSourceTab.XTREAM) },
                        text = { Text("Xtream") },
                    )
                }

                OutlinedTextField(
                    value = form.displayName,
                    onValueChange = onDisplayNameChange,
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    enabled = !form.isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )

                when (form.selectedTab) {
                    AddSourceTab.M3U_URL -> {
                        OutlinedTextField(
                            value = form.m3uUrl,
                            onValueChange = onM3uUrlChange,
                            label = { Text("M3U / M3U8 URL") },
                            placeholder = { Text("https://example.com/playlist.m3u8") },
                            singleLine = true,
                            enabled = !form.isSubmitting,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    AddSourceTab.M3U_LOCAL -> {
                        OutlinedButton(
                            onClick = onPickLocalFile,
                            enabled = !form.isSubmitting,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                            Text("  Choose .m3u or .m3u8 file")
                        }
                    }
                    AddSourceTab.XTREAM -> {
                        OutlinedTextField(
                            value = form.xtreamServerUrl,
                            onValueChange = onXtreamServerChange,
                            label = { Text("Server URL") },
                            placeholder = { Text("https://panel.example.com") },
                            singleLine = true,
                            enabled = !form.isSubmitting,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = form.xtreamUsername,
                            onValueChange = onXtreamUserChange,
                            label = { Text("Username") },
                            singleLine = true,
                            enabled = !form.isSubmitting,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = form.xtreamPassword,
                            onValueChange = onXtreamPasswordChange,
                            label = { Text("Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            enabled = !form.isSubmitting,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (form.isSubmitting) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OttSpacing.sm),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.padding(4.dp))
                        Text("Connecting and parsing...", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                if (form.errorMessage != null) {
                    Text(
                        text = form.errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            if (form.selectedTab != AddSourceTab.M3U_LOCAL) {
                Button(
                    onClick = onSubmitRemote,
                    enabled = !form.isSubmitting,
                ) {
                    Text("Connect")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !form.isSubmitting,
            ) {
                Text("Cancel")
            }
        },
    )
}
