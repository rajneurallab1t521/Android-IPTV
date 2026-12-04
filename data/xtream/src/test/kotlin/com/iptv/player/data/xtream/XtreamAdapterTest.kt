package com.iptv.player.data.xtream

import com.iptv.player.core.common.AppError
import com.iptv.player.core.network.SafeHttpClientFactory
import com.iptv.player.domain.model.Category
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ContentType
import com.iptv.player.domain.model.Episode
import com.iptv.player.domain.model.Movie
import com.iptv.player.domain.model.Playlist
import com.iptv.player.domain.model.PlaylistCredentialReference
import com.iptv.player.domain.model.PlaylistStatus
import com.iptv.player.domain.model.Series
import com.iptv.player.domain.repository.CatalogueRepository
import com.iptv.player.domain.repository.CredentialStore
import com.iptv.player.domain.repository.PlaylistRepository
import com.iptv.player.domain.repository.ProviderCredentials
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class XtreamAdapterTest {

    private lateinit var server: MockWebServer
    private lateinit var client: XtreamApiClient
    private lateinit var playlistRepo: InMemoryPlaylistRepo
    private lateinit var catalogueRepo: InMemoryCatalogueRepo
    private lateinit var credStore: InMemoryCredStore
    private lateinit var importer: XtreamPlaylistImporter

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        client = XtreamApiClient(SafeHttpClientFactory.create())
        playlistRepo = InMemoryPlaylistRepo()
        catalogueRepo = InMemoryCatalogueRepo()
        credStore = InMemoryCredStore()
        importer = XtreamPlaylistImporter(client, playlistRepo, catalogueRepo, credStore, clockMs = { 5000L })
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `connectAndImport loads Live, VOD, and Series with mixed JSON types`() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val url = request.requestUrl ?: return MockResponse().setResponseCode(404)
                val action = url.queryParameter("action")
                return when (action) {
                    null -> MockResponse().setBody("""{"user_info":{"username":"u1","auth":1,"status":"Active"}}""")
                    "get_live_categories" -> MockResponse().setBody("""[{"category_id":10,"category_name":"News"}]""")
                    "get_live_streams" -> MockResponse().setBody("""[{"stream_id":"100","num":"1","name":"News HD","category_id":10,"epg_channel_id":"news.hd"}]""")
                    "get_vod_categories" -> MockResponse().setBody("""[{"category_id":"20","category_name":"Action"}]""")
                    "get_vod_streams" -> MockResponse().setBody("""[{"stream_id":200,"name":"Sample VOD","category_id":"20","container_extension":"mp4"}]""")
                    "get_series_categories" -> MockResponse().setBody("""[{"category_id":30,"category_name":"Sci-Fi"}]""")
                    "get_series" -> MockResponse().setBody("""[{"series_id":300,"name":"Space Show","category_id":30,"releaseDate":"2024-05-01"}]""")
                    else -> MockResponse().setBody("[]")
                }
            }
        }

        val result = importer.connectAndImport(
            displayName = "Test Xtream",
            serverUrl = server.url("/").toString(),
            username = "u1",
            password = "p1",
        )

        assertTrue(result is XtreamImportResult.Success)
        val success = result as XtreamImportResult.Success
        assertEquals(1, success.channelCount)
        assertEquals(1, success.movieCount)
        assertEquals(1, success.seriesCount)
        assertEquals(3, catalogueRepo.categories.size)
        assertEquals("Sample VOD", catalogueRepo.movies.first().name)
        assertEquals(2024, catalogueRepo.series.first().releaseYear)
    }

    @Test
    fun `returns AuthenticationFailed when auth flag is 0`() = runTest {
        server.enqueue(MockResponse().setBody("""{"user_info":{"auth":0}}"""))
        val result = importer.connectAndImport("Bad", server.url("/").toString(), "u", "wrong")
        assertTrue(result is XtreamImportResult.Failure)
        assertTrue((result as XtreamImportResult.Failure).error is AppError.AuthenticationFailed)
    }

    @Test
    fun `maps HTTP 429 to RateLimited`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429))
        val result = importer.connectAndImport("RL", server.url("/").toString(), "u", "p")
        assertTrue(result is XtreamImportResult.Failure)
        assertTrue((result as XtreamImportResult.Failure).error is AppError.RateLimited)
    }

    @Test
    fun `rejects unsafe server URL`() = runTest {
        val result = importer.connectAndImport("BadUrl", "file:///local", "u", "p")
        assertTrue(result is XtreamImportResult.Failure)
        assertTrue((result as XtreamImportResult.Failure).error is AppError.InvalidPlaylistUrl)
        assertEquals(0, server.requestCount)
    }
}

