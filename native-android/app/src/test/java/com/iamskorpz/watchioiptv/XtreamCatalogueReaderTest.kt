package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.data.xtream.XtreamApi
import com.iamskorpz.watchioiptv.data.xtream.XtreamVodStreamDto
import com.iamskorpz.watchioiptv.data.xtream.readXtreamCatalogue
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType
import okhttp3.ResponseBody
import okio.Buffer
import okio.Source
import okio.Timeout
import okio.buffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Retrofit

class XtreamCatalogueReaderTest {
    @Test fun mapsFlexibleIdsMissingFieldsAndOriginalOrder() = runBlocking {
        val payload = """[{"stream_id":34,"name":"Café"},{"name":"missing ID"},{"stream_id":"34"},{"stream_id":"90012"}]"""
        val mapped = readXtreamCatalogue(XtreamVodStreamDto.serializer(), { payload.toResponseBody() }) { index, dto ->
            dto.streamId?.let { index to it }
        }
        assertEquals(listOf(0 to "34", 2 to "34", 3 to "90012"), mapped)
    }

    @Test fun retriesTemporaryHttpFailureButPreservesAuthenticationFailure() = runBlocking {
        MockWebServer().use { server ->
            val api = Retrofit.Builder().baseUrl(server.url("/")).build()
                .let { it.create(XtreamApi::class.java) }
            server.enqueue(MockResponse().setResponseCode(503))
            server.enqueue(MockResponse().setBody("""[{"stream_id":17}]"""))
            val rows = readXtreamCatalogue(XtreamVodStreamDto.serializer(), { api.vodStreams("fixture", "fixture") }) { _, dto ->
                dto.streamId
            }
            assertEquals(listOf("17"), rows)
            assertEquals(2, server.requestCount)

            server.enqueue(MockResponse().setResponseCode(401))
            val failed = runCatching {
                readXtreamCatalogue(XtreamVodStreamDto.serializer(), { api.vodStreams("fixture", "fixture") }) { _, dto ->
                    dto.streamId
                }
            }.exceptionOrNull()
            assertEquals(401, (failed as HttpException).code())
            assertEquals(3, server.requestCount)
        }
    }

    @Test fun interruptedMoviesReopenOnceAndReturnOnlyCompleteReplacement() = runBlocking {
        MockWebServer().use { server ->
            val api = Retrofit.Builder().baseUrl(server.url("/")).build().create(XtreamApi::class.java)
            fun interrupt() = server.enqueue(MockResponse()
                .setBody((1..4000).joinToString(",", "[", "]") { """{"stream_id":$it}""" })
                .setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY))
            val timings = mutableListOf<String>()
            suspend fun movies() = readXtreamCatalogue(XtreamVodStreamDto.serializer(),
                { api.vodStreams("fixture", "fixture") }, retryInterruptedBody = true,
                timing = { timings.add(it) }) { _, dto -> dto.streamId }
            interrupt()
            server.enqueue(MockResponse().setBody("""[{"stream_id":9090}]"""))
            assertEquals(listOf("9090"), movies())
            assertEquals(2, timings.size)
            assertTrue(timings.first().endsWith("failedAt=body"))
            assertTrue(timings.last().endsWith("failedAt=none"))
            assertTrue(timings.none { "fixture" in it || "http" in it })
            assertEquals(2, server.requestCount)
            interrupt()
            interrupt()
            server.enqueue(MockResponse().setResponseCode(400))
            assertTrue(runCatching { movies() }.exceptionOrNull() is IOException)
            assertEquals(4, server.requestCount)
        }
    }

    @Test fun malformedOrDeniedMoviesDoNotRetry() = runBlocking {
        for (code in listOf(200, 400, 401, 403, 404)) {
            var calls = 0
            val failure = runCatching {
                readXtreamCatalogue(XtreamVodStreamDto.serializer(), {
                    calls++
                    if (code != 200) throw HttpException(retrofit2.Response.error<Any>(code, "".toResponseBody()))
                    """[{"stream_id":3},""".toResponseBody()
                }, retryInterruptedBody = true) { _, dto -> dto.streamId }
            }.exceptionOrNull()
            assertEquals(1, calls)
            if (code == 200) assertTrue(failure is kotlinx.serialization.SerializationException)
            else assertEquals(code, (failure as HttpException).code())
        }
    }

    @Test fun rejectsTruncationAndInterruptedBodies() = runBlocking {
        val malformed = runCatching {
            readXtreamCatalogue(XtreamVodStreamDto.serializer(), { """[{"stream_id":1},""".toResponseBody() }) { _, dto ->
                dto.streamId
            }
        }
        assertTrue(malformed.isFailure)
        MockWebServer().use { server ->
            server.enqueue(MockResponse()
                .setBody((1..4000).joinToString(",", "[", "]") { """{"stream_id":$it,"name":"Synthetic movie"}""" })
                .setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY))
            val api = Retrofit.Builder().baseUrl(server.url("/")).build().create(XtreamApi::class.java)
            val failure = runCatching {
                readXtreamCatalogue(XtreamVodStreamDto.serializer(), { api.vodStreams("fixture", "fixture") }) { _, dto ->
                    dto.streamId
                }
            }.exceptionOrNull()
            assertTrue(failure is IOException || failure is kotlinx.serialization.SerializationException)
            assertEquals(1, server.requestCount)
        }
    }
    @Test fun cancellationClosesBlockedBodyWithoutReportingANetworkFailure() = runBlocking {
        val reading = CountDownLatch(1)
        val closed = CountDownLatch(1)
        val blocked = object : Source {
            override fun read(sink: Buffer, byteCount: Long): Long {
                reading.countDown()
                check(closed.await(5, TimeUnit.SECONDS))
                throw IOException("Fixture body closed")
            }
            override fun timeout(): Timeout = Timeout.NONE
            override fun close() { closed.countDown() }
        }.buffer()
        val body = object : ResponseBody() {
            override fun contentType(): MediaType? = null
            override fun contentLength(): Long = -1
            override fun source() = blocked
        }
        val pending = async(Dispatchers.IO) {
            readXtreamCatalogue(XtreamVodStreamDto.serializer(), { body }) { _, dto -> dto.streamId }
        }
        assertTrue(reading.await(5, TimeUnit.SECONDS))
        pending.cancelAndJoin()
        assertTrue(pending.isCancelled)
        assertEquals(0L, closed.count)
    }
}
