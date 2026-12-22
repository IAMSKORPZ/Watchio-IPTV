package com.iamskorpz.watchioiptv.data.movies

import com.iamskorpz.watchioiptv.BuildConfig
import com.iamskorpz.watchioiptv.core.database.CategoryEntity
import com.iamskorpz.watchioiptv.core.database.M3uItemEntity
import com.iamskorpz.watchioiptv.core.database.MovieDetailEntity
import com.iamskorpz.watchioiptv.core.database.TmdbTrailerCacheEntity
import com.iamskorpz.watchioiptv.core.database.VodStreamEntity
import com.iamskorpz.watchioiptv.core.database.WatchioDatabase
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.core.network.DetailRequests
import com.iamskorpz.watchioiptv.core.security.ProviderCredentialStore
import com.iamskorpz.watchioiptv.core.util.MediaTitleNormalizer
import com.iamskorpz.watchioiptv.core.util.TextNormalizer
import com.iamskorpz.watchioiptv.data.library.prepareSearchText
import com.iamskorpz.watchioiptv.data.library.rankPreparedSearchText
import com.iamskorpz.watchioiptv.core.util.WatchioClock
import com.iamskorpz.watchioiptv.data.xtream.XtreamApi
import com.iamskorpz.watchioiptv.data.xtream.XtreamVodInfoDto
import com.iamskorpz.watchioiptv.domain.model.ContentType
import com.iamskorpz.watchioiptv.domain.model.ProviderType
import com.iamskorpz.watchioiptv.domain.playback.PlaybackUrlRequest
import com.iamskorpz.watchioiptv.domain.playback.PlaybackUrlResolver
import com.iamskorpz.watchioiptv.domain.repository.FavoritesRepository
import com.iamskorpz.watchioiptv.domain.repository.HistoryRepository
import com.iamskorpz.watchioiptv.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.Locale

