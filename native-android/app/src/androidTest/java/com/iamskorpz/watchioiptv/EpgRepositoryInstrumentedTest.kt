package com.iamskorpz.watchioiptv

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.iamskorpz.watchioiptv.core.database.ProviderEntity
import com.iamskorpz.watchioiptv.core.database.WatchioDatabase
import com.iamskorpz.watchioiptv.core.database.WatchioMigrations
import com.iamskorpz.watchioiptv.core.security.ProviderCredentialStore
import com.iamskorpz.watchioiptv.core.security.SecretStore
import com.iamskorpz.watchioiptv.core.util.WatchioClock
import com.iamskorpz.watchioiptv.data.epg.EpgRepository
import com.iamskorpz.watchioiptv.data.epg.EpgRefreshCoordinator
import com.iamskorpz.watchioiptv.domain.model.ProviderType
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPOutputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EpgRepositoryInstrumentedTest {
    @get:Rule
    val migrationHelper = MigrationTestHelper(
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation(),
        WatchioDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private lateinit var database: WatchioDatabase
    private lateinit var server: MockWebServer
    private lateinit var repository: EpgRepository
    private lateinit var secrets: InMemorySecretStore
    private var now = 1_767_225_600_000L

    @Before
    fun setup() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            WatchioDatabase::class.java,
        ).build()
        server = MockWebServer()
        server.start()
        secrets = InMemorySecretStore()
        repository = EpgRepository(
            database = database,
            okHttpClient = com.iamskorpz.watchioiptv.core.network.NetworkModule().okHttpClient,
            credentialStore = ProviderCredentialStore(secrets),
            clock = object : WatchioClock { override fun nowEpochMs(): Long = now },
        )
        database.providerDao().upsert(ProviderEntity("p1", "Provider", ProviderType.M3uUrl.persisted, server.url("/guide.xml").toString(), 1, 1, null, true))
        database.providerDao().upsert(ProviderEntity("xt", "Xtream", ProviderType.Xtream.persisted, server.url("/").toString().trimEnd('/'), 1, 1, null, true))
        ProviderCredentialStore(secrets).saveXtreamCredentials("xt", com.iamskorpz.watchioiptv.core.security.XtreamCredentials("fake-user", "fake-pass"))
    }

    @After
    fun tearDown() {
        server.shutdown()
        database.close()
    }

    @Test
    fun importsPlainGzipAndBrotliXmltvAndQueriesCurrentNext() = runBlocking {
        val url = server.url("/guide.xml").toString()
        repository.upsertCustomSource("p1", url)
        server.enqueue(xmlResponse(xml()))
        val first = repository.refresh("p1")
        assertEquals(2, first.channelCount)
        assertEquals(2, first.programmeCount)
        val nowNext = repository.currentNext("p1", "bbc.one", parserTime("20260101003000 +0000"))
        assertEquals("Morning & News", nowNext.current?.title)
        assertEquals(0.5f, nowNext.progress, 0.01f)
        assertEquals("Next", nowNext.next?.title)

        server.enqueue(xmlResponse(xml(), gzip = true))
        val gzip = repository.refresh("p1")
        assertEquals(2, gzip.programmeCount)

        server.enqueue(MockResponse().setHeader("Content-Encoding", "br").setBody(okio.Buffer().write(Base64.getDecoder().decode(BROTLI_XML_BASE64))))
        val brotli = repository.refresh("p1")
        assertEquals(1, brotli.channelCount)
        assertEquals(1, brotli.programmeCount)
    }

    @Test
    fun unusableGuideKeepsPublishedRowsAndValidators() = runBlocking {
        repository.upsertCustomSource("p1", server.url("/guide.xml").toString())
        server.enqueue(xmlResponse(xml(), etag = "v1"))
        repository.refresh("p1")
        val dao = database.epgDao()
        val success = now
        val before = repository.currentNext("p1", "bbc.one", now)
        val channel = """<channel id="other"><display-name>Other</display-name></channel>"""
        for (body in listOf(
            "<tv>$channel</tv>",
            xml().replace("start=\"2026", "start=\"bad"),
            xml().replace("20260101", "20250101"),
        )) {
            now += 1000L
            server.enqueue(xmlResponse(body, etag = "invalid"))
            assertTrue(runCatching { repository.refresh("p1") }.isFailure)
            assertEquals(before, repository.currentNext("p1", "bbc.one", success))
            assertEquals(2, dao.programmeCount("p1"))
            val source = requireNotNull(dao.getEnabledSource("p1"))
            assertEquals(success, source.lastSuccessAtEpochMs)
            assertEquals("v1", source.etag)
            assertEquals(now, source.lastErrorAtEpochMs)
        }
        server.enqueue(xmlResponse(xml(), etag = "v2"))
        assertEquals(2, repository.refresh("p1").programmeCount)
        assertEquals("v2", dao.getEnabledSource("p1")?.etag)
    }

    @Test
    fun emptyCache304ForcesFullRetry() = checkEmptyRevalidation(false)

    @Test
    fun prunedCache304RollsBackAndForcesFullRetry() = checkEmptyRevalidation(true)

    private fun checkEmptyRevalidation(expire: Boolean) = runBlocking {
        repository.upsertCustomSource("p1", server.url("/guide.xml").toString())
        server.enqueue(xmlResponse(xml(), etag = "v1"))
        repository.refresh("p1")
        server.takeRequest()
        val dao = database.epgDao()
        val success = now
        if (expire) now += 72 * 3600000L else dao.deleteProgrammes("p1")
        now += 1000L
        server.enqueue(MockResponse().setResponseCode(304))
        assertTrue(runCatching { repository.refresh("p1") }.isFailure)
        assertEquals("v1", server.takeRequest().getHeader("If-None-Match"))
        assertEquals(if (expire) 2 else 0, dao.programmeCount("p1"))
        val source = requireNotNull(dao.getEnabledSource("p1"))
        assertEquals(success, source.lastSuccessAtEpochMs)
        assertEquals("v1", source.etag)
        assertEquals(now, source.lastErrorAtEpochMs)
        server.enqueue(xmlResponse(if (expire) xml().replace("20260101", "20260104") else xml(), etag = "v2"))
        assertEquals(2, repository.refresh("p1").programmeCount)
        assertEquals(null, server.takeRequest().getHeader("If-None-Match"))
        assertEquals(now, dao.latestSuccess("p1"))
    }

    @Test
    fun failedRefreshAnd304PreserveExistingGuide() = runBlocking {
        val url = server.url("/guide.xml").toString()
        repository.upsertCustomSource("p1", url)
        server.enqueue(xmlResponse(xml(), etag = "v1", lastModified = "Mon, 01 Jan 2026 00:00:00 GMT"))
        repository.refresh("p1")
        server.enqueue(MockResponse().setResponseCode(500))
        assertTrue(runCatching { repository.refresh("p1") }.isFailure)
        assertEquals(2, database.epgDao().programmeCount("p1"))
        repeat(2) {
            now += 60_000L
            server.enqueue(MockResponse().setResponseCode(304))
            val notModified = repository.refresh("p1")
            assertEquals(2, notModified.programmeCount)
            assertEquals(now, database.epgDao().latestSuccess("p1"))
        }
    }

    @Test
    fun coalescedEpgRefreshCannotPublishAgainstReplacedSource() = runBlocking {
        repository.upsertCustomSource("p1", server.url("/old.xml").toString())
        val coordinator = EpgRefreshCoordinator(database, repository)
        server.enqueue(xmlResponse(xml()).setBodyDelay(2, TimeUnit.SECONDS))
        val first = async(start = CoroutineStart.UNDISPATCHED) { runCatching { coordinator.refreshProvider("p1") } }
        assertEquals("/old.xml", server.takeRequest(5, TimeUnit.SECONDS)?.path)
        val joined = async(start = CoroutineStart.UNDISPATCHED) { runCatching { coordinator.refreshProvider("p1") } }
        repository.upsertCustomSource("p1", server.url("/new.xml").toString())
        assertTrue(first.await().isFailure)
        assertTrue(joined.await().isFailure)
        assertEquals(1, server.requestCount)
        assertEquals(0, database.epgDao().programmeCount("p1"))
        assertEquals(server.url("/new.xml").toString(), database.epgDao().getEnabledSource("p1")?.url)

        server.enqueue(xmlResponse(xml()))
        assertEquals(2, coordinator.refreshProvider("p1").programmeCount)
        assertEquals("/new.xml", server.takeRequest(5, TimeUnit.SECONDS)?.path)
    }

    @Test
    fun rejectsUnsafeTruncatedAndOversizedXml() = runBlocking {
        val unsafe = """<!DOCTYPE tv [<!ENTITY read SYSTEM "file:///invalid">]><tv><channel id="x"><display-name>&read;</display-name></channel></tv>"""
        val truncated = """<tv><channel id="x"><display-name>Start</display-name>"""
        for (document in listOf(unsafe, truncated)) {
            val parser = com.iamskorpz.watchioiptv.data.epg.XmlTvParser()
            assertTrue(runCatching { parser.parse(document.byteInputStream(), {}, {}) }.isFailure)
        }
        val bounded = com.iamskorpz.watchioiptv.data.epg.XmlTvParser(128)
        assertTrue(runCatching { bounded.parse(xml().byteInputStream(), {}, {}) }.isFailure)
    }

    @Test
    fun repeatedRefreshReplacesGuideWithoutDuplicates() = runBlocking {
        repository.upsertCustomSource("p1", server.url("/guide.xml").toString())
        server.enqueue(xmlResponse(xml()))
        repository.refresh("p1")
        assertEquals(2, database.epgDao().programmeCount("p1"))

        server.enqueue(xmlResponse(xml()))
        val second = repository.refresh("p1")

        assertEquals(2, second.programmeCount)
        assertEquals(2, database.epgDao().programmeCount("p1"))
        assertEquals(2, database.epgDao().channelCount("p1"))
    }

    @Test
    fun xtreamSourceBuildsEphemeralXmltvUrlAndProviderIsolationWorks() = runBlocking {
        server.enqueue(xmlResponse(xml()))
        val result = repository.refresh("xt")
        assertEquals(2, result.programmeCount)
        val request = server.takeRequest()
        assertEquals("/xmltv.php?username=fake-user&password=fake-pass", request.path)
        assertEquals(0, database.epgDao().programmeCount("p1"))
    }

    @Test
    fun xtreamExplicitSourceFallsBackToStandardXmltv() = runBlocking {
        repository.upsertCustomSource("xt", server.url("/explicit-guide.xml").toString())
        server.enqueue(MockResponse().setResponseCode(500))
        server.enqueue(xmlResponse(xml()))

        val result = repository.refresh("xt")

        assertEquals(2, result.programmeCount)
        assertEquals("/explicit-guide.xml", server.takeRequest().path)
        assertEquals("/xmltv.php?username=fake-user&password=fake-pass", server.takeRequest().path)
    }

    @Test
    fun largeGuideImportsAndPrunes() = runBlocking {
        val url = server.url("/large.xml").toString()
        repository.upsertCustomSource("p1", url)
        server.enqueue(xmlResponse(largeXml(channelCount = 2_000, programmes = 10_000)))
        val result = repository.refresh("p1")
        assertEquals(2_000, result.channelCount)
        assertEquals(10_000, database.epgDao().programmeCount("p1"))
    }

    @Test
    fun migrationThreeToFourCreatesEpgSourceTables() {
        val db = migrationHelper.createDatabase("phase5-migration", 3)
        db.close()
        migrationHelper.runMigrationsAndValidate("phase5-migration", 4, true, WatchioMigrations.MIGRATION_3_4)
    }

    private fun xml(): String =
        """
        <tv>
          <channel id="bbc.one"><display-name>BBC One</display-name><icon src="http://example.invalid/bbc.png"/></channel>
          <channel id="bbc.two"><display-name>BBC Two</display-name></channel>
          <programme channel="bbc.one" start="20260101000000 +0000" stop="20260101010000 +0000"><title>Morning &amp; News</title><desc>Desc &lt;x&gt;</desc></programme>
          <programme channel="bbc.one" start="20260101010000 +0000" stop="20260101020000 +0000"><title>Next</title></programme>
          <programme channel="bbc.one" start="bad" stop="20260101030000 +0000"><title>Bad</title></programme>
        </tv>
        """.trimIndent()

    private fun largeXml(channelCount: Int, programmes: Int): String = buildString {
        appendLine("<tv>")
        repeat(channelCount) { appendLine("""<channel id="c$it"><display-name>Channel $it</display-name></channel>""") }
        repeat(programmes) {
            val channel = "c${it % channelCount}"
            appendLine("""<programme channel="$channel" start="20260101000000 +0000" stop="20260101010000 +0000"><title>Program $it</title></programme>""")
        }
        appendLine("</tv>")
    }

    private fun xmlResponse(body: String, gzip: Boolean = false, etag: String? = null, lastModified: String? = null): MockResponse {
        val response = MockResponse().setHeader("Content-Type", "application/xml")
        etag?.let { response.setHeader("ETag", it) }
        lastModified?.let { response.setHeader("Last-Modified", it) }
        return if (gzip) {
            response.setHeader("Content-Encoding", "gzip").setBody(okio.Buffer().write(gzip(body)))
        } else {
            response.setBody(body)
        }
    }

    private fun gzip(value: String): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(value.toByteArray(Charsets.UTF_8)) }
        return out.toByteArray()
    }

    private fun parserTime(value: String): Long = com.iamskorpz.watchioiptv.data.epg.XmlTvParser().parseXmlTvTime(value)!!

    private class InMemorySecretStore : SecretStore {
        private val values = mutableMapOf<String, String>()
        override suspend fun putSecret(key: String, value: String) { values[key] = value }
        override suspend fun getSecret(key: String): String? = values[key]
        override suspend fun removeSecret(key: String) { values.remove(key) }
    }

    companion object {
        const val BROTLI_XML_BASE64 = "GwgBoBwHdky8xVzgTbjiCYL/dk6rrNK/m+kNpt2ghEFSJk+WuwgzTPluD/32bRU8UNL2AlmYaDavT49Pz4pyYsZsJtwHex5jLY8oprlqY+n2X71KoWI/wZPnIc6xkGzK7IiCvDhmepHQK38pEQO3mzMph2QG3bsPlW60x4J+tfsOSFtl72qbt/wOTZQ5xVCxHg8="
    }
}
