package com.iptv.player.data.downloads

import com.iptv.player.domain.model.ContentType
import com.iptv.player.domain.model.DownloadItem
import com.iptv.player.domain.model.DownloadMediaType
import com.iptv.player.domain.model.DownloadPathType
import com.iptv.player.domain.model.DownloadPolicyResult
import com.iptv.player.domain.model.DownloadState
import com.iptv.player.domain.model.Episode
import com.iptv.player.domain.model.Movie
import com.iptv.player.domain.repository.DownloadRepository
import com.iptv.player.domain.repository.DownloadStorageLocation
import com.iptv.player.domain.repository.PlaylistRepository
import com.iptv.player.domain.repository.PreferencesRepository
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class DownloadCoordinator(
    private val policy: DownloadEligibilityPolicy,
    private val storageManager: StorageManager,
    private val downloader: ProgressiveVodDownloader,
    private val downloadRepository: DownloadRepository,
    private val playlistRepository: PlaylistRepository,
    private val preferencesRepository: PreferencesRepository,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val retryDelayMs: Long = DEFAULT_RETRY_DELAY_MS,
    private val speedRefreshPauseMs: Long = DEFAULT_SPEED_REFRESH_PAUSE_MS,
) {
    @Inject
    constructor(
        policy: DownloadEligibilityPolicy,
        storageManager: StorageManager,
        downloader: ProgressiveVodDownloader,
        downloadRepository: DownloadRepository,
        playlistRepository: PlaylistRepository,
        preferencesRepository: PreferencesRepository,
    ) : this(
        policy = policy,
        storageManager = storageManager,
        downloader = downloader,
        downloadRepository = downloadRepository,
        playlistRepository = playlistRepository,
        preferencesRepository = preferencesRepository,
        ioDispatcher = Dispatchers.IO,
    )

    private data class QueuedTask(
        val downloadId: String,
        val streamUrl: String,
        val extension: String,
    )

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val queueMutex = Mutex()
    private val pendingQueue = ArrayDeque<QueuedTask>()
    private val pausedOrDeletedIds = ConcurrentHashMap.newKeySet<String>()
    private var currentActiveDownloadId: String? = null
    private var currentActiveJob: Job? = null

    suspend fun evaluateMovieEligibility(movie: Movie, isOnUnmeteredNetwork: Boolean = true): DownloadPolicyResult {
        val playlist = playlistRepository.getPlaylist(movie.playlistId)
        val prefs = preferencesRepository.observePreferences().first()
        return policy.evaluate(
            DownloadEligibilityRequest(
                contentType = ContentType.MOVIE,
                playlist = playlist,
                streamUrl = movie.streamUrlReference,
                hasSufficientStorage = storageManager.hasSpaceFor(null, prefs.downloadStorageLocation),
                wifiOnlyRequired = prefs.wifiOnlyDownloads,
                isOnUnmeteredNetwork = isOnUnmeteredNetwork,
            ),
        )
    }

    suspend fun evaluateEpisodeEligibility(episode: Episode, isOnUnmeteredNetwork: Boolean = true): DownloadPolicyResult {
        val playlist = playlistRepository.getPlaylist(episode.playlistId)
        val prefs = preferencesRepository.observePreferences().first()
        return policy.evaluate(
            DownloadEligibilityRequest(
                contentType = ContentType.SERIES,
                playlist = playlist,
                streamUrl = episode.streamUrlReference,
                hasSufficientStorage = storageManager.hasSpaceFor(null, prefs.downloadStorageLocation),
                wifiOnlyRequired = prefs.wifiOnlyDownloads,
                isOnUnmeteredNetwork = isOnUnmeteredNetwork,
            ),
        )
    }

    suspend fun enqueueMovie(movie: Movie, isOnUnmeteredNetwork: Boolean = true): DownloadPolicyResult {
        val decision = evaluateMovieEligibility(movie, isOnUnmeteredNetwork)
        if (!decision.isEligible) return decision

        val downloadId = "dl_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        val ext = movie.streamUrlReference.substringAfterLast('.', "mp4").substringBefore('?').take(8)
        val item = DownloadItem(
            id = downloadId,
            contentId = movie.id,
            playlistId = movie.playlistId,
            title = movie.name,
            mediaType = DownloadMediaType.MOVIE,
            downloadType = DownloadPathType.PROGRESSIVE_FILE,
            state = DownloadState.QUEUED,
            bytesDownloaded = 0L,
            totalBytes = null,
            localReference = movie.streamUrlReference,
            createdAtUtcMs = now,
            updatedAtUtcMs = now,
        )
        downloadRepository.upsertDownload(item)
        enqueueTask(QueuedTask(downloadId, movie.streamUrlReference, ext))
        return decision
    }

    suspend fun enqueueEpisode(episode: Episode, isOnUnmeteredNetwork: Boolean = true): DownloadPolicyResult {
        val decision = evaluateEpisodeEligibility(episode, isOnUnmeteredNetwork)
        if (!decision.isEligible) return decision

        val downloadId = "dl_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        val ext = episode.streamUrlReference.substringAfterLast('.', "mp4").substringBefore('?').take(8)
        val item = DownloadItem(
            id = downloadId,
            contentId = episode.id,
            playlistId = episode.playlistId,
            title = "S${episode.seasonNumber}E${episode.episodeNumber} • ${episode.title}",
            mediaType = DownloadMediaType.EPISODE,
            downloadType = DownloadPathType.PROGRESSIVE_FILE,
            state = DownloadState.QUEUED,
            bytesDownloaded = 0L,
            totalBytes = null,
            localReference = episode.streamUrlReference,
            createdAtUtcMs = now,
            updatedAtUtcMs = now,
        )
        downloadRepository.upsertDownload(item)
        enqueueTask(QueuedTask(downloadId, episode.streamUrlReference, ext))
        return decision
    }

    fun pauseDownload(downloadId: String) {
        pausedOrDeletedIds.add(downloadId)
        scope.launch {
            queueMutex.withLock {
                pendingQueue.removeAll { it.downloadId == downloadId }
                if (currentActiveDownloadId == downloadId) {
                    currentActiveJob?.cancel()
                }
            }
            val item = downloadRepository.getDownload(downloadId) ?: return@launch
            if (item.state != DownloadState.COMPLETED) {
                downloadRepository.updateDownloadState(
                    downloadId = downloadId,
                    state = DownloadState.PAUSED,
                    bytesDownloaded = item.bytesDownloaded,
                    totalBytes = item.totalBytes,
                    failureCode = null,
                )
            }
        }
    }

    fun resumeDownload(downloadId: String) {
        pausedOrDeletedIds.remove(downloadId)
        scope.launch {
            val item = downloadRepository.getDownload(downloadId) ?: return@launch
            val streamUrl = item.localReference ?: return@launch
            if (item.state == DownloadState.COMPLETED) return@launch
            downloadRepository.updateDownloadState(
                downloadId = downloadId,
                state = DownloadState.QUEUED,
                bytesDownloaded = item.bytesDownloaded,
                totalBytes = item.totalBytes,
                failureCode = null,
            )
            val ext = streamUrl.substringAfterLast('.', "mp4").substringBefore('?').take(8)
            enqueueTask(QueuedTask(downloadId, streamUrl, ext))
        }
    }

    fun deleteDownload(downloadId: String) {
        pausedOrDeletedIds.add(downloadId)
        scope.launch {
            queueMutex.withLock {
                pendingQueue.removeAll { it.downloadId == downloadId }
                if (currentActiveDownloadId == downloadId) {
                    currentActiveJob?.cancel()
                }
            }
            val existing = downloadRepository.getDownload(downloadId)
            storageManager.deleteFilesFor(downloadId, existing?.localReference)
            downloadRepository.deleteDownload(downloadId)
        }
    }

    fun resolveOfflineUri(item: DownloadItem): String? {
        if (item.state != DownloadState.COMPLETED) return null
        val ref = item.localReference ?: return null
        return if (ref.startsWith("file://") || ref.startsWith("content://")) ref else "file://${File(ref).absolutePath}"
    }

    fun totalUsedBytes(): Long = storageManager.totalUsedBytes()

    private fun enqueueTask(task: QueuedTask) {
        pausedOrDeletedIds.remove(task.downloadId)
        scope.launch {
            queueMutex.withLock {
                if (currentActiveDownloadId != task.downloadId &&
                    pendingQueue.none { it.downloadId == task.downloadId }
                ) {
                    pendingQueue.addLast(task)
                }
                if (currentActiveJob == null || currentActiveJob?.isActive == false) {
                    launchNextLocked()
                }
            }
        }
    }

    private fun launchNextLocked() {
        val next = pendingQueue.removeFirstOrNull() ?: run {
            currentActiveDownloadId = null
            currentActiveJob = null
            return
        }
        currentActiveDownloadId = next.downloadId
        currentActiveJob = scope.launch {
            try {
                executeWithRetryAndSpeedRefresh(next)
            } finally {
                queueMutex.withLock {
                    if (currentActiveDownloadId == next.downloadId) {
                        currentActiveDownloadId = null
                        currentActiveJob = null
                    }
                    launchNextLocked()
                }
            }
        }
    }

    private suspend fun executeWithRetryAndSpeedRefresh(task: QueuedTask) {
        var consecutiveFailures = 0
        var speedRefreshCount = 0

        while (true) {
            if (task.downloadId in pausedOrDeletedIds) return

            val prefs = preferencesRepository.observePreferences().first()
            val outcome = try {
                downloader.download(
                    downloadId = task.downloadId,
                    streamUrl = task.streamUrl,
                    extension = task.extension,
                    storageLocation = prefs.downloadStorageLocation,
                    allowSpeedRefresh = speedRefreshCount < MAX_SPEED_REFRESH_CYCLES,
                )
            } catch (_: CancellationException) {
                return
            }

            when (outcome) {
                is ProgressiveDownloadOutcome.Completed -> {
                    val existing = downloadRepository.getDownload(task.downloadId)
                    if (existing != null) {
                        val finalRef = if (
                            prefs.downloadStorageLocation == DownloadStorageLocation.CUSTOM_SAF_FOLDER &&
                            prefs.customDownloadTreeUri != null
                        ) {
                            storageManager.exportToSafFolder(
                                sourceFile = File(outcome.localFilePath),
                                treeUriString = prefs.customDownloadTreeUri!!,
                                displayTitle = existing.title,
                                extension = task.extension,
                            ) ?: "file://${outcome.localFilePath}"
                        } else {
                            "file://${outcome.localFilePath}"
                        }
                        downloadRepository.upsertDownload(
                            existing.copy(
                                state = DownloadState.COMPLETED,
                                bytesDownloaded = outcome.totalBytes,
                                totalBytes = outcome.totalBytes,
                                localReference = finalRef,
                                updatedAtUtcMs = System.currentTimeMillis(),
                                failureCode = null,
                            ),
                        )
                    }
                    return
                }

                is ProgressiveDownloadOutcome.NeedsConnectionRefresh -> {
                    speedRefreshCount++
                    consecutiveFailures = 0
                    downloadRepository.updateDownloadState(
                        downloadId = task.downloadId,
                        state = DownloadState.PAUSED,
                        bytesDownloaded = outcome.bytesDownloaded,
                        totalBytes = outcome.totalBytes,
                        failureCode = null,
                    )
                    delay(speedRefreshPauseMs)
                    if (task.downloadId in pausedOrDeletedIds) return
                }

                is ProgressiveDownloadOutcome.PausedOrCancelled -> return

                is ProgressiveDownloadOutcome.Failed -> {
                    consecutiveFailures++
                    val existing = downloadRepository.getDownload(task.downloadId)
                    if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
                        downloadRepository.updateDownloadState(
                            downloadId = task.downloadId,
                            state = DownloadState.FAILED,
                            bytesDownloaded = existing?.bytesDownloaded ?: 0L,
                            totalBytes = existing?.totalBytes,
                            failureCode = outcome.failureCode,
                        )
                        return
                    }
                    downloadRepository.updateDownloadState(
                        downloadId = task.downloadId,
                        state = DownloadState.QUEUED,
                        bytesDownloaded = existing?.bytesDownloaded ?: 0L,
                        totalBytes = existing?.totalBytes,
                        failureCode = "RETRY_${consecutiveFailures}_OF_$MAX_CONSECUTIVE_FAILURES",
                    )
                    delay(retryDelayMs)
                }
            }
        }
    }

    companion object {
        private const val MAX_CONSECUTIVE_FAILURES = 3
        private const val DEFAULT_RETRY_DELAY_MS = 5_000L
        private const val DEFAULT_SPEED_REFRESH_PAUSE_MS = 500L
        private const val MAX_SPEED_REFRESH_CYCLES = 8
    }
}