class MoviesRepository(
    private val database: WatchioDatabase,
    private val settingsRepository: SettingsRepository,
    private val favoritesRepository: FavoritesRepository,
    private val historyRepository: HistoryRepository,
    private val playbackUrlResolver: PlaybackUrlResolver,
    private val credentialStore: ProviderCredentialStore,
    private val retrofitFactory: (String) -> Retrofit,
    private val tmdbRetrofitFactory: (String) -> Retrofit,
    private val clock: WatchioClock,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val cacheMutex = Mutex()
    @Volatile
    private var catalogCache: MovieCatalogCache? = null
    private var searchWarmupJob: Job? = null
    private var catalogGeneration: Long = 0L
    private val repositoryScope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    fun invalidateCache(providerId: ProviderId? = null) {
        val current = catalogCache
        if (providerId == null || current?.providerId == providerId) {
            searchWarmupJob?.cancel()
            searchWarmupJob = null
            catalogCache = null
        }
    }

    suspend fun selectedProviderId(): ProviderId? = settingsRepository.selectedProviderId.first()

    suspend fun categories(providerId: ProviderId): List<MovieCategory> = withContext(ioDispatcher) {
        listOf(
            MovieCategory("all", "ALL MOVIES", MovieCategoryKind.All),
            MovieCategory("continue_watching", "CONTINUE WATCHING", MovieCategoryKind.ContinueWatching),
            MovieCategory("favorites", "FAVOURITES", MovieCategoryKind.Favorites),
            MovieCategory("history", "HISTORY", MovieCategoryKind.History),
        ) + database.categoryDao().getByType(providerId.value, ContentType.Movie.persisted).map { it.toMovieCategory() }
    }

    suspend fun getOrLoadCatalog(providerId: ProviderId): MovieCatalogCache = withContext(ioDispatcher) {
        val current = catalogCache
        if (current != null && current.providerId == providerId) {
            return@withContext current
        }
        cacheMutex.withLock {
            val locked = catalogCache
            if (locked != null && locked.providerId == providerId) {
                locked
            } else {
                val provider = database.providerDao().findById(providerId.value)
                if (provider == null) {
                    MovieCatalogCache(providerId, emptyList(), emptyMap(), emptyMap(), emptyMap())
                } else {
                    val providerType = ProviderType.fromPersisted(provider.type)
                    val rows = when (providerType) {
                        ProviderType.Xtream -> prepareMovieSearchSnapshot(
                            database.vodDao().getByProvider(providerId.value).map { row -> row.toMovie(providerType) },
                        )
                        ProviderType.M3uUrl, ProviderType.M3uFile -> prepareMovieSearchSnapshot(
                            database.m3uItemDao().getByProviderAndType(providerId.value, ContentType.Movie.persisted).map { row -> row.toMovie(providerType) },
                        )
                    }
                    val lookup = rows.associateBy { it.id }
                    val categoryMap = rows.groupBy { it.categoryId.orEmpty() }
                    val newCache = MovieCatalogCache(
                        providerId = providerId,
                        movies = rows,
                        movieLookup = lookup,
                        providerCategories = categoryMap,
                        searchIndex = emptyMap(),
                    )
                    catalogCache = newCache

                    // Launch cancellable background search index warmup
                    val currentGeneration = ++catalogGeneration
                    searchWarmupJob?.cancel()
                    searchWarmupJob = repositoryScope.launch {
                        val searchMap = buildMap(rows.size) {
                            for (item in rows) {
                                put(item.id, TextNormalizer.normalizeForSearch("${item.name} ${item.genre.orEmpty()}"))
                            }
                        }
                        if (catalogGeneration == currentGeneration) {
                            newCache.searchIndex = searchMap
                        }
                    }

                    newCache
                }
            }
        }
    }

    suspend fun movies(providerId: ProviderId, category: MovieCategory, query: String = ""): List<WatchioMovieItem> = withContext(ioDispatcher) {
        val catalog = getOrLoadCatalog(providerId)
        val normalizedQuery = if (query.isNotBlank()) TextNormalizer.normalizeForSearch(query) else ""

        if (normalizedQuery.isNotBlank()) {
            val searchIdx = catalog.searchIndex
            return@withContext if (searchIdx.isNotEmpty()) {
                catalog.movies.filter { (searchIdx[it.id] ?: "").contains(normalizedQuery) }
            } else {
                withContext(Dispatchers.Default) {
                    catalog.movies.filter { TextNormalizer.normalizeForSearch("${it.name} ${it.genre.orEmpty()}").contains(normalizedQuery) }
                }
            }
        }

        when (category.kind) {
            MovieCategoryKind.All -> catalog.movies
            MovieCategoryKind.ContinueWatching -> {
                val resumableHistory = historyRepository.recent(providerId)
                    .filter { it.contentType == ContentType.Movie && shouldResumePosition(it.positionMs, it.durationMs) }
                resumableHistory.mapNotNull { hist ->
                    catalog.movieLookup[hist.contentId]?.copy(
                        resumePositionMs = hist.positionMs,
                        resumeDurationMs = hist.durationMs,
                    )
                }
            }
            MovieCategoryKind.Favorites -> {
                val favoriteIds = favoritesRepository.getFavorites(providerId)
                    .filter { it.contentType == ContentType.Movie }
                    .map { it.contentId }
                    .toSet()
                catalog.movies.filter { favoriteIds.contains(it.id) }.map { it.copy(isFavorite = true) }
            }
            MovieCategoryKind.History -> {
                val historyList = historyRepository.recent(providerId).filter { it.contentType == ContentType.Movie }
                historyList.mapNotNull { hist ->
                    catalog.movieLookup[hist.contentId]?.copy(
                        resumePositionMs = hist.positionMs,
                        resumeDurationMs = hist.durationMs,
                    )
                }
            }
            MovieCategoryKind.Provider -> {
                catalog.providerCategories[category.sourceCategoryId.orEmpty()] ?: emptyList()
            }
        }
    }

    suspend fun moviePage(
        providerId: ProviderId,
        category: MovieCategory,
        offset: Int,
        limit: Int,
        query: String = "",
    ): List<WatchioMovieItem> = withContext(ioDispatcher) {
        val provider = database.providerDao().findById(providerId.value) ?: return@withContext emptyList()
        val providerType = ProviderType.fromPersisted(provider.type)
        val normalizedQuery = TextNormalizer.normalizeForSearch(query)
        if (normalizedQuery.isNotBlank()) {
            return@withContext searchMovies(providerId, query, SEARCH_LIMIT)
        }

        when (category.kind) {
            MovieCategoryKind.All, MovieCategoryKind.Provider -> {
                when (providerType) {
                    ProviderType.Xtream -> {
                        val rows = if (category.kind == MovieCategoryKind.Provider) {
                            database.vodDao().getCategoryPage(providerId.value, category.sourceCategoryId.orEmpty(), limit, offset)
                        } else database.vodDao().getPage(providerId.value, limit, offset)
                        rows.map { it.toMovie(providerType) }
                    }
                    ProviderType.M3uUrl, ProviderType.M3uFile -> {
                        val rows = if (category.kind == MovieCategoryKind.Provider) {
                            database.m3uItemDao().getCategoryPageByType(providerId.value, ContentType.Movie.persisted, category.sourceCategoryId.orEmpty(), limit, offset)
                        } else database.m3uItemDao().getPageByType(providerId.value, ContentType.Movie.persisted, limit, offset)
                        rows.map { it.toMovie(providerType) }
                    }
                }
            }
            else -> targetedMovies(providerId, providerType, category)
        }
    }

    suspend fun searchMovies(
        providerId: ProviderId,
        query: String,
        limit: Int = SEARCH_LIMIT,
        includeFuzzy: Boolean = true,
    ): List<WatchioMovieItem> = withContext(ioDispatcher) {
        if (TextNormalizer.normalizeForSearch(query).isBlank()) return@withContext emptyList()
        val startedNs = System.nanoTime()
        val cacheWasWarm = catalogCache?.providerId == providerId
        val candidates = getOrLoadCatalog(providerId).movies
        val cacheReadyNs = System.nanoTime()
        val results = withContext(Dispatchers.Default) {
            val job = currentCoroutineContext()[Job]
            rankActiveProviderMovieSearchResults(candidates, providerId, query, limit, includeFuzzy) {
                job?.isActive != false
            }
        }
        if (BuildConfig.DEBUG) {
            val finishedNs = System.nanoTime()
            android.util.Log.d(
                SEARCH_TIMING_TAG,
                "phase=${if (includeFuzzy) "complete" else "strong"} cacheWarm=$cacheWasWarm candidateCount=${candidates.size} " +
                    "catalogueMs=${(cacheReadyNs - startedNs) / 1_000_000.0} " +
                    "rankingMs=${(finishedNs - cacheReadyNs) / 1_000_000.0} " +
                    "totalMs=${(finishedNs - startedNs) / 1_000_000.0} resultCount=${results.size}",
            )
        }
        results
    }

    fun requiresFuzzySearch(query: String): Boolean =
        com.iamskorpz.watchioiptv.data.library.normalizeSearchQuery(query).length >= 5

    private suspend fun targetedMovies(
        providerId: ProviderId,
        providerType: ProviderType,
        category: MovieCategory,
    ): List<WatchioMovieItem> {
        val histories = historyRepository.recent(providerId).filter { it.contentType == ContentType.Movie }
        val favoriteIds = if (category.kind == MovieCategoryKind.Favorites) {
            favoritesRepository.getFavorites(providerId).filter { it.contentType == ContentType.Movie }.map { it.contentId }
        } else emptyList()
        val selectedHistory = when (category.kind) {
            MovieCategoryKind.ContinueWatching -> histories.filter { shouldResumePosition(it.positionMs, it.durationMs) }
            MovieCategoryKind.History -> histories
            else -> emptyList()
        }
        val ids = if (category.kind == MovieCategoryKind.Favorites) favoriteIds else selectedHistory.map { it.contentId }
        if (ids.isEmpty()) return emptyList()
        val rows = ids.distinct().chunked(400).flatMap { chunk ->
            when (providerType) {
                ProviderType.Xtream -> database.vodDao().getByIds(providerId.value, chunk).map { it.toMovie(providerType) }
                ProviderType.M3uUrl, ProviderType.M3uFile -> database.m3uItemDao().getByIds(providerId.value, chunk).map { it.toMovie(providerType) }
            }
        }.associateBy { it.id }
        return if (category.kind == MovieCategoryKind.Favorites) {
            favoriteIds.mapNotNull { rows[it]?.copy(isFavorite = true) }
        } else selectedHistory.mapNotNull { history ->
            rows[history.contentId]?.copy(resumePositionMs = history.positionMs, resumeDurationMs = history.durationMs)
        }
    }

    suspend fun movie(providerId: ProviderId, movieId: String): WatchioMovieItem? {
        val provider = database.providerDao().findById(providerId.value) ?: return null
        val providerType = ProviderType.fromPersisted(provider.type)
        val base = when (providerType) {
            ProviderType.Xtream -> database.vodDao().find(providerId.value, movieId)?.toMovie(providerType)
            ProviderType.M3uUrl, ProviderType.M3uFile -> database.m3uItemDao().find(providerId.value, movieId)?.toMovie(providerType)
        } ?: return null
        val fav = favoritesRepository.isFavorite(providerId, ContentType.Movie, movieId)
        val hist = historyRepository.find(providerId, ContentType.Movie, movieId)
        return base.copy(
            isFavorite = fav,
            resumePositionMs = hist?.positionMs,
            resumeDurationMs = hist?.durationMs,
        )
    }

    private val detailRequests = DetailRequests<MovieDetails>()

    suspend fun details(movie: WatchioMovieItem): MovieDetails =
        detailRequests.load(movie.providerId, movie.id) { readDetails(movie) }

    private suspend fun readDetails(movie: WatchioMovieItem): MovieDetails = withContext(ioDispatcher) {
        val cached = database.movieDetailDao().findDetail(movie.providerId.value, movie.id)
        val freshEnough = cached != null && clock.nowEpochMs() - cached.updatedAtEpochMs < DETAIL_CACHE_MS
        val detail = if (freshEnough) cached else loadXtreamDetail(movie) ?: cached
        val providerTrailer = detail?.youtubeTrailer ?: movie.trailerKey
        val trailer = providerTrailer?.takeIf { it.isNotBlank() } ?: detail?.tmdbId?.let { tmdbTrailer(it) }
        MovieDetails(
            movie = movie,
            title = detail?.title ?: movie.name,
            posterUrl = detail?.posterUrl ?: movie.posterUrl,
            backdropUrl = detail?.backdropUrl,
            plot = detail?.plot,
            cast = detail?.cast,
            director = detail?.director,
            genre = detail?.genre ?: movie.genre,
            releaseDate = detail?.releaseDate,
            rating = detail?.rating ?: movie.rating,
            runtime = detail?.runtime,
            trailerKey = trailer,
            tmdbId = detail?.tmdbId,
        )
    }

    suspend fun playback(movie: WatchioMovieItem, resume: Boolean): MoviePlaybackRequest {
        val url = when (movie.providerType) {
            ProviderType.Xtream -> playbackUrlResolver.resolve(
                PlaybackUrlRequest(movie.providerId, ContentType.Movie, movie.id, movie.containerExtension?.let { ".$it" }),
            )
            ProviderType.M3uUrl, ProviderType.M3uFile -> movie.directUrl ?: throw IllegalStateException("Movie URL unavailable.")
        }
        val start = if (resume && shouldResume(movie.resumePositionMs, movie.resumeDurationMs)) clampedResumePosition(movie.resumePositionMs, movie.resumeDurationMs) else 0L
        return MoviePlaybackRequest(movie, url, movie.headers, start)
    }

    fun shouldResume(positionMs: Long?, durationMs: Long?): Boolean {
        return shouldResumePosition(positionMs, durationMs)
    }

    fun isCompleted(positionMs: Long?, durationMs: Long?): Boolean {
        return isCompletedPosition(positionMs, durationMs)
    }

    private suspend fun loadXtreamDetail(movie: WatchioMovieItem): MovieDetailEntity? {
        if (movie.providerType != ProviderType.Xtream) return null
        val provider = database.providerDao().findById(movie.providerId.value) ?: return null
        val credentials = credentialStore.getXtreamCredentials(movie.providerId.value) ?: return null
        val base = provider.serverUrl ?: return null
        return runCatching {
            val dto = retrofitFactory(base).create(XtreamApi::class.java)
                .vodInfo(credentials.username, credentials.password, vodId = movie.id)
                .info ?: return null
            dto.toEntity(movie)
        }.onFailure { if (it is CancellationException) throw it }.getOrNull()?.let { detail ->
            val current = database.providerDao().findById(movie.providerId.value)
            if (current?.serverUrl != base || current.type != provider.type ||
                credentialStore.getXtreamCredentials(movie.providerId.value) != credentials
            ) return null
            database.movieDetailDao().upsertDetail(detail)
            detail
        }
    }

    private suspend fun tmdbTrailer(tmdbId: Int): String? {
        val now = clock.nowEpochMs()
        val cached = database.movieDetailDao().findTrailer(tmdbId.toString(), "movie")
        if (cached != null && now - cached.cachedAtEpochMs < TRAILER_CACHE_MS) return cached.trailerKey
        val apiKey = BuildConfig.TMDB_API_KEY.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            val videos = tmdbRetrofitFactory(TMDB_BASE).create(TmdbApi::class.java).movieVideos(tmdbId, apiKey).results
            videos.firstOrNull { it.site == "YouTube" && it.type == "Trailer" && it.official == true }
                ?: videos.firstOrNull { it.site == "YouTube" && it.type == "Trailer" }
                ?: videos.firstOrNull { it.site == "YouTube" }
        }.onFailure { if (it is CancellationException) throw it }.getOrNull()?.key?.also { key ->
            database.movieDetailDao().upsertTrailer(TmdbTrailerCacheEntity(tmdbId.toString(), "movie", key, now))
        }
    }

    private fun CategoryEntity.toMovieCategory() = MovieCategory(categoryId, name, MovieCategoryKind.Provider, categoryId)

    private fun VodStreamEntity.toMovie(providerType: ProviderType) = WatchioMovieItem(
        providerId = ProviderId(providerId),
        providerType = providerType,
        id = streamId,
        name = MediaTitleNormalizer.cleanTitle(name).displayTitle,
        posterUrl = posterUrl,
        categoryId = categoryId,
        rating = rating,
        genre = genre,
        containerExtension = containerExtension,
        trailerKey = trailer,
        serverOrder = serverOrder,
        directUrl = null,
        headers = emptyMap(),
        isFavorite = false,
        resumePositionMs = null,
        resumeDurationMs = null,
        normalizedSearchText = "",
        formattedRating = com.iamskorpz.watchioiptv.feature.movies.formatRating(rating),
    )

    private fun M3uItemEntity.toMovie(providerType: ProviderType) = WatchioMovieItem(
        providerId = ProviderId(providerId),
        providerType = providerType,
        id = itemId,
        name = MediaTitleNormalizer.cleanTitle(name).displayTitle,
        posterUrl = tvgLogo,
        categoryId = categoryId,
        rating = null,
        genre = null,
        containerExtension = directUrl.substringAfterLast('.', "").substringBefore('?').takeIf { it.isNotBlank() },
        trailerKey = null,
        serverOrder = playlistOrder,
        directUrl = directUrl,
        headers = buildMap {
            userAgent?.takeIf { it.isNotBlank() }?.let { put("User-Agent", it) }
            referrer?.takeIf { it.isNotBlank() }?.let { put("Referer", it) }
        },
        isFavorite = false,
        resumePositionMs = null,
        resumeDurationMs = null,
        normalizedSearchText = "",
        formattedRating = null,
    )

    private fun cleanM3uMovieTitle(raw: String): String = MediaTitleNormalizer.cleanTitle(raw).displayTitle

    private fun XtreamVodInfoDto.toEntity(movie: WatchioMovieItem): MovieDetailEntity = MovieDetailEntity(
        providerId = movie.providerId.value,
        movieId = movie.id,
        title = name ?: movie.name,
        posterUrl = movieImage ?: coverBig ?: cover ?: movie.posterUrl,
        backdropUrl = backdropPath.firstOrNull(),
        plot = plot,
        cast = cast,
        director = director,
        genre = genre ?: movie.genre,
        releaseDate = releaseDate,
        rating = rating ?: movie.rating,
        runtime = duration,
        youtubeTrailer = youtubeTrailer ?: movie.trailerKey,
        tmdbId = tmdbId,
        containerExtension = containerExtension ?: movie.containerExtension,
        updatedAtEpochMs = clock.nowEpochMs(),
    )

    private sealed interface MovieRow {
        data class Xtream(val entity: VodStreamEntity) : MovieRow
        data class M3u(val entity: M3uItemEntity) : MovieRow
    }

    @Serializable
    private data class TmdbVideosDto(val results: List<TmdbVideoDto> = emptyList())

    @Serializable
    private data class TmdbVideoDto(
        val key: String? = null,
        val site: String? = null,
        val type: String? = null,
        val official: Boolean? = null,
    )

    private interface TmdbApi {
        @GET("movie/{tmdbId}/videos")
        suspend fun movieVideos(@Path("tmdbId") tmdbId: Int, @Query("api_key") apiKey: String): TmdbVideosDto
    }

    companion object {
        const val PAGE_SIZE = 150
        private const val SEARCH_LIMIT = 500
        const val RESUME_MIN_MS = 30_000L
        const val RESUME_REMAINING_MIN_MS = 60_000L
        const val COMPLETE_REMAINING_MS = 120_000L
        const val COMPLETE_FRACTION = 0.90f
        private const val DETAIL_CACHE_MS = 24 * 60 * 60 * 1000L
        private const val TRAILER_CACHE_MS = 30L * 24L * 60L * 60L * 1000L
        private const val TMDB_BASE = "https://api.themoviedb.org/3/"
        private const val SEARCH_TIMING_TAG = "WatchioMovieSearch"

        fun isCompletedPosition(positionMs: Long?, durationMs: Long?): Boolean {
            val position = positionMs ?: return false
            val duration = durationMs ?: return false
            if (duration <= 0L || position < 0L) return false
            if (position >= duration) return true
            val fraction = position.toFloat() / duration.toFloat()
            val remaining = duration - position
            return fraction >= COMPLETE_FRACTION || remaining <= COMPLETE_REMAINING_MS
        }

        fun shouldResumePosition(positionMs: Long?, durationMs: Long?): Boolean {
            val position = positionMs ?: return false
            if (position < RESUME_MIN_MS) return false
            val duration = durationMs
            if (duration == null || duration <= 0L) return true
            if (position >= duration) return false
            if (isCompletedPosition(position, duration)) return false
            val remaining = duration - position
            return remaining > RESUME_REMAINING_MIN_MS
        }

        fun clampedResumePosition(positionMs: Long?, durationMs: Long?): Long {
            val position = positionMs ?: return 0L
            if (position < RESUME_MIN_MS) return 0L
            val duration = durationMs
            if (duration != null && duration > 0L) {
                if (position >= duration || isCompletedPosition(position, duration)) return 0L
                if (duration - position <= RESUME_REMAINING_MIN_MS) return 0L
                return position.coerceIn(0L, duration)
            }
            return position.coerceAtLeast(0L)
        }
    }
}

