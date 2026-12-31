package com.iamskorpz.watchioiptv.feature.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.core.player.PlaybackMedia
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerManager
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerState
import com.iamskorpz.watchioiptv.core.util.WatchioClock
import com.iamskorpz.watchioiptv.data.live.LiveTvCategory
import com.iamskorpz.watchioiptv.data.live.LiveTvCategoryKind
import com.iamskorpz.watchioiptv.data.live.LiveTvChannel
import com.iamskorpz.watchioiptv.data.live.LiveTvNowNext
import com.iamskorpz.watchioiptv.data.live.LiveTvRepository
import com.iamskorpz.watchioiptv.data.epg.EpgRefreshCoordinator
import com.iamskorpz.watchioiptv.data.library.SearchRepository
import com.iamskorpz.watchioiptv.data.library.SearchScope
import com.iamskorpz.watchioiptv.data.library.WatchioSearchResult
import com.iamskorpz.watchioiptv.domain.model.ContentType
import com.iamskorpz.watchioiptv.domain.model.ProviderType
import com.iamskorpz.watchioiptv.domain.playback.PlaybackUrlRequest
import com.iamskorpz.watchioiptv.domain.repository.FavoriteItem
import com.iamskorpz.watchioiptv.domain.repository.FavoritesRepository
import com.iamskorpz.watchioiptv.domain.repository.HistoryItem
import com.iamskorpz.watchioiptv.domain.repository.HistoryRepository
import com.iamskorpz.watchioiptv.domain.repository.LiveTvBrowsingState
import com.iamskorpz.watchioiptv.domain.repository.SettingsRepository
import com.iamskorpz.watchioiptv.data.refresh.CatalogRefreshCoordinator
import com.iamskorpz.watchioiptv.data.refresh.RefreshStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LiveTvUiState(
    val loading: Boolean = true,
    val errorMessage: String? = null,
    val categories: List<LiveTvCategory> = emptyList(),
    val selectedCategory: LiveTvCategory? = null,
    val channels: List<LiveTvChannel> = emptyList(),
    val selectedChannel: LiveTvChannel? = null,
    val browsedChannel: LiveTvChannel? = null,
    val initialScrollIndex: Int = 0,
    val nowNext: LiveTvNowNext = LiveTvNowNext(null, null, 0f),
    val channelProgrammes: Map<String, LiveTvNowNext> = emptyMap(),
    val categorySearchQuery: String = "",
    val liveSearchQuery: String = "",
    val liveSearchResults: List<WatchioSearchResult> = emptyList(),
    val liveSearchLoading: Boolean = false,
    val epgRefreshing: Boolean = false,
    val epgRefreshMessage: String? = null,
    val playingChannel: LiveTvChannel? = null,
    val playingProgramme: LiveTvNowNext = LiveTvNowNext(null, null, 0f),
)

