package com.iptv.player.data.m3u

import com.iptv.player.core.common.AppError
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {

    private fun parseText(
        text: String,
        limits: M3uParserLimits = M3uParserLimits(),
        clockMs: () -> Long = System::currentTimeMillis,
    ) = runTest {
        M3uParser(limits = limits, clockMs = clockMs)
            .parse("pl-1", ByteArrayInputStream(text.toByteArray(StandardCharsets.UTF_8)))
    }

    @Test
    fun `parses valid playlist with BOM, CRLF, quoted attributes, and EPG url`() = runTest {
        val playlist = "\uFEFF#EXTM3U url-tvg=\"https://epg.example.com/guide.xml\"\r\n" +
            "#EXTINF:-1 tvg-id=\"ch.news\" tvg-name=\"World, News\" tvg-logo=\"https://img.example.com/news.png\" group-title=\"News & Info\",World News HD\r\n" +
            "https://stream.example.com/news/index.m3u8\r\n" +
            "#EXTINF:0,Fallback Channel\r\n" +
            "#EXTGRP:Sports\r\n" +
            "http://stream.example.com/sports.ts\r\n"

        val outcome = M3uParser().parse("pl-1", ByteArrayInputStream(playlist.toByteArray(StandardCharsets.UTF_8)))
        assertTrue(outcome is M3uParseOutcome.Success)
        val result = (outcome as M3uParseOutcome.Success).result

        assertEquals("https://epg.example.com/guide.xml", result.epgUrl)
        assertEquals(2, result.channels.size)
        assertEquals(2, result.categories.size)
        assertEquals(0, result.skippedUnsafeUrls)

        val first = result.channels[0]
        assertEquals("World News HD", first.name)
        assertEquals("ch.news", first.tvgId)
        assertEquals("https://img.example.com/news.png", first.logoUrl)
        assertEquals("https://stream.example.com/news/index.m3u8", first.streamUrlReference)

        val second = result.channels[1]
        assertEquals("Fallback Channel", second.name)
        assertEquals("Sports", result.categories[1].name)
        assertEquals(result.categories[1].id, second.groupId)
    }

    @Test
    fun `deduplicates identical channels with unique IDs`() = runTest {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 tvg-id="dup",Channel A
            https://stream.example.com/a.m3u8
            #EXTINF:-1 tvg-id="dup",Channel A
            https://stream.example.com/a.m3u8
        """.trimIndent()

        val outcome = M3uParser().parse("pl-1", ByteArrayInputStream(playlist.toByteArray()))
        val result = (outcome as M3uParseOutcome.Success).result
        assertEquals(2, result.channels.size)
        assertNotEquals(result.channels[0].id, result.channels[1].id)
    }

    @Test
    fun `rejects unsafe schemes for streams and logos`() = runTest {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 tvg-logo="file:///etc/passwd",Unsafe Stream
            javascript:alert(1)
            #EXTINF:-1 tvg-logo="javascript:evil()",Valid Stream With Bad Logo
            https://stream.example.com/ok.m3u8
        """.trimIndent()

        val outcome = M3uParser().parse("pl-1", ByteArrayInputStream(playlist.toByteArray()))
        val result = (outcome as M3uParseOutcome.Success).result
        assertEquals(1, result.skippedUnsafeUrls)
        assertEquals(1, result.channels.size)
        assertEquals("Valid Stream With Bad Logo", result.channels[0].name)
        assertNull(result.channels[0].logoUrl)
    }

    @Test
    fun `enforces maxBytes limit`() = runTest {
        val playlist = "#EXTM3U\n#EXTINF:-1,Chan\nhttps://stream.example.com/live.m3u8\n"
        val outcome = M3uParser(M3uParserLimits(maxBytes = 20L))
            .parse("pl-1", ByteArrayInputStream(playlist.toByteArray()))
        assertTrue(outcome is M3uParseOutcome.Failure)
        assertTrue((outcome as M3uParseOutcome.Failure).error is AppError.ParsingLimitExceeded)
    }

    @Test
    fun `enforces maxLineLength limit`() = runTest {
        val longName = "A".repeat(200)
        val playlist = "#EXTM3U\n#EXTINF:-1,$longName\nhttps://stream.example.com/live.m3u8\n"
        val outcome = M3uParser(M3uParserLimits(maxLineLength = 50))
            .parse("pl-1", ByteArrayInputStream(playlist.toByteArray()))
        assertTrue(outcome is M3uParseOutcome.Failure)
        assertTrue((outcome as M3uParseOutcome.Failure).error is AppError.ParsingLimitExceeded)
    }

    @Test
    fun `enforces maxItems limit`() = runTest {
        val playlist = """
            #EXTM3U
            #EXTINF:-1,C1
            https://example.com/1.m3u8
            #EXTINF:-1,C2
            https://example.com/2.m3u8
        """.trimIndent()
        val outcome = M3uParser(M3uParserLimits(maxItems = 1))
            .parse("pl-1", ByteArrayInputStream(playlist.toByteArray()))
        assertTrue(outcome is M3uParseOutcome.Failure)
        assertTrue((outcome as M3uParseOutcome.Failure).error is AppError.ParsingLimitExceeded)
    }

    @Test
    fun `enforces parse duration limit`() = runTest {
        var tick = 0L
        val playlist = "#EXTM3U\n#EXTINF:-1,C1\nhttps://example.com/1.m3u8\n"
        val outcome = M3uParser(
            limits = M3uParserLimits(maxParseDurationMs = 10L),
            clockMs = {
                val now = tick
                tick += 15L
                now
            },
        ).parse("pl-1", ByteArrayInputStream(playlist.toByteArray()))
        assertTrue(outcome is M3uParseOutcome.Failure)
        assertTrue((outcome as M3uParseOutcome.Failure).error is AppError.ParsingLimitExceeded)
    }

    @Test
    fun `returns EmptyPlaylist when header exists with no channels and UnsupportedPlaylistStructure on garbage`() = runTest {
        val emptyOutcome = M3uParser().parse("pl-1", ByteArrayInputStream("#EXTM3U\n".toByteArray()))
        assertTrue(emptyOutcome is M3uParseOutcome.Failure)
        assertTrue((emptyOutcome as M3uParseOutcome.Failure).error is AppError.EmptyPlaylist)

        val garbageOutcome = M3uParser().parse("pl-1", ByteArrayInputStream("<html>not a playlist</html>".toByteArray()))
        assertTrue(garbageOutcome is M3uParseOutcome.Failure)
        assertTrue((garbageOutcome as M3uParseOutcome.Failure).error is AppError.UnsupportedPlaylistStructure)
    }
}
