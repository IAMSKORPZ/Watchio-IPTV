package com.iamskorpz.watchioiptv.feature.series

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iamskorpz.watchioiptv.core.player.PlaybackMedia
import com.iamskorpz.watchioiptv.core.player.PlayerReliability
import com.iamskorpz.watchioiptv.core.player.WatchioPlayerManager
import com.iamskorpz.watchioiptv.core.util.WatchioClock
import com.iamskorpz.watchioiptv.data.series.NextEpisodeState
import com.iamskorpz.watchioiptv.data.series.SeriesCardUiModel
import com.iamskorpz.watchioiptv.data.series.SeriesCategory
import com.iamskorpz.watchioiptv.data.series.SeriesDetails
import com.iamskorpz.watchioiptv.data.series.SeriesRepository
import com.iamskorpz.watchioiptv.data.series.WatchioEpisodeItem
import com.iamskorpz.watchioiptv.data.series.WatchioSeriesItem
import com.iamskorpz.watchioiptv.core.database.OfflineDownloadEntity
import com.iamskorpz.watchioiptv.data.downloads.DownloadAuthorization
import com.iamskorpz.watchioiptv.data.downloads.OfflineDownloadsRepository
import com.iamskorpz.watchioiptv.data.downloads.OfflineMovieDownloadCandidate
import com.iamskorpz.watchioiptv.data.library.SearchRepository
import com.iamskorpz.watchioiptv.data.library.SearchScope
import com.iamskorpz.watchioiptv.data.library.WatchioSearchResult
import com.iamskorpz.watchioiptv.data.xtream.CatalogSyncKey
import com.iamskorpz.watchioiptv.data.xtream.CatalogSyncState
import com.iamskorpz.watchioiptv.data.xtream.XtreamRepository
import com.iamskorpz.watchioiptv.domain.model.ContentType
import com.iamskorpz.watchioiptv.domain.model.ProviderType
import com.iamskorpz.watchioiptv.domain.playback.PlaybackUrlRequest
import com.iamskorpz.watchioiptv.domain.repository.FavoriteItem
import com.iamskorpz.watchioiptv.domain.repository.FavoritesRepository
import com.iamskorpz.watchioiptv.domain.repository.HistoryItem
import com.iamskorpz.watchioiptv.domain.repository.HistoryRepository
import com.iamskorpz.watchioiptv.domain.repository.SettingsRepository
import com.iamskorpz.watchioiptv.data.refresh.CatalogRefreshCoordinator
import com.iamskorpz.watchioiptv.data.refresh.RefreshStatus
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

data class SeriesUiState(
    val loading: Boolean = true,
    val errorMessage: String? = null,
    val categories: List<SeriesCategory> = emptyList(),
    val selectedCategory: SeriesCategory? = null,
    val series: List<SeriesCardUiModel> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<WatchioSearchResult> = emptyList(),
    val searchLoading: Boolean = false,
    val loadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val catalogSyncState: CatalogSyncState = CatalogSyncState.Idle,
)

data class SeriesDetailsUiState(
    val loading: Boolean = true,
    val errorMessage: String? = null,
    val details: SeriesDetails? = null,
    val selectedSeasonNumber: Int? = null,
    val targetEpisodeId: String? = null,
    val activeTab: String = "episodes",
    val autoResumeEnabled: Boolean = true,
    val episodeDownloads: Map<String, OfflineDownloadEntity> = emptyMap(),
) {
    val selectedEpisodes: List<WatchioEpisodeItem>
        get() = details?.episodes?.filter { it.seasonNumber == selectedSeasonNumber }.orEmpty()
    val resumeEpisode: WatchioEpisodeItem?
        get() = (targetEpisodeId?.let { id -> details?.episodes?.firstOrNull { it.episodeId == id } })
            ?: details?.episodes?.firstOrNull { SeriesRepository.shouldResumePosition(it.resumePositionMs, it.resumeDurationMs) }
}

