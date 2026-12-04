package com.iptv.player.data.downloads

import com.iptv.player.core.common.UrlValidator
import com.iptv.player.core.network.awaitCancellable
import com.iptv.player.domain.model.DownloadState
import com.iptv.player.domain.repository.DownloadRepository
import com.iptv.player.domain.repository.DownloadStorageLocation
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface ProgressiveDownloadOutcome {
    data class Completed(val localFilePath: String, val totalBytes: Long) : ProgressiveDownloadOutcome
    data class NeedsConnectionRefresh(val bytesDownloaded: Long, val totalBytes: Long?) : ProgressiveDownloadOutcome
    data object PausedOrCancelled : ProgressiveDownloadOutcome
    data class Failed(val failureCode: String) : ProgressiveDownloadOutcome
}

class ProgressiveVodDownloader(
    private val httpClient: OkHttpClient,
    private val storageManager: StorageManager,
    private val downloadRepository: DownloadRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val maxFileBytes: Long = 8L * 1024L * 1024L * 1024L,
    private val clockMs: () -> Long = System::currentTimeMillis,
) {
    @Inject
    constructor(
        httpClient: OkHttpClient,
        storageManager: StorageManager,
        downloadRepository: DownloadRepository,
    ) : this(httpClient, storageManager, downloadRepository, Dispatchers.IO)

    suspend fun download(
        downloadId: String,
        streamUrl: String,
        extension: String = "mp4",
        storageLocation: DownloadStorageLocation = DownloadStorageLocation.APP_INTERNAL,
        allowSpeedRefresh: Boolean = true,
    ): ProgressiveDownloadOutcome = withContext(ioDispatcher) {
        if (!UrlValidator.isSafeNetworkUrl(streamUrl)) {
            return@withContext ProgressiveDownloadOutcome.Failed("INVALID_URL")
        }

        val tempFile = storageManager.tempFileFor(downloadId, storageLocation)
        val finalFile = storageManager.finalFileFor(downloadId, extension, storageLocation)
        val existingBytes = if (tempFile.exists()) tempFile.length() else 0L

        // For fresh downloads, probe HEAD to check if multi-range parallel download is supported.
        if (existingBytes == 0L) {
            val probe = probeHead(streamUrl)
            if (probe != null && probe.acceptsRanges && probe.contentLength in MULTI_RANGE_MIN_BYTES..maxFileBytes) {
                if (!storageManager.hasSpaceFor(probe.contentLength, storageLocation)) {
                    return@withContext ProgressiveDownloadOutcome.Failed("INSUFFICIENT_STORAGE")
                }
                val multiOutcome = downloadMultiRange(
                    downloadId = downloadId,
                    streamUrl = streamUrl,
                    totalBytes = probe.contentLength,
                    tempFile = tempFile,
                    finalFile = finalFile,
                )
                if (multiOutcome != null) {
                    return@withContext multiOutcome
                }
                // Fall back to single-stream download if server rejected range requests.
                if (tempFile.exists()) tempFile.delete()
            }
        }

        downloadSingleStream(
            downloadId = downloadId,
            streamUrl = streamUrl,
            tempFile = tempFile,
            finalFile = finalFile,
            existingBytes = existingBytes,
            storageLocation = storageLocation,
            allowSpeedRefresh = allowSpeedRefresh,
        )
    }

    private data class HeadProbe(val contentLength: Long, val acceptsRanges: Boolean)

    private suspend fun probeHead(streamUrl: String): HeadProbe? {
        val req = Request.Builder().url(streamUrl).head().build()
        return runCatching {
            httpClient.newCall(req).awaitCancellable().use { resp ->
                if (!resp.isSuccessful) return@use null
                val len = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                val acceptRanges = resp.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
                if (len > 0L) HeadProbe(len, acceptRanges) else null
            }
        }.getOrNull()
    }

    private suspend fun downloadMultiRange(
        downloadId: String,
        streamUrl: String,
        totalBytes: Long,
        tempFile: File,
        finalFile: File,
    ): ProgressiveDownloadOutcome? = try {
        RandomAccessFile(tempFile, "rw").use { raf ->
            raf.setLength(totalBytes)
        }
        downloadRepository.updateDownloadState(
            downloadId = downloadId,
            state = DownloadState.DOWNLOADING,
            bytesDownloaded = 0L,
            totalBytes = totalBytes,
            failureCode = null,
        )

        val downloadedCounter = AtomicLong(0L)
        val lastReportTimeMs = AtomicLong(System.currentTimeMillis())
        val chunkCount = PARALLEL_CONNECTIONS
        val chunkSize = totalBytes / chunkCount

        coroutineScope {
            val jobs = (0 until chunkCount).map { idx ->
                val start = idx * chunkSize
                val end = if (idx == chunkCount - 1) totalBytes - 1 else (start + chunkSize - 1)
                async(ioDispatcher) {
                    val req = Request.Builder()
                        .url(streamUrl)
                        .header("Range", "bytes=$start-$end")
                        .get()
                        .build()
                    httpClient.newCall(req).awaitCancellable().use { resp ->
                        if (resp.code != 206) throw RangeUnsupportedException()
                        val body = resp.body ?: throw IOException("Empty range body")
                        val buf = ByteArray(READ_BUFFER_BYTES)
                        RandomAccessFile(tempFile, "rw").use { raf ->
                            raf.seek(start)
                            body.byteStream().use { input ->
                                while (true) {
                                    currentCoroutineContext().ensureActive()
                                    val read = input.read(buf)
                                    if (read == -1) break
                                    raf.write(buf, 0, read)
                                    val totalNow = downloadedCounter.addAndGet(read.toLong())
                                    val nowMs = System.currentTimeMillis()
                                    val prevMs = lastReportTimeMs.get()
                                    if (nowMs - prevMs >= PROGRESS_INTERVAL_MS &&
                                        lastReportTimeMs.compareAndSet(prevMs, nowMs)
                                    ) {
                                        downloadRepository.updateDownloadState(
                                            downloadId = downloadId,
                                            state = DownloadState.DOWNLOADING,
                                            bytesDownloaded = totalNow.coerceAtMost(totalBytes),
                                            totalBytes = totalBytes,
                                            failureCode = null,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            jobs.awaitAll()
        }

        if (finalFile.exists()) finalFile.delete()
        if (!tempFile.renameTo(finalFile)) {
            ProgressiveDownloadOutcome.Failed("FINALIZE_FAILED")
        } else {
            ProgressiveDownloadOutcome.Completed(finalFile.absolutePath, totalBytes)
        }
    } catch (_: RangeUnsupportedException) {
        null
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: IOException) {
        ProgressiveDownloadOutcome.Failed("NETWORK_ERROR")
    }

    private suspend fun downloadSingleStream(
        downloadId: String,
        streamUrl: String,
        tempFile: File,
        finalFile: File,
        existingBytes: Long,
        storageLocation: DownloadStorageLocation,
        allowSpeedRefresh: Boolean,
    ): ProgressiveDownloadOutcome {
        val reqBuilder = Request.Builder().url(streamUrl).get()
        if (existingBytes > 0L) {
            reqBuilder.header("Range", "bytes=$existingBytes-")
        }

        return try {
            httpClient.newCall(reqBuilder.build()).awaitCancellable().use { response ->
                val isPartial = response.code == 206
                if (response.code != 200 && !isPartial) {
                    return ProgressiveDownloadOutcome.Failed("HTTP_${response.code}")
                }

                val body = response.body
                    ?: return ProgressiveDownloadOutcome.Failed("EMPTY_BODY")

                val contentLength = body.contentLength()
                val totalBytes = when {
                    isPartial && contentLength > 0L -> existingBytes + contentLength
                    !isPartial && contentLength > 0L -> contentLength
                    else -> null
                }

                if (totalBytes != null && totalBytes > maxFileBytes) {
                    return ProgressiveDownloadOutcome.Failed("FILE_TOO_LARGE")
                }

                val remainingNeeded = totalBytes?.let { (it - if (isPartial) existingBytes else 0L).coerceAtLeast(0L) }
                if (!storageManager.hasSpaceFor(remainingNeeded, storageLocation)) {
                    return ProgressiveDownloadOutcome.Failed("INSUFFICIENT_STORAGE")
                }

                val append = isPartial && existingBytes > 0L
                var bytesWritten = if (append) existingBytes else 0L
                downloadRepository.updateDownloadState(
                    downloadId = downloadId,
                    state = DownloadState.DOWNLOADING,
                    bytesDownloaded = bytesWritten,
                    totalBytes = totalBytes,
                    failureCode = null,
                )

                val buffer = ByteArray(READ_BUFFER_BYTES)
                var lastReportMs = clockMs()
                var lastReportedBytes = bytesWritten
                val speedWindowStartMs = lastReportMs
                val speedWindowStartBytes = bytesWritten
                val canResumeWithRange = response.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true || isPartial

                body.byteStream().use { input ->
                    BufferedOutputStream(FileOutputStream(tempFile, append), WRITE_BUFFER_BYTES).use { output ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            bytesWritten += read
                            if (bytesWritten > maxFileBytes) {
                                return ProgressiveDownloadOutcome.Failed("FILE_TOO_LARGE")
                            }
                            output.write(buffer, 0, read)
                            val nowMs = clockMs()
                            val windowBytes = bytesWritten - speedWindowStartBytes
                            val windowElapsedMs = nowMs - speedWindowStartMs
                            if (allowSpeedRefresh && canResumeWithRange &&
                                windowBytes >= SPEED_CHECK_BYTES && windowElapsedMs > SPEED_CHECK_MAX_MS
                            ) {
                                output.flush()
                                return ProgressiveDownloadOutcome.NeedsConnectionRefresh(
                                    bytesDownloaded = bytesWritten,
                                    totalBytes = totalBytes,
                                )
                            }
                            if (bytesWritten - lastReportedBytes >= PROGRESS_STEP_BYTES ||
                                nowMs - lastReportMs >= PROGRESS_INTERVAL_MS
                            ) {
                                lastReportedBytes = bytesWritten
                                lastReportMs = nowMs
                                downloadRepository.updateDownloadState(
                                    downloadId = downloadId,
                                    state = DownloadState.DOWNLOADING,
                                    bytesDownloaded = bytesWritten,
                                    totalBytes = totalBytes,
                                    failureCode = null,
                                )
                            }
                        }
                        output.flush()
                    }
                }

                if (finalFile.exists()) {
                    finalFile.delete()
                }
                if (!tempFile.renameTo(finalFile)) {
                    return ProgressiveDownloadOutcome.Failed("FINALIZE_FAILED")
                }

                ProgressiveDownloadOutcome.Completed(
                    localFilePath = finalFile.absolutePath,
                    totalBytes = bytesWritten,
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: IOException) {
            ProgressiveDownloadOutcome.Failed("NETWORK_ERROR")
        }
    }

    private class RangeUnsupportedException : RuntimeException()

    companion object {
        private const val READ_BUFFER_BYTES = 128 * 1024
        private const val WRITE_BUFFER_BYTES = 256 * 1024
        private const val PROGRESS_STEP_BYTES = 1024L * 1024L
        private const val PROGRESS_INTERVAL_MS = 500L
        private const val MULTI_RANGE_MIN_BYTES = 4L * 1024L * 1024L
        private const val PARALLEL_CONNECTIONS = 3
        private const val SPEED_CHECK_BYTES = 5L * 1024L * 1024L
        private const val SPEED_CHECK_MAX_MS = 5_000L
    }
}
