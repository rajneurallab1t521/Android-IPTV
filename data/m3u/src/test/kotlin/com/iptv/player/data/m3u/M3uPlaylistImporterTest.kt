package com.iptv.player.data.m3u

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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class M3uPlaylistImporterTest {

    private lateinit var server: MockWebServer
    private lateinit var playlistRepo: FakePlaylistRepository
    private lateinit var catalogueRepo: FakeCatalogueRepository
    private lateinit var credStore: FakeCredentialStore
    private lateinit var importer: M3uPlaylistImporter

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        playlistRepo = FakePlaylistRepository()
        catalogueRepo = FakeCatalogueRepository()
        credStore = FakeCredentialStore()
        importer = M3uPlaylistImporter(
            httpClient = SafeHttpClientFactory.create(),
            parser = M3uParser(),
            playlistRepository = playlistRepo,
            catalogueRepository = catalogueRepo,
            credentialStore = credStore,
            clockMs = { 12345L },
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `imports remote M3U playlist and persists credentials and catalogue`() = runTest {
        val body = """
            #EXTM3U
            #EXTINF:-1 group-title="News",News 1
            https://cdn.example.com/news1.m3u8
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(body))

        val url = server.url("/playlist.m3u8").toString()
        val result = importer.importRemoteUrl("My IPTV", url)

        assertTrue(result is M3uImportResult.Success)
        val success = result as M3uImportResult.Success
        assertEquals(1, success.channelCount)
        assertEquals(1, success.categoryCount)
        assertEquals(PlaylistStatus.CONNECTED, success.playlist.status)

        val storedCred = credStore.load(success.playlist.credentialReference)
        assertEquals(ProviderCredentials.M3uUrl(url), storedCred)
        assertEquals(1, catalogueRepo.channels.size)
    }

    @Test
    fun `refresh failure preserves last known-good catalogue`() = runTest {
        val body = """
            #EXTM3U
            #EXTINF:-1,Channel 1
            https://cdn.example.com/ch1.m3u8
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(body))

        val initial = importer.importRemoteUrl("My IPTV", server.url("/list.m3u").toString()) as M3uImportResult.Success

        server.enqueue(MockResponse().setResponseCode(500))
        val refresh = importer.refreshRemotePlaylist(initial.playlist.id)

        assertTrue(refresh is M3uImportResult.Failure)
        assertTrue((refresh as M3uImportResult.Failure).error is AppError.ProviderUnavailable)
        assertEquals(1, catalogueRepo.channels.size)
        assertEquals(PlaylistStatus.UNAVAILABLE, playlistRepo.getPlaylist(initial.playlist.id)?.status)
    }

    @Test
    fun `rejects unsafe url scheme without network request`() = runTest {
        val result = importer.importRemoteUrl("Bad", "file:///etc/passwd")
        assertTrue(result is M3uImportResult.Failure)
        assertTrue((result as M3uImportResult.Failure).error is AppError.InvalidPlaylistUrl)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `maps 401 response to AuthenticationFailed`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))
        val result = importer.importRemoteUrl("Auth", server.url("/auth.m3u").toString())
        assertTrue(result is M3uImportResult.Failure)
        assertTrue((result as M3uImportResult.Failure).error is AppError.AuthenticationFailed)
    }
}

private class FakePlaylistRepository : PlaylistRepository {
    private val store = linkedMapOf<String, Playlist>()
    private val flow = MutableStateFlow<List<Playlist>>(emptyList())

    override fun observePlaylists(): Flow<List<Playlist>> = flow
    override suspend fun getPlaylist(playlistId: String): Playlist? = store[playlistId]
    override suspend fun upsertPlaylist(playlist: Playlist) {
        store[playlist.id] = playlist
        flow.value = store.values.toList()
    }
    override suspend fun updateStatus(playlistId: String, status: PlaylistStatus, refreshedAtUtcMs: Long?) {
        val existing = store[playlistId] ?: return
        store[playlistId] = existing.copy(status = status, lastRefreshAtUtcMs = refreshedAtUtcMs ?: existing.lastRefreshAtUtcMs)
        flow.value = store.values.toList()
    }
    override suspend fun updateVodDownloadAuthorization(playlistId: String, authorized: Boolean) {
        val existing = store[playlistId] ?: return
        store[playlistId] = existing.copy(allowVodDownloads = authorized)
        flow.value = store.values.toList()
    }
    override suspend fun deletePlaylist(playlistId: String) {
        store.remove(playlistId)
        flow.value = store.values.toList()
    }
}

private class FakeCatalogueRepository : CatalogueRepository {
    val channels = mutableListOf<Channel>()
    val categories = mutableListOf<Category>()

    override fun observeCategories(playlistId: String, type: ContentType): Flow<List<Category>> =
        MutableStateFlow(categories.filter { it.playlistId == playlistId && it.type == type })
    override fun observeChannels(playlistId: String, categoryId: String?): Flow<List<Channel>> =
        MutableStateFlow(channels.filter { it.playlistId == playlistId && (categoryId == null || it.groupId == categoryId) })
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
        this.categories.removeAll { it.playlistId == playlistId }
        this.channels.removeAll { it.playlistId == playlistId }
        this.categories.addAll(categories)
        this.channels.addAll(channels)
    }
    override suspend fun searchChannels(query: String): List<Channel> = channels.filter { it.name.contains(query, ignoreCase = true) }
    override suspend fun searchMovies(query: String): List<Movie> = emptyList()
    override suspend fun searchSeries(query: String): List<Series> = emptyList()
}

private class FakeCredentialStore : CredentialStore {
    private val map = hashMapOf<String, ProviderCredentials>()
    override suspend fun save(reference: PlaylistCredentialReference, credentials: ProviderCredentials) {
        map[reference.referenceId] = credentials
    }
    override suspend fun load(reference: PlaylistCredentialReference): ProviderCredentials? = map[reference.referenceId]
    override suspend fun delete(reference: PlaylistCredentialReference) {
        map.remove(reference.referenceId)
    }
}
