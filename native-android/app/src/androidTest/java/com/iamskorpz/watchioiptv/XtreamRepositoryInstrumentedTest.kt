package com.iamskorpz.watchioiptv

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import com.iamskorpz.watchioiptv.core.datastore.WatchioSettingsRepository
import com.iamskorpz.watchioiptv.core.util.SystemWatchioClock
import com.iamskorpz.watchioiptv.core.security.AndroidSecretStore
import com.iamskorpz.watchioiptv.data.xtream.WatchioEndpointConfigSource
import com.iamskorpz.watchioiptv.data.xtream.WatchioEndpointManager
import com.iamskorpz.watchioiptv.data.m3u.M3uRepository
import com.iamskorpz.watchioiptv.data.epg.EpgRefreshCoordinator
import com.iamskorpz.watchioiptv.data.epg.EpgRepository
import com.iamskorpz.watchioiptv.data.library.SearchRepository
import com.iamskorpz.watchioiptv.data.library.SearchBackendMode
import com.iamskorpz.watchioiptv.data.library.SearchScope
import com.iamskorpz.watchioiptv.data.refresh.ContentSync
import com.iamskorpz.watchioiptv.data.refresh.Preparation
import com.iamskorpz.watchioiptv.data.refresh.CatalogRefreshCoordinator
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.iamskorpz.watchioiptv.core.database.WatchioDatabase
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.core.network.NetworkModule
import com.iamskorpz.watchioiptv.core.security.ProviderCredentialStore
import com.iamskorpz.watchioiptv.core.security.SecretStore
import com.iamskorpz.watchioiptv.core.util.WatchioClock
import com.iamskorpz.watchioiptv.data.RoomProviderRepository
import com.iamskorpz.watchioiptv.data.library.SearchCatalogGeneration
import com.iamskorpz.watchioiptv.data.xtream.XtreamCredentialsInput
import com.iamskorpz.watchioiptv.data.xtream.CatalogSyncKey
import com.iamskorpz.watchioiptv.data.xtream.CatalogSyncState
import com.iamskorpz.watchioiptv.data.xtream.XtreamRepository
import com.iamskorpz.watchioiptv.domain.model.InputMode
import com.iamskorpz.watchioiptv.domain.model.StreamFormat
import com.iamskorpz.watchioiptv.domain.repository.SettingsRepository
import com.iamskorpz.watchioiptv.domain.repository.XtreamAccountMetadata
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class XtreamRepositoryInstrumentedTest {
    private lateinit var database: WatchioDatabase
    private lateinit var server: MockWebServer
    private lateinit var secretStore: InMemorySecretStore
    private lateinit var credentialStore: ProviderCredentialStore
    private lateinit var settings: FakeSettingsRepository
    private lateinit var repository: XtreamRepository
    private lateinit var searchGeneration: SearchCatalogGeneration

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            WatchioDatabase::class.java,
        ).build()
        server = MockWebServer()
        server.start()
        secretStore = InMemorySecretStore()
        credentialStore = ProviderCredentialStore(secretStore)
        settings = FakeSettingsRepository()
        searchGeneration = SearchCatalogGeneration()
        repository = XtreamRepository(
            searchGeneration = searchGeneration,
            database = database,
            credentialStore = credentialStore,
            settingsRepository = settings,
            retrofitFactory = NetworkModule()::retrofit,
            clock = object : WatchioClock { override fun nowEpochMs(): Long = 1000L },
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
        database.close()
    }

    @Test
    fun importsXtreamCatalogAndRefreshReplacesProviderRows() = runBlocking {
        enqueueSuccessfulCatalog(live = 2, movies = 2, series = 1)
        val result = repository.addProvider(input())

        assertEquals(2, result.liveCount)
        assertEquals(2, result.movieCount)
        assertEquals(1, result.seriesCount)
        assertEquals(result.providerId, settings.selected.value)
        assertNotNull(secretStore.getSecret("provider.${result.providerId.value}.xtream_password"))
        assertEquals(2, database.liveStreamDao().countByProvider(result.providerId.value))
        assertEquals(2, database.vodDao().countByProvider(result.providerId.value))
        assertEquals(1, database.seriesDao().countByProvider(result.providerId.value))
        assertEquals("2", settings.metadata(result.providerId).value.maxConnections)
        assertEquals("1", settings.metadata(result.providerId).value.activeConnections)
        assertEquals(listOf("ts", "m3u8"), settings.metadata(result.providerId).value.allowedOutputFormats)

        enqueueSuccessfulCatalog(live = 1, movies = 1, series = 2)
        val refresh = repository.refreshProvider(result.providerId)
        assertEquals(1, refresh.liveCount)
        assertEquals(1, database.liveStreamDao().countByProvider(result.providerId.value))
        assertEquals(2, database.seriesDao().countByProvider(result.providerId.value))
    }

    @Test
    fun sectionRefreshPublishesCommittedIdsForCompactSearch() = runBlocking {
        enqueueSuccessfulCatalog(live = 2, movies = 1, series = 1)
        val provider = repository.addProvider(input()).providerId
        val before = database.liveStreamDao().getByProvider(provider.value).map { it.streamId }.toSet()
        val revision = searchGeneration.idleRevision()
        server.enqueue(json("""{"user_info":{"auth":1,"status":"Active"}}"""))
        server.enqueue(json("""[{"category_id":"1","category_name":"Live"}]"""))
        server.enqueue(json("""[{"stream_id":"new","name":"Replacement","category_id":"1"}]"""))
        repository.refreshLive(provider)
        val committed = searchGeneration.completeChange(revision, searchGeneration.idleRevision())
        assertEquals(provider, committed?.provider)
        assertEquals(before + "new", committed?.ids)
        assertEquals(listOf("new"), database.liveStreamDao().getByProvider(provider.value).map { it.streamId })
    }

    @Test
    fun duplicateProviderIsRejectedBeforeNetworkAndDeleteRemovesXtreamSecrets() = runBlocking {
        enqueueSuccessfulCatalog(live = 1, movies = 1, series = 1)
        val result = repository.addProvider(input())

        val duplicate = runCatching { repository.addProvider(input()) }
        assertTrue(duplicate.isFailure)
        assertEquals(0, server.requestCount - 7)

        RoomProviderRepository(database.providerDao(), credentialStore).deleteProvider(result.providerId)
        assertEquals(0, database.liveStreamDao().countByProvider(result.providerId.value))
        assertNull(credentialStore.getXtreamCredentials(result.providerId.value))
    }

    @Test
    fun invalidAuthDoesNotCreateProviderOrSecrets() = runBlocking {
        server.enqueue(json("""{"user_info":{"auth":0,"status":"Disabled"}}"""))
        val failure = runCatching { repository.addProvider(input()) }

        assertTrue(failure.isFailure)
        assertTrue(database.providerDao().getAll().isEmpty())
        assertTrue(secretStore.isEmpty())
    }

    @Test
    fun failedSectionRefreshPreservesPreviousAccountMetadata() = runBlocking {
        enqueueSuccessfulCatalog(live = 1, movies = 1, series = 1)
        val result = repository.addProvider(input())
        assertEquals("2", settings.metadata(result.providerId).value.maxConnections)

        server.enqueue(MockResponse().setResponseCode(500).setBody("{}"))
        val failure = runCatching { repository.refreshLive(result.providerId) }

        assertTrue(failure.isFailure)
        assertEquals("2", settings.metadata(result.providerId).value.maxConnections)
        assertEquals("1", settings.metadata(result.providerId).value.activeConnections)
    }

    @Test
    fun largeSyntheticCatalogImportsWithoutDuplicates() = runBlocking {
        enqueueSuccessfulCatalog(live = 10_000, movies = 10_000, series = 5_000)
        val result = repository.addProvider(input(displayName = "Large Provider"))

        assertEquals(10_000, database.liveStreamDao().countByProvider(result.providerId.value))
        assertEquals(10_000, database.vodDao().countByProvider(result.providerId.value))
        assertEquals(5_000, database.seriesDao().countByProvider(result.providerId.value))
    }

    @Test
    fun twoPhaseReturnsAfterLiveWhileMoviesAndSeriesRunConcurrently() = runBlocking {
        val deferredRequests = CountDownLatch(2)
        val releaseDeferred = CountDownLatch(1)
        server.dispatcher = twoPhaseDispatcher(deferredRequests, releaseDeferred)

        val result = repository.addProviderTwoPhase(input())

        assertEquals(1, result.liveCount)
        assertEquals(0, result.movieCount)
        assertEquals(0, result.seriesCount)
        assertEquals(result.providerId, settings.selected.value)
        assertNotNull(credentialStore.getXtreamCredentials(result.providerId.value))
        assertEquals(1, database.liveStreamDao().countByProvider(result.providerId.value))
        assertEquals(0, database.vodDao().countByProvider(result.providerId.value))
        assertEquals(0, database.seriesDao().countByProvider(result.providerId.value))
        assertEquals(0, database.episodeDao().getByProvider(result.providerId.value).size)
        assertEquals(CatalogSyncState.Syncing, repository.catalogSyncStates.value[CatalogSyncKey(result.providerId, com.iamskorpz.watchioiptv.domain.model.ContentType.Movie)])
        assertEquals(CatalogSyncState.Syncing, repository.catalogSyncStates.value[CatalogSyncKey(result.providerId, com.iamskorpz.watchioiptv.domain.model.ContentType.Series)])
        assertTrue(deferredRequests.await(5, TimeUnit.SECONDS))

        releaseDeferred.countDown()
        repository.awaitDeferredCatalogSync(result.providerId)
        assertEquals(1, database.vodDao().countByProvider(result.providerId.value))
        assertEquals(1, database.seriesDao().countByProvider(result.providerId.value))
        assertEquals(CatalogSyncState.Ready, repository.catalogSyncStates.value[CatalogSyncKey(result.providerId, com.iamskorpz.watchioiptv.domain.model.ContentType.Movie)])
        assertEquals(CatalogSyncState.Ready, repository.catalogSyncStates.value[CatalogSyncKey(result.providerId, com.iamskorpz.watchioiptv.domain.model.ContentType.Series)])
    }

    @Test
    fun duplicateTwoPhaseImportReusesProviderAndDoesNotDuplicateActiveDeferredSync() = runBlocking {
        val deferredRequests = CountDownLatch(2)
        val releaseDeferred = CountDownLatch(1)
        val deferredStarts = AtomicInteger()
        repository.onDeferredSyncStarted = { deferredStarts.incrementAndGet() }
        server.dispatcher = twoPhaseDispatcher(deferredRequests, releaseDeferred)

        val first = repository.addProviderTwoPhase(input())
        assertTrue(deferredRequests.await(5, TimeUnit.SECONDS))
        val second = repository.addProviderTwoPhase(input())

        assertEquals(first.providerId, second.providerId)
        assertEquals(1, database.providerDao().getAll().size)
        assertEquals(1, deferredStarts.get())
        releaseDeferred.countDown()
        repository.awaitDeferredCatalogSync(first.providerId)
    }

    @Test
    fun deferredFailureKeepsPhaseOneProviderUsable() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when {
                request.path?.contains("action=get_vod_categories") == true -> MockResponse().setResponseCode(500)
                else -> twoPhaseResponse(request)
            }
        }
        val result = repository.addProviderTwoPhase(input())
        repository.awaitDeferredCatalogSync(result.providerId)

        assertNotNull(database.providerDao().findById(result.providerId.value))
        assertEquals(result.providerId, settings.selected.value)
        assertEquals(1, database.liveStreamDao().countByProvider(result.providerId.value))
        assertEquals(CatalogSyncState.Failed, repository.catalogSyncStates.value[CatalogSyncKey(result.providerId, com.iamskorpz.watchioiptv.domain.model.ContentType.Movie)])
    }

    @Test
    fun twoPhaseAuthenticationFailureCreatesNothing() = runBlocking {
        server.enqueue(json("""{"user_info":{"auth":0,"status":"Disabled"}}"""))
        assertTrue(runCatching { repository.addProviderTwoPhase(input()) }.isFailure)
        assertTrue(database.providerDao().getAll().isEmpty())
        assertTrue(secretStore.isEmpty())
    }

    @Test
    fun refreshPreservesRetainedSeriesSeasonsEpisodesAndRejectsEmptyResponse() = runBlocking {
        enqueueSuccessfulCatalog(live = 1, movies = 1, series = 2)
        val added = repository.addProvider(input())
        val pid = added.providerId.value

        database.seriesDao().upsertSeasons(
            listOf(com.iamskorpz.watchioiptv.core.database.SeasonEntity(pid, "1", 1, "Season 1", "s1", null, null, null, null, null, 1, 1000L)),
        )
        database.episodeDao().upsertAll(
            listOf(com.iamskorpz.watchioiptv.core.database.EpisodeEntity(pid, "1", "ep-1", 1, 1, "Ep 1", "ep 1", null, null, "mp4", null, 1200, null, null, null, null, null, null, 1000L)),
        )
        database.seriesDao().upsertSeasons(
            listOf(com.iamskorpz.watchioiptv.core.database.SeasonEntity(pid, "2", 1, "Season 1", "s2", null, null, null, null, null, 1, 1000L)),
        )
        database.episodeDao().upsertAll(
            listOf(com.iamskorpz.watchioiptv.core.database.EpisodeEntity(pid, "2", "ep-2", 1, 1, "Ep 2", "ep 2", null, null, "mp4", null, 1200, null, null, null, null, null, null, 1000L)),
        )

        // Refresh retaining Series 1 and removing Series 2
        server.enqueue(json("""{"user_info":{"username":"fake-user","auth":1,"status":"Active"},"server_info":{}}"""))
        server.enqueue(json(categories("series", 1)))
        server.enqueue(json(series(1)))
        repository.refreshSeries(added.providerId)

        assertEquals(1, database.seriesDao().countByProvider(pid))
        assertEquals(1, database.seriesDao().getSeasons(pid, "1").size)
        assertEquals(1, database.episodeDao().getBySeries(pid, "1").size)
        assertEquals(0, database.episodeDao().getBySeries(pid, "2").size)

        // Suspicious empty series response is rejected and preserves Series 1 + its episodes
        server.enqueue(json("""{"user_info":{"username":"fake-user","auth":1,"status":"Active"},"server_info":{}}"""))
        server.enqueue(json(categories("series", 1)))
        server.enqueue(json("[]"))
        assertTrue(runCatching { repository.refreshSeries(added.providerId) }.isFailure)
        assertEquals(1, database.seriesDao().countByProvider(pid))
        assertEquals(1, database.episodeDao().getBySeries(pid, "1").size)
    }

    private fun twoPhaseDispatcher(started: CountDownLatch, release: CountDownLatch) = object : Dispatcher() {
        override fun dispatch(request: RecordedRequest): MockResponse {
            if (request.path?.contains("action=get_vod_categories") == true || request.path?.contains("action=get_series_categories") == true) {
                started.countDown()
                release.await(10, TimeUnit.SECONDS)
            }
            return twoPhaseResponse(request)
        }
    }

    private fun twoPhaseResponse(request: RecordedRequest): MockResponse = when {
        request.path?.contains("action=get_live_categories") == true -> json(categories("live", 1))
        request.path?.contains("action=get_live_streams") == true -> json(liveStreams(1))
        request.path?.contains("action=get_vod_categories") == true -> json(categories("movie", 1))
        request.path?.contains("action=get_vod_streams") == true -> json(vodStreams(1))
        request.path?.contains("action=get_series_categories") == true -> json(categories("series", 1))
        request.path?.contains("action=get_series") == true -> json(series(1))
        else -> json("""{"user_info":{"username":"fake-user","auth":1,"status":"Active"},"server_info":{}}""")
    }

    @Test
    fun managedContentFirstLoginAndUpgrade() = runBlocking {
        val args = androidx.test.platform.app.InstrumentationRegistry.getArguments()
        val base = ApplicationProvider.getApplicationContext<Context>()
        check(base.packageName == "com.iamskorpz.watchioiptv.uitest.syncgate" ||
            (base.packageName == "com.iamskorpz.watchioiptv.uitest" && !args.containsKey("phase")))
        val name = "sync-" + java.util.UUID.fromString(args.getString("syncId") ?: java.util.UUID.randomUUID().toString())
        val folder = java.io.File(base.noBackupFilesDir, name).apply { mkdirs() }
        val isolated = object : android.content.ContextWrapper(base) {
            override fun getNoBackupFilesDir() = folder
            override fun getSharedPreferences(key: String, mode: Int) = base.getSharedPreferences("$name-$key", mode)
        }
        val job = kotlinx.coroutines.SupervisorJob()
        val scope = kotlinx.coroutines.CoroutineScope(job + kotlinx.coroutines.Dispatchers.IO)
        val localStore = PreferenceDataStoreFactory.create(scope = scope) {
            java.io.File(folder, "state.preferences_pb")
        }
        val prefs = WatchioSettingsRepository(localStore)
        val db = Room.databaseBuilder(base, WatchioDatabase::class.java, "$name.db").build()
        try {
            val upgrade = args.getString("phase") == "upgrade"
            val port = java.io.File(folder, "port")
            server.shutdown()
            server = MockWebServer()
            server.start(java.net.InetAddress.getByName("127.0.0.1"), if (upgrade) port.readText().toInt() else 0)
            if (!upgrade) port.writeText(server.port.toString())
            val address = "http://127.0.0.1:${server.port}"
            val manager = WatchioEndpointManager(object : WatchioEndpointConfigSource {
                override suspend fun remote(): String? = null
                override suspend fun cached(): String? = null
                override suspend fun bundled() = """{"version":1,"endpoints":[{"id":"fixture","url":"$address"}]}"""
                override suspend fun saveCache(raw: String) = Unit
                override fun lastWorking(): String? = null
                override fun saveLastWorking(url: String) = Unit
                override fun clearLastWorking() = Unit
            })
            val guideRequests = AtomicInteger()
            val guideOffline = java.util.concurrent.atomic.AtomicBoolean()
            val movieRequests = AtomicInteger()
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    if (request.path?.contains("action=get_vod_streams") == true) movieRequests.incrementAndGet()
                    if (request.path?.startsWith("/xmltv.php") == true) {
                        guideRequests.incrementAndGet()
                        if (guideOffline.get()) return MockResponse().setResponseCode(503)
                        val format = java.text.SimpleDateFormat("yyyyMMddHHmmss Z", java.util.Locale.US)
                        val now = System.currentTimeMillis()
                        val start = format.format(java.util.Date(now - 60000))
                        val end = format.format(java.util.Date(now + 3600000))
                        return MockResponse().setBody("""<tv><channel id="live.1"><display-name>Live 1</display-name></channel><programme channel="live.1" start="$start" stop="$end"><title>Fixture</title></programme></tv>""")
                    }
                    if (upgrade && request.path?.contains("action=get_vod_streams") == true) return json(vodStreams(2))
                    return twoPhaseResponse(request)
                }
            }
            val network = NetworkModule()
            val clock = SystemWatchioClock
            val credentialStore = ProviderCredentialStore(AndroidSecretStore(base, "$name-secrets"))
            val xtream = XtreamRepository(database = db, credentialStore = credentialStore, settingsRepository = prefs,
                retrofitFactory = network::retrofit, clock = clock, searchGeneration = searchGeneration, endpointManager = manager)
            val m3u = M3uRepository(db, network.okHttpClient, prefs, clock, { null })
            val catalog = CatalogRefreshCoordinator(db, xtream, m3u, clock, scope)
            val guide = EpgRefreshCoordinator(database = db, epgRepository = EpgRepository(db, network.okHttpClient, credentialStore, clock))
            val search = SearchRepository(db, prefs, indexContext = isolated, mode = SearchBackendMode.Indexed, generation = searchGeneration)
            fun sync() = ContentSync(isolated, db, prefs, xtream, catalog, guide, search)
            val state = java.io.File(folder, "installed")
            val id = if (upgrade) {
                val saved = checkNotNull(prefs.selectedProviderId.first())
                assertEquals("${saved.value}:900013", state.readText())
                assertEquals(900014, BuildConfig.VERSION_CODE)
                assertEquals(1, xtream.counts(saved).movieCount)
                assertNotNull(credentialStore.getXtreamCredentials(saved.value))
                saved
            } else {
                assertNull(prefs.selectedProviderId.first())
                xtream.addProvider(input().copy(managed = true)).providerId
            }
            val stages = mutableListOf<Preparation>()
            sync().prepare(id) { stages.add(it) }
            assertTrue(stages.map { it.stage }.toString(), stages.last().ready)
            assertEquals(listOf("Live TV", "Movies", "TV Shows", "TV Guide", "Preparing search"),
                stages.map { it.stage }.distinct().filterNot { it == "Finishing account import" || it == "Content ready" })
            assertEquals(5, stages.last().completed)
            assertEquals(listOf(1, if (upgrade) 2 else 1, 1), stages.last().counts)
            assertEquals(id, prefs.selectedProviderId.first())
            assertEquals(1, guideRequests.get())
            assertNotNull(guide.latestSuccessForProvider(id.value))
            assertEquals(if (upgrade) 2 else 1, search.search(id, "movie", SearchScope.Movies).movies.size)
            val requests = server.requestCount
            stages.clear()
            sync().prepare(id) { stages.add(it) }
            assertTrue(stages.single().ready)
            assertEquals(requests, server.requestCount)
            if (!args.containsKey("phase")) {
                val movie = com.iamskorpz.watchioiptv.domain.model.ContentType.Movie
                prefs.setRefreshOnMobile(true)
                prefs.setAutomaticContentRefreshEnabled(true)
                prefs.setSectionRefreshEpochMs(id, movie, 1L)
                prefs.setRefreshOnStart(false)
                sync().prepare(id) { stages.add(it) }
                assertEquals(requests, server.requestCount)
                prefs.setRefreshOnStart(true)
                val before = movieRequests.get()
                val cold = sync()
                val dueStages = mutableListOf<Preparation>()
                cold.prepare(id) { stages.add(it); dueStages.add(it) }
                assertTrue(dueStages.any { it.stage == "Movies" && it.dueOnly })
                assertTrue(dueStages.none { it.stage in setOf("Live TV", "TV Shows", "TV Guide", "Preparing search") })
                assertTrue(stages.last().ready)
                assertEquals(before + 1, movieRequests.get())
                assertTrue(!cold.needsStartupRefresh(id))
                sync().prepare(id) { stages.add(it) }
                assertEquals(before + 1, movieRequests.get())

                val backup = com.iamskorpz.watchioiptv.feature.backup.WatchioBackupRepository(
                    isolated, db, localStore, AndroidSecretStore(base, "$name-secrets"))
                val bytes = backup.create("fixture backup".toCharArray(), includeCredentials = false)
                val payload = backup.preview(bytes, "fixture backup".toCharArray()).first
                val installed = base.packageManager.getPackageInfo(base.packageName, 0).lastUpdateTime
                assertTrue(checkNotNull(payload.epgSources.single().lastSuccessAt) > installed)
                assertTrue(checkNotNull(prefs.observeSectionRefreshEpochMs(id, movie).first()) > installed)
                db.liveStreamDao().deleteByProvider(id.value)
                db.vodDao().deleteByProvider(id.value)
                db.seriesDao().deleteByProvider(id.value)
                db.epgDao().deleteProgrammes(id.value)
                backup.restore(payload)
                assertNull(guide.latestSuccessForProvider(id.value))
                assertEquals(0L, prefs.observeSectionRefreshEpochMs(id, movie).first())
                guideOffline.set(true)
                val restored = sync()
                restored.prepare(id) { stages.add(it) }
                assertTrue(stages.last().guideUnavailable && !stages.last().ready)
                assertEquals(listOf(1, 1, 1), stages.last().counts)
                assertTrue(restored.canRefreshAutomatically(id))
                assertNull(guide.latestSuccessForProvider(id.value))
                val imported = movieRequests.get()
                guideOffline.set(false)
                restored.prepare(id, retryGuide = true) { stages.add(it) }
                assertTrue(stages.last().ready)
                assertEquals(imported, movieRequests.get())
                assertEquals(1, db.epgDao().programmeCount(id.value))
            }
            state.writeText("${id.value}:${BuildConfig.VERSION_CODE}")
        } finally {
            job.cancelAndJoin()
            db.close()
        }
    }

    private fun input(displayName: String = "Provider A") = XtreamCredentialsInput(
        displayName = displayName,
        serverUrl = server.url("/").toString(),
        username = "fake-user",
        password = "fake-pass",
    )

    private fun enqueueSuccessfulCatalog(live: Int, movies: Int, series: Int) {
        server.enqueue(json("""{"user_info":{"username":"fake-user","auth":1,"status":"Active","active_cons":"1","max_connections":"2","allowed_output_formats":["ts","m3u8"]},"server_info":{"url":"example.invalid","server_protocol":"http"}}"""))
        server.enqueue(json(categories("live", 3)))
        server.enqueue(json(liveStreams(live)))
        server.enqueue(json(categories("movie", 2)))
        server.enqueue(json(vodStreams(movies)))
        server.enqueue(json(categories("series", 2)))
        server.enqueue(json(series(series)))
    }

    private fun categories(prefix: String, count: Int): String =
        (1..count).joinToString(prefix = "[", postfix = "]") { index ->
            """{"category_id":"$prefix-$index","category_name":"${prefix.uppercase()} $index","parent_id":0}"""
        }

    private fun liveStreams(count: Int): String =
        (1..count).joinToString(prefix = "[", postfix = "]") { index ->
            """{"stream_id":$index,"name":"Live $index","stream_icon":"http://example.invalid/$index.png","category_id":"live-1","epg_channel_id":"live.$index","container_extension":"ts"}"""
        }

    private fun vodStreams(count: Int): String =
        (1..count).joinToString(prefix = "[", postfix = "]") { index ->
            """{"stream_id":"$index","name":"Movie $index","stream_icon":"http://example.invalid/m$index.png","category_id":"movie-1","rating":"7","container_extension":"mp4","genre":"Drama","youtube_trailer":"trailer"}"""
        }

    private fun series(count: Int): String =
        (1..count).joinToString(prefix = "[", postfix = "]") { index ->
            """{"series_id":"$index","name":"Series $index","cover":"http://example.invalid/s$index.png","plot":"Plot","cast":"Cast","director":"Director","genre":"Drama","releaseDate":"2024","rating":"8","youtube_trailer":"trailer","episode_run_time":"45","category_id":"series-1","last_modified":"100"}"""
        }

    private fun json(body: String): MockResponse =
        MockResponse().setHeader("Content-Type", "application/json").setBody(body)

    private class InMemorySecretStore : SecretStore {
        private val values = mutableMapOf<String, String>()
        override suspend fun putSecret(key: String, value: String) { values[key] = value }
        override suspend fun getSecret(key: String): String? = values[key]
        override suspend fun removeSecret(key: String) { values.remove(key) }
        fun isEmpty(): Boolean = values.isEmpty()
    }

    private class FakeSettingsRepository : SettingsRepository {
        val selected = MutableStateFlow<ProviderId?>(null)
        private val metadata = mutableMapOf<ProviderId, MutableStateFlow<XtreamAccountMetadata>>()
        override val selectedProviderId: Flow<ProviderId?> = selected
        override val inputMode: Flow<InputMode> = MutableStateFlow(InputMode.Auto)
        override val streamFormat: Flow<StreamFormat> = MutableStateFlow(StreamFormat.Auto)
        override suspend fun setSelectedProviderId(providerId: ProviderId?) { selected.value = providerId }
        override suspend fun setInputMode(inputMode: InputMode) = Unit
        override suspend fun setStreamFormat(streamFormat: StreamFormat) = Unit
        override fun observeXtreamAccountMetadata(providerId: ProviderId): Flow<XtreamAccountMetadata> = metadata(providerId)
        override suspend fun setXtreamAccountMetadata(providerId: ProviderId, metadata: XtreamAccountMetadata) {
            metadataFlow(providerId).value = metadata
        }
        fun metadata(providerId: ProviderId): MutableStateFlow<XtreamAccountMetadata> = metadataFlow(providerId)
        private fun metadataFlow(providerId: ProviderId): MutableStateFlow<XtreamAccountMetadata> =
            metadata.getOrPut(providerId) { MutableStateFlow(XtreamAccountMetadata()) }
    }
}