@OptIn(kotlinx.coroutines.FlowPreview::class)
class LiveTvViewModel(
    private val liveTvRepository: LiveTvRepository,
    private val favoritesRepository: FavoritesRepository,
    private val historyRepository: HistoryRepository,
    private val settingsRepository: SettingsRepository,
    private val epgRefreshCoordinator: EpgRefreshCoordinator,
    private val playerManager: WatchioPlayerManager,
    private val clock: WatchioClock,
    private val initialChannel: LiveTvChannel? = null,
    private val searchRepository: SearchRepository? = null,
    private val catalogRefreshCoordinator: CatalogRefreshCoordinator? = null,
    private var searchChannel: Array<String>? = null,
) : ViewModel() {
    private val mutableUi = MutableStateFlow(LiveTvUiState())
    private var playbackJob: Job? = null
    private var epgJob: Job? = null
    private var channelProgrammesJob: Job? = null
    private val liveSearchFlow = MutableStateFlow("")

    val uiState: StateFlow<LiveTvUiState> = mutableUi.asStateFlow()
    val playerState: StateFlow<WatchioPlayerState> = playerManager.state
    val combinedState: StateFlow<Pair<LiveTvUiState, WatchioPlayerState>> =
        uiState.combine(playerState) { ui, player -> ui to player }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), mutableUi.value to playerManager.state.value)

    init {
        load()
        catalogRefreshCoordinator?.let { coordinator ->
            viewModelScope.launch {
                coordinator.updates.collect { event ->
                    val activeProviderId = liveTvRepository.selectedProviderId()
                    if (event.status == RefreshStatus.Updated &&
                        event.providerId == activeProviderId &&
                        ContentType.Live in event.changedSections
                    ) {
                        refreshSilently()
                    }
                }
            }
        }
        viewModelScope.launch {
            liveSearchFlow.debounce(50).distinctUntilChanged().collectLatest { query ->
                if (query.isBlank()) return@collectLatest
                val providerId = liveTvRepository.selectedProviderId() ?: return@collectLatest
                val shared = searchRepository
                if (shared == null) {
                    val all = mutableUi.value.categories.firstOrNull { it.kind == LiveTvCategoryKind.All }
                    val rows = all?.let { liveTvRepository.channels(providerId, it) }.orEmpty()
                    val normalizedQuery = query.trim()
                    val results = rows.filter { it.name.contains(normalizedQuery, ignoreCase = true) }.map { channel ->
                        WatchioSearchResult(
                            providerId = channel.providerId,
                            contentType = ContentType.Live,
                            contentId = channel.id,
                            title = channel.name,
                            subtitle = channel.categoryId,
                            imageUrl = channel.logoUrl,
                        )
                    }
                    if (mutableUi.value.liveSearchQuery == query && liveTvRepository.selectedProviderId() == providerId) {
                        mutableUi.value = mutableUi.value.copy(liveSearchResults = results, liveSearchLoading = false)
                    }
                    return@collectLatest
                }
                val final = shared.searchProgressively(providerId, query, SearchScope.Live) { strong ->
                    if (mutableUi.value.liveSearchQuery == query) {
                        mutableUi.value = mutableUi.value.copy(
                            liveSearchResults = strong.results.live,
                            liveSearchLoading = true,
                        )
                    }
                }
                if (mutableUi.value.liveSearchQuery == query && shared.selectedProviderId() == providerId) {
                    mutableUi.value = mutableUi.value.copy(
                        liveSearchResults = final.results.live,
                        liveSearchLoading = false,
                    )
                }
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            mutableUi.value = LiveTvUiState(loading = true)
            val providerId = liveTvRepository.selectedProviderId()
            if (providerId == null) {
                mutableUi.value = LiveTvUiState(loading = false, errorMessage = "Add a provider first.")
                return@launch
            }
            val categories = liveTvRepository.categories(providerId)
            if (categories.isEmpty()) {
                mutableUi.value = LiveTvUiState(loading = false, categories = emptyList())
                return@launch
            }
            val settings = settingsRepository.playerSettings.first()
            val savedState = if (settings.rememberLastLiveChannel) {
                settingsRepository.observeLiveBrowsingState(providerId).first()
            } else {
                LiveTvBrowsingState()
            }

            // Category restoration priority:
            // 1. Stable ID match
            // 2. Name match (case-insensitive)
            // 3. Default first category (All Channels)
            val requestedChannel = initialChannel?.takeIf { it.providerId == providerId }
            val searchId = searchChannel?.takeIf { it.first() == providerId.value }?.last()
            val requestedId = requestedChannel?.id ?: searchId
            val targetCategory = requestedId?.let {
                categories.firstOrNull { category -> category.kind == LiveTvCategoryKind.All }
            } ?: savedState.categoryId?.let { id ->
                categories.firstOrNull { it.id == id || it.sourceCategoryId == id }
            } ?: savedState.categoryName?.let { name ->
                categories.firstOrNull { it.name.equals(name, ignoreCase = true) }
            } ?: categories.first()

            val channels = liveTvRepository.channels(providerId, targetCategory)

            // Channel restoration priority:
            // 1. Stable ID match
            // 2. Name match (case-insensitive)
            // 3. Saved list index fallback
            // 4. Default first channel in category
            val targetChannel = if (searchId != null && requestedChannel == null) {
                channels.firstOrNull { it.providerId == providerId && it.id == searchId }
            } else requestedChannel?.let { requested ->
                channels.firstOrNull { it.providerId == requested.providerId && it.id == requested.id }
            } ?: savedState.channelId?.let { id ->
                channels.firstOrNull { it.id == id }
            } ?: savedState.channelName?.let { name ->
                channels.firstOrNull { it.name.equals(name, ignoreCase = true) }
            } ?: savedState.channelIndex?.let { index ->
                if (index in channels.indices) channels[index] else null
            } ?: channels.firstOrNull()

            val targetIndex = if (targetChannel != null) {
                channels.indexOfFirst { it.id == targetChannel.id }.coerceAtLeast(0)
            } else {
                savedState.scrollIndex ?: 0
            }

            mutableUi.value = LiveTvUiState(
                loading = false,
                categories = categories,
                selectedCategory = targetCategory,
                channels = channels,
                selectedChannel = targetChannel,
                browsedChannel = targetChannel,
                initialScrollIndex = targetIndex,

            )
            searchChannel = null
            if (targetChannel != null && (requestedId != null ||
                    (settings.rememberLastLiveChannel && settings.autoPlayLiveChannel))) {
                selectChannel(targetChannel)
            }
            loadChannelProgrammes(providerId, channels)
            if (targetChannel != null) updateNowNext(targetChannel)
            searchRepository?.warm(providerId)
        }
    }

    fun refreshSilently() {
        viewModelScope.launch {
            val providerId = liveTvRepository.selectedProviderId() ?: return@launch
            val categories = liveTvRepository.categories(providerId)
            if (categories.isEmpty()) return@launch

            val current = mutableUi.value
            val currentSelectedCategory = current.selectedCategory
            val targetCategory = currentSelectedCategory?.let { sel ->
                categories.firstOrNull { it.id == sel.id || (sel.sourceCategoryId != null && it.sourceCategoryId == sel.sourceCategoryId) }
            } ?: categories.firstOrNull { it.kind == LiveTvCategoryKind.All } ?: categories.first()

            val updatedChannels = liveTvRepository.channels(providerId, targetCategory)

            // Preserve selectedChannel and browsedChannel identity.
            // If the playing channel disappeared from the provider catalogue, keep the existing instance
            // so active playback is preserved until the user manually changes or stops it.
            val retainedSelectedChannel = current.selectedChannel?.let { sel ->
                updatedChannels.firstOrNull { it.id == sel.id } ?: sel
            } ?: updatedChannels.firstOrNull()

            val retainedBrowsedChannel = current.browsedChannel?.let { browsed ->
                updatedChannels.firstOrNull { it.id == browsed.id } ?: retainedSelectedChannel
            } ?: retainedSelectedChannel

            val preservedIndex = if (retainedSelectedChannel != null) {
                val found = updatedChannels.indexOfFirst { it.id == retainedSelectedChannel.id }
                if (found >= 0) found else current.initialScrollIndex.coerceIn(0, (updatedChannels.size - 1).coerceAtLeast(0))
            } else 0

            // Do NOT call playerManager.load() or restart playback here!
            mutableUi.value = current.copy(
                categories = categories,
                selectedCategory = targetCategory,
                channels = updatedChannels,
                selectedChannel = retainedSelectedChannel,
                browsedChannel = retainedBrowsedChannel,
                initialScrollIndex = preservedIndex,
            )

            loadChannelProgrammes(providerId, updatedChannels)
            searchRepository?.warm(providerId)

            retainedBrowsedChannel?.let { updateNowNext(it) }
        }
    }

    fun selectCategory(category: LiveTvCategory) {
        viewModelScope.launch {
            val providerId = liveTvRepository.selectedProviderId() ?: return@launch
            val channels = liveTvRepository.channels(providerId, category)
            val currentSelected = mutableUi.value.selectedChannel
            val newSelected = currentSelected?.takeIf { sel -> channels.any { it.id == sel.id } }
                ?: channels.firstOrNull()
            val newIndex = if (newSelected != null) {
                channels.indexOfFirst { it.id == newSelected.id }.coerceAtLeast(0)
            } else 0

            mutableUi.value = mutableUi.value.copy(
                selectedCategory = category,
                channels = channels,
                selectedChannel = newSelected,
                browsedChannel = newSelected,
                initialScrollIndex = newIndex,
                nowNext = LiveTvNowNext(null, null, 0f),
            )
            newSelected?.let { updateNowNext(it) }
            loadChannelProgrammes(providerId, channels)

            persistBrowsingState(
                providerId = providerId,
                category = category,
                channel = newSelected,
                channelIndex = newIndex,
            )
        }
    }

    fun updateCategorySearch(query: String) {
        mutableUi.value = mutableUi.value.copy(categorySearchQuery = query)
    }

    fun updateLiveSearch(query: String) {
        // Echo editable text before asynchronous filtering so Compose can keep
        // the IME selection and composition attached to the current value.
        mutableUi.value = mutableUi.value.copy(
            liveSearchQuery = query,
            liveSearchResults = if (query.isBlank()) emptyList() else mutableUi.value.liveSearchResults,
            liveSearchLoading = query.isNotBlank(),
        )
        liveSearchFlow.value = query
    }

    fun selectChannelById(channelId: String) {
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            val providerId = liveTvRepository.selectedProviderId() ?: return@launch
            val allCategory = mutableUi.value.categories.firstOrNull { it.id == "all" }
                ?: LiveTvCategory("all", "ALL CHANNELS", LiveTvCategoryKind.All)
            val allChannels = liveTvRepository.channels(providerId, allCategory)
            val target = allChannels.firstOrNull { it.id == channelId } ?: return@launch
            selectChannel(target)
        }
    }

    fun selectChannel(channel: LiveTvChannel) {
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            val currentChannels = mutableUi.value.channels
            val index = currentChannels.indexOfFirst { it.id == channel.id }.coerceAtLeast(0)
            mutableUi.value = mutableUi.value.copy(
                selectedChannel = channel,
                browsedChannel = channel,
                initialScrollIndex = index,
                errorMessage = null,
                nowNext = (mutableUi.value.channelProgrammes[channel.id] ?: LiveTvNowNext(null, null, 0f)).takeIf { it.hasAny } ?: mutableUi.value.nowNext,
            )
            val playback = liveTvRepository.playback(channel)
            playerManager.load(
                PlaybackMedia(
                    url = playback.url,
                    title = channel.name,
                    headers = playback.headers,
                    isLive = true,
                    recoveryRequest = if (channel.providerType == ProviderType.Xtream) {
                        PlaybackUrlRequest(channel.providerId, ContentType.Live, channel.id)
                    } else null,
                ),
            )
            mutableUi.value = mutableUi.value.copy(
                playingChannel = channel,
                playingProgramme = mutableUi.value.channelProgrammes[channel.id] ?: LiveTvNowNext(null, null, 0f),
            )
            historyRepository.upsert(
                HistoryItem(
                    providerId = channel.providerId,
                    contentType = ContentType.Live,
                    contentId = channel.id,
                    title = channel.name,
                    imageUrl = channel.logoUrl,
                    positionMs = null,
                    durationMs = null,
                    lastWatchedAtEpochMs = clock.nowEpochMs(),
                ),
            )
            mutableUi.value.selectedCategory?.let { category ->
                persistBrowsingState(
                    providerId = channel.providerId,
                    category = category,
                    channel = channel,
                    channelIndex = index,
                )
            }
            startEpgTicker(channel)
        }
    }

    fun browseChannel(channel: LiveTvChannel) {
        if (mutableUi.value.browsedChannel?.id == channel.id) return
        val cached = mutableUi.value.channelProgrammes[channel.id] ?: LiveTvNowNext(null, null, 0f)
        mutableUi.value = mutableUi.value.copy(browsedChannel = channel, nowNext = cached)
        viewModelScope.launch { updateNowNext(channel) }
    }

    private suspend fun persistBrowsingState(
        providerId: ProviderId,
        category: LiveTvCategory,
        channel: LiveTvChannel?,
        channelIndex: Int,
    ) {
        if (!settingsRepository.playerSettings.first().rememberLastLiveChannel) return
        settingsRepository.saveLiveBrowsingState(
            providerId = providerId,
            state = LiveTvBrowsingState(
                categoryId = category.id,
                categoryName = category.name,
                channelId = channel?.id,
                channelName = channel?.name,
                channelIndex = channelIndex,
                scrollIndex = channelIndex,
            ),
        )
    }

    fun toggleFavorite(channel: LiveTvChannel? = mutableUi.value.selectedChannel) {
        channel ?: return
        viewModelScope.launch {
            val isFavorite = favoritesRepository.toggle(
                FavoriteItem(
                    providerId = channel.providerId,
                    contentType = ContentType.Live,
                    contentId = channel.id,
                    title = channel.name,
                    imageUrl = channel.logoUrl,
                    createdAtEpochMs = clock.nowEpochMs(),
                ),
            )
            fun updated(item: LiveTvChannel) =
                if (item.providerId == channel.providerId && item.id == channel.id) item.copy(isFavorite = isFavorite) else item
            val state = mutableUi.value
            mutableUi.value = state.copy(
                selectedChannel = state.selectedChannel?.let(::updated),
                browsedChannel = state.browsedChannel?.let(::updated),
                playingChannel = state.playingChannel?.let(::updated),
                channels = state.channels.map(::updated),
            )
        }
    }

    fun retry() = playerManager.retry()

    fun refreshEpg() {
        val providerId = (mutableUi.value.browsedChannel ?: mutableUi.value.selectedChannel)?.providerId ?: return
        if (mutableUi.value.epgRefreshing) return
        viewModelScope.launch {
            mutableUi.value = mutableUi.value.copy(epgRefreshing = true, epgRefreshMessage = null)
            val result = runCatching { epgRefreshCoordinator.refreshProvider(providerId.value) }
            mutableUi.value = mutableUi.value.copy(
                epgRefreshing = false,
                epgRefreshMessage = if (result.isSuccess) "EPG refreshed." else "EPG refresh failed. Cached guide retained.",
            )
            (mutableUi.value.browsedChannel ?: mutableUi.value.selectedChannel)?.let { updateNowNext(it) }
            loadChannelProgrammes(providerId, mutableUi.value.channels)
        }
    }
    fun playPause() {
        when (playerManager.state.value) {
            is WatchioPlayerState.Playing -> playerManager.pause()
            else -> playerManager.play()
        }
    }

    fun hasPreviousChannel(): Boolean = mutableUi.value.channels.size > 1

    fun hasNextChannel(): Boolean = mutableUi.value.channels.size > 1

    fun selectPreviousChannel() {
        val currentChannels = mutableUi.value.channels
        val currentSelected = mutableUi.value.playingChannel ?: mutableUi.value.selectedChannel ?: return
        val currentIndex = currentChannels.indexOfFirst { it.id == currentSelected.id }
        if (currentIndex > 0) {
            selectChannel(currentChannels[currentIndex - 1])
        } else if (currentChannels.isNotEmpty()) {
            selectChannel(currentChannels.last())
        }
    }

    fun selectNextChannel() {
        val currentChannels = mutableUi.value.channels
        val currentSelected = mutableUi.value.playingChannel ?: mutableUi.value.selectedChannel ?: return
        val currentIndex = currentChannels.indexOfFirst { it.id == currentSelected.id }
        if (currentIndex >= 0 && currentIndex < currentChannels.size - 1) {
            selectChannel(currentChannels[currentIndex + 1])
        } else if (currentChannels.isNotEmpty()) {
            selectChannel(currentChannels.first())
        }
    }

    fun leaveLiveTv() {
        mutableUi.value = mutableUi.value.copy(playingChannel = null)
        playbackJob?.cancel()
        epgJob?.cancel()
        channelProgrammesJob?.cancel()
        playerManager.stop()
    }

    fun pauseForBackground() {
        mutableUi.value = mutableUi.value.copy(playingChannel = null)
        playbackJob?.cancel()
        channelProgrammesJob?.cancel()
        playerManager.stop()
    }

    private fun startEpgTicker(channel: LiveTvChannel) {
        epgJob?.cancel()
        epgJob = viewModelScope.launch {
            while (true) {
                updateNowNext(channel)
                val currentChannels = mutableUi.value.channels
                if (currentChannels.isNotEmpty()) {
                    val updated = liveTvRepository.nowNextForChannels(channel.providerId, currentChannels, clock.nowEpochMs())
                    mutableUi.value = mutableUi.value.copy(channelProgrammes = updated)
                }
                delay(60_000L)
            }
        }
    }

    private suspend fun updateNowNext(channel: LiveTvChannel) {
        val nowNext = liveTvRepository.nowNext(channel, clock.nowEpochMs())
        if (mutableUi.value.playingChannel?.id == channel.id) {
            mutableUi.value = mutableUi.value.copy(playingProgramme = nowNext)
        }
        val displayedChannel = mutableUi.value.browsedChannel ?: mutableUi.value.selectedChannel
        if (displayedChannel?.id == channel.id) mutableUi.value = mutableUi.value.copy(nowNext = nowNext)
    }

    private fun loadChannelProgrammes(providerId: ProviderId, channels: List<LiveTvChannel>) {
        channelProgrammesJob?.cancel()
        if (channels.isEmpty()) {
            mutableUi.value = mutableUi.value.copy(channelProgrammes = emptyMap())
            return
        }
        channelProgrammesJob = viewModelScope.launch {
            val programmes = liveTvRepository.nowNextForChannels(providerId, channels, clock.nowEpochMs())
            val activeChannel = mutableUi.value.browsedChannel ?: mutableUi.value.selectedChannel
            val activeNowNext = activeChannel?.let { programmes[it.id] } ?: mutableUi.value.nowNext
            mutableUi.value = mutableUi.value.copy(
                channelProgrammes = programmes,
                nowNext = if (activeNowNext.hasAny) activeNowNext else mutableUi.value.nowNext,
            )
        }
    }

    override fun onCleared() {
        leaveLiveTv()
        super.onCleared()
    }
}