internal fun prepareMovieSearchSnapshot(items: List<WatchioMovieItem>): List<WatchioMovieItem> = items.map { item ->
    val prepared = prepareSearchText(item.name)
    item.copy(normalizedSearchText = prepared.normalized, normalizedSearchWords = prepared.words)
}

internal fun rankMovieSearchResults(
    items: List<WatchioMovieItem>,
    query: String,
    limit: Int,
    includeFuzzy: Boolean = true,
    activeProviderId: ProviderId? = null,
    keepRunning: () -> Boolean = { true },
): List<WatchioMovieItem> {
    val preparedQuery = prepareSearchText(query)
    val ranked = ArrayList<Triple<WatchioMovieItem, com.iamskorpz.watchioiptv.data.library.SearchRank, Int>>()
    items.forEachIndexed { index, item ->
        if (index and 127 == 0 && !keepRunning()) throw CancellationException("Movie search superseded")
        if (activeProviderId == null || item.providerId == activeProviderId) {
            val prepared = if (item.normalizedSearchText.isNotBlank()) null else prepareSearchText(item.name)
            val normalized = prepared?.normalized ?: item.normalizedSearchText
            val words = prepared?.words ?: item.normalizedSearchWords
            rankPreparedSearchText(normalized, words, null, preparedQuery, includeFuzzy)?.let { rank ->
                ranked += Triple(item, rank, index)
            }
        }
    }
    return ranked
        .sortedWith(compareBy<Triple<WatchioMovieItem, com.iamskorpz.watchioiptv.data.library.SearchRank, Int>> { it.second.type.rank }
            .thenBy { it.second.distance }
            .thenBy { it.third })
        .map { it.first }
        .distinctBy { it.providerId to it.id }
        .take(limit)
}

internal fun rankActiveProviderMovieSearchResults(
    items: List<WatchioMovieItem>,
    activeProviderId: ProviderId,
    query: String,
    limit: Int,
    includeFuzzy: Boolean = true,
    keepRunning: () -> Boolean = { true },
): List<WatchioMovieItem> = rankMovieSearchResults(
    items = items,
    query = query,
    limit = limit,
    includeFuzzy = includeFuzzy,
    activeProviderId = activeProviderId,
    keepRunning = keepRunning,
)
