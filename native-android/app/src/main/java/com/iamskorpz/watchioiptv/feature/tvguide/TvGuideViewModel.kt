package com.iamskorpz.watchioiptv.feature.tvguide

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iamskorpz.watchioiptv.data.live.LiveTvCategory
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerManager
import com.iamskorpz.watchioiptv.core.util.WatchioClock
import com.iamskorpz.watchioiptv.domain.model.ContentType
import com.iamskorpz.watchioiptv.data.refresh.CatalogRefreshCoordinator
import com.iamskorpz.watchioiptv.data.refresh.RefreshStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TvGuideUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val errorMessage: String? = null,
    val message: String? = null,
    val nowEpochMs: Long = 0L,
    val window: WatchioGuideWindow = TvGuideTimeline.defaultWindow(0L),
    val categories: List<LiveTvCategory> = emptyList(),
    val selectedCategory: LiveTvCategory? = null,
    val channels: List<WatchioGuideChannel> = emptyList(),
    val programmes: Map<String, List<WatchioGuideProgramme>> = emptyMap(),
    val selectedChannelId: String? = null,
    val selectedProgrammeId: String? = null,
    val details: ProgrammeDetails? = null,
    val hasProvider: Boolean = true,
    val hasEpgSource: Boolean = false,
    val epgChannelCount: Int = 0,
    val epgProgrammeCount: Int = 0,
    val previewChannelId: String? = null,
)

