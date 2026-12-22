package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.data.downloads.DownloadHttpContract
import com.iamskorpz.watchioiptv.data.downloads.UnsafeDownloadResume
import com.iamskorpz.watchioiptv.data.downloads.OfflineMediaStore
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class DownloadHttpContractTest {
    @Test
    fun acceptsCompleteAndExactPartialResponses() {
        assertEquals(100L, DownloadHttpContract.validate(200, 0, -1, null, "100", null))
        assertEquals(100L, DownloadHttpContract.validate(206, 30, -1, "bytes 30-99/100", "70", 100))
        assertEquals(100L, DownloadHttpContract.validate(206, 30, 10, "bytes 30-39/100", "10", 100))
        assertNull(DownloadHttpContract.validate(200, 0, -1, null, null, null))
    }

    @Test
    fun rejectsFullResponsesOnResumeAndInvalidRanges() {
        assertThrows(UnsafeDownloadResume::class.java) {
            DownloadHttpContract.validate(200, 30, -1, null, "100", 100)
        }
        for (range in listOf(null, "bytes 0-69/100", "bytes 30-98/100", "bytes 30-99/101", "bytes 30-100/100")) {
            assertThrows(UnsafeDownloadResume::class.java) {
                DownloadHttpContract.validate(206, 30, -1, range, "70", 100)
            }
        }
        assertThrows(UnsafeDownloadResume::class.java) {
            DownloadHttpContract.validate(206, 30, -1, "bytes 30-99/100", "69", 100)
        }
    }

    @Test
    fun onlyStrongSingleEntityTagsCanIdentifyPartialBytes() {
        assertEquals("\"v1\"", DownloadHttpContract.strongTag("\"v1\""))
        assertNull(DownloadHttpContract.strongTag("W/\"v1\""))
        assertNull(DownloadHttpContract.strongTag("\"v1\", \"v2\""))
        assertNull(DownloadHttpContract.strongTag(null))
    }

    @Test
    fun loopbackFixtureMeasuresBytesAdmittedByGuard() {
        val firstByte = 4_096L
        val total = 16_384L
        val client = OkHttpClient()
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(206)
                .setHeader("ETag", "\"v1\"")
                .setHeader("Content-Range", "bytes 4096-16383/16384")
                .setBody("x".repeat(12_288)))
            server.enqueue(MockResponse().setResponseCode(200)
                .setHeader("ETag", "\"v2\"").setBody("y".repeat(16_384)))
            val request = Request.Builder().url(server.url("/fixture"))
                .header("Range", "bytes=$firstByte-").header("If-Range", "\"v1\"").build()
            client.newCall(request).execute().use { response ->
                assertEquals(total, DownloadHttpContract.validate(
                    response.code, firstByte, -1, response.header("Content-Range"), response.header("Content-Length"), total,
                ))
                assertEquals(12_288, response.body!!.bytes().size)
            }
            client.newCall(request).execute().use { response ->
                assertThrows(UnsafeDownloadResume::class.java) {
                    DownloadHttpContract.validate(
                        response.code, firstByte, -1, response.header("Content-Range"), response.header("Content-Length"), total,
                    )
                }
            }
            assertEquals(2, server.requestCount)
            println("resume-fixture bytesReused=4096 validBodyBytes=12288 replacementBytesAdmitted=0 requests=2")
        }
    }

    @Test
    fun orphanCleanupOnlyMatchesOldOwnedArtworkTemps() {
        val id = "4318c973-8b2f-45d5-befb-b660c0c94642"
        val now = 200_000_000L
        assertTrue(OfflineMediaStore.isAbandonedArtworkTemp("$id-poster-42.tmp", 1, now))
        assertTrue(OfflineMediaStore.isAbandonedArtworkTemp("$id-backdrop.tmp", 1, now))
        assertFalse(OfflineMediaStore.isAbandonedArtworkTemp("$id-poster-42.tmp", now - 100, now))
        assertFalse(OfflineMediaStore.isAbandonedArtworkTemp("$id-poster.img", 1, now))
        assertFalse(OfflineMediaStore.isAbandonedArtworkTemp("../$id-poster.tmp", 1, now))
    }

    @Test
    fun rejectsProviderErrorDocumentsServedWithSuccessStatus() {
        for (type in listOf("text/html; charset=UTF-8", "application/json", "application/xml")) {
            assertThrows(java.io.IOException::class.java) { DownloadHttpContract.requireBinaryMedia(type) }
        }
        DownloadHttpContract.requireBinaryMedia("video/mp4")
        DownloadHttpContract.requireBinaryMedia("application/octet-stream")
        DownloadHttpContract.requireBinaryMedia(null)
    }
}
