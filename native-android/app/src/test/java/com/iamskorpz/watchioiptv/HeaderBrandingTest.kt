package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.ui.components.LogoCache
import java.io.IOException
import java.util.Base64
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class HeaderBrandingTest {
    @get:Rule val folder = TemporaryFolder()
    private val http = OkHttpClient()

    private fun png(width: Int): ByteArray = Base64.getDecoder().decode(when (width) {
        2 -> "iVBORw0KGgoAAAANSUhEUgAAAAIAAAACCAYAAABytg0kAAAAAXNSR0IArs4c6QAAAARnQU1BAACxjwv8YQUAAAAJcEhZcwAADsMAAA7DAcdvqGQAAAALSURBVBhXY2BABwAAEgABp3qZbgAAAABJRU5ErkJggg=="
        6 -> "iVBORw0KGgoAAAANSUhEUgAAAAYAAAACCAYAAAB7Xa1eAAAAAXNSR0IArs4c6QAAAARnQU1BAACxjwv8YQUAAAAJcEhZcwAADsMAAA7DAcdvqGQAAAAMSURBVBhXY2AgFQAAADIAAevmWyoAAAAASUVORK5CYII="
        9 -> "iVBORw0KGgoAAAANSUhEUgAAAAkAAAACCAYAAACKVvbTAAAAAXNSR0IArs4c6QAAAARnQU1BAACxjwv8YQUAAAAJcEhZcwAADsMAAA7DAcdvqGQAAAAMSURBVBhXY2CgFgAAAEoAAdPX/YUAAAAASUVORK5CYII="
        else -> error("Unknown fixture")
    })

    private fun fixtureWidth(bytes: ByteArray) = listOf(2, 6, 9).find { png(it).contentEquals(bytes) }

    @Test fun reopenRevalidatesAndReplacesSameUrlOnlyOnChangedResponse() {
        MockWebServer().use { server ->
            val path = folder.root.resolve("home")
            val url = server.url("/same.png").toString()
            var decodes = 0
            fun cache() = LogoCache(path, url) { bytes ->
                decodes++
                fixtureWidth(bytes)
            }
            server.enqueue(MockResponse().setHeader("ETag", "v1").setBody(Buffer().write(png(6))))
            cache().refresh(http)
            val first = server.takeRequest()
            assertNull(first.getHeader("Authorization"))
            assertNull(first.getHeader("Cookie"))
            assertNull(first.getHeader("If-None-Match"))
            val reopened = cache()
            reopened.restore()
            assertEquals(6, reopened.image.value)
            server.enqueue(MockResponse().setResponseCode(304))
            reopened.refresh(http)
            assertEquals("v1", server.takeRequest().getHeader("If-None-Match"))
            assertEquals(2, decodes)
            server.enqueue(MockResponse().setHeader("ETag", "v2").setBody(Buffer().write(png(9))))
            reopened.refresh(http)
            assertEquals(9, reopened.image.value)
            assertEquals(9, cache().apply { restore() }.image.value)
        }
    }

    @Test fun offlineInvalidTruncatedAndOversizeKeepLastGoodBytesAndTag() {
        MockWebServer().use { server ->
            val file = folder.root.resolve("small")
            val url = server.url("/small.png").toString()
            val cache = LogoCache(file, url, ::fixtureWidth)
            val offline = http.newBuilder().addInterceptor { throw IOException("offline") }.build()
            cache.refresh(offline)
            assertNull(cache.image.value)
            server.enqueue(MockResponse().setHeader("ETag", "good").setBody(Buffer().write(png(2))))
            cache.refresh(http)
            server.takeRequest()
            val good = file.readBytes()
            cache.refresh(offline)
            for (bytes in listOf("not PNG".toByteArray(), png(6).dropLast(6).toByteArray(), ByteArray(2097153))) {
                server.enqueue(MockResponse().setHeader("ETag", "bad").setBody(Buffer().write(bytes)))
                cache.refresh(http)
                assertEquals("good", server.takeRequest().getHeader("If-None-Match"))
                assertArrayEquals(good, file.readBytes())
                assertEquals(2, cache.image.value)
            }
        }
    }
}
