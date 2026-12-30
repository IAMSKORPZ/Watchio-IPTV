package com.iamskorpz.watchioiptv

import android.view.ViewGroup
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.core.player.PlaybackMedia
import com.iamskorpz.watchioiptv.core.player.WatchioAudioTrack
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerManager
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerMetadata
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerState
import com.iamskorpz.watchioiptv.core.player.WatchioSubtitleTrack
import com.iamskorpz.watchioiptv.core.util.WatchioClock
import com.iamskorpz.watchioiptv.data.epg.EpgImportResult
import com.iamskorpz.watchioiptv.data.epg.EpgRefreshCoordinator
import com.iamskorpz.watchioiptv.data.live.LiveTvCategory
import com.iamskorpz.watchioiptv.data.live.LiveTvCategoryKind
import com.iamskorpz.watchioiptv.data.live.LiveTvChannel
import com.iamskorpz.watchioiptv.data.live.LiveTvNowNext
import com.iamskorpz.watchioiptv.data.live.LiveTvPlaybackRequest
import com.iamskorpz.watchioiptv.data.live.LiveTvRepository
import com.iamskorpz.watchioiptv.domain.model.ContentType
import com.iamskorpz.watchioiptv.domain.model.InputMode
import com.iamskorpz.watchioiptv.domain.model.ProviderType
import com.iamskorpz.watchioiptv.domain.model.StreamFormat
import com.iamskorpz.watchioiptv.domain.repository.FavoriteItem
import com.iamskorpz.watchioiptv.domain.repository.FavoritesRepository
import com.iamskorpz.watchioiptv.domain.repository.HistoryItem
import com.iamskorpz.watchioiptv.domain.repository.HistoryRepository
import com.iamskorpz.watchioiptv.domain.repository.LiveTvBrowsingState
import com.iamskorpz.watchioiptv.domain.repository.PlayerSettings
import com.iamskorpz.watchioiptv.domain.repository.SettingsRepository
import com.iamskorpz.watchioiptv.domain.repository.VideoScalingMode
import com.iamskorpz.watchioiptv.feature.live.LiveTvViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveTvBrowsingStateTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun testChannel(
        providerId: ProviderId,
        id: String,
        name: String,
        categoryId: String,
    ) = LiveTvChannel(
        providerId = providerId,
        providerType = ProviderType.Xtream,
        id = id,
        name = name,
        logoUrl = null,
        categoryId = categoryId,
        epgChannelId = null,
        extension = "ts",
        directUrl = null,
        headers = emptyMap(),
        serverOrder = 1,
        isFavorite = false,
    )

    private class FakeSettingsRepository : SettingsRepository {
        var currentProviderId: ProviderId? = ProviderId("provider-1")
        val browsingStates = mutableMapOf<String, LiveTvBrowsingState>()
        var playerSettingsValue = PlayerSettings(
            autoPlayLiveChannel = false,
            rememberLastLiveChannel = true,
        )

        override val selectedProviderId: Flow<ProviderId?>
            get() = flowOf(currentProviderId)
        override val inputMode: Flow<InputMode>
            get() = flowOf(InputMode.TvRemote)
        override val streamFormat: Flow<StreamFormat>
            get() = flowOf(StreamFormat.Auto)
        override val playerSettings: Flow<PlayerSettings>
            get() = flowOf(playerSettingsValue)

        override suspend fun setSelectedProviderId(providerId: ProviderId?) {
            currentProviderId = providerId
        }
        override suspend fun setInputMode(inputMode: InputMode) = Unit
        override suspend fun setStreamFormat(streamFormat: StreamFormat) = Unit

        override fun observeLiveBrowsingState(providerId: ProviderId): Flow<LiveTvBrowsingState> =
            flowOf(browsingStates[providerId.value] ?: LiveTvBrowsingState())

        override suspend fun saveLiveBrowsingState(providerId: ProviderId, state: LiveTvBrowsingState) {
            browsingStates[providerId.value] = state
        }
    }

    private class FakeFavoritesRepository : FavoritesRepository {
        override suspend fun toggle(favorite: FavoriteItem): Boolean = false
        override suspend fun isFavorite(providerId: ProviderId, contentType: ContentType, contentId: String, subContentId: String?): Boolean = false
        override suspend fun getFavorites(providerId: ProviderId): List<FavoriteItem> = emptyList()
    }

    private class FakeHistoryRepository : HistoryRepository {
        override suspend fun upsert(item: HistoryItem) = Unit
        override suspend fun find(providerId: ProviderId, contentType: ContentType, contentId: String, subContentId: String?): HistoryItem? = null
        override suspend fun recent(providerId: ProviderId): List<HistoryItem> = emptyList()
    }

    private class FakePlayerManager : WatchioPlayerManager {
        private var metadata = WatchioPlayerMetadata()
        private val mutableState = MutableStateFlow<WatchioPlayerState>(WatchioPlayerState.Idle(metadata))
        override val state: StateFlow<WatchioPlayerState> = mutableState
        var lastLoadedMedia: PlaybackMedia? = null
        var loadCount: Int = 0

        override suspend fun load(media: PlaybackMedia) {
            loadCount++
            lastLoadedMedia = media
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
        override fun selectAudioTrack(track: WatchioAudioTrack) {
            metadata = metadata.copy(selectedAudioTrack = track)
        }
        override fun selectSubtitleTrack(track: WatchioSubtitleTrack?) {
            metadata = metadata.copy(selectedSubtitleTrack = track)
        }
        override fun setVideoScalingMode(mode: VideoScalingMode) {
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

    private class FakeLiveTvRepo(
        private val categoriesMap: Map<String, List<LiveTvCategory>>,
        private val channelsMap: Map<String, Map<String, List<LiveTvChannel>>>,
    ) : LiveTvRepository() {
        var selectedProvId: ProviderId? = ProviderId("provider-1")
        var beforePlayback: suspend (LiveTvChannel) -> Unit = {}
        var beforeNowNext: suspend (LiveTvChannel) -> Unit = {}

        override suspend fun selectedProviderId(): ProviderId? = selectedProvId

        override suspend fun categories(providerId: ProviderId): List<LiveTvCategory> =
            categoriesMap[providerId.value].orEmpty()

        override suspend fun channels(providerId: ProviderId, category: LiveTvCategory): List<LiveTvChannel> =
            channelsMap[providerId.value]?.get(category.id).orEmpty()

        override suspend fun playback(channel: LiveTvChannel): LiveTvPlaybackRequest {
            beforePlayback(channel)
            return LiveTvPlaybackRequest(channel, "http://example.com/${channel.id}.ts", emptyMap())
        }

        override suspend fun nowNext(channel: LiveTvChannel, nowEpochMs: Long): LiveTvNowNext {
            beforeNowNext(channel)
            return LiveTvNowNext("Now on ${channel.name}", "Next on ${channel.name}", 0.5f)
        }

        override suspend fun nowNextForChannels(
            providerId: ProviderId,
            channels: List<LiveTvChannel>,
            nowEpochMs: Long,
        ): Map<String, LiveTvNowNext> = channels.associate { it.id to nowNext(it, nowEpochMs) }
    }

    private class FakeEpgCoordinator : EpgRefreshCoordinator() {
        override suspend fun refreshProvider(providerId: String): EpgImportResult =
            EpgImportResult(providerId, 0, 0)
    }

    @Test
    fun latestChannelStartsWhileGuideIsPendingAndObsoleteResolutionCannotLoad() = runTest(testDispatcher) {
        val provider = ProviderId("provider-1")
        val oldChannel = testChannel(provider, "old", "Old", "all")
        val currentChannel = testChannel(provider, "current", "Current", "all")
        val oldResolution = CompletableDeferred<Unit>()
        val guide = CompletableDeferred<Unit>()
        val repository = FakeLiveTvRepo(emptyMap(), emptyMap()).apply {
            beforePlayback = { if (it == oldChannel) oldResolution.await() }
            beforeNowNext = { guide.await() }
        }
        val manager = FakePlayerManager()
        val viewModel = LiveTvViewModel(
            liveTvRepository = repository,
            favoritesRepository = FakeFavoritesRepository(),
            historyRepository = FakeHistoryRepository(),
            settingsRepository = FakeSettingsRepository(),
            epgRefreshCoordinator = FakeEpgCoordinator(),
            playerManager = manager,
            clock = object : WatchioClock { override fun nowEpochMs(): Long = 1_000L },
        )
        testScheduler.runCurrent()

        viewModel.selectChannel(oldChannel)
        testScheduler.runCurrent()
        assertEquals(0, manager.loadCount)

        viewModel.selectChannel(currentChannel)
        testScheduler.runCurrent()
        assertEquals("http://example.com/current.ts", manager.lastLoadedMedia?.url)
        assertFalse(guide.isCompleted)

        oldResolution.complete(Unit)
        guide.complete(Unit)
        testScheduler.runCurrent()
        assertEquals(1, manager.loadCount)
        assertEquals(currentChannel, viewModel.uiState.value.selectedChannel)
        viewModel.leaveLiveTv()
    }
    @Test
    fun sportsInitialChannelUsesCanonicalLivePlaybackWithoutDuplicatePlayer() = runTest(testDispatcher) {
        val providerId = ProviderId("provider-1")
        val all = LiveTvCategory("all", "ALL CHANNELS", LiveTvCategoryKind.All)
        val sports = LiveTvCategory("sports", "Sports", LiveTvCategoryKind.Provider)
        val channel = testChannel(providerId, "sports-1", "Sky Sports Main Event", "sports")
        val repository = FakeLiveTvRepo(
            mapOf(providerId.value to listOf(all, sports)),
            mapOf(providerId.value to mapOf("all" to listOf(channel), "sports" to listOf(channel))),
        )
        val playerManager = FakePlayerManager()

        val viewModel = LiveTvViewModel(
            liveTvRepository = repository,
            favoritesRepository = FakeFavoritesRepository(),
            historyRepository = FakeHistoryRepository(),
            settingsRepository = FakeSettingsRepository(),
            epgRefreshCoordinator = FakeEpgCoordinator(),
            playerManager = playerManager,
            clock = object : WatchioClock { override fun nowEpochMs(): Long = 1000L },
            initialChannel = channel,
        )

        testScheduler.runCurrent()

        assertEquals(providerId, viewModel.uiState.value.selectedChannel?.providerId)
        assertEquals(channel.id, viewModel.uiState.value.selectedChannel?.id)
        assertEquals("http://example.com/${channel.id}.ts", playerManager.lastLoadedMedia?.url)
        assertEquals(channel.name, playerManager.lastLoadedMedia?.title)
        assertEquals(true, playerManager.lastLoadedMedia?.isLive)
        assertEquals(1, playerManager.loadCount)
        viewModel.leaveLiveTv()
    }

    @Test
    fun reentryPlaysRememberedChannelWhenEnabled() = runTest(testDispatcher) {
        val providerId = ProviderId("provider-1")
        val catAll = LiveTvCategory("all", "ALL CHANNELS", LiveTvCategoryKind.All)
        val catMovies = LiveTvCategory("cat-movies", "Sky Movies", LiveTvCategoryKind.Provider)
        val catSports = LiveTvCategory("cat-sports", "Sports", LiveTvCategoryKind.Provider)

        val ch1 = testChannel(providerId, "ch-1", "Sky Premiere", "cat-movies")
        val ch2 = testChannel(providerId, "ch-2", "Sky Comedy", "cat-movies")
        val ch3 = testChannel(providerId, "ch-3", "Sky Action", "cat-movies")

        val categoriesMap = mapOf("provider-1" to listOf(catAll, catMovies, catSports))
        val channelsMap = mapOf(
            "provider-1" to mapOf(
                "all" to listOf(ch1, ch2, ch3),
                "cat-movies" to listOf(ch1, ch2, ch3),
                "cat-sports" to emptyList(),
            )
        )

        val settingsRepo = FakeSettingsRepository().apply {
            currentProviderId = providerId
            browsingStates[providerId.value] = LiveTvBrowsingState(
                categoryId = "cat-movies",
                categoryName = "Sky Movies",
                channelId = "ch-2",
                channelName = "Sky Comedy",
                channelIndex = 1,
                scrollIndex = 1,
            )
        }

        val fakeRepo = FakeLiveTvRepo(categoriesMap, channelsMap)
        settingsRepo.playerSettingsValue = settingsRepo.playerSettingsValue.copy(autoPlayLiveChannel = true)
        val playerManager = FakePlayerManager()

        val viewModel = LiveTvViewModel(
            liveTvRepository = fakeRepo,
            favoritesRepository = FakeFavoritesRepository(),
            historyRepository = FakeHistoryRepository(),
            settingsRepository = settingsRepo,
            epgRefreshCoordinator = FakeEpgCoordinator(),
            playerManager = playerManager,
            clock = object : WatchioClock { override fun nowEpochMs(): Long = 1000L },
        )

        try {
            testScheduler.runCurrent()
            assertEquals("cat-movies", viewModel.uiState.value.selectedCategory?.id)
            assertEquals("http://example.com/ch-2.ts", playerManager.lastLoadedMedia?.url)
            viewModel.leaveLiveTv()

            // Guide preview is distinct from the remembered Live TV channel.
            val preview = com.iamskorpz.watchioiptv.feature.tvguide.WatchioGuideChannel(
                providerId, ch1.id, ch1.name, null, null, null, false, true, null, ch1,
            )
            val remembered = preview.copy(channelId = ch2.id, displayName = ch2.name, liveChannel = ch2)
            playerManager.load(PlaybackMedia(url = "http://example.invalid/ch-1.ts", title = ch1.name, isLive = true))
            val guide = com.iamskorpz.watchioiptv.feature.tvguide.TvGuideUiState(
                channels = listOf(remembered, preview), previewChannelId = ch1.id,
                selectedChannelId = ch1.id, selectedProgrammeId = "programme-b",
            )
            var returned = false
            val fullscreen = com.iamskorpz.watchioiptv.ui.guideFullscreenContext(
                guide, { error("Unexpected channel switch") }, { returned = true },
            )
            assertEquals(ch1.name, fullscreen.channelName)
            fullscreen.onChannelsClick()
            testScheduler.runCurrent()
            assertEquals(true, returned)
            assertEquals(2, playerManager.loadCount)
            assertEquals(ch1.name, playerManager.lastLoadedMedia?.title)
            assertEquals(ch2.id, settingsRepo.browsingStates[providerId.value]?.channelId)
        } finally {
            viewModel.leaveLiveTv()
        }
    }

    @Test
    fun restoresLastCategoryAndChannelById() = runTest(testDispatcher) {
        val providerId = ProviderId("provider-1")
        val catAll = LiveTvCategory("all", "ALL CHANNELS", LiveTvCategoryKind.All)
        val catMovies = LiveTvCategory("cat-movies", "Sky Movies", LiveTvCategoryKind.Provider)
        val catSports = LiveTvCategory("cat-sports", "Sports", LiveTvCategoryKind.Provider)

        val ch1 = testChannel(providerId, "ch-1", "Sky Premiere", "cat-movies")
        val ch2 = testChannel(providerId, "ch-2", "Sky Comedy", "cat-movies")
        val ch3 = testChannel(providerId, "ch-3", "Sky Action", "cat-movies")

        val categoriesMap = mapOf("provider-1" to listOf(catAll, catMovies, catSports))
        val channelsMap = mapOf(
            "provider-1" to mapOf(
                "all" to listOf(ch1, ch2, ch3),
                "cat-movies" to listOf(ch1, ch2, ch3),
                "cat-sports" to emptyList(),
            )
        )

        val settingsRepo = FakeSettingsRepository().apply {
            currentProviderId = providerId
            browsingStates[providerId.value] = LiveTvBrowsingState(
                categoryId = "cat-movies",
                categoryName = "Sky Movies",
                channelId = "ch-2",
                channelName = "Sky Comedy",
                channelIndex = 1,
                scrollIndex = 1,
            )
        }

        val fakeRepo = FakeLiveTvRepo(categoriesMap, channelsMap)
        val playerManager = FakePlayerManager()

        val viewModel = LiveTvViewModel(
            liveTvRepository = fakeRepo,
            favoritesRepository = FakeFavoritesRepository(),
            historyRepository = FakeHistoryRepository(),
            settingsRepository = settingsRepo,
            epgRefreshCoordinator = FakeEpgCoordinator(),
            playerManager = playerManager,
            clock = object : WatchioClock { override fun nowEpochMs(): Long = 1000L },
        )

        testScheduler.runCurrent()

        val state = viewModel.uiState.value
        assertEquals("cat-movies", state.selectedCategory?.id)
        assertEquals("Sky Movies", state.selectedCategory?.name)
        assertEquals("ch-2", state.selectedChannel?.id)
        assertEquals("Sky Comedy", state.selectedChannel?.name)
        assertEquals(1, state.initialScrollIndex)
        // Auto-play was false, so playerManager did not load
        assertNull(playerManager.lastLoadedMedia)
        viewModel.leaveLiveTv()
    }

    @Test
    fun intentionallySelectedAllChannelsIsPersistedAndRestored() = runTest(testDispatcher) {
        val providerId = ProviderId("provider-1")
        val catAll = LiveTvCategory("all", "ALL CHANNELS", LiveTvCategoryKind.All)
        val catNews = LiveTvCategory("cat-news", "News", LiveTvCategoryKind.Provider)

        val ch1 = testChannel(providerId, "ch-1", "BBC News", "cat-news")
        val ch2 = testChannel(providerId, "ch-2", "CNN", "cat-news")

        val categoriesMap = mapOf("provider-1" to listOf(catAll, catNews))
        val channelsMap = mapOf(
            "provider-1" to mapOf(
                "all" to listOf(ch1, ch2),
                "cat-news" to listOf(ch1, ch2),
            )
        )

        val settingsRepo = FakeSettingsRepository().apply {
            currentProviderId = providerId
            browsingStates[providerId.value] = LiveTvBrowsingState(
                categoryId = "all",
                categoryName = "ALL CHANNELS",
                channelId = "ch-2",
                channelName = "CNN",
                channelIndex = 1,
            )
        }

        val fakeRepo = FakeLiveTvRepo(categoriesMap, channelsMap)
        val viewModel = LiveTvViewModel(
            liveTvRepository = fakeRepo,
            favoritesRepository = FakeFavoritesRepository(),
            historyRepository = FakeHistoryRepository(),
            settingsRepository = settingsRepo,
            epgRefreshCoordinator = FakeEpgCoordinator(),
            playerManager = FakePlayerManager(),
            clock = object : WatchioClock { override fun nowEpochMs(): Long = 1000L },
        )

        testScheduler.runCurrent()

        val state = viewModel.uiState.value
        assertEquals("all", state.selectedCategory?.id)
        assertEquals("ch-2", state.selectedChannel?.id)
        viewModel.leaveLiveTv()
    }

    @Test
    fun staleCategoryFallsBackToDefaultAllChannels() = runTest(testDispatcher) {
        val providerId = ProviderId("provider-1")
        val catAll = LiveTvCategory("all", "ALL CHANNELS", LiveTvCategoryKind.All)
        val catSports = LiveTvCategory("cat-sports", "Sports", LiveTvCategoryKind.Provider)

        val ch1 = testChannel(providerId, "ch-1", "Sky Sports Main Event", "cat-sports")

        val categoriesMap = mapOf("provider-1" to listOf(catAll, catSports))
        val channelsMap = mapOf(
            "provider-1" to mapOf(
                "all" to listOf(ch1),
                "cat-sports" to listOf(ch1),
            )
        )

        val settingsRepo = FakeSettingsRepository().apply {
            currentProviderId = providerId
            browsingStates[providerId.value] = LiveTvBrowsingState(
                categoryId = "deleted-category",
                categoryName = "Deleted Category",
                channelId = "ch-1",
            )
        }

        val fakeRepo = FakeLiveTvRepo(categoriesMap, channelsMap)
        val viewModel = LiveTvViewModel(
            liveTvRepository = fakeRepo,
            favoritesRepository = FakeFavoritesRepository(),
            historyRepository = FakeHistoryRepository(),
            settingsRepository = settingsRepo,
            epgRefreshCoordinator = FakeEpgCoordinator(),
            playerManager = FakePlayerManager(),
            clock = object : WatchioClock { override fun nowEpochMs(): Long = 1000L },
        )

        testScheduler.runCurrent()

        val state = viewModel.uiState.value
        assertEquals("all", state.selectedCategory?.id)
        assertEquals("ch-1", state.selectedChannel?.id)
        viewModel.leaveLiveTv()
    }

    @Test
    fun staleChannelFallsBackToIndexOrFirstChannel() = runTest(testDispatcher) {
        val providerId = ProviderId("provider-1")
        val catMovies = LiveTvCategory("cat-movies", "Movies", LiveTvCategoryKind.Provider)

        val ch1 = testChannel(providerId, "ch-1", "Movie 1", "cat-movies")
        val ch2 = testChannel(providerId, "ch-2", "Movie 2", "cat-movies")

        val categoriesMap = mapOf("provider-1" to listOf(catMovies))
        val channelsMap = mapOf(
            "provider-1" to mapOf(
                "cat-movies" to listOf(ch1, ch2),
            )
        )

        val settingsRepo = FakeSettingsRepository().apply {
            currentProviderId = providerId
            browsingStates[providerId.value] = LiveTvBrowsingState(
                categoryId = "cat-movies",
                categoryName = "Movies",
                channelId = "deleted-channel",
                channelName = "Deleted Channel",
                channelIndex = 1,
            )
        }

        val fakeRepo = FakeLiveTvRepo(categoriesMap, channelsMap)
        val viewModel = LiveTvViewModel(
            liveTvRepository = fakeRepo,
            favoritesRepository = FakeFavoritesRepository(),
            historyRepository = FakeHistoryRepository(),
            settingsRepository = settingsRepo,
            epgRefreshCoordinator = FakeEpgCoordinator(),
            playerManager = FakePlayerManager(),
            clock = object : WatchioClock { override fun nowEpochMs(): Long = 1000L },
        )

        testScheduler.runCurrent()

        val state = viewModel.uiState.value
        assertEquals("ch-2", state.selectedChannel?.id)
        assertEquals("Movie 2", state.selectedChannel?.name)
        viewModel.leaveLiveTv()
    }

    @Test
    fun changingCategoryAndSurfingChannelsPersistsAuthoritativeState() = runTest(testDispatcher) {
        val providerId = ProviderId("provider-1")
        val catMovies = LiveTvCategory("cat-movies", "Movies", LiveTvCategoryKind.Provider)
        val catSports = LiveTvCategory("cat-sports", "Sports", LiveTvCategoryKind.Provider)

        val ch1 = testChannel(providerId, "ch-1", "Movie 1", "cat-movies")
        val ch2 = testChannel(providerId, "ch-2", "Movie 2", "cat-movies")
        val ch3 = testChannel(providerId, "ch-3", "Movie 3", "cat-movies")
        val chSport = testChannel(providerId, "ch-sport", "Sport 1", "cat-sports")

        val categoriesMap = mapOf("provider-1" to listOf(catMovies, catSports))
        val channelsMap = mapOf(
            "provider-1" to mapOf(
                "cat-movies" to listOf(ch1, ch2, ch3),
                "cat-sports" to listOf(chSport),
            )
        )

        val settingsRepo = FakeSettingsRepository().apply {
            currentProviderId = providerId
        }

        val fakeRepo = FakeLiveTvRepo(categoriesMap, channelsMap)
        val playerManager = FakePlayerManager()

        val viewModel = LiveTvViewModel(
            liveTvRepository = fakeRepo,
            favoritesRepository = FakeFavoritesRepository(),
            historyRepository = FakeHistoryRepository(),
            settingsRepository = settingsRepo,
            epgRefreshCoordinator = FakeEpgCoordinator(),
            playerManager = playerManager,
            clock = object : WatchioClock { override fun nowEpochMs(): Long = 1000L },
        )

        testScheduler.runCurrent()

        assertEquals(0, playerManager.loadCount)
        assertEquals(null, viewModel.uiState.value.playingChannel)
        viewModel.selectChannel(ch1)
        testScheduler.runCurrent()

        var saved = settingsRepo.browsingStates[providerId.value]
        assertEquals("ch-1", saved?.channelId)
        assertEquals("cat-movies", saved?.categoryId)

        viewModel.selectNextChannel()
        testScheduler.runCurrent()

        saved = settingsRepo.browsingStates[providerId.value]
        assertEquals("ch-2", saved?.channelId)
        assertEquals("Movie 2", saved?.channelName)
        assertEquals(1, saved?.channelIndex)

        viewModel.toggleFavorite(ch1)
        testScheduler.runCurrent()
        val afterFavorite = viewModel.uiState.value
        val loadsAfterFavorite = playerManager.loadCount

        viewModel.selectNextChannel()
        testScheduler.runCurrent()

        saved = settingsRepo.browsingStates[providerId.value]
        assertEquals("ch-3", saved?.channelId)
        assertEquals(2, saved?.channelIndex)

        viewModel.selectCategory(catSports)
        testScheduler.runCurrent()

        saved = settingsRepo.browsingStates[providerId.value]
        assertEquals("cat-sports", saved?.categoryId)
        assertEquals("ch-sport", saved?.channelId)
        val afterCategory = viewModel.uiState.value
        viewModel.leaveLiveTv()
        assertEquals(ch2.id, afterFavorite.selectedChannel?.id)
        assertEquals(ch2.id, afterFavorite.playingChannel?.id)
        assertEquals(2, loadsAfterFavorite)
        assertEquals(chSport.id, afterCategory.selectedChannel?.id)
        assertEquals(ch3.id, afterCategory.playingChannel?.id)
        assertEquals(3, playerManager.loadCount)
    }

    @Test
    fun providerStateIsIsolated() = runTest(testDispatcher) {
        val providerA = ProviderId("provider-A")
        val providerB = ProviderId("provider-B")

        val catA = LiveTvCategory("cat-a", "Cat A", LiveTvCategoryKind.Provider)
        val catB = LiveTvCategory("cat-b", "Cat B", LiveTvCategoryKind.Provider)

        val chA = testChannel(providerA, "ch-a", "Channel A", "cat-a")
        val chB = testChannel(providerB, "ch-b", "Channel B", "cat-b")

        val categoriesMap = mapOf(
            "provider-A" to listOf(catA),
            "provider-B" to listOf(catB),
        )
        val channelsMap = mapOf(
            "provider-A" to mapOf("cat-a" to listOf(chA)),
            "provider-B" to mapOf("cat-b" to listOf(chB)),
        )

        val settingsRepo = FakeSettingsRepository().apply {
            browsingStates["provider-A"] = LiveTvBrowsingState(
                categoryId = "cat-a",
                channelId = "ch-a",
            )
            browsingStates["provider-B"] = LiveTvBrowsingState(
                categoryId = "cat-b",
                channelId = "ch-b",
            )
        }

        val fakeRepo = FakeLiveTvRepo(categoriesMap, channelsMap).apply {
            selectedProvId = providerA
        }

        val viewModelA = LiveTvViewModel(
            liveTvRepository = fakeRepo,
            favoritesRepository = FakeFavoritesRepository(),
            historyRepository = FakeHistoryRepository(),
            settingsRepository = settingsRepo,
            epgRefreshCoordinator = FakeEpgCoordinator(),
            playerManager = FakePlayerManager(),
            clock = object : WatchioClock { override fun nowEpochMs(): Long = 1000L },
        )

        testScheduler.runCurrent()
        assertEquals("cat-a", viewModelA.uiState.value.selectedCategory?.id)
        assertEquals("ch-a", viewModelA.uiState.value.selectedChannel?.id)
        viewModelA.leaveLiveTv()

        fakeRepo.selectedProvId = providerB
        settingsRepo.currentProviderId = providerB

        val viewModelB = LiveTvViewModel(
            liveTvRepository = fakeRepo,
            favoritesRepository = FakeFavoritesRepository(),
            historyRepository = FakeHistoryRepository(),
            settingsRepository = settingsRepo,
            epgRefreshCoordinator = FakeEpgCoordinator(),
            playerManager = FakePlayerManager(),
            clock = object : WatchioClock { override fun nowEpochMs(): Long = 1000L },
        )

        testScheduler.runCurrent()
        assertEquals("cat-b", viewModelB.uiState.value.selectedCategory?.id)
        assertEquals("ch-b", viewModelB.uiState.value.selectedChannel?.id)
        viewModelB.leaveLiveTv()
    }
}
