package com.iptv.player.feature.catalogue

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.iptv.player.core.designsystem.components.OttEmptyState
import com.iptv.player.core.designsystem.theme.OttRadius
import com.iptv.player.core.designsystem.theme.OttSpacing
import com.iptv.player.domain.model.Category
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ContentType
import com.iptv.player.domain.model.Episode
import com.iptv.player.domain.model.Movie
import com.iptv.player.domain.model.Series
import com.iptv.player.playback.media3.Media3PlayerDialog

@Composable
fun LiveTvRoute(
    modifier: Modifier = Modifier,
    viewModel: CatalogueViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        if (state.activePlaylist == null) {
            OttEmptyState(
                title = "No playlist connected",
                subtitle = "Add an M3U or Xtream playlist on the Home tab to browse Live TV.",
            )
        } else {
            SearchAndCategoryHeader(
                query = state.searchQuery,
                onQueryChange = viewModel::updateSearchQuery,
                categories = state.liveCategories,
                selectedCategoryId = state.selectedLiveCategoryId,
                onSelectCategory = viewModel::selectLiveCategory,
            )

            if (state.channels.isEmpty()) {
                OttEmptyState(
                    title = "No channels found",
                    subtitle = "Try another category or clear your search filter.",
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(OttSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(OttSpacing.sm),
                ) {
                    items(state.channels, key = { it.id }) { channel ->
                        ChannelRowCard(
                            channel = channel,
                            isFavorite = channel.id in state.favoriteIds,
                            onPlay = { viewModel.playChannel(channel) },
                            onToggleFavorite = {
                                viewModel.toggleFavorite(channel.id, ContentType.LIVE, channel.playlistId)
                            },
                        )
                    }
                }
            }
        }
    }

    PlaybackOverlay(state = state, viewModel = viewModel)
}

