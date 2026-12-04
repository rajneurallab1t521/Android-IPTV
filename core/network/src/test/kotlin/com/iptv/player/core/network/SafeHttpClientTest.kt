package com.iptv.player.core.network

import java.io.IOException
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class SafeHttpClientTest {

    private lateinit var server1: MockWebServer
    private lateinit var server2: MockWebServer

    @Before
    fun setUp() {
        server1 = MockWebServer().apply { start() }
        server2 = MockWebServer().apply { start() }
    }

    @After
    fun tearDown() {
        server1.shutdown()
        server2.shutdown()
    }

    @Test
    fun `strips Authorization header on cross-host redirect`() {
        val targetUrl = server2.url("/final").toString()
        server1.enqueue(MockResponse().setResponseCode(302).addHeader("Location", targetUrl))
        server2.enqueue(MockResponse().setResponseCode(200).setBody("ok"))

        val client = SafeHttpClientFactory.create()
        val req = Request.Builder()
            .url(server1.url("/start"))
            .header("Authorization", "Bearer secret-token")
            .build()

        client.newCall(req).execute().use { resp ->
            assertEquals(200, resp.code)
        }

        val redirectedReq = server2.takeRequest()
        assertNull(redirectedReq.getHeader("Authorization"))
    }

    @Test(expected = IOException::class)
    fun `blocks redirect to file scheme`() {
        server1.enqueue(MockResponse().setResponseCode(302).addHeader("Location", "file:///etc/passwd"))
        val client = SafeHttpClientFactory.create()
        val req = Request.Builder().url(server1.url("/bad")).build()
        client.newCall(req).execute().close()
    }
}
