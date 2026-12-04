package com.iptv.player.feature.catalogue

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.player.data.downloads.DownloadCoordinator
import com.iptv.player.data.xtream.XtreamApiResult
import com.iptv.player.data.xtream.XtreamPlaylistImporter
import com.iptv.player.domain.model.Category
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ContentType
import com.iptv.player.domain.model.DownloadEligibilityStatus
import com.iptv.player.domain.model.DownloadPolicyResult
import com.iptv.player.domain.model.Episode
import com.iptv.player.domain.model.Favorite
import com.iptv.player.domain.model.Movie
import com.iptv.player.domain.model.Playlist
import com.iptv.player.domain.model.Series
import com.iptv.player.domain.model.WatchProgress
import com.iptv.player.domain.repository.CatalogueRepository
import com.iptv.player.domain.repository.PlaylistRepository
import com.iptv.player.domain.repository.PreferencesRepository
import com.iptv.player.domain.repository.UserActivityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

data class ActivePlayback(
    val contentId: String,
    val contentType: ContentType,
    val title: String,
    val streamUrl: String,
)

data class SeriesDetailState(
    val series: Series,
    val episodes: List<Episode> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

data class CatalogueUiState(
    val playlists: List<Playlist> = emptyList(),
    val activePlaylist: Playlist? = null,
    val liveCategories: List<Category> = emptyList(),
    val channels: List<Channel> = emptyList(),
    val selectedLiveCategoryId: String? = null,
    val movieCategories: List<Category> = emptyList(),
    val movies: List<Movie> = emptyList(),
    val selectedMovieCategoryId: String? = null,
    val seriesCategories: List<Category> = emptyList(),
    val seriesList: List<Series> = emptyList(),
    val selectedSeriesCategoryId: String? = null,
    val searchQuery: String = "",
    val favoriteIds: Set<String> = emptySet(),
    val activePlayback: ActivePlayback? = null,
    val seekIncrementSeconds: Int = 10,
    val selectedMovie: Movie? = null,
    val selectedMovieEligibility: DownloadPolicyResult? = null,
    val downloadStatusMessage: String? = null,
    val seriesDetail: SeriesDetailState? = null,
)

private data class OverlayState(
    val playback: ActivePlayback?,
    val movie: Movie?,
    val eligibility: DownloadPolicyResult?,
    val dlMsg: String?,
    val detail: SeriesDetailState?,
)

private data class CatalogueBundle(
    val playlists: List<Playlist>,
    val active: Playlist?,
    val liveCats: List<Category>,
    val channels: List<Channel>,
    val movieCats: List<Category>,
    val movies: List<Movie>,
    val seriesCats: List<Category>,
    val series: List<Series>,
    val favorites: List<Favorite>,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CatalogueViewModel @Inject constructor(
    playlistRepository: PlaylistRepository,
    private val catalogueRepository: CatalogueRepository,
    private val userActivityRepository: UserActivityRepository,
    private val xtreamImporter: XtreamPlaylistImporter,
    private val downloadCoordinator: DownloadCoordinator,
    preferencesRepository: PreferencesRepository,
    val httpClient: OkHttpClient,
) : ViewModel() {

    private val selectedPlaylistId = MutableStateFlow<String?>(null)
    private val selectedLiveCat = MutableStateFlow<String?>(null)
    private val selectedMovieCat = MutableStateFlow<String?>(null)
    private val selectedSeriesCat = MutableStateFlow<String?>(null)
    private val searchQuery = MutableStateFlow("")
    private val activePlayback = MutableStateFlow<ActivePlayback?>(null)
    private val selectedMovie = MutableStateFlow<Movie?>(null)
    private val selectedMovieEligibility = MutableStateFlow<DownloadPolicyResult?>(null)
    private val downloadStatusMessage = MutableStateFlow<String?>(null)
    private val seriesDetail = MutableStateFlow<SeriesDetailState?>(null)

    private val activePlaylistFlow = combine(
        playlistRepository.observePlaylists(),
        selectedPlaylistId,
    ) { playlists, chosenId ->
        val active = playlists.firstOrNull { it.id == chosenId }
            ?: playlists.firstOrNull { it.isDefault }
            ?: playlists.firstOrNull()
        playlists to active
    }

    private val liveDataFlow = activePlaylistFlow.flatMapLatest { (_, active) ->
        if (active == null) {
            flowOf(emptyList<Category>() to emptyList<Channel>())
        } else {
            combine(
                catalogueRepository.observeCategories(active.id, ContentType.LIVE),
                selectedLiveCat.flatMapLatest { catId ->
                    catalogueRepository.observeChannels(active.id, catId)
                },
            ) { cats, channels -> cats to channels }
        }
    }

    private val movieDataFlow = activePlaylistFlow.flatMapLatest { (_, active) ->
        if (active == null) {
            flowOf(emptyList<Category>() to emptyList<Movie>())
        } else {
            combine(
                catalogueRepository.observeCategories(active.id, ContentType.MOVIE),
                selectedMovieCat.flatMapLatest { catId ->
                    catalogueRepository.observeMovies(active.id, catId)
                },
            ) { cats, movies -> cats to movies }
        }
    }

    private val seriesDataFlow = activePlaylistFlow.flatMapLatest { (_, active) ->
        if (active == null) {
            flowOf(emptyList<Category>() to emptyList<Series>())
        } else {
            combine(
                catalogueRepository.observeCategories(active.id, ContentType.SERIES),
                selectedSeriesCat.flatMapLatest { catId ->
                    catalogueRepository.observeSeries(active.id, catId)
                },
            ) { cats, series -> cats to series }
        }
    }

    private val catalogueBundleFlow = combine(
        activePlaylistFlow,
        liveDataFlow,
        movieDataFlow,
        seriesDataFlow,
        userActivityRepository.observeFavorites(),
    ) { (playlists, active), (liveCats, channels), (movieCats, movies), (seriesCats, series), favorites ->
        CatalogueBundle(
            playlists = playlists,
            active = active,
            liveCats = liveCats,
            channels = channels,
            movieCats = movieCats,
            movies = movies,
            seriesCats = seriesCats,
            series = series,
            favorites = favorites,
        )
    }

    private val filtersFlow = combine(
        searchQuery,
        selectedLiveCat,
        selectedMovieCat,
        selectedSeriesCat,
    ) { query, liveCat, movieCat, seriesCat ->
        listOf(query, liveCat, movieCat, seriesCat)
    }

    private val overlayFlow = combine(
        activePlayback,
        selectedMovie,
        selectedMovieEligibility,
        downloadStatusMessage,
        seriesDetail,
    ) { playback, movie, eligibility, dlMsg, detail ->
        OverlayState(playback, movie, eligibility, dlMsg, detail)
    }

    val uiState: StateFlow<CatalogueUiState> = combine(
        catalogueBundleFlow,
        filtersFlow,
        overlayFlow,
        preferencesRepository.observePreferences(),
    ) { bundle, filters, overlay, prefs ->
        val query = filters[0].orEmpty()
        val liveCatId = filters[1]
        val movieCatId = filters[2]
        val seriesCatId = filters[3]
        val q = query.trim()

        val channels = if (q.isEmpty()) bundle.channels else bundle.channels.filter { it.name.contains(q, ignoreCase = true) }
        val movies = if (q.isEmpty()) bundle.movies else bundle.movies.filter { it.name.contains(q, ignoreCase = true) }
        val seriesList = if (q.isEmpty()) bundle.series else bundle.series.filter { it.name.contains(q, ignoreCase = true) }

        CatalogueUiState(
            playlists = bundle.playlists,
            activePlaylist = bundle.active,
            liveCategories = bundle.liveCats,
            channels = channels,
            selectedLiveCategoryId = liveCatId,
            movieCategories = bundle.movieCats,
            movies = movies,
            selectedMovieCategoryId = movieCatId,
            seriesCategories = bundle.seriesCats,
            seriesList = seriesList,
            selectedSeriesCategoryId = seriesCatId,
            searchQuery = query,
            favoriteIds = bundle.favorites.map { it.contentId }.toSet(),
            activePlayback = overlay.playback,
            seekIncrementSeconds = prefs.seekIncrementSeconds,
            selectedMovie = overlay.movie,
            selectedMovieEligibility = overlay.eligibility,
            downloadStatusMessage = overlay.dlMsg,
            seriesDetail = overlay.detail,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CatalogueUiState(),
    )

    fun selectLiveCategory(categoryId: String?) {
        selectedLiveCat.value = categoryId
    }

    fun selectMovieCategory(categoryId: String?) {
        selectedMovieCat.value = categoryId
    }

    fun selectSeriesCategory(categoryId: String?) {
        selectedSeriesCat.value = categoryId
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun playChannel(channel: Channel) {
        activePlayback.value = ActivePlayback(
            contentId = channel.id,
            contentType = ContentType.LIVE,
            title = channel.name,
            streamUrl = channel.streamUrlReference,
        )
    }

    fun openMovieDetail(movie: Movie) {
        selectedMovie.value = movie
        selectedMovieEligibility.value = null
        downloadStatusMessage.value = null
        viewModelScope.launch {
            selectedMovieEligibility.value = downloadCoordinator.evaluateMovieEligibility(movie)
        }
    }

    fun closeMovieDetail() {
        selectedMovie.value = null
        selectedMovieEligibility.value = null
        downloadStatusMessage.value = null
    }

    fun downloadMovie(movie: Movie) {
        viewModelScope.launch {
            val result = downloadCoordinator.enqueueMovie(movie)
            downloadStatusMessage.value = if (result.isEligible) {
                "Added \"${movie.name}\" to Downloads"
            } else {
                result.reason
            }
        }
    }

    fun downloadEpisode(episode: Episode) {
        viewModelScope.launch {
            val result = downloadCoordinator.enqueueEpisode(episode)
            downloadStatusMessage.value = if (result.isEligible) {
                "Added \"${episode.title}\" to Downloads"
            } else {
                result.reason
            }
        }
    }

    fun playMovie(movie: Movie) {
        activePlayback.value = ActivePlayback(
            contentId = movie.id,
            contentType = ContentType.MOVIE,
            title = movie.name,
            streamUrl = movie.streamUrlReference,
        )
    }

    fun playEpisode(episode: Episode) {
        activePlayback.value = ActivePlayback(
            contentId = episode.id,
            contentType = ContentType.SERIES,
            title = "S${episode.seasonNumber}E${episode.episodeNumber} • ${episode.title}",
            streamUrl = episode.streamUrlReference,
        )
    }

    fun closePlayback() {
        activePlayback.value = null
    }

    fun saveWatchProgress(contentId: String, contentType: ContentType, positionMs: Long, durationMs: Long) {
        if (contentType == ContentType.LIVE || durationMs <= 0L) return
        viewModelScope.launch {
            userActivityRepository.saveWatchProgress(
                WatchProgress(
                    contentId = contentId,
                    contentType = contentType,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    updatedAtUtcMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun toggleFavorite(contentId: String, contentType: ContentType, playlistId: String) {
        viewModelScope.launch {
            userActivityRepository.toggleFavorite(
                Favorite(
                    id = "fav_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                    contentType = contentType,
                    contentId = contentId,
                    playlistId = playlistId,
                    createdAtUtcMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun openSeriesDetail(series: Series) {
        seriesDetail.value = SeriesDetailState(series = series, isLoading = true)
        viewModelScope.launch {
            when (val res = xtreamImporter.fetchSeriesEpisodes(series)) {
                is XtreamApiResult.Failure -> {
                    seriesDetail.update { it?.copy(isLoading = false, errorMessage = res.error.message) }
                }
                is XtreamApiResult.Success -> {
                    seriesDetail.update { it?.copy(episodes = res.value, isLoading = false, errorMessage = null) }
                }
            }
        }
    }

    fun closeSeriesDetail() {
        seriesDetail.value = null
    }
}
