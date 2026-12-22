package com.iamskorpz.watchioiptv

import androidx.media3.common.PlaybackException
import com.iamskorpz.watchioiptv.core.player.PlayerReliability
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackRetryPolicyTest {
    @Test
    fun retriesOnlyTransientHttpStatuses() {
        val http = PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
        for (status in listOf(401, 403, 404, 410, 451, null)) {
            assertFalse("HTTP $status", PlayerReliability.shouldAutoRetry(http, status))
        }
        for (status in listOf(408, 429, 500, 502, 503)) {
            assertTrue("HTTP $status", PlayerReliability.shouldAutoRetry(http, status))
        }
    }

    @Test
    fun retriesTimeoutsButDoesNotReprepareUnsupportedStreams() {
        assertTrue(PlayerReliability.shouldAutoRetry(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT, null))
        assertTrue(PlayerReliability.shouldAutoRetry(PlaybackException.ERROR_CODE_TIMEOUT, null))
        assertFalse(PlayerReliability.shouldAutoRetry(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, null))
        assertFalse(PlayerReliability.shouldAutoRetry(PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED, null))
    }

    @Test
    fun loopbackRequestsMeasureTheOuterRetryBudget() {
        data class Trial(val requests: Int, val scheduledBackoffMs: Long)

        fun run(statuses: List<Int>, retry: (Int) -> Boolean): Trial {
            val client = OkHttpClient()
            MockWebServer().use { server ->
                statuses.forEach { server.enqueue(MockResponse().setResponseCode(it)) }
                val request = Request.Builder().url(server.url("/fixture")).build()
                var retries = 0
                var backoffMs = 0L
                while (true) {
                    val status = client.newCall(request).execute().use { it.code }
                    if (status == 200 || retries == PlayerReliability.MaxAutomaticRetries || !retry(status)) {
                        return Trial(server.requestCount, backoffMs)
                    }
                    retries++
                    backoffMs += retries * 1_500L
                }
            }
        }

        val baseline: (Int) -> Boolean = { true } // Phase 4 retried all bad HTTP statuses.
        val current: (Int) -> Boolean = {
            PlayerReliability.shouldAutoRetry(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, it)
        }
        for (status in listOf(401, 403, 404, 410, 451)) {
            val fixture = List(4) { status }
            assertEquals(Trial(4, 9_000), run(fixture, baseline))
            assertEquals(Trial(1, 0), run(fixture, current))
        }
        assertEquals(Trial(2, 1_500), run(listOf(503, 200), current))
        assertEquals(Trial(4, 9_000), run(List(4) { 503 }, current))
    }
}
