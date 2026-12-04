package com.iptv.player.feature.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptv.player.core.designsystem.components.DownloadProgressCard
import com.iptv.player.core.designsystem.components.OttEmptyState
import com.iptv.player.core.designsystem.theme.OttRadius
import com.iptv.player.core.designsystem.theme.OttSpacing
import com.iptv.player.domain.model.DownloadItem
import com.iptv.player.domain.model.DownloadState
import com.iptv.player.playback.media3.Media3PlayerDialog

@Composable
fun DownloadsRoute(
    modifier: Modifier = Modifier,
    viewModel: DownloadsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        StorageHeaderCard(
            usedBytes = state.usedBytes,
            wifiOnly = state.preferences.wifiOnlyDownloads,
            onToggleWifiOnly = viewModel::setWifiOnly,
        )

        if (state.downloads.isEmpty()) {
            OttEmptyState(
                title = "No offline downloads",
                subtitle = "Authorize offline VOD downloads for a playlist on the Home tab, then tap Download on any Movie or Series episode.",
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(OttSpacing.md),
                verticalArrangement = Arrangement.spacedBy(OttSpacing.sm),
            ) {
                items(state.downloads, key = { it.id }) { item ->
                    DownloadItemRow(
                        item = item,
                        onPlay = { viewModel.playOffline(item) },
                        onPause = { viewModel.pause(item.id) },
                        onResume = { viewModel.resume(item.id) },
                        onDelete = { viewModel.delete(item.id) },
                    )
                }
            }
        }
    }

    state.activeOfflinePlayback?.let { target ->
        Media3PlayerDialog(
            title = target.title,
            streamUrl = target.localUri,
            httpClient = viewModel.httpClient,
            allowLocalFile = true,
            seekIncrementSeconds = state.preferences.seekIncrementSeconds,
            onDismiss = viewModel::closeOfflinePlayback,
        )
    }
}

@Composable
private fun StorageHeaderCard(
    usedBytes: Long,
    wifiOnly: Boolean,
    onToggleWifiOnly: (Boolean) -> Unit,
) {
    val usedMb = usedBytes / (1024L * 1024L)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = OttSpacing.md, vertical = OttSpacing.sm),
        shape = RoundedCornerShape(OttRadius.card),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(OttSpacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Offline Storage", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "$usedMb MB used",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Wi-Fi only  ", style = MaterialTheme.typography.labelMedium)
                Switch(checked = wifiOnly, onCheckedChange = onToggleWifiOnly)
            }
        }
    }
}

@Composable
private fun DownloadItemRow(
    item: DownloadItem,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit,
) {
    val mbDownloaded = item.bytesDownloaded / (1024L * 1024L)
    val subtitle = when (item.state) {
        DownloadState.COMPLETED -> "$mbDownloaded MB • Ready for offline playback"
        DownloadState.FAILED -> "Failed (${item.failureCode ?: "ERROR"})"
        else -> {
            val totalMb = item.totalBytes?.let { "${it / (1024L * 1024L)} MB" } ?: "Unknown size"
            "$mbDownloaded MB / $totalMb"
        }
    }

    Column {
        DownloadProgressCard(
            title = item.title,
            state = item.state,
            progressFraction = item.progressFraction,
            subtitle = subtitle,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            when (item.state) {
                DownloadState.COMPLETED -> {
                    IconButton(onClick = onPlay) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = "Play ${item.title} offline")
                    }
                }
                DownloadState.DOWNLOADING, DownloadState.QUEUED -> {
                    IconButton(onClick = onPause) {
                        Icon(Icons.Outlined.Pause, contentDescription = "Pause ${item.title}")
                    }
                }
                DownloadState.PAUSED, DownloadState.FAILED, DownloadState.WAITING_FOR_WIFI -> {
                    IconButton(onClick = onResume) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Resume ${item.title}")
                    }
                }
                DownloadState.REMOVED -> Unit
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete ${item.title}")
            }
        }
    }
}