@OptIn(FlowPreview::class)
class SeriesViewModel(
    private val seriesRepository: SeriesRepository,
    private val favoritesRepository: FavoritesRepository,
    private val historyRepository: HistoryRepository,
    private val settingsRepository: SettingsRepository,
    private val playerManager: WatchioPlayerManager,
    private val clock: WatchioClock,
    private val xtreamRepository: XtreamRepository,
    private val searchRepository: SearchRepository? = null,
    private val catalogRefreshCoordinator: CatalogRefreshCoordinator? = null,
    private val defaultDispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Default,
    private val downloadsRepository: OfflineDownloadsRepository? = null,
) : ViewModel() {
    private val mutableSeries = MutableStateFlow(SeriesUiState())
    private val mutableDetails = MutableStateFlow(SeriesDetailsUiState())
    private val mutableNextEpisodeState = MutableStateFlow<NextEpisodeState>(NextEpisodeState.None)
    private val searchQueryFlow = MutableStateFlow("")
    private var categoryJob: Job? = null
    private var selectedEpisode: WatchioEpisodeItem? = null
    private var progressJob: Job? = null
    private var countdownJob: Job? = null
    private var initialResumePending = false
    private var initialResumeStartMs = 0L
    private var cancelledForThisEpisode = false
    private var autoPlayNextEpisodeEnabled = true
    private var nextDelaySeconds = 10
    private val isEpisodeTransitionInProgress = java.util.concurrent.atomic.AtomicBoolean(false)
    private var lastSavedCompletedEpisodeId: String? = null
    private var lastProgressSaveEpochMs = 0L
    private var downloadRecords: List<OfflineDownloadEntity> = emptyList()

    val seriesState: StateFlow<SeriesUiState> = mutableSeries.asStateFlow()
    val detailsState: StateFlow<SeriesDetailsUiState> = mutableDetails.asStateFlow()
    val nextEpisodeState: StateFlow<NextEpisodeState> = mutableNextEpisodeState.asStateFlow()
    val playerState = playerManager.state

    init {
        downloadsRepository?.let { downloads ->
            viewModelScope.launch {
                downloads.downloads.collect { records ->
                    downloadRecords = records
                    val details = mutableDetails.value.details
                    val matching = if (details == null) emptyMap() else records
                        .filter { it.contentType == "Episode" && it.providerId == details.series.providerId.value && it.showId == details.series.id }
                        .associateBy { it.contentId }
                    mutableDetails.value = mutableDetails.value.copy(episodeDownloads = matching)
                }
            }
        }
        catalogRefreshCoordinator?.let { coordinator ->
            viewModelScope.launch {
                coordinator.updates.collect { event ->
                    val activeProviderId = seriesRepository.selectedProviderId()
                    if (event.status == RefreshStatus.Updated &&
                        event.providerId == activeProviderId &&
                        ContentType.Series in event.changedSections
                    ) {
                        refreshSilently()
                    }
                }
            }
        }
        viewModelScope.launch {
            combine(settingsRepository.selectedProviderId, xtreamRepository.catalogSyncStates) { providerId, states ->
                providerId to providerId?.let { states[CatalogSyncKey(it, ContentType.Series)] }.orIdle()
            }.distinctUntilChanged().collectLatest { (_, syncState) ->
                mutableSeries.value = mutableSeries.value.copy(catalogSyncState = syncState)
                loadSeries()
            }
        }
        viewModelScope.launch {
            searchQueryFlow
                .debounce(50)
                .distinctUntilChanged()
                .collectLatest { query ->
                    val providerId = seriesRepository.selectedProviderId() ?: return@collectLatest
                    if (query.isBlank()) return@collectLatest
                    mutableSeries.value = mutableSeries.value.copy(searchLoading = true, searchResults = emptyList())
                    val shared = searchRepository
                    if (shared != null) {
                        shared.searchProgressively(providerId, query, SearchScope.Series) { strong ->
                            if (mutableSeries.value.searchQuery == query && shared.selectedProviderId() == providerId) {
                                mutableSeries.value = mutableSeries.value.copy(searchResults = strong.results.series, searchLoading = true)
                            }
                        }.also { final ->
                            if (mutableSeries.value.searchQuery == query && shared.selectedProviderId() == providerId) {
                                mutableSeries.value = mutableSeries.value.copy(searchResults = final.results.series, searchLoading = false)
                            }
                        }
                    } else {
                        val all = mutableSeries.value.categories.firstOrNull { it.id == "all" }
                            ?: mutableSeries.value.selectedCategory
                            ?: return@collectLatest
                        val items = seriesRepository.seriesPage(providerId, all, 0, 500, query)
                        val results = items.map { item ->
                            WatchioSearchResult(
                                providerId = item.series.providerId,
                                contentType = ContentType.Series,
                                contentId = item.series.id,
                                title = item.series.name,
                                subtitle = item.series.genre,
                                imageUrl = item.series.coverUrl,
                                rating = item.series.rating,
                            )
                        }
                        if (mutableSeries.value.searchQuery == query) {
                            mutableSeries.value = mutableSeries.value.copy(searchResults = results, searchLoading = false)
                        }
                    }
                }
        }
        viewModelScope.launch {
            settingsRepository.playerSettings.collect { settings ->
                mutableDetails.value = mutableDetails.value.copy(autoResumeEnabled = settings.autoResume)
                val prevAutoplay = autoPlayNextEpisodeEnabled
                autoPlayNextEpisodeEnabled = settings.autoPlayNextEpisode
                nextDelaySeconds = settings.general.nextDelay
                if (!settings.autoPlayNextEpisode && prevAutoplay) {
                    if (mutableNextEpisodeState.value is NextEpisodeState.Countdown) {
                        countdownJob?.cancel()
                        countdownJob = null
                        val nextEp = resolveNextEpisode()
                        val seriesTitle = mutableDetails.value.details?.title ?: "TV Show"
                        mutableNextEpisodeState.value = if (nextEp != null) {
                            NextEpisodeState.Ready(nextEp, seriesTitle)
                        } else NextEpisodeState.None
                    }
                }
            }
        }
        viewModelScope.launch {
            playerManager.state.collect { state ->
                when (state) {
                    is com.iamskorpz.watchioiptv.core.player.WatchioPlayerState.Ended -> {
                        val snapshot = playerManager.snapshot()
                        val episode = selectedEpisode ?: seriesRepository.currentActiveEpisode()
                        if (episode != null) {
                            val finalDur = snapshot.durationMs ?: episode.resumeDurationMs ?: snapshot.positionMs
                            saveCompletedProgress(episode, finalDur)
                            if (!isEpisodeTransitionInProgress.get() && !cancelledForThisEpisode) {
                                val nextEp = resolveNextEpisode()
                                if (nextEp != null) {
                                    val seriesTitle = mutableDetails.value.details?.title ?: "TV Show"
                                    if (autoPlayNextEpisodeEnabled) {
                                        if (countdownJob?.isActive != true) {
                                            performEpisodeTransition(nextEp)
                                        }
                                    } else {
                                        mutableNextEpisodeState.value = NextEpisodeState.Ready(nextEp, seriesTitle)
                                    }
                                }
                            }
                        }
                        progressJob?.cancel()
                    }
                    is com.iamskorpz.watchioiptv.core.player.WatchioPlayerState.Playing -> {
                        if (progressJob?.isActive != true) {
                            (selectedEpisode ?: seriesRepository.currentActiveEpisode())?.let { startPlaybackLoop(it) }
                        }
                    }
                    else -> {
                        progressJob?.cancel()
                    }
                }
            }
        }
    }

    fun loadSeries() {
        categoryJob?.cancel()
        categoryJob = viewModelScope.launch(defaultDispatcher) {
            val providerId = seriesRepository.selectedProviderId()
            if (providerId == null) {
                mutableSeries.value = SeriesUiState(loading = false, errorMessage = "Add a provider first.")
                return@launch
            }
            val categories = seriesRepository.categories(providerId)
            val remembered = settingsRepository.lastLibraryCategory(providerId, ContentType.Series)
            val selected = categories.firstOrNull { it.id == remembered } ?: categories.firstOrNull()
            val items = selected?.let { seriesRepository.seriesPage(providerId, it, 0, SeriesRepository.PAGE_SIZE) }.orEmpty()
            mutableSeries.value = SeriesUiState(
                loading = false,
                errorMessage = if (mutableSeries.value.catalogSyncState == CatalogSyncState.Failed) "Series couldn't finish syncing." else null,
                categories = categories,
                selectedCategory = selected,
                series = items,
                hasMore = items.size == SeriesRepository.PAGE_SIZE,
                catalogSyncState = mutableSeries.value.catalogSyncState,
            )
            searchRepository?.warm(providerId)
        }
    }

    fun refreshSilently() {
        categoryJob?.cancel()
        categoryJob = viewModelScope.launch(defaultDispatcher) {
            val providerId = seriesRepository.selectedProviderId() ?: return@launch
            val categories = seriesRepository.categories(providerId)
            if (categories.isEmpty()) return@launch

            val current = mutableSeries.value
            val restored = current.selectedCategory?.let { selected ->
                categories.firstOrNull { it.id == selected.id }
            }
            val targetCategory = restored ?: categories.firstOrNull() ?: return@launch

            val currentItemCount = current.series.size.coerceAtLeast(SeriesRepository.PAGE_SIZE)
            val updatedSeries = seriesRepository.seriesPage(providerId, targetCategory, 0, currentItemCount)

            val activeQuery = current.searchQuery
            mutableSeries.value = current.copy(
                categories = categories,
                selectedCategory = targetCategory,
                series = updatedSeries,
                hasMore = activeQuery.isBlank() && updatedSeries.size == currentItemCount,
            )

            // If user has series details screen open, refresh details silently without closing
            val currentDetails = mutableDetails.value.details
            if (currentDetails != null) {
                val currentSeries = currentDetails.series
                val freshSeries: WatchioSeriesItem = updatedSeries.firstOrNull { it.series.id == currentSeries.id }?.series
                    ?: seriesRepository.item(providerId, currentSeries.id)
                    ?: currentSeries
                val updatedDetails = runCatching { seriesRepository.details(freshSeries) }.getOrNull()
                if (updatedDetails != null) {
                    val preservedSeason = mutableDetails.value.selectedSeasonNumber
                        ?.takeIf { sNum -> updatedDetails.seasons.any { it.seasonNumber == sNum } }
                        ?: updatedDetails.seasons.firstOrNull { it.seasonNumber == 1 }?.seasonNumber
                        ?: updatedDetails.seasons.firstOrNull { it.seasonNumber > 0 }?.seasonNumber
                        ?: updatedDetails.seasons.firstOrNull()?.seasonNumber
                    mutableDetails.value = mutableDetails.value.copy(
                        details = updatedDetails,
                        selectedSeasonNumber = preservedSeason,
                    )
                }
            }

            searchRepository?.warm(providerId)
        }
    }

    fun selectCategory(category: SeriesCategory) {
        categoryJob?.cancel()
        mutableSeries.value = mutableSeries.value.copy(selectedCategory = category, series = emptyList(), loadingMore = false, hasMore = false)
        categoryJob = viewModelScope.launch(defaultDispatcher) {
            val providerId = seriesRepository.selectedProviderId() ?: return@launch
            settingsRepository.saveLibraryCategory(providerId, ContentType.Series, category.id)
            val items = seriesRepository.seriesPage(providerId, category, 0, SeriesRepository.PAGE_SIZE)
            mutableSeries.value = mutableSeries.value.copy(series = items, hasMore = items.size == SeriesRepository.PAGE_SIZE)
        }
    }

    fun updateSearch(query: String) {
        // Text ownership must update synchronously. The debounced flow owns only
        // result loading; delaying this echo makes IMEs edit against stale text.
        mutableSeries.value = mutableSeries.value.copy(
            searchQuery = query,
            searchResults = if (query.isBlank()) emptyList() else mutableSeries.value.searchResults,
            searchLoading = query.isNotBlank(),
        )
        if (query.isBlank()) {
            searchQueryFlow.value = ""
        } else {
            searchQueryFlow.value = query
        }
    }

    fun loadMore() {
        val state = mutableSeries.value
        if (state.loadingMore || !state.hasMore || state.searchQuery.isNotBlank()) return
        val category = state.selectedCategory ?: return
        mutableSeries.value = state.copy(loadingMore = true)
        categoryJob = viewModelScope.launch(defaultDispatcher) {
            val providerId = seriesRepository.selectedProviderId() ?: run {
                mutableSeries.value = mutableSeries.value.copy(loadingMore = false, hasMore = false)
                return@launch
            }
            val page = seriesRepository.seriesPage(providerId, category, state.series.size, SeriesRepository.PAGE_SIZE)
            val current = mutableSeries.value
            if (current.selectedCategory == category) {
                mutableSeries.value = current.copy(
                    series = (current.series + page).distinctBy { it.series.id },
                    loadingMore = false,
                    hasMore = page.size == SeriesRepository.PAGE_SIZE,
                )
            }
        }
    }

    fun loadDetails(series: WatchioSeriesItem, targetEpisodeId: String? = null) {
        viewModelScope.launch {
            val currentAutoResume = mutableDetails.value.autoResumeEnabled
            val catalogDetails = series.catalogDetails()
            mutableDetails.value = SeriesDetailsUiState(
                loading = true,
                details = catalogDetails,
                autoResumeEnabled = currentAutoResume,
                targetEpisodeId = targetEpisodeId,
                episodeDownloads = matchingDownloads(catalogDetails),
            )
            val details = runCatching { seriesRepository.details(series) }.getOrElse {
                mutableDetails.value = mutableDetails.value.copy(
                    loading = false,
                    errorMessage = "Unable to load episodes from this provider.",
                )
                return@launch
            }
            val targetEpisode = targetEpisodeId?.let { id -> details.episodes.firstOrNull { it.episodeId == id } }
            val selected = targetEpisode?.seasonNumber
                ?: details.seasons.firstOrNull { it.seasonNumber == 1 }?.seasonNumber
                ?: details.seasons.firstOrNull { it.seasonNumber > 0 }?.seasonNumber
                ?: details.seasons.firstOrNull()?.seasonNumber
            selectedEpisode = targetEpisode
            mutableDetails.value = SeriesDetailsUiState(
                loading = false,
                details = details,
                selectedSeasonNumber = selected,
                targetEpisodeId = targetEpisodeId,
                autoResumeEnabled = currentAutoResume,
                episodeDownloads = matchingDownloads(details),
            )
            val existingEpisodeIds = matchingDownloads(details).keys
            details.episodes.filter { it.episodeId in existingEpisodeIds }.forEach { episode ->
                downloadsRepository?.backfillMetadata(episode.toDownloadCandidate(details))
            }
        }
    }

    private fun WatchioSeriesItem.catalogDetails() = SeriesDetails(
        series = this,
        title = name,
        posterUrl = coverUrl,
        backdropUrl = null,
        plot = plot,
        cast = cast,
        director = director,
        genre = genre,
        releaseDate = releaseDate,
        rating = rating,
        runtime = runtime,
        trailerKey = trailerKey,
        tmdbId = tmdbId,
        seasons = emptyList(),
        episodes = emptyList(),
    )

    fun loadDetails(seriesId: String, targetEpisodeId: String? = null) {
        viewModelScope.launch {
            val providerId = seriesRepository.selectedProviderId()
            val item = providerId?.let { seriesRepository.item(it, seriesId) }
            if (item == null) {
                mutableDetails.value = SeriesDetailsUiState(
                    loading = false,
                    errorMessage = "Series not found.",
                    autoResumeEnabled = mutableDetails.value.autoResumeEnabled,
                )
                return@launch
            }
            loadDetails(item, targetEpisodeId)
        }
    }

    fun refreshDetails() {
        val current = mutableDetails.value
        val seriesId = current.details?.series?.id ?: return
        viewModelScope.launch {
            val providerId = seriesRepository.selectedProviderId()
            val item = providerId?.let { seriesRepository.item(it, seriesId) } ?: return@launch
            val refreshed = runCatching { seriesRepository.details(item) }.getOrElse {
                mutableDetails.value = mutableDetails.value.copy(
                    loading = false,
                    errorMessage = "Unable to refresh episodes from this provider.",
                )
                return@launch
            }
            val selected = current.selectedSeasonNumber ?: refreshed.seasons.firstOrNull { it.seasonNumber == 1 }?.seasonNumber
            mutableDetails.value = current.copy(
                loading = false,
                errorMessage = null,
                details = refreshed,
                selectedSeasonNumber = selected,
                activeTab = current.activeTab,
                autoResumeEnabled = current.autoResumeEnabled,
                episodeDownloads = matchingDownloads(refreshed),
            )
        }
    }

    fun selectSeason(seasonNumber: Int) {
        mutableDetails.value = mutableDetails.value.copy(selectedSeasonNumber = seasonNumber)
    }

    fun selectTab(tab: String) {
        mutableDetails.value = mutableDetails.value.copy(activeTab = tab)
    }

    fun toggleFavorite() {
        val details = mutableDetails.value.details ?: return
        viewModelScope.launch {
            val nowFavorite = favoritesRepository.toggle(
                FavoriteItem(
                    providerId = details.series.providerId,
                    contentType = ContentType.Series,
                    contentId = details.series.id,
                    title = details.series.name,
                    imageUrl = details.series.coverUrl,
                    createdAtEpochMs = clock.nowEpochMs(),
                ),
            )
            mutableDetails.value = mutableDetails.value.copy(details = details.copy(series = details.series.copy(isFavorite = nowFavorite)))
        }
    }

    fun playEpisode(episode: WatchioEpisodeItem, resume: Boolean = true) {
        selectedEpisode = episode
        cancelledForThisEpisode = false
        mutableNextEpisodeState.value = NextEpisodeState.None
        countdownJob?.cancel()
        countdownJob = null
        isEpisodeTransitionInProgress.set(false)
        lastSavedCompletedEpisodeId = null
        seriesRepository.markActiveEpisode(episode)
        mutableDetails.value = mutableDetails.value.copy(targetEpisodeId = episode.episodeId, selectedSeasonNumber = episode.seasonNumber)
        viewModelScope.launch {
            val request = seriesRepository.playback(episode, resume)
            if (request.startPositionMs > 0L) {
                initialResumeStartMs = request.startPositionMs
                initialResumePending = true
            } else {
                initialResumeStartMs = 0L
                initialResumePending = false
            }
            playerManager.load(
                PlaybackMedia(
                    request.url,
                    episode.title,
                    request.headers,
                    request.startPositionMs,
                    isLive = false,
                    recoveryRequest = episode.recoveryRequest(),
                ),
            )
            startPlaybackLoop(episode)
        }
    }

    fun downloadEpisode(episode: WatchioEpisodeItem) {
        val details = mutableDetails.value.details ?: return
        val repository = downloadsRepository ?: return
        viewModelScope.launch { repository.enqueue(episode.toDownloadCandidate(details)) }
    }

    fun downloadSeason(seasonNumber: Int) {
        val details = mutableDetails.value.details ?: return
        val repository = downloadsRepository ?: return
        viewModelScope.launch {
            details.episodes.filter { it.seasonNumber == seasonNumber }.sortedBy { it.episodeNumber }.forEach { episode ->
                repository.enqueue(episode.toDownloadCandidate(details))
            }
        }
    }

    fun pauseEpisode(downloadId: String) = downloadsRepository?.pause(downloadId)
    fun resumeEpisode(downloadId: String) = downloadsRepository?.resume(downloadId)
    fun retryEpisode(downloadId: String) = downloadsRepository?.retry(downloadId)
    fun cancelEpisode(downloadId: String) = downloadsRepository?.cancel(downloadId)

    private fun WatchioEpisodeItem.toDownloadCandidate(details: SeriesDetails) = OfflineMovieDownloadCandidate(
        providerId = providerId.value,
        contentId = episodeId,
        title = "${details.title} - S${seasonNumber.toString().padStart(2, '0')}E${episodeNumber.toString().padStart(2, '0')} - $title",
        posterUrl = details.posterUrl,
        backdropUrl = details.backdropUrl,
        thumbnailUrl = imageUrl,
        containerExtension = containerExtension,
        authorization = DownloadAuthorization.ProviderApproved,
        contentType = "Episode",
        showId = seriesId,
        showTitle = details.title,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        synopsis = details.plot,
        releaseYear = details.releaseDate?.take(4),
        genre = details.genre,
        rating = rating ?: details.rating,
        runtime = duration ?: details.runtime,
        episodeTitle = title,
    )

    private fun matchingDownloads(details: SeriesDetails): Map<String, OfflineDownloadEntity> = downloadRecords
        .filter { it.contentType == "Episode" && it.providerId == details.series.providerId.value && it.showId == details.series.id }
        .associateBy { it.contentId }

    fun playTopLevel(resume: Boolean = true) {
        val details = mutableDetails.value.details ?: return
        val targetEpId = mutableDetails.value.targetEpisodeId
        val targetEpisode = targetEpId?.let { id -> details.episodes.firstOrNull { it.episodeId == id } }
        val resumeEpisode = targetEpisode ?: details.episodes.firstOrNull { seriesRepository.shouldResume(it.resumePositionMs, it.resumeDurationMs) }
        val target = if (resume) {
            if (mutableDetails.value.autoResumeEnabled) resumeEpisode ?: details.episodes.firstOrNull() else details.episodes.firstOrNull()
        } else {
            resumeEpisode ?: details.series.lastEpisodeId?.let { id -> details.episodes.firstOrNull { it.episodeId == id } } ?: details.episodes.firstOrNull()
        } ?: return
        playEpisode(target, resume)
    }

    fun restartPlayback() {
        resetNextEpisodeCountdown()
        cancelledForThisEpisode = false
        initialResumePending = false
        initialResumeStartMs = 0L
        playerManager.restart()
        saveProgress(forcedPosition = 0L)
    }

    fun seekBy(deltaMs: Long) {
        val snapshot = playerManager.snapshot()
        val target = PlayerReliability.clampedSeekTarget(snapshot.positionMs, deltaMs, snapshot.durationMs, snapshot.currentMedia?.isLive == true)
        playerManager.seekTo(target)
        saveProgress(forcedPosition = target)
    }

    fun playPause() {
        when (playerManager.state.value) {
            is com.iamskorpz.watchioiptv.core.player.WatchioPlayerState.Playing -> {
                saveProgress()
                progressJob?.cancel()
                playerManager.pause()
            }
            else -> {
                playerManager.play()
                selectedEpisode?.let { startPlaybackLoop(it) }
            }
        }
    }

    fun pauseForBackground() {
        resetNextEpisodeCountdown()
        saveProgress()
        progressJob?.cancel()
        playerManager.pause()
    }

    val currentEpisode: WatchioEpisodeItem?
        get() = selectedEpisode ?: seriesRepository.currentActiveEpisode()

    private fun canonicalEpisodes(): List<WatchioEpisodeItem> {
        val details = mutableDetails.value.details ?: return emptyList()
        return details.episodes
            .distinctBy { it.episodeId }
            .sortedWith(
                compareBy<WatchioEpisodeItem> { ep ->
                    if (ep.seasonNumber > 0) ep.seasonNumber else Int.MAX_VALUE - 1000 + ep.seasonNumber
                }.thenBy { ep ->
                    if (ep.episodeNumber > 0) ep.episodeNumber else Int.MAX_VALUE - 1000 + ep.episodeNumber
                }
            )
    }

    fun resolveNextEpisode(): WatchioEpisodeItem? {
        val current = currentEpisode ?: return null
        val episodes = canonicalEpisodes()
        val idx = episodes.indexOfFirst { it.episodeId == current.episodeId }
        if (idx < 0 || idx >= episodes.size - 1) return null
        val next = episodes[idx + 1]
        return if (next.episodeId != current.episodeId) next else null
    }

    fun resolvePreviousEpisode(): WatchioEpisodeItem? {
        val current = currentEpisode ?: return null
        val episodes = canonicalEpisodes()
        val idx = episodes.indexOfFirst { it.episodeId == current.episodeId }
        if (idx <= 0) return null
        val prev = episodes[idx - 1]
        return if (prev.episodeId != current.episodeId) prev else null
    }

    fun hasPreviousEpisode(): Boolean = resolvePreviousEpisode() != null

    fun hasNextEpisode(): Boolean = resolveNextEpisode() != null

    fun playPreviousEpisode() {
        val prev = resolvePreviousEpisode() ?: return
        resetNextEpisodeCountdown()
        cancelledForThisEpisode = false
        playEpisode(prev, resume = false)
    }

    fun playNextEpisode() {
        val next = resolveNextEpisode() ?: return
        resetNextEpisodeCountdown()
        performEpisodeTransition(next)
    }

    fun dismissNextEpisodeForCurrentEpisode() {
        countdownJob?.cancel()
        countdownJob = null
        cancelledForThisEpisode = true
        mutableNextEpisodeState.value = NextEpisodeState.None
    }

    fun resetNextEpisodeCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        mutableNextEpisodeState.value = NextEpisodeState.None
    }

    fun stopPlayback() {
        resetNextEpisodeCountdown()
        saveProgress()
        progressJob?.cancel()
        playerManager.stop()
        seriesRepository.clearActiveEpisode()
    }

    private fun startPlaybackLoop(episode: WatchioEpisodeItem) {
        progressJob?.cancel()
        selectedEpisode = episode
        progressJob = viewModelScope.launch {
            while (true) {
                delay(500L)
                if (currentEpisode?.episodeId != episode.episodeId) break
                val playerVal = playerManager.state.value
                val snapshot = playerManager.snapshot()
                if (playerVal is com.iamskorpz.watchioiptv.core.player.WatchioPlayerState.Playing) {
                    val pos = snapshot.positionMs
                    val dur = snapshot.durationMs ?: episode.resumeDurationMs ?: 0L
                    checkCountdownTrigger(episode, pos, dur)

                    if (System.currentTimeMillis() - lastProgressSaveEpochMs >= 15_000L) {
                        lastProgressSaveEpochMs = System.currentTimeMillis()
                        saveProgress()
                    }
                }
            }
        }
    }

    private fun checkCountdownTrigger(episode: WatchioEpisodeItem, positionMs: Long, durationMs: Long) {
        if (isEpisodeTransitionInProgress.get() || cancelledForThisEpisode) return
        if (durationMs <= 0L || positionMs < 0L) return

        val remainingMs = durationMs - positionMs
        val nextEp = resolveNextEpisode() ?: run {
            resetNextEpisodeCountdown()
            return
        }
        val seriesTitle = mutableDetails.value.details?.title ?: "TV Show"

        val countdownWindow = (if (nextDelaySeconds == 10) 15 else nextDelaySeconds) * 1000L
        if (remainingMs in 1..countdownWindow) {
            if (!autoPlayNextEpisodeEnabled) {
                if (mutableNextEpisodeState.value !is NextEpisodeState.Ready) {
                    mutableNextEpisodeState.value = NextEpisodeState.Ready(
                        nextEpisode = nextEp,
                        seriesTitle = seriesTitle,
                    )
                }
                return
            }

            if (countdownJob?.isActive != true && mutableNextEpisodeState.value !is NextEpisodeState.Countdown) {
                startCountdown(episode, nextEp, seriesTitle, remainingMs)
            }
        } else if (remainingMs > countdownWindow) {
            if (mutableNextEpisodeState.value !is NextEpisodeState.None) {
                resetNextEpisodeCountdown()
            }
        }
    }

    private fun startCountdown(
        currentEp: WatchioEpisodeItem,
        nextEp: WatchioEpisodeItem,
        seriesTitle: String,
        initialRemainingMs: Long,
    ) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            val initialSecs = kotlin.math.min(nextDelaySeconds, kotlin.math.ceil(initialRemainingMs / 1000.0).toInt()).coerceAtLeast(1)
            var secondsLeft = initialSecs
            mutableNextEpisodeState.value = NextEpisodeState.Countdown(
                nextEpisode = nextEp,
                secondsRemaining = secondsLeft,
                seriesTitle = seriesTitle,
            )

            while (secondsLeft > 0) {
                delay(1_000L)
                if (isEpisodeTransitionInProgress.get() || cancelledForThisEpisode) return@launch
                if (currentEpisode?.episodeId != currentEp.episodeId) return@launch
                if (!autoPlayNextEpisodeEnabled) {
                    mutableNextEpisodeState.value = NextEpisodeState.Ready(nextEp, seriesTitle)
                    return@launch
                }
                secondsLeft -= 1
                if (secondsLeft > 0) {
                    mutableNextEpisodeState.value = NextEpisodeState.Countdown(
                        nextEpisode = nextEp,
                        secondsRemaining = secondsLeft,
                        seriesTitle = seriesTitle,
                    )
                }
            }

            if (autoPlayNextEpisodeEnabled && !cancelledForThisEpisode) {
                performEpisodeTransition(nextEp)
            }
        }
    }

    private fun performEpisodeTransition(nextEpisode: WatchioEpisodeItem) {
        if (isEpisodeTransitionInProgress.getAndSet(true)) return

        val current = currentEpisode
        countdownJob?.cancel()
        countdownJob = null

        viewModelScope.launch {
            try {
                if (current != null) {
                    val snap = playerManager.snapshot()
                    val finalDur = snap.durationMs ?: current.resumeDurationMs ?: snap.positionMs
                    saveCompletedProgress(current, finalDur)
                }

                cancelledForThisEpisode = false
                mutableNextEpisodeState.value = NextEpisodeState.None
                selectedEpisode = nextEpisode
                seriesRepository.markActiveEpisode(nextEpisode)
                mutableDetails.value = mutableDetails.value.copy(
                    targetEpisodeId = nextEpisode.episodeId,
                    selectedSeasonNumber = nextEpisode.seasonNumber,
                )

                val request = seriesRepository.playback(nextEpisode, resume = false)
                initialResumeStartMs = 0L
                initialResumePending = false

                playerManager.load(
                    PlaybackMedia(
                        url = request.url,
                        title = nextEpisode.title,
                        headers = request.headers,
                        startPositionMs = 0L,
                        isLive = false,
                        recoveryRequest = nextEpisode.recoveryRequest(),
                    )
                )

                startPlaybackLoop(nextEpisode)
            } finally {
                delay(300L)
                isEpisodeTransitionInProgress.set(false)
            }
        }
    }

    private fun WatchioEpisodeItem.recoveryRequest(): PlaybackUrlRequest? =
        if (providerType == ProviderType.Xtream) {
            PlaybackUrlRequest(providerId, ContentType.Episode, episodeId, containerExtension?.let { ".$it" })
        } else null

    private suspend fun saveCompletedProgress(episode: WatchioEpisodeItem, durationMs: Long) {
        if (lastSavedCompletedEpisodeId == episode.episodeId) return
        lastSavedCompletedEpisodeId = episode.episodeId

        val validDuration = if (durationMs > 0L) durationMs else episode.resumeDurationMs ?: 600_000L
        historyRepository.upsert(
            HistoryItem(
                providerId = episode.providerId,
                contentType = ContentType.Episode,
                contentId = episode.seriesId,
                subContentId = episode.episodeId,
                title = episode.title,
                imageUrl = episode.imageUrl,
                positionMs = validDuration,
                durationMs = validDuration,
                lastWatchedAtEpochMs = clock.nowEpochMs(),
            ),
        )
    }

    private fun saveProgress(forcedPosition: Long? = null, forcedDuration: Long? = null) {
        val episode = selectedEpisode ?: seriesRepository.currentActiveEpisode() ?: return
        val snapshot = playerManager.snapshot()
        val rawPosition = forcedPosition ?: snapshot.positionMs
        val rawDuration = forcedDuration ?: snapshot.durationMs ?: episode.resumeDurationMs

        if (initialResumePending && forcedPosition == null) {
            if (rawPosition < 5_000L && initialResumeStartMs > 5_000L) {
                return
            } else {
                initialResumePending = false
            }
        }

        viewModelScope.launch {
            historyRepository.upsert(
                HistoryItem(
                    providerId = episode.providerId,
                    contentType = ContentType.Episode,
                    contentId = episode.seriesId,
                    subContentId = episode.episodeId,
                    title = episode.title,
                    imageUrl = episode.imageUrl,
                    positionMs = rawPosition,
                    durationMs = rawDuration,
                    lastWatchedAtEpochMs = clock.nowEpochMs(),
                ),
            )
        }
    }

    override fun onCleared() {
        stopPlayback()
        super.onCleared()
    }
}

private fun CatalogSyncState?.orIdle(): CatalogSyncState = this ?: CatalogSyncState.Idle
