package com.iptv.player.feature.playlist

import com.iptv.player.core.network.SafeHttpClientFactory
import com.iptv.player.data.m3u.M3uParser
import com.iptv.player.data.m3u.M3uPlaylistImporter
import com.iptv.player.data.xtream.XtreamApiClient
import com.iptv.player.data.xtream.XtreamPlaylistImporter
import com.iptv.player.domain.model.Category
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ContentType
import com.iptv.player.domain.model.Episode
import com.iptv.player.domain.model.Movie
import com.iptv.player.domain.model.Playlist
import com.iptv.player.domain.model.PlaylistCredentialReference
import com.iptv.player.domain.model.PlaylistSourceType
import com.iptv.player.domain.model.PlaylistStatus
import com.iptv.player.domain.model.Series
import com.iptv.player.domain.repository.CatalogueRepository
import com.iptv.player.domain.repository.CredentialStore
import com.iptv.player.domain.repository.PlaylistRepository
import com.iptv.player.domain.repository.ProviderCredentials
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlaylistViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var playlistRepo: FakePlaylistRepo
    private lateinit var credStore: FakeCredStore
    private lateinit var viewModel: PlaylistViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        playlistRepo = FakePlaylistRepo()
        credStore = FakeCredStore()
        val httpClient = SafeHttpClientFactory.create()
        val catalogueRepo = FakeCatalogueRepo()
        viewModel = PlaylistViewModel(
            playlistRepository = playlistRepo,
            credentialStore = credStore,
            m3uImporter = M3uPlaylistImporter(
                httpClient = httpClient,
                parser = M3uParser(),
                playlistRepository = playlistRepo,
                catalogueRepository = catalogueRepo,
                credentialStore = credStore,
            ),
            xtreamImporter = XtreamPlaylistImporter(
                apiClient = XtreamApiClient(httpClient),
                playlistRepository = playlistRepo,
                catalogueRepository = catalogueRepo,
                credentialStore = credStore,
            ),
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `http url triggers warning dialog before connecting`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        viewModel.openAddPlaylist()
        viewModel.selectTab(AddSourceTab.M3U_URL)
        viewModel.updateM3uUrl("http://example.com/list.m3u8")

        viewModel.submitRemoteSource(allowInsecureHttp = false)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.form.showHttpWarning)
        assertFalse(viewModel.uiState.value.form.isSubmitting)
    }

    @Test
    fun `invalid url sets errorMessage without warning dialog`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        viewModel.openAddPlaylist()
        viewModel.selectTab(AddSourceTab.M3U_URL)
        viewModel.updateM3uUrl("javascript:alert(1)")

        viewModel.submitRemoteSource(allowInsecureHttp = false)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.form.showHttpWarning)
        assertEquals("Enter a valid http:// or https:// URL", viewModel.uiState.value.form.errorMessage)
    }

    @Test
    fun `deletePlaylist removes both playlist record and stored credentials`() = runTest {
        val ref = PlaylistCredentialReference("cred_1")
        val playlist = Playlist(
            id = "pl_1",
            displayName = "Test",
            sourceType = PlaylistSourceType.M3U,
            credentialReference = ref,
            createdAtUtcMs = 1L,
            updatedAtUtcMs = 1L,
            lastRefreshAtUtcMs = 1L,
            status = PlaylistStatus.CONNECTED,
        )
        credStore.save(ref, ProviderCredentials.M3uUrl("https://example.com/a.m3u"))
        playlistRepo.upsertPlaylist(playlist)

        viewModel.deletePlaylist(playlist)
        advanceUntilIdle()

        assertNull(playlistRepo.getPlaylist("pl_1"))
        assertNull(credStore.load(ref))
    }
}

private class FakePlaylistRepo : PlaylistRepository {
    private val map = linkedMapOf<String, Playlist>()
    private val flow = MutableStateFlow<List<Playlist>>(emptyList())
    override fun observePlaylists(): Flow<List<Playlist>> = flow
    override suspend fun getPlaylist(playlistId: String): Playlist? = map[playlistId]
    override suspend fun upsertPlaylist(playlist: Playlist) {
        map[playlist.id] = playlist
        flow.value = map.values.toList()
    }
    override suspend fun updateStatus(playlistId: String, status: PlaylistStatus, refreshedAtUtcMs: Long?) {}
    override suspend fun updateVodDownloadAuthorization(playlistId: String, authorized: Boolean) {}
    override suspend fun deletePlaylist(playlistId: String) {
        map.remove(playlistId)
        flow.value = map.values.toList()
    }
}

private class FakeCatalogueRepo : CatalogueRepository {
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
    ) {}
    override suspend fun searchChannels(query: String): List<Channel> = emptyList()
    override suspend fun searchMovies(query: String): List<Movie> = emptyList()
    override suspend fun searchSeries(query: String): List<Series> = emptyList()
}

private class FakeCredStore : CredentialStore {
    private val map = hashMapOf<String, ProviderCredentials>()
    override suspend fun save(reference: PlaylistCredentialReference, credentials: ProviderCredentials) {
        map[reference.referenceId] = credentials
    }
    override suspend fun load(reference: PlaylistCredentialReference): ProviderCredentials? = map[reference.referenceId]
    override suspend fun delete(reference: PlaylistCredentialReference) {
        map.remove(reference.referenceId)
    }
}
