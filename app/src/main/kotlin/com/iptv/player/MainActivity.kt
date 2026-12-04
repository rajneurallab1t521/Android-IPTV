package com.iptv.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.iptv.player.core.designsystem.components.DownloadProgressCard
import com.iptv.player.core.designsystem.components.OttEmptyState
import com.iptv.player.core.designsystem.theme.IptvPlayerTheme
import com.iptv.player.core.designsystem.theme.OttSpacing
import com.iptv.player.domain.model.DownloadItem
import com.iptv.player.domain.model.DownloadMediaType
import com.iptv.player.domain.model.DownloadPathType
import com.iptv.player.domain.model.DownloadState
import com.iptv.player.feature.catalogue.LiveTvRoute
import com.iptv.player.feature.catalogue.MoviesRoute
import com.iptv.player.feature.catalogue.SeriesRoute
import com.iptv.player.feature.downloads.DownloadsRoute
import com.iptv.player.feature.playlist.PlaylistRoute
import com.iptv.player.feature.settings.SettingsDialog
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            IptvPlayerTheme {
                IptvAppShell(useNavigationRail = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact)
            }
        }
    }
}

private enum class TopDestination(
    val label: String,
    val icon: ImageVector,
) {
    HOME("Home", Icons.Outlined.Home),
    LIVE_TV("Live TV", Icons.Outlined.LiveTv),
    MOVIES("Movies", Icons.Outlined.Movie),
    SERIES("Series", Icons.Outlined.Tv),
    DOWNLOADS("Downloads", Icons.Outlined.Download),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IptvAppShell(useNavigationRail: Boolean) {
    var selectedDestination by rememberSaveable { mutableStateOf(TopDestination.HOME) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(selectedDestination.label) },
                actions = {
                    IconButton(onClick = { /* Wired in Search milestone */ }) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search")
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                    }
                },
            )
        },
        bottomBar = {
            if (!useNavigationRail) {
                NavigationBar {
                    TopDestination.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = selectedDestination == destination,
                            onClick = { selectedDestination = destination },
                            icon = { Icon(destination.icon, contentDescription = destination.label) },
                            label = { Text(destination.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (useNavigationRail) {
                NavigationRail {
                    TopDestination.entries.forEach { destination ->
                        NavigationRailItem(
                            selected = selectedDestination == destination,
                            onClick = { selectedDestination = destination },
                            icon = { Icon(destination.icon, contentDescription = destination.label) },
                            label = { Text(destination.label) },
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                when (selectedDestination) {
                    TopDestination.HOME -> PlaylistRoute()
                    TopDestination.LIVE_TV -> LiveTvRoute()
                    TopDestination.MOVIES -> MoviesRoute()
                    TopDestination.SERIES -> SeriesRoute()
                    TopDestination.DOWNLOADS -> DownloadsRoute()
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(onDismiss = { showSettings = false })
    }
}