class TvGuideViewModel(
    private val repository: TvGuideRepository,
    private val playerManager: WatchioPlayerManager,
    private val clock: WatchioClock,
    initialCategoryId: String? = null,
    private val catalogRefreshCoordinator: CatalogRefreshCoordinator? = null,
) : ViewModel() {
    constructor(
        repository: TvGuideRepository,
        playerManager: WatchioPlayerManager,
        clock: WatchioClock,
    ) : this(repository, playerManager, clock, null, null)

    constructor(
        repository: TvGuideRepository,
        playerManager: WatchioPlayerManager,
        clock: WatchioClock,
        initialCategoryId: String? = null,
    ) : this(repository, playerManager, clock, initialCategoryId, null)

    private val mutableState = MutableStateFlow(TvGuideUiState(nowEpochMs = clock.nowEpochMs()))
    private var ticker: Job? = null
    private var loadJob: Job? = null
    private var previewJob: Job? = null
    private var guidePlaybackJob: Job? = null
    private var previewChannelId: String? = null
    private var selectedCategoryId: String? = initialCategoryId
    private val sourceDiscoveryAttempts = mutableSetOf<String>()
    private var activeProviderId: ProviderId? = null

    val state: StateFlow<TvGuideUiState> = mutableState.asStateFlow()

    init {
        observeProvider()
        catalogRefreshCoordinator?.let { coordinator ->
            viewModelScope.launch {
                coordinator.updates.collect { event ->
                    if (event.status == RefreshStatus.Updated &&
                        event.providerId == activeProviderId &&
                        ContentType.Live in event.changedSections
                    ) {
                        val now = clock.nowEpochMs()
                        load(activeProviderId, mutableState.value.window, now)
                    }
                }
            }
        }
        startTicker()
    }

    fun jumpToNow() {
        val now = clock.nowEpochMs()
        load(activeProviderId, TvGuideTimeline.defaultWindow(now), now)
    }

    fun selectDay(day: LocalDate) {
        val now = clock.nowEpochMs()
        load(activeProviderId, TvGuideTimeline.windowForDay(day, now), now)
    }

    fun refreshEpg() {
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(refreshing = true, errorMessage = null, message = null)
            repository.refresh()
                .onSuccess { message ->
                    mutableState.value = mutableState.value.copy(refreshing = false, message = message)
                    load(activeProviderId, mutableState.value.window, clock.nowEpochMs())
                }
                .onFailure {
                    mutableState.value = mutableState.value.copy(
                        refreshing = false,
                        loading = false,
                        errorMessage = "Could not refresh TV Guide. Existing guide data is still available.",
                    )
                }
        }
    }

    fun selectCategory(category: LiveTvCategory) {
        selectedCategoryId = category.id
        mutableState.value = mutableState.value.copy(
            loading = true, channels = emptyList(), selectedChannelId = null, selectedProgrammeId = null,
        )
        val now = clock.nowEpochMs()
        load(activeProviderId, mutableState.value.window, now)
    }

    fun selectProgramme(channel: WatchioGuideChannel, programme: WatchioGuideProgramme) {
        mutableState.value = mutableState.value.copy(
            selectedChannelId = channel.channelId,
            selectedProgrammeId = programme.programmeId,
            details = null,
        )
    }

    fun focusProgramme(channel: WatchioGuideChannel, programme: WatchioGuideProgramme) {
        val current = mutableState.value
        if (current.selectedChannelId == channel.channelId && current.selectedProgrammeId == programme.programmeId) return
        mutableState.value = current.copy(
            selectedChannelId = channel.channelId,
            selectedProgrammeId = programme.programmeId,
        )
    }

    fun selectChannel(channel: WatchioGuideChannel) {
        val programme = mutableState.value.programmes[channel.channelId]?.firstOrNull { it.isLiveNow }
            ?: mutableState.value.programmes[channel.channelId]?.firstOrNull()
        mutableState.value = mutableState.value.copy(
            selectedChannelId = channel.channelId,
            selectedProgrammeId = programme?.programmeId,
            details = null,
        )
    }

    fun closeDetails() {
        mutableState.value = mutableState.value.copy(details = null)
    }

    fun playLive(onStarted: () -> Unit) {
        val details = mutableState.value.details ?: return
        playProgramme(details.channel, details.programme, onStarted)
    }

    fun previewChannel(channel: WatchioGuideChannel?) {
        if (channel?.channelId == previewChannelId) return
        guidePlaybackJob?.cancel()
        previewJob?.cancel()
        previewChannelId = channel?.channelId
        mutableState.value = mutableState.value.copy(previewChannelId = previewChannelId)
        if (channel == null) {
            playerManager.stop()
            return
        }
        previewJob = viewModelScope.launch {
            runCatching { playerManager.load(repository.playback(channel)) }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    if (previewChannelId == channel.channelId) {
                        playerManager.stop()
                        previewChannelId = null
                        mutableState.value = mutableState.value.copy(previewChannelId = null)
                    }
                }
        }
    }

    fun leaveGuide() {
        guidePlaybackJob?.cancel()
        previewJob?.cancel()
        previewChannelId = null
        mutableState.value = mutableState.value.copy(previewChannelId = null)
        playerManager.stop()
    }

    fun playProgramme(channel: WatchioGuideChannel, programme: WatchioGuideProgramme, onStarted: () -> Unit) {
        val existingPreview = previewJob.takeIf { previewChannelId == channel.channelId }
        if (existingPreview == null) previewJob?.cancel()
        guidePlaybackJob?.cancel()
        guidePlaybackJob = viewModelScope.launch {
            existingPreview?.join()
            try {
                if (previewChannelId != channel.channelId) {
                    playerManager.load(repository.playback(channel))
                    previewChannelId = channel.channelId
                    mutableState.value = mutableState.value.copy(previewChannelId = previewChannelId)
                }
                focusProgramme(channel, programme)
                onStarted()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.value = mutableState.value.copy(errorMessage = "Unable to start playback.")
            }
        }
    }
    private fun load(providerId: ProviderId?, requested: WatchioGuideWindow, nowEpochMs: Long) {
        val window = TvGuideTimeline.windowForDay(requested.day, nowEpochMs)
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (providerId == null) {
                mutableState.value = mutableState.value.copy(
                    loading = false,
                    refreshing = false,
                    nowEpochMs = nowEpochMs,
                    window = window,
                    hasProvider = false,
                    categories = emptyList(),
                    selectedCategory = null,
                    channels = emptyList(),
                    programmes = emptyMap(),
                    hasEpgSource = false,
                    epgChannelCount = 0,
                    epgProgrammeCount = 0,
                )
                return@launch
            }
            val previous = mutableState.value
            mutableState.value = previous.copy(
                loading = previous.channels.isEmpty(),
                nowEpochMs = nowEpochMs,
                window = window,
            )
            try {
                val categories = repository.categories(providerId)
                val fallbackCategory = categories.firstOrNull { it.id == selectedCategoryId } ?: categories.firstOrNull()
                mutableState.value = mutableState.value.copy(
                    hasProvider = true,
                    categories = categories,
                    selectedCategory = fallbackCategory,
                )
                selectedCategoryId = fallbackCategory?.id

                val data = repository.guideForProvider(providerId, window, nowEpochMs, selectedCategoryId)
                selectedCategoryId = data.selectedCategory?.id
                val currentChannel = mutableState.value.selectedChannelId?.takeIf { id -> data.channels.any { it.channelId == id } }
                val selectedChannelId = currentChannel ?: data.channels.firstOrNull()?.channelId
                val selectedProgrammeId = selectedChannelId?.let { channelId ->
                    val channelProgrammes = data.programmes[channelId].orEmpty()
                    mutableState.value.selectedProgrammeId?.takeIf { selected ->
                        channelProgrammes.any { it.programmeId == selected }
                    } ?: channelProgrammes.firstOrNull { it.isLiveNow }?.programmeId
                        ?: channelProgrammes.firstOrNull()?.programmeId
                }
                mutableState.value = mutableState.value.copy(
                    loading = false,
                    hasProvider = true,
                    categories = data.categories,
                    selectedCategory = data.selectedCategory,
                    channels = data.channels,
                    programmes = data.programmes,
                    selectedChannelId = selectedChannelId,
                    selectedProgrammeId = selectedProgrammeId,
                    hasEpgSource = data.hasEpgSource,
                    epgChannelCount = data.epgChannelCount,
                    epgProgrammeCount = data.epgProgrammeCount,
                    errorMessage = null,
                )
                val providerId = data.providerId?.value
                if (providerId != null && shouldAttemptSourceRefresh(data) && sourceDiscoveryAttempts.add(providerId)) {
                    refreshEpg()
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                mutableState.value = mutableState.value.copy(
                    loading = false,
                    errorMessage = "Could not load saved TV Guide.",
                )
            }
        }
    }

    private fun shouldAttemptSourceRefresh(data: TvGuideData): Boolean =
        !data.hasEpgSource || (data.epgChannelCount == 0 && data.epgProgrammeCount == 0)

    private fun observeProvider() {
        viewModelScope.launch {
            repository.observeSelectedProviderId()
                .distinctUntilChanged()
                .collect { providerId ->
                    if (activeProviderId != null && (previewChannelId != null || guidePlaybackJob?.isActive == true)) {
                        leaveGuide()
                    }
                    activeProviderId = providerId
                    val now = clock.nowEpochMs()
                    load(providerId, TvGuideTimeline.defaultWindow(now), now)
                }
        }
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (true) {
                delay(60_000L)
                val now = clock.nowEpochMs()
                val state = mutableState.value
                load(activeProviderId, state.window, now)
            }
        }
    }

    override fun onCleared() {
        ticker?.cancel()
        loadJob?.cancel()
        guidePlaybackJob?.cancel()
        previewJob?.cancel()
        playerManager.stop()
        super.onCleared()
    }
}
