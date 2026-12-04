package com.iptv.player.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogRedactorTest {
    @Test
    fun `redactUrl masks userinfo and sensitive query parameters`() {
        val raw = "https://alice:s3cr3t@example.com/get.php?username=alice&password=s3cr3t&type=m3u_plus&token=abc123"
        val redacted = LogRedactor.redactUrl(raw)

        assertFalse(redacted.contains("s3cr3t"))
        assertFalse(redacted.contains("abc123"))
        assertTrue(redacted.contains("https://[REDACTED]@example.com/get.php"))
        assertTrue(redacted.contains("type=m3u_plus"))
        assertTrue(redacted.contains("password=[REDACTED]"))
        assertTrue(redacted.contains("token=[REDACTED]"))
    }
}

class UrlValidatorTest {
    @Test
    fun `allows http and https and rejects dangerous schemes`() {
        assertTrue(UrlValidator.isSafeNetworkUrl("https://iptv.example.com/playlist.m3u8"))
        assertTrue(UrlValidator.isSafeNetworkUrl("http://iptv.example.com/live/1.ts"))
        assertFalse(UrlValidator.isSafeNetworkUrl("file:///etc/passwd"))
        assertFalse(UrlValidator.isSafeNetworkUrl("javascript:alert(1)"))
        assertFalse(UrlValidator.isSafeNetworkUrl("content://media/external/file/1"))
        assertFalse(UrlValidator.isSafeNetworkUrl("   "))
    }

    @Test
    fun `isHttps detects https case-insensitively`() {
        assertTrue(UrlValidator.isHttps("HTTPS://example.com/a.m3u"))
        assertFalse(UrlValidator.isHttps("http://example.com/a.m3u"))
    }
}
