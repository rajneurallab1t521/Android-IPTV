package com.iptv.player.data.m3u

import com.iptv.player.core.common.AppError
import com.iptv.player.core.common.UrlValidator
import com.iptv.player.domain.model.Category
import com.iptv.player.domain.model.Channel
import com.iptv.player.domain.model.ContentType
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

data class M3uParserLimits(
    val maxBytes: Long = 25L * 1024L * 1024L,
    val maxLineLength: Int = 8_192,
    val maxItems: Int = 50_000,
    val maxParseDurationMs: Long = 15_000L,
)

data class M3uParseResult(
    val epgUrl: String?,
    val categories: List<Category>,
    val channels: List<Channel>,
    val skippedUnsafeUrls: Int,
)

sealed interface M3uParseOutcome {
    data class Success(val result: M3uParseResult) : M3uParseOutcome
    data class Failure(val error: AppError) : M3uParseOutcome
}

private data class PendingExtInf(
    val displayName: String,
    val tvgId: String?,
    val tvgLogo: String?,
    val groupTitle: String?,
)

class M3uParser(
    private val limits: M3uParserLimits = M3uParserLimits(),
    private val clockMs: () -> Long = System::currentTimeMillis,
) {
    suspend fun parse(playlistId: String, inputStream: InputStream): M3uParseOutcome {
        val startMs = clockMs()
        val countingStream = BoundedCountingInputStream(inputStream, limits.maxBytes)
        val reader = BufferedReader(InputStreamReader(countingStream, StandardCharsets.UTF_8))

        var sawHeader = false
        var epgUrl: String? = null
        var pendingExtInf: PendingExtInf? = null
        var pendingGroupOverride: String? = null
        var skippedUnsafeUrls = 0

        val categoryMap = linkedMapOf<String, Category>()
        val channels = mutableListOf<Channel>()
        val seenChannelIds = hashMapOf<String, Int>()

        return try {
            var lineNumber = 0
            while (true) {
                currentCoroutineContext().ensureActive()
                if (clockMs() - startMs > limits.maxParseDurationMs) {
                    return M3uParseOutcome.Failure(
                        AppError.ParsingLimitExceeded("M3U parse exceeded ${limits.maxParseDurationMs}ms limit"),
                    )
                }

                val rawLine = reader.readLineLimited(limits.maxLineLength) ?: break
                lineNumber++
                val line = if (lineNumber == 1) rawLine.removePrefix("\uFEFF").trim() else rawLine.trim()
                if (line.isEmpty()) continue

                when {
                    line.startsWith("#EXTM3U", ignoreCase = true) -> {
                        sawHeader = true
                        val attrs = parseAttributes(line.substring(7))
                        val candidateEpg = attrs["url-tvg"] ?: attrs["x-tvg-url"]
                        if (candidateEpg != null && UrlValidator.isSafeNetworkUrl(candidateEpg)) {
                            epgUrl = candidateEpg
                        }
                    }

                    line.startsWith("#EXTINF:", ignoreCase = true) -> {
                        pendingExtInf = parseExtInf(line.substring(8))
                    }

                    line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                        val grp = line.substring(8).trim()
                        if (grp.isNotEmpty()) {
                            pendingGroupOverride = grp
                        }
                    }

                    line.startsWith("#") -> {
                        // Ignore other comments/directives without executing them.
                    }

                    else -> {
                        if (!UrlValidator.isSafeNetworkUrl(line)) {
                            skippedUnsafeUrls++
                            pendingExtInf = null
                            pendingGroupOverride = null
                            continue
                        }

                        if (channels.size >= limits.maxItems) {
                            return M3uParseOutcome.Failure(
                                AppError.ParsingLimitExceeded("M3U playlist exceeded ${limits.maxItems} items"),
                            )
                        }

                        val info = pendingExtInf
                        val groupName = (pendingGroupOverride ?: info?.groupTitle)?.trim()?.takeIf { it.isNotEmpty() }
                        val groupId = groupName?.let { name ->
                            val id = "${playlistId}_cat_${shortHash(name)}"
                            categoryMap.putIfAbsent(
                                id,
                                Category(
                                    id = id,
                                    playlistId = playlistId,
                                    type = ContentType.LIVE,
                                    name = name,
                                    sortOrder = categoryMap.size,
                                ),
                            )
                            id
                        }

                        val displayName = info?.displayName?.takeIf { it.isNotBlank() } ?: "Channel ${channels.size + 1}"
                        val baseKey = "${info?.tvgId ?: displayName}|$line"
                        val baseId = "${playlistId}_ch_${shortHash(baseKey)}"
                        val occurrence = seenChannelIds.merge(baseId, 1, Int::plus) ?: 1
                        val uniqueId = if (occurrence == 1) baseId else "${baseId}_$occurrence"

                        val safeLogo = info?.tvgLogo?.takeIf { UrlValidator.isSafeNetworkUrl(it) }

                        channels += Channel(
                            id = uniqueId,
                            playlistId = playlistId,
                            providerId = info?.tvgId,
                            name = displayName,
                            streamUrlReference = line,
                            logoUrl = safeLogo,
                            groupId = groupId,
                            tvgId = info?.tvgId,
                            channelNumber = null,
                        )

                        pendingExtInf = null
                        pendingGroupOverride = null
                    }
                }
            }

            if (channels.isEmpty() && !sawHeader) {
                M3uParseOutcome.Failure(AppError.UnsupportedPlaylistStructure())
            } else if (channels.isEmpty()) {
                M3uParseOutcome.Failure(AppError.EmptyPlaylist())
            } else {
                M3uParseOutcome.Success(
                    M3uParseResult(
                        epgUrl = epgUrl,
                        categories = categoryMap.values.toList(),
                        channels = channels,
                        skippedUnsafeUrls = skippedUnsafeUrls,
                    ),
                )
            }
        } catch (_: ByteLimitExceededException) {
            M3uParseOutcome.Failure(AppError.ParsingLimitExceeded("M3U exceeded ${limits.maxBytes} bytes"))
        } catch (_: LineLengthExceededException) {
            M3uParseOutcome.Failure(AppError.ParsingLimitExceeded("M3U line exceeded ${limits.maxLineLength} chars"))
        }
    }

    private fun parseExtInf(rest: String): PendingExtInf {
        // Split header metadata from display name at the first comma outside quotes.
        var inQuotes = false
        var commaIndex = -1
        for (i in rest.indices) {
            when (rest[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) {
                    commaIndex = i
                    break
                }
            }
        }
        val metaPart = if (commaIndex >= 0) rest.substring(0, commaIndex) else rest
        val displayName = if (commaIndex >= 0) rest.substring(commaIndex + 1).trim() else ""
        val attrs = parseAttributes(metaPart)

        val resolvedName = displayName.ifEmpty { attrs["tvg-name"].orEmpty() }
        return PendingExtInf(
            displayName = resolvedName,
            tvgId = attrs["tvg-id"]?.takeIf { it.isNotBlank() },
            tvgLogo = attrs["tvg-logo"]?.takeIf { it.isNotBlank() },
            groupTitle = attrs["group-title"]?.takeIf { it.isNotBlank() },
        )
    }

    private fun parseAttributes(input: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        var i = 0
        val n = input.length
        while (i < n) {
            while (i < n && input[i].isWhitespace()) i++
            if (i >= n) break

            val keyStart = i
            while (i < n && input[i] != '=' && !input[i].isWhitespace()) i++
            val key = input.substring(keyStart, i).lowercase()
            if (i >= n || input[i] != '=') {
                continue
            }
            i++ // skip '='
            if (i >= n) break

            val value: String
            if (input[i] == '"') {
                i++
                val valStart = i
                while (i < n && input[i] != '"') i++
                value = input.substring(valStart, i)
                if (i < n && input[i] == '"') i++
            } else {
                val valStart = i
                while (i < n && !input[i].isWhitespace()) i++
                value = input.substring(valStart, i)
            }

            if (key.isNotEmpty()) {
                result[key] = value
            }
        }
        return result
    }

    private fun shortHash(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(StandardCharsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}

private class ByteLimitExceededException : RuntimeException()
private class LineLengthExceededException : RuntimeException()

private class BoundedCountingInputStream(
    private val delegate: InputStream,
    private val maxBytes: Long,
) : InputStream() {
    private var bytesRead = 0L

    override fun read(): Int {
        val b = delegate.read()
        if (b >= 0) {
            bytesRead++
            if (bytesRead > maxBytes) throw ByteLimitExceededException()
        }
        return b
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val count = delegate.read(b, off, len)
        if (count > 0) {
            bytesRead += count
            if (bytesRead > maxBytes) throw ByteLimitExceededException()
        }
        return count
    }
}

private fun BufferedReader.readLineLimited(maxLength: Int): String? {
    val sb = StringBuilder()
    while (true) {
        val ch = read()
        if (ch == -1) {
            return if (sb.isEmpty()) null else sb.toString()
        }
        if (ch == '\n'.code) {
            return sb.toString()
        }
        if (ch == '\r'.code) {
            mark(1)
            if (read() != '\n'.code) {
                reset()
            }
            return sb.toString()
        }
        if (sb.length >= maxLength) {
            throw LineLengthExceededException()
        }
        sb.append(ch.toChar())
    }
}