private class InMemoryPlaylistRepo : PlaylistRepository {
    private val map = linkedMapOf<String, Playlist>()
    private val flow = MutableStateFlow<List<Playlist>>(emptyList())
    override fun observePlaylists(): Flow<List<Playlist>> = flow
    override suspend fun getPlaylist(playlistId: String): Playlist? = map[playlistId]
    override suspend fun upsertPlaylist(playlist: Playlist) { map[playlist.id] = playlist; flow.value = map.values.toList() }
    override suspend fun updateStatus(playlistId: String, status: PlaylistStatus, refreshedAtUtcMs: Long?) {
        val cur = map[playlistId] ?: return
        map[playlistId] = cur.copy(status = status)
        flow.value = map.values.toList()
    }
    override suspend fun updateVodDownloadAuthorization(playlistId: String, authorized: Boolean) {
        val cur = map[playlistId] ?: return
        map[playlistId] = cur.copy(allowVodDownloads = authorized)
        flow.value = map.values.toList()
    }
    override suspend fun deletePlaylist(playlistId: String) { map.remove(playlistId); flow.value = map.values.toList() }
}

private class InMemoryCatalogueRepo : CatalogueRepository {
    val categories = mutableListOf<Category>()
    val channels = mutableListOf<Channel>()
    val movies = mutableListOf<Movie>()
    val series = mutableListOf<Series>()

    override fun observeCategories(playlistId: String, type: ContentType): Flow<List<Category>> = MutableStateFlow(emptyList())
    override fun observeChannels(playlistId: String, categoryId: String?): Flow<List<Channel>> = MutableStateFlow(emptyList())
    override fun observeMovies(playlistId: String, categoryId: String?): Flow<List<Movie>> = MutableStateFlow(emptyList())
    override fun observeSeries(playlistId: String, categoryId: String?): Flow<List<Series>> = MutableStateFlow(emptyList())
    override fun observeEpisodes(seriesId: String): Flow<List<Episode>> = MutableStateFlow(emptyList())
    override suspend fun replacePlaylistCatalogue(
        playlistId: String,
        categories: List<Category>,
        channels: List<Channel>,
        movies: List<Movie>,
        series: List<Series>,
        episodes: List<Episode>,
    ) {
        this.categories.addAll(categories)
        this.channels.addAll(channels)
        this.movies.addAll(movies)
        this.series.addAll(series)
    }
    override suspend fun searchChannels(query: String): List<Channel> = emptyList()
    override suspend fun searchMovies(query: String): List<Movie> = emptyList()
    override suspend fun searchSeries(query: String): List<Series> = emptyList()
}

private class InMemoryCredStore : CredentialStore {
    private val map = hashMapOf<String, ProviderCredentials>()
    override suspend fun save(reference: PlaylistCredentialReference, credentials: ProviderCredentials) { map[reference.referenceId] = credentials }
    override suspend fun load(reference: PlaylistCredentialReference): ProviderCredentials? = map[reference.referenceId]
    override suspend fun delete(reference: PlaylistCredentialReference) { map.remove(reference.referenceId) }
}
