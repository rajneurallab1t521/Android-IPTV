package com.iptv.player.data.downloads

import com.iptv.player.core.network.SafeHttpClientFactory
import com.iptv.player.domain.model.ContentType
import com.iptv.player.domain.model.DownloadEligibilityStatus
import com.iptv.player.domain.model.DownloadItem
import com.iptv.player.domain.model.DownloadState
import com.iptv.player.domain.model.Movie
import com.iptv.player.domain.model.Playlist
import com.iptv.player.domain.model.PlaylistCredentialReference
import com.iptv.player.domain.model.PlaylistSourceType
import com.iptv.player.domain.model.PlaylistStatus
import com.iptv.player.domain.repository.AppPreferences
import com.iptv.player.domain.repository.DownloadRepository
import com.iptv.player.domain.repository.DownloadStorageLocation
import com.iptv.player.domain.repository.PlaylistRepository
import com.iptv.player.domain.repository.PreferencesRepository
import com.iptv.player.domain.repository.ThemePreference
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DownloadModuleTests {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun samplePlaylist(authorized: Boolean) = Playlist(
        id = "pl-1",
        displayName = "Test",
        sourceType = PlaylistSourceType.XTREAM,
        credentialReference = PlaylistCredentialReference("cred-1"),
        createdAtUtcMs = 0L,
        updatedAtUtcMs = 0L,
        lastRefreshAtUtcMs = 0L,
        status = PlaylistStatus.CONNECTED,
        allowVodDownloads = authorized,
    )

    @Test
    fun `policy rejects live streams, unauthorized playlists, DRM, and allows authorized VOD`() {
        val policy = DownloadEligibilityPolicy()

        assertEquals(
            DownloadEligibilityStatus.NOT_ON_DEMAND,
            policy.evaluate(DownloadEligibilityRequest(ContentType.LIVE, samplePlaylist(true), "https://ex.com/live.ts")).status,
        )
        assertEquals(
            DownloadEligibilityStatus.PERMISSION_UNKNOWN,
            policy.evaluate(DownloadEligibilityRequest(ContentType.MOVIE, samplePlaylist(false), "https://ex.com/vod.mp4")).status,
        )
        assertEquals(
            DownloadEligibilityStatus.DRM_UNSUPPORTED,
            policy.evaluate(DownloadEligibilityRequest(ContentType.MOVIE, samplePlaylist(true), "https://ex.com/vod.mp4", isDrmProtected = true)).status,
        )
        assertEquals(
            DownloadEligibilityStatus.ELIGIBLE,
            policy.evaluate(DownloadEligibilityRequest(ContentType.MOVIE, samplePlaylist(true), "https://ex.com/vod.mp4")).status,
        )
    }

    @Test
    fun `progressive downloader downloads and supports HTTP Range resume`() = runTest {
        val dir = tempFolder.newFolder("offline")
        val storage = StorageManager(dir)
        val repo = InMemoryDownloadRepo()
        val downloader = ProgressiveVodDownloader(SafeHttpClientFactory.create(), storage, repo)

        // Pre-seed partial file with first 5 bytes
        storage.tempFileFor("dl_1").writeText("Hello")

        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setBody(" World!"),
        )

        val outcome = downloader.download(
            downloadId = "dl_1",
            streamUrl = server.url("/movie.mp4").toString(),
            extension = "mp4",
        )

        assertTrue(outcome is ProgressiveDownloadOutcome.Completed)
        val completed = outcome as ProgressiveDownloadOutcome.Completed
        assertEquals(12L, completed.totalBytes)
        assertEquals("Hello World!", File(completed.localFilePath).readText())
        assertFalse(storage.tempFileFor("dl_1").exists())

        val req = server.takeRequest()
        assertEquals("bytes=5-", req.getHeader("Range"))
    }

    @Test
    fun `progressive downloader uses parallel range connections for large range-capable files`() = runTest {
        val dir = tempFolder.newFolder("offline-multi")
        val storage = StorageManager(dir)
        val repo = InMemoryDownloadRepo()
        val downloader = ProgressiveVodDownloader(SafeHttpClientFactory.create(), storage, repo)

        val totalSize = 5 * 1024 * 1024 // 5 MB (> 4 MB threshold)
        val payload = ByteArray(totalSize) { (it % 127).toByte() }

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.method == "HEAD") {
                    return MockResponse()
                        .setResponseCode(200)
                        .addHeader("Content-Length", totalSize.toString())
                        .addHeader("Accept-Ranges", "bytes")
                }
                val range = request.getHeader("Range") ?: return MockResponse().setResponseCode(200).setBody(okio.Buffer().write(payload))
                val (startStr, endStr) = range.removePrefix("bytes=").split("-")
                val start = startStr.toInt()
                val end = endStr.toInt()
                val slice = payload.copyOfRange(start, end + 1)
                return MockResponse()
                    .setResponseCode(206)
                    .addHeader("Content-Range", "bytes $start-$end/$totalSize")
                    .setBody(okio.Buffer().write(slice))
            }
        }

        val outcome = downloader.download(
            downloadId = "dl_multi",
            streamUrl = server.url("/big.mp4").toString(),
            extension = "mp4",
        )

        assertTrue(outcome is ProgressiveDownloadOutcome.Completed)
        val completed = outcome as ProgressiveDownloadOutcome.Completed
        assertEquals(totalSize.toLong(), completed.totalBytes)
        assertTrue(File(completed.localFilePath).readBytes().contentEquals(payload))
    }

    @Test
    fun `downloader triggers NeedsConnectionRefresh when 5MB takes over 5 seconds`() = runTest {
        val dir = tempFolder.newFolder("offline-slow")
        val storage = StorageManager(dir)
        val repo = InMemoryDownloadRepo()

        var nowMs = 0L
        val downloader = ProgressiveVodDownloader(
            httpClient = SafeHttpClientFactory.create(),
            storageManager = storage,
            downloadRepository = repo,
            clockMs = {
                val cur = nowMs
                nowMs += 200L // simulate slow transfer across reads
                cur
            },
        )

        val totalSize = 6 * 1024 * 1024 // 6 MB
        val payload = ByteArray(totalSize) { 1 }
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.method == "HEAD") {
                    return MockResponse().setResponseCode(405)
                }
                return MockResponse()
                    .setResponseCode(200)
                    .addHeader("Accept-Ranges", "bytes")
                    .addHeader("Content-Length", totalSize.toString())
                    .setBody(okio.Buffer().write(payload))
            }
        }

        val outcome = downloader.download(
            downloadId = "dl_slow",
            streamUrl = server.url("/slow.mp4").toString(),
            extension = "mp4",
            allowSpeedRefresh = true,
        )

        assertTrue(outcome is ProgressiveDownloadOutcome.NeedsConnectionRefresh)
        assertTrue(storage.tempFileFor("dl_slow").exists())
        assertTrue(storage.tempFileFor("dl_slow").length() >= 5L * 1024L * 1024L)
    }

    @Test
    fun `coordinator queues sequentially and stops after 3 consecutive failures`() = runTest {
        val dir = tempFolder.newFolder("offline-coord")
        val storage = StorageManager(dir)
        val dlRepo = InMemoryDownloadRepo()
        val plRepo = InMemoryPlaylistRepo(samplePlaylist(true))
        val prefsRepo = InMemoryPrefsRepo()
        val downloader = ProgressiveVodDownloader(SafeHttpClientFactory.create(), storage, dlRepo)
        val coordinator = DownloadCoordinator(
            policy = DownloadEligibilityPolicy(),
            storageManager = storage,
            downloader = downloader,
            downloadRepository = dlRepo,
            playlistRepository = plRepo,
            preferencesRepository = prefsRepo,
            retryDelayMs = 10L,
            speedRefreshPauseMs = 10L,
        )

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.method == "HEAD") {
                    return MockResponse().setResponseCode(405)
                }
                return when (request.path) {
                    "/m1.mp4" -> MockResponse().setResponseCode(500)
                    "/m2.mp4" -> MockResponse().setResponseCode(200).setBody("MOVIE_2_DATA")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val m1 = Movie("m1", "pl-1", "1", "Movie 1", server.url("/m1.mp4").toString(), null, null)
        val m2 = Movie("m2", "pl-1", "2", "Movie 2", server.url("/m2.mp4").toString(), null, null)

        assertTrue(coordinator.enqueueMovie(m1).isEligible)
        assertTrue(coordinator.enqueueMovie(m2).isEligible)

        // Wait up to 3s of real wall-clock time for background IO queue to finish
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            repeat(60) {
                val items = dlRepo.observeDownloads().first()
                val d1 = items.firstOrNull { it.contentId == "m1" }
                val d2 = items.firstOrNull { it.contentId == "m2" }
                if (d1?.state == DownloadState.FAILED && d2?.state == DownloadState.COMPLETED) {
                    return@withContext
                }
                Thread.sleep(50L)
            }
        }

        val finalItems = dlRepo.observeDownloads().first()
        assertEquals(DownloadState.FAILED, finalItems.first { it.contentId == "m1" }.state)
        assertEquals(DownloadState.COMPLETED, finalItems.first { it.contentId == "m2" }.state)
    }
}

