package com.iamskorpz.watchioiptv.domain.repository

import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.domain.model.ContentType
import com.iamskorpz.watchioiptv.domain.model.InputMode
import com.iamskorpz.watchioiptv.domain.model.StreamFormat
import com.iamskorpz.watchioiptv.domain.model.WatchioCategory
import com.iamskorpz.watchioiptv.domain.model.WatchioChannel
import com.iamskorpz.watchioiptv.domain.model.WatchioMovie
import com.iamskorpz.watchioiptv.domain.model.WatchioProvider
import com.iamskorpz.watchioiptv.domain.model.WatchioSeries
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

enum class ControlAutoHideDelay(val seconds: Int, val persisted: String, val label: String) {
    ThreeSeconds(3, "3", "3 Seconds"),
    FiveSeconds(5, "5", "5 Seconds"),
    EightSeconds(8, "8", "8 Seconds"),
    Never(0, "never", "Never");

    companion object {
        val Default = FiveSeconds
        fun fromPersisted(value: String?): ControlAutoHideDelay =
            entries.firstOrNull { it.persisted == value } ?: Default
    }
}

enum class VideoScalingMode(val persisted: String, val label: String) {
    Fit("fit", "Fit"),
    Fill("fill", "Fill"),
    Zoom("zoom", "Zoom");

    companion object {
        val Default = Fit
        fun fromPersisted(value: String?): VideoScalingMode =
            entries.firstOrNull { it.persisted == value } ?: Default
    }
}

data class GeneralSettings(
    val twelveHour: Boolean = false,
    val channelGuide: Boolean = false,
    val channelNumbers: Boolean = false,
    val fullGuide: Boolean = true,
    val nextDelay: Int = 10,
    val historyLimit: Int = 0,
    val playlistAgent: String = "",
    val language: String = "",
    val subtitles: String = "auto",
    val autoClean: Boolean = false,
) {
    val clockPattern: String get() = if (twelveHour) "h:mm a" else "HH:mm"

    companion object {
        fun validAgent(value: String) = value.length <= 160 && value.all { it in ' '..'~' }
    }
}

data class PlayerSettings(
    val autoResume: Boolean = true,
    val autoPlayNextEpisode: Boolean = true,
    val autoPlayLiveChannel: Boolean = false,
    val rememberLastLiveChannel: Boolean = true,
    val showPlayerControls: Boolean = true,
    val controlAutoHideDelay: ControlAutoHideDelay = ControlAutoHideDelay.Default,
    val autoRetryStreams: Boolean = true,
    val retryAttempts: Int = 2,
    val videoScalingMode: VideoScalingMode = VideoScalingMode.Default,
    val general: GeneralSettings = GeneralSettings(),
)

data class XtreamAccountMetadata(
    val status: String? = null,
    val maxConnections: String? = null,
    val activeConnections: String? = null,
    val allowedOutputFormats: List<String> = emptyList(),
)

interface ProviderRepository {
    fun observeProviders(): Flow<List<WatchioProvider>>
    suspend fun getProviders(): List<WatchioProvider>
    suspend fun getProvider(providerId: ProviderId): WatchioProvider?
    suspend fun saveProvider(provider: WatchioProvider)
    suspend fun deleteProvider(providerId: ProviderId)
}

interface CatalogRepository {
    suspend fun replaceCategories(providerId: ProviderId, contentType: ContentType, categories: List<WatchioCategory>)
    suspend fun replaceLiveStreams(providerId: ProviderId, streams: List<WatchioChannel>)
    suspend fun replaceMovies(providerId: ProviderId, movies: List<WatchioMovie>)
    suspend fun replaceSeries(providerId: ProviderId, series: List<WatchioSeries>)
}

data class FavoriteItem(
    val providerId: ProviderId,
    val contentType: ContentType,
    val contentId: String,
    val subContentId: String? = null,
    val title: String,
    val imageUrl: String? = null,
    val createdAtEpochMs: Long,
)

