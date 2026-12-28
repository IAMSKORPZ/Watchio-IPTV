package com.iamskorpz.watchioiptv

import android.content.Context
import android.view.ViewGroup
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.iamskorpz.watchioiptv.core.database.EpgSourceEntity
import com.iamskorpz.watchioiptv.core.database.M3uItemEntity
import com.iamskorpz.watchioiptv.core.database.ProviderEntity
import com.iamskorpz.watchioiptv.core.database.WatchioDatabase
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.core.player.PlaybackMedia
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerManager
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerMetadata
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerState
import com.iamskorpz.watchioiptv.core.security.ProviderCredentialStore
import com.iamskorpz.watchioiptv.core.security.SecretStore
import com.iamskorpz.watchioiptv.core.util.WatchioClock
import com.iamskorpz.watchioiptv.data.RoomFavoritesRepository
import com.iamskorpz.watchioiptv.data.RoomHistoryRepository
import com.iamskorpz.watchioiptv.data.epg.EpgRepository
import com.iamskorpz.watchioiptv.data.live.LiveTvRepository
import com.iamskorpz.watchioiptv.domain.model.InputMode
import com.iamskorpz.watchioiptv.domain.model.StreamFormat
import com.iamskorpz.watchioiptv.domain.playback.PlaybackUrlRequest
import com.iamskorpz.watchioiptv.domain.playback.PlaybackUrlResolver
import com.iamskorpz.watchioiptv.domain.repository.SettingsRepository
import com.iamskorpz.watchioiptv.feature.tvguide.TvGuideRepository
import com.iamskorpz.watchioiptv.feature.tvguide.TvGuideViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TvGuideViewModelInstrumentedTest {
    private lateinit var database: WatchioDatabase
    private lateinit var server: MockWebServer

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            WatchioDatabase::class.java,
        ).build()
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
        database.close()
    }

    @Test
    fun noCacheFailedRefreshLeavesLoadingFalse() = runBlocking {
        val providerId = ProviderId("p1")
        database.providerDao().upsert(ProviderEntity("p1", "Provider", "m3u_url", "http://example.invalid/list.m3u", 1, 1, null, true))
        database.epgDao().upsertSource(EpgSourceEntity("p1", "source", "custom_url", server.url("/guide.xml").toString(), true, 1, null, null, null, null, null, null, 0, 0, 1, 1))
        database.m3uItemDao().upsertAll(listOf(item("p1", "ch-1", "Channel One", "channel.one")))
        server.enqueue(MockResponse().setResponseCode(500))

        val viewModel = TvGuideViewModel(tvGuideRepository(providerId), FakePlayerManager(), FixedClock)
        repeat(40) {
            val state = viewModel.state.value
            if (!state.loading && !state.refreshing && state.errorMessage != null) return@repeat
            delay(100)
        }
        val state = viewModel.state.value

        assertFalse(state.loading)
        assertFalse(state.refreshing)
        assertTrue(state.channels.map { it.channelId }.contains("ch-1"))
        assertTrue(state.errorMessage.orEmpty().isNotBlank())
    }

    @Test
    fun previewLoadsOncePerChannelAndStopsWhenGuideLeaves() = runBlocking {
        val providerId = ProviderId("p1")
        database.providerDao().upsert(ProviderEntity("p1", "Provider", "m3u_url", "http://example.invalid/list.m3u", 1, 1, null, true))
        database.m3uItemDao().upsertAll(
            listOf(
                item("p1", "ch-1", "Channel One", "channel.one"),
                item("p1", "ch-2", "Channel Two", "channel.two"),
            ),
        )
        val player = FakePlayerManager()
        val viewModel = TvGuideViewModel(tvGuideRepository(providerId), player, FixedClock)
        repeat(40) {
            if (!viewModel.state.value.loading && viewModel.state.value.channels.size == 2) return@repeat
            delay(50)
        }
        val first = viewModel.state.value.channels[0]
        val second = viewModel.state.value.channels[1]

        viewModel.previewChannel(first)
        delay(50)
        viewModel.previewChannel(first)
        delay(50)
        assertEquals(1, player.loadCount)

        viewModel.previewChannel(second)
        delay(50)
        assertEquals(2, player.loadCount)

        val slot = com.iamskorpz.watchioiptv.feature.tvguide.WatchioGuideProgramme(
            "slot-b", second.channelId, "channel.two", "Programme B",
            startUtcMs = 1L, endUtcMs = FixedClock.nowEpochMs() + 60000, progress = 0.5f, isLiveNow = true,
        )
        val started = kotlinx.coroutines.CompletableDeferred<Unit>()
        viewModel.playProgramme(second, slot) { started.complete(Unit) }
        kotlinx.coroutines.withTimeout(5000) { started.await() }
        val fullscreen = com.iamskorpz.watchioiptv.ui.guideFullscreenContext(
            viewModel.state.value, viewModel::previewChannel, {},
        )
        assertEquals(second.displayName, fullscreen.channelName)
        assertEquals(second.displayName, player.snapshot().currentMedia?.title)
        assertEquals(second.channelId, viewModel.state.value.previewChannelId)
        assertEquals(slot.programmeId, viewModel.state.value.selectedProgrammeId)
        assertEquals(2, player.loadCount)

        viewModel.leaveGuide()
        assertTrue(player.state.value is WatchioPlayerState.Idle)
    }

    private fun tvGuideRepository(providerId: ProviderId): TvGuideRepository {
        val live = LiveTvRepository(
            database,
            FakeSettings(providerId),
            RoomFavoritesRepository(database.favoriteDao()),
            RoomHistoryRepository(database.watchHistoryDao()),
            FakeResolver,
        )
        val epg = EpgRepository(database, com.iamskorpz.watchioiptv.core.network.NetworkModule().okHttpClient, ProviderCredentialStore(FakeSecretStore), FixedClock)
        return TvGuideRepository(database, live, epg)
    }

    private fun item(providerId: String, id: String, name: String, tvgId: String) = M3uItemEntity(
        providerId = providerId,
        itemId = id,
        directUrl = "http://example.invalid/$id.ts",
        name = name,
        normalizedName = name.lowercase(),
        tvgId = tvgId,
        tvgName = name,
        tvgLogo = null,
        tvgUrl = null,
        tvgRec = null,
        tvgShift = null,
        groupTitle = "All",
        groupName = null,
        categoryId = "all",
        userAgent = null,
        referrer = null,
        catchupType = null,
        catchupSource = null,
        catchupDays = null,
        timeshiftHours = null,
        channelNumber = "1",
        contentType = "live",
        seriesName = null,
        seasonNumber = null,
        episodeNumber = null,
        playlistOrder = 1,
        createdAtEpochMs = 1,
        updatedAtEpochMs = 1,
    )

    private class FakeSettings(providerId: ProviderId) : SettingsRepository {
        override val selectedProviderId: Flow<ProviderId?> = flowOf(providerId)
        override val inputMode: Flow<InputMode> = flowOf(InputMode.Auto)
        override val streamFormat: Flow<StreamFormat> = flowOf(StreamFormat.Auto)
        override suspend fun setSelectedProviderId(providerId: ProviderId?) = Unit
        override suspend fun setInputMode(inputMode: InputMode) = Unit
        override suspend fun setStreamFormat(streamFormat: StreamFormat) = Unit
    }

    private object FakeResolver : PlaybackUrlResolver {
        override suspend fun resolve(request: PlaybackUrlRequest): String = "http://example.invalid/${request.contentId}.ts"
    }

    private class FakePlayerManager : WatchioPlayerManager {
        var loadCount = 0
            private set
        private var metadata = WatchioPlayerMetadata()
        private val mutableState = MutableStateFlow<WatchioPlayerState>(WatchioPlayerState.Idle(metadata))
        override val state: StateFlow<WatchioPlayerState> = mutableState
        override suspend fun load(media: PlaybackMedia) {
            loadCount += 1
            metadata = metadata.copy(currentMedia = media, isSeekable = !media.isLive)
            mutableState.value = WatchioPlayerState.Playing(metadata)
        }
        override fun play() {
            mutableState.value = WatchioPlayerState.Playing(metadata)
        }
        override fun pause() {
            mutableState.value = WatchioPlayerState.Paused(metadata)
        }
        override fun stop() {
            metadata = metadata.copy(currentMedia = null)
            mutableState.value = WatchioPlayerState.Idle(metadata)
        }
        override fun retry() = Unit
        override fun seekTo(positionMs: Long) {
            metadata = metadata.copy(positionMs = positionMs)
        }
        override fun seekBy(deltaMs: Long) {
            metadata = metadata.copy(positionMs = (metadata.positionMs + deltaMs).coerceAtLeast(0L))
        }
        override fun selectAudioTrack(track: com.iamskorpz.watchioiptv.core.player.WatchioAudioTrack) {
            metadata = metadata.copy(selectedAudioTrack = track)
        }
        override fun selectSubtitleTrack(track: com.iamskorpz.watchioiptv.core.player.WatchioSubtitleTrack?) {
            metadata = metadata.copy(selectedSubtitleTrack = track)
        }
        override fun setVideoScalingMode(mode: com.iamskorpz.watchioiptv.domain.repository.VideoScalingMode) {
            metadata = metadata.copy(videoScalingMode = mode)
        }
        override fun setPlaybackSpeed(speed: Float) {
            metadata = metadata.copy(playbackSpeed = speed)
        }
        override fun setMuted(muted: Boolean) {
            metadata = metadata.copy(isMuted = muted)
        }
        override fun restart() {
            seekTo(0L)
            play()
        }
        override fun snapshot(): WatchioPlayerMetadata = metadata
        override fun attachSurface(container: ViewGroup) = Unit
        override fun detachSurface(container: ViewGroup) = Unit
        override fun release() = Unit
    }

    private object FixedClock : WatchioClock {
        override fun nowEpochMs(): Long = 90 * 60_000L
    }

    private object FakeSecretStore : SecretStore {
        override suspend fun putSecret(key: String, value: String) = Unit
        override suspend fun getSecret(key: String): String? = null
        override suspend fun removeSecret(key: String) = Unit
    }
}