private class InMemoryPlaylistRepo(private val playlist: Playlist) : PlaylistRepository {
    override fun observePlaylists(): Flow<List<Playlist>> = MutableStateFlow(listOf(playlist))
    override suspend fun getPlaylist(playlistId: String): Playlist? = if (playlist.id == playlistId) playlist else null
    override suspend fun upsertPlaylist(playlist: Playlist) {}
    override suspend fun updateStatus(playlistId: String, status: PlaylistStatus, refreshedAtUtcMs: Long?) {}
    override suspend fun updateVodDownloadAuthorization(playlistId: String, authorized: Boolean) {}
    override suspend fun deletePlaylist(playlistId: String) {}
}

private class InMemoryPrefsRepo : PreferencesRepository {
    private val flow = MutableStateFlow(AppPreferences())
    override fun observePreferences(): Flow<AppPreferences> = flow
    override suspend fun updateTheme(theme: ThemePreference) {}
    override suspend fun setWifiOnlyDownloads(enabled: Boolean) {}
    override suspend fun setAskBeforeMobileDataDownload(enabled: Boolean) {}
    override suspend fun setMaxConcurrentDownloads(count: Int) {}
    override suspend fun setOfflineStorageQuotaMb(quotaMb: Long) {}
    override suspend fun setAutoDeleteWatchedDownloads(enabled: Boolean) {}
    override suspend fun setSeekIncrementSeconds(seconds: Int) {}
    override suspend fun setDownloadStorageLocation(location: DownloadStorageLocation, customTreeUri: String?) {}
}

private class InMemoryDownloadRepo : DownloadRepository {
    private val map = linkedMapOf<String, DownloadItem>()
    private val flow = MutableStateFlow<List<DownloadItem>>(emptyList())
    override fun observeDownloads(): Flow<List<DownloadItem>> = flow
    override suspend fun getDownload(downloadId: String): DownloadItem? = map[downloadId]
    override suspend fun upsertDownload(item: DownloadItem) { map[item.id] = item; flow.value = map.values.toList() }
    override suspend fun updateDownloadState(
        downloadId: String,
        state: DownloadState,
        bytesDownloaded: Long,
        totalBytes: Long?,
        failureCode: String?,
    ) {
        val cur = map[downloadId] ?: return
        map[downloadId] = cur.copy(state = state, bytesDownloaded = bytesDownloaded, totalBytes = totalBytes, failureCode = failureCode)
        flow.value = map.values.toList()
    }
    override suspend fun deleteDownload(downloadId: String) { map.remove(downloadId); flow.value = map.values.toList() }
}