interface FavoritesRepository {
    suspend fun toggle(favorite: FavoriteItem): Boolean
    suspend fun isFavorite(providerId: ProviderId, contentType: ContentType, contentId: String, subContentId: String? = null): Boolean
    suspend fun getFavorites(providerId: ProviderId): List<FavoriteItem>
}

data class HistoryItem(
    val providerId: ProviderId,
    val contentType: ContentType,
    val contentId: String,
    val subContentId: String? = null,
    val title: String,
    val imageUrl: String? = null,
    val positionMs: Long? = null,
    val durationMs: Long? = null,
    val lastWatchedAtEpochMs: Long,
)

interface HistoryRepository {
    suspend fun upsert(item: HistoryItem)
    suspend fun find(providerId: ProviderId, contentType: ContentType, contentId: String, subContentId: String? = null): HistoryItem?
    suspend fun recent(providerId: ProviderId): List<HistoryItem>
}

data class LiveTvBrowsingState(
    val categoryId: String? = null,
    val categoryName: String? = null,
    val channelId: String? = null,
    val channelName: String? = null,
    val channelIndex: Int? = null,
    val scrollIndex: Int? = null,
    val scrollOffset: Int? = null,
)

interface SettingsRepository {
    suspend fun lastLibraryCategory(providerId: ProviderId, type: ContentType): String? = null
    suspend fun saveLibraryCategory(providerId: ProviderId, type: ContentType, id: String) = Unit
    val selectedProviderId: Flow<ProviderId?>
    val inputMode: Flow<InputMode>
    val streamFormat: Flow<StreamFormat>
    suspend fun setSelectedProviderId(providerId: ProviderId?)
    suspend fun setInputMode(inputMode: InputMode)
    suspend fun setStreamFormat(streamFormat: StreamFormat)
    fun observeProviderExpiryEpochMs(providerId: ProviderId): Flow<Long?> = flowOf(null)
    suspend fun setProviderExpiryEpochMs(providerId: ProviderId, expiryEpochMs: Long?) = Unit
    val deviceModeOnboardingCompleted: Flow<Boolean> get() = flowOf(false)
    suspend fun setDeviceModeOnboardingCompleted(completed: Boolean) = Unit
    fun observeSectionRefreshEpochMs(providerId: ProviderId, contentType: ContentType): Flow<Long?> = flowOf(null)
    suspend fun setSectionRefreshEpochMs(providerId: ProviderId, contentType: ContentType, epochMs: Long?) = Unit
    fun observeXtreamAccountMetadata(providerId: ProviderId): Flow<XtreamAccountMetadata> = flowOf(XtreamAccountMetadata())
    suspend fun setXtreamAccountMetadata(providerId: ProviderId, metadata: XtreamAccountMetadata) = Unit
    val playerSettings: Flow<PlayerSettings> get() = flowOf(PlayerSettings())
    suspend fun setAutoResume(enabled: Boolean) = Unit
    suspend fun setAutoPlayNextEpisode(enabled: Boolean) = Unit
    suspend fun setAutoPlayLiveChannel(enabled: Boolean) = Unit
    suspend fun setRememberLastLiveChannel(enabled: Boolean) = Unit
    suspend fun setShowPlayerControls(enabled: Boolean) = Unit
    suspend fun setControlAutoHideDelay(delay: ControlAutoHideDelay) = Unit
    suspend fun setAutoRetryStreams(enabled: Boolean) = Unit
    suspend fun setRetryAttempts(attempts: Int) = Unit
    suspend fun setVideoScalingMode(mode: VideoScalingMode) = Unit
    val automaticContentRefreshEnabled: Flow<Boolean> get() = flowOf(true)
    suspend fun setAutomaticContentRefreshEnabled(enabled: Boolean) = Unit
    fun observeLastLiveChannelId(providerId: ProviderId): Flow<String?> = flowOf(null)
    suspend fun setLastLiveChannelId(providerId: ProviderId, channelId: String?) = Unit
    fun observeLiveBrowsingState(providerId: ProviderId): Flow<LiveTvBrowsingState> = flowOf(LiveTvBrowsingState())
    suspend fun saveLiveBrowsingState(providerId: ProviderId, state: LiveTvBrowsingState) = Unit
}
