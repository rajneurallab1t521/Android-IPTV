package com.iptv.player.feature.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptv.player.core.designsystem.theme.OttSpacing
import com.iptv.player.domain.repository.DownloadStorageLocation

@Composable
fun SettingsDialog(
    onDismiss: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            viewModel.setDownloadStorageLocation(DownloadStorageLocation.CUSTOM_SAF_FOLDER, uri.toString())
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(OttSpacing.md),
            ) {
                Text("Player Seek Interval", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(OttSpacing.sm)) {
                    listOf(10, 30, 60).forEach { seconds ->
                        FilterChip(
                            selected = prefs.seekIncrementSeconds == seconds,
                            onClick = { viewModel.setSeekIncrementSeconds(seconds) },
                            label = { Text("${seconds}s") },
                        )
                    }
                }

                HorizontalDivider()

                Text("Download Storage Location", style = MaterialTheme.typography.titleMedium)
                Column(verticalArrangement = Arrangement.spacedBy(OttSpacing.xs)) {
                    FilterChip(
                        selected = prefs.downloadStorageLocation == DownloadStorageLocation.APP_INTERNAL,
                        onClick = { viewModel.setDownloadStorageLocation(DownloadStorageLocation.APP_INTERNAL) },
                        label = { Text("App Internal Storage") },
                    )
                    FilterChip(
                        selected = prefs.downloadStorageLocation == DownloadStorageLocation.APP_EXTERNAL,
                        onClick = { viewModel.setDownloadStorageLocation(DownloadStorageLocation.APP_EXTERNAL) },
                        label = { Text("App External / SD Storage") },
                    )
                    FilterChip(
                        selected = prefs.downloadStorageLocation == DownloadStorageLocation.CUSTOM_SAF_FOLDER,
                        onClick = { folderPickerLauncher.launch(null) },
                        label = { Text("Custom Folder (SAF)") },
                    )
                    if (prefs.downloadStorageLocation == DownloadStorageLocation.CUSTOM_SAF_FOLDER) {
                        Text(
                            text = prefs.customDownloadTreeUri ?: "No folder selected",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = { folderPickerLauncher.launch(null) }) {
                            Text("Change Folder")
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Wi-Fi Only Downloads", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = prefs.wifiOnlyDownloads,
                        onCheckedChange = viewModel::setWifiOnlyDownloads,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        },
    )
}