@Composable
fun MoviesRoute(
    modifier: Modifier = Modifier,
    viewModel: CatalogueViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        if (state.activePlaylist == null) {
            OttEmptyState(
                title = "No playlist connected",
                subtitle = "Add a playlist on the Home tab to browse Movies.",
            )
        } else {
            SearchAndCategoryHeader(
                query = state.searchQuery,
                onQueryChange = viewModel::updateSearchQuery,
                categories = state.movieCategories,
                selectedCategoryId = state.selectedMovieCategoryId,
                onSelectCategory = viewModel::selectMovieCategory,
            )

            if (state.movies.isEmpty()) {
                OttEmptyState(
                    title = "No movies found",
                    subtitle = "This playlist has no movies or none match your filter.",
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 140.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(OttSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(OttSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(OttSpacing.sm),
                ) {
                    items(state.movies, key = { it.id }) { movie ->
                        PosterCard(
                            title = movie.name,
                            posterUrl = movie.posterUrl,
                            isFavorite = movie.id in state.favoriteIds,
                            fallbackIcon = Icons.Outlined.Movie,
                            onClick = { viewModel.openMovieDetail(movie) },
                            onToggleFavorite = {
                                viewModel.toggleFavorite(movie.id, ContentType.MOVIE, movie.playlistId)
                            },
                        )
                    }
                }
            }
        }
    }

    state.selectedMovie?.let { movie ->
        val eligibility = state.selectedMovieEligibility ?: movie.downloadEligibility
        AlertDialog(
            onDismissRequest = viewModel::closeMovieDetail,
            title = { Text(movie.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(OttSpacing.sm)) {
                    movie.plot?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    OutlinedButton(
                        onClick = { viewModel.downloadMovie(movie) },
                        enabled = eligibility.isEligible,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null)
                        Text(
                            text = if (eligibility.isEligible) "  Download" else "  Download Unavailable",
                        )
                    }
                    if (!eligibility.isEligible) {
                        Text(
                            text = eligibility.reason,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    state.downloadStatusMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.closeMovieDetail()
                    viewModel.playMovie(movie)
                }) {
                    Text("Play")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::closeMovieDetail) {
                    Text("Close")
                }
            },
        )
    }

    PlaybackOverlay(state = state, viewModel = viewModel)
}

@Composable
fun SeriesRoute(
    modifier: Modifier = Modifier,
    viewModel: CatalogueViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        if (state.activePlaylist == null) {
            OttEmptyState(
                title = "No playlist connected",
                subtitle = "Add a playlist on the Home tab to browse Series.",
            )
        } else {
            SearchAndCategoryHeader(
                query = state.searchQuery,
                onQueryChange = viewModel::updateSearchQuery,
                categories = state.seriesCategories,
                selectedCategoryId = state.selectedSeriesCategoryId,
                onSelectCategory = viewModel::selectSeriesCategory,
            )

            if (state.seriesList.isEmpty()) {
                OttEmptyState(
                    title = "No series found",
                    subtitle = "This playlist has no series or none match your filter.",
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 140.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(OttSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(OttSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(OttSpacing.sm),
                ) {
                    items(state.seriesList, key = { it.id }) { series ->
                        PosterCard(
                            title = series.name,
                            posterUrl = series.posterUrl,
                            isFavorite = series.id in state.favoriteIds,
                            fallbackIcon = Icons.Outlined.Tv,
                            onClick = { viewModel.openSeriesDetail(series) },
                            onToggleFavorite = {
                                viewModel.toggleFavorite(series.id, ContentType.SERIES, series.playlistId)
                            },
                        )
                    }
                }
            }
        }
    }

    state.seriesDetail?.let { detail ->
        SeriesDetailDialog(
            detail = detail,
            canDownloadEpisodes = state.activePlaylist?.allowVodDownloads == true,
            statusMessage = state.downloadStatusMessage,
            onPlayEpisode = viewModel::playEpisode,
            onDownloadEpisode = viewModel::downloadEpisode,
            onDismiss = viewModel::closeSeriesDetail,
        )
    }

    PlaybackOverlay(state = state, viewModel = viewModel)
}

@Composable
private fun PlaybackOverlay(
    state: CatalogueUiState,
    viewModel: CatalogueViewModel,
) {
    val playback = state.activePlayback ?: return
    Media3PlayerDialog(
        title = playback.title,
        streamUrl = playback.streamUrl,
        httpClient = viewModel.httpClient,
        seekIncrementSeconds = state.seekIncrementSeconds,
        onSaveProgress = { pos, dur ->
            viewModel.saveWatchProgress(playback.contentId, playback.contentType, pos, dur)
        },
        onDismiss = viewModel::closePlayback,
    )
}

@Composable
private fun SearchAndCategoryHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    categories: List<Category>,
    selectedCategoryId: String?,
    onSelectCategory: (String?) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = OttSpacing.md, vertical = OttSpacing.sm),
        )
        if (categories.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = OttSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(OttSpacing.sm),
            ) {
                item {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("All") },
                    )
                }
                items(categories, key = { it.id }) { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { onSelectCategory(cat.id) },
                        label = { Text(cat.name) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelRowCard(
    channel: Channel,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay),
        shape = RoundedCornerShape(OttRadius.card),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(OttSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(OttRadius.chip)),
                contentAlignment = Alignment.Center,
            ) {
                if (channel.logoUrl != null) {
                    AsyncImage(
                        model = channel.logoUrl,
                        contentDescription = channel.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.LiveTv,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.width(OttSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                channel.channelNumber?.let { num ->
                    Text(
                        text = "Channel $num",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                    tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PosterCard(
    title: String,
    posterUrl: String?,
    isFavorite: Boolean,
    fallbackIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(OttRadius.card),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f),
                contentAlignment = Alignment.Center,
            ) {
                if (posterUrl != null) {
                    AsyncImage(
                        model = posterUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = fallbackIcon,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.align(Alignment.TopEnd),
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(OttSpacing.sm),
            )
        }
    }
}

@Composable
private fun SeriesDetailDialog(
    detail: SeriesDetailState,
    canDownloadEpisodes: Boolean,
    statusMessage: String?,
    onPlayEpisode: (Episode) -> Unit,
    onDownloadEpisode: (Episode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(detail.series.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(OttSpacing.xs)) {
                statusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                when {
                    detail.isLoading -> {
                        Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    detail.errorMessage != null -> {
                        Text(detail.errorMessage, color = MaterialTheme.colorScheme.error)
                    }
                    detail.episodes.isEmpty() -> {
                        Text("No episodes available.")
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.height(320.dp),
                            verticalArrangement = Arrangement.spacedBy(OttSpacing.xs),
                        ) {
                            items(detail.episodes, key = { it.id }) { ep ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onPlayEpisode(ep) }
                                        .padding(vertical = OttSpacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "S${ep.seasonNumber}E${ep.episodeNumber} • ${ep.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (canDownloadEpisodes) {
                                        IconButton(onClick = { onDownloadEpisode(ep) }) {
                                            Icon(Icons.Outlined.Download, contentDescription = "Download ${ep.title}")
                                        }
                                    }
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = "Play episode")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}
