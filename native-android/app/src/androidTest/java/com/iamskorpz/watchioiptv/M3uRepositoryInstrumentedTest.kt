package com.iamskorpz.watchioiptv

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import com.iamskorpz.watchioiptv.data.library.SearchCatalogGeneration
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.iamskorpz.watchioiptv.core.database.FavoriteEntity
import com.iamskorpz.watchioiptv.core.database.WatchHistoryEntity
import com.iamskorpz.watchioiptv.core.database.WatchioDatabase
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.core.network.NetworkModule
import com.iamskorpz.watchioiptv.core.util.WatchioClock
import com.iamskorpz.watchioiptv.data.m3u.M3uFileInput
import com.iamskorpz.watchioiptv.data.m3u.M3uRepository
import com.iamskorpz.watchioiptv.data.m3u.M3uUrlInput
import com.iamskorpz.watchioiptv.domain.model.ContentType
import com.iamskorpz.watchioiptv.domain.model.InputMode
import com.iamskorpz.watchioiptv.domain.model.StreamFormat
import com.iamskorpz.watchioiptv.domain.repository.SettingsRepository
import java.io.ByteArrayInputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class M3uRepositoryInstrumentedTest {
    private lateinit var database: WatchioDatabase
    private lateinit var server: MockWebServer
    private lateinit var settings: FakeSettingsRepository
    private lateinit var repository: M3uRepository
    private val generation = SearchCatalogGeneration()
    private var localContent: String = ""

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            WatchioDatabase::class.java,
        ).build()
        server = MockWebServer()
        server.start()
        settings = FakeSettingsRepository()
        repository = M3uRepository(
            database = database,
            okHttpClient = NetworkModule().okHttpClient,
            settingsRepository = settings,
            clock = object : WatchioClock { override fun nowEpochMs(): Long = 2000L },
            searchGeneration = generation,
            runInTransaction = { block -> generation.mutate { database.withTransaction { block() } } },
            openLocalInputStream = { ByteArrayInputStream(localContent.toByteArray(Charsets.UTF_8)) },
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
        database.close()
    }

    @Test
    fun importsUrlAndLocalProvidersWithCountsAndCategories() = runBlocking {
        server.enqueue(playlistResponse(samplePlaylist()))
        val urlProviderId = repository.addUrlProvider(M3uUrlInput("M3U URL", server.url("/playlist.m3u?token=fake").toString()))
        assertEquals(1, repository.counts(urlProviderId).liveCount)
        assertEquals(1, repository.counts(urlProviderId).movieCount)
        assertEquals(1, repository.counts(urlProviderId).seriesCount)
        assertEquals(3, database.m3uItemDao().getFirstByProvider(urlProviderId, 10).size)
        assertEquals("http://example.invalid/epg.xml", database.epgDao().getEnabledSource(urlProviderId)?.url)

        localContent = samplePlaylist()
        val fileProviderId = repository.addFileProvider(M3uFileInput("Local M3U", "content://watchio/fake.m3u"))
        assertEquals(ProviderId(fileProviderId), settings.selected.value)
        assertEquals(1, repository.counts(fileProviderId).liveCount)
    }

    @Test
    fun failedRefreshPreservesExistingCatalog() = runBlocking {
        server.enqueue(playlistResponse(samplePlaylist()))
        val providerId = repository.addUrlProvider(M3uUrlInput("M3U URL", server.url("/playlist.m3u").toString()))
        assertEquals(1, repository.counts(providerId).liveCount)

        server.enqueue(MockResponse().setResponseCode(500))
        val refresh = runCatching { repository.refresh(providerId) }
        assertTrue(refresh.isFailure)
        assertEquals(1, repository.counts(providerId).liveCount)
        assertEquals(1, repository.counts(providerId).movieCount)
    }

    @Test
    fun stableIdentityPreservesFavoritesAndHistoryAcrossRefresh() = runBlocking {
        server.enqueue(playlistResponse(samplePlaylist(urlSuffix = "one.ts")))
        val providerId = repository.addUrlProvider(M3uUrlInput("M3U URL", server.url("/playlist.m3u").toString()))
        val item = database.m3uItemDao().getFirstByProvider(providerId, 1).single()
        database.favoriteDao().upsert(
            FavoriteEntity(providerId, ContentType.Live.persisted, item.itemId, "", item.name, item.tvgLogo, 2000L),
        )
        database.watchHistoryDao().upsert(
            WatchHistoryEntity(providerId, ContentType.Live.persisted, item.itemId, "", item.name, item.tvgLogo, 0L, null, 2000L),
        )

        server.enqueue(playlistResponse(samplePlaylist(urlSuffix = "rotated.ts", displayName = "Live One HD")))
        repository.refresh(providerId)

        assertNotNull(database.favoriteDao().find(providerId, ContentType.Live.persisted, item.itemId))
        assertNotNull(database.watchHistoryDao().find(providerId, ContentType.Live.persisted, item.itemId))
    }

    @Test
    fun largePlaylistImportsFiftyThousandEntries() = runBlocking {
        server.enqueue(playlistResponse(largePlaylist(50_000)))
        val providerId = repository.addUrlProvider(M3uUrlInput("Large M3U", server.url("/large.m3u").toString()))
        assertEquals(50_000, repository.counts(providerId).liveCount)
        assertEquals(50_000, database.m3uItemDao().countByProviderAndType(providerId, ContentType.Live.persisted))
    }

    @Test
    fun emptyPlaylistRefreshIsRejectedWhenCachedCatalogExists() = runBlocking {
        server.enqueue(playlistResponse(samplePlaylist()))
        val providerId = repository.addUrlProvider(M3uUrlInput("M3U URL", server.url("/playlist.m3u").toString()))
        assertEquals(1, repository.counts(providerId).liveCount)

        server.enqueue(playlistResponse("#EXTM3U\n"))
        val emptyRefresh = runCatching { repository.refresh(providerId) }
        assertTrue(emptyRefresh.isFailure)
        assertEquals(1, repository.counts(providerId).liveCount)
        assertEquals(1, repository.counts(providerId).movieCount)
        assertEquals(1, repository.counts(providerId).seriesCount)
    }

    @Test
    fun unchangedRefreshKeepsRowsAndPartialRefreshPublishesOnlyTheDelta() = runBlocking {
        fun livePlaylist(vararg rows: Pair<String, String>) = buildString {
            appendLine("#EXTM3U")
            rows.forEach { (name, url) ->
                appendLine("#EXTINF:-1 tvg-id=\"$name\" group-title=\"News\",$name")
                appendLine("https://fixture.invalid/live/$url.ts")
            }
        }
        val initial = livePlaylist("First" to "one", "Second" to "two")
        server.enqueue(playlistResponse(initial))
        val provider = repository.addUrlProvider(M3uUrlInput("Fixture", server.url("/playlist.m3u").toString()))
        val dao = database.m3uItemDao()
        val cached = dao.getFirstByProvider(provider, 10).associateBy { it.name }
        dao.upsertAll(cached.values.map { it.copy(createdAtEpochMs = 111, updatedAtEpochMs = 222) })

        server.enqueue(playlistResponse(initial))
        assertTrue(repository.refresh(provider).changedSections.isEmpty())
        assertEquals(listOf(222L, 222L), dao.getFirstByProvider(provider, 10).map { it.updatedAtEpochMs })

        server.enqueue(playlistResponse(livePlaylist("First" to "rotated", "Third" to "three")))
        assertEquals(setOf(ContentType.Live), repository.refresh(provider).changedSections)
        val after = dao.getFirstByProvider(provider, 10).associateBy { it.name }
        assertEquals(setOf("First", "Third"), after.keys)
        assertEquals(cached.getValue("First").itemId, after.getValue("First").itemId)
        assertEquals(111L, after.getValue("First").createdAtEpochMs)
        assertTrue(after.getValue("First").directUrl.endsWith("/rotated.ts"))
    }

    @Test
    fun conditionalRefreshPreservesGenerationAndRejectsInvalidatedReceipt() = runBlocking {
        val tag = "\"playlist-1\""
        server.enqueue(playlistResponse(samplePlaylist()).setHeader("ETag", tag))
        val provider = repository.addUrlProvider(M3uUrlInput("Fixture", server.url("/playlist.m3u").toString()))
        assertEquals(null, server.takeRequest().getHeader("If-None-Match"))
        val revision = generation.idleRevision()
        val epg = database.epgDao()
        val source = requireNotNull(epg.getEnabledSource(provider)).copy(etag = "\"guide-1\"", lastSuccessAtEpochMs = 123L)
        epg.upsertSource(source)

        val sql = database.openHelper.writableDatabase
        sql.execSQL(
            "CREATE TRIGGER reject_staging BEFORE INSERT ON m3u_import_items " +
                "BEGIN SELECT RAISE(ABORT, '304 must bypass staging'); END",
        )
        try {
            server.enqueue(MockResponse().setResponseCode(304))
            assertTrue(repository.refresh(provider).changedSections.isEmpty())
        } finally {
            sql.execSQL("DROP TRIGGER reject_staging")
        }
        assertEquals(tag, server.takeRequest().getHeader("If-None-Match"))
        assertEquals(revision, generation.idleRevision())
        assertEquals(source, epg.getEnabledSource(provider))

        generation.invalidate()
        server.enqueue(playlistResponse(samplePlaylist()).setHeader("ETag", tag))
        assertTrue(repository.refresh(provider).changedSections.isEmpty())
        assertEquals(null, server.takeRequest().getHeader("If-None-Match"))
        assertEquals(source, epg.getEnabledSource(provider))
    }

    private fun samplePlaylist(
        urlSuffix: String = "one.ts",
        displayName: String = "Live One",
    ): String =
        """
        #EXTM3U url-tvg="http://example.invalid/epg.xml"
        #EXTINF:-1 tvg-id="live-one" tvg-logo="http://example.invalid/live.png" group-title="Live" catchup="default" catchup-days="3" tvg-shift="1",$displayName
        http://example.invalid/live/$urlSuffix
        #EXTINF:-1 group-title="Movies",Movie One
        http://example.invalid/movie/1.mp4
        #EXTINF:-1 group-title="Series",Series One S01E01
        http://example.invalid/series/1.mkv
        """.trimIndent()

    private fun largePlaylist(count: Int): String = buildString {
        appendLine("#EXTM3U")
        repeat(count) { index ->
            appendLine("""#EXTINF:-1 tvg-id="live-$index" group-title="Live",Live $index""")
            appendLine("http://example.invalid/live/$index.ts")
        }
    }

    private fun playlistResponse(body: String): MockResponse =
        MockResponse().setHeader("Content-Type", "audio/x-mpegurl").setBody(body)

    private class FakeSettingsRepository : SettingsRepository {
        val selected = MutableStateFlow<ProviderId?>(null)
        override val selectedProviderId: Flow<ProviderId?> = selected
        override val inputMode: Flow<InputMode> = MutableStateFlow(InputMode.Auto)
        override val streamFormat: Flow<StreamFormat> = MutableStateFlow(StreamFormat.Auto)
        override suspend fun setSelectedProviderId(providerId: ProviderId?) { selected.value = providerId }
        override suspend fun setInputMode(inputMode: InputMode) = Unit
        override suspend fun setStreamFormat(streamFormat: StreamFormat) = Unit
    }
}
