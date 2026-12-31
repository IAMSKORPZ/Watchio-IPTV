package com.iamskorpz.watchioiptv.data.library

import android.content.Context
import com.iamskorpz.watchioiptv.core.database.CatalogSearchRow
import com.iamskorpz.watchioiptv.core.database.WatchioDatabase
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.core.util.MediaTitleNormalizer
import com.iamskorpz.watchioiptv.core.util.TextNormalizer
import com.iamskorpz.watchioiptv.domain.model.ContentType
import com.iamskorpz.watchioiptv.domain.model.ProviderType
import com.iamskorpz.watchioiptv.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.system.measureNanoTime

enum class SearchScope { Global, Live, Movies, Series }

data class SearchPhaseResult(
    val results: SearchResults,
    val cacheWarm: Boolean,
    val candidateCount: Int,
    val preparationMs: Double,
    val rankingMs: Double,
    val catalogueRevision: Long? = null,
)

private val ukRegion = Regex("""(?i)(?<![\p{L}\p{N}])(?:UK|U\.K\.|GB|GBR|United Kingdom|Great Britain|🇬🇧)(?![\p{L}\p{N}])""")

internal fun ukFirst(rows: List<WatchioSearchResult>, categories: Set<String>): List<WatchioSearchResult> {
    val (uk, other) = rows.partition {
        it.subtitle in categories || ukRegion.containsMatchIn(it.title) || ukRegion.containsMatchIn(it.subtitle.orEmpty())
    }
    return uk + other
}

private data class IndexedSearchResult(
    val result: WatchioSearchResult,
    val title: PreparedSearchText,
    val subtitle: PreparedSearchText?,
    val sourceOrder: Int,
)

private data class ProviderSearchSnapshot(
    val providerId: ProviderId,
    val live: List<IndexedSearchResult>,
    val movies: List<IndexedSearchResult>,
    val series: List<IndexedSearchResult>,
) {
    fun items(scope: SearchScope): List<IndexedSearchResult> = when (scope) {
        SearchScope.Live -> live
        SearchScope.Movies -> movies
        SearchScope.Series -> series
        SearchScope.Global -> live + movies + series
    }
}

class SearchRepository(
    private val database: WatchioDatabase,
    private val settingsRepository: SettingsRepository,
    private val historyStore: SearchHistoryStore = EmptySearchHistoryStore,
    indexContext: Context? = null,
    private val mode: SearchBackendMode = SearchBackendMode.Legacy,
    private val generation: SearchCatalogGeneration = SearchCatalogGeneration(),
    private val eligible: ((ProviderId, ContentType, String) -> Boolean)? = null,
) {
    @Volatile private var snapshot: Pair<Long, ProviderSearchSnapshot>? = null
    private val index = indexContext?.let(::SearchIndex)
    val catalogueChanges = generation.changes
    fun isCatalogueCurrent(revision: Long) = generation.isCurrent(revision)
    suspend fun awaitCatalogueRevision() = generation.idleRevision()
    private val snapshotMutex = Mutex()
    @Volatile private var regions: Triple<ProviderId, Long, Set<String>>? = null

    private suspend fun liveOrder(id: ProviderId, revision: Long, rows: List<WatchioSearchResult>): List<WatchioSearchResult> {
        if (rows.size < 2) return rows
        val ids = regions?.takeIf { it.first == id && it.second == revision }?.third
            ?: database.categoryDao().getByType(id.value, ContentType.Live.persisted)
                .filter { ukRegion.containsMatchIn(it.name) }.map { it.categoryId }.toSet()
                .also { regions = Triple(id, revision, it) }
        return ukFirst(rows, ids)
    }

    val activeProviderId: Flow<ProviderId?> = settingsRepository.selectedProviderId
    suspend fun selectedProviderId(): ProviderId? = settingsRepository.selectedProviderId.first()

    internal suspend fun removeExperimentalIndex(providerId: ProviderId) {
        index?.removeIfOwned(providerId)
    }

    fun invalidate(providerId: ProviderId? = null) {
        clearSnapshot(providerId)
        generation.invalidate()
    }

    internal fun clearSnapshot(providerId: ProviderId?) {
        val current = snapshot
        if (providerId == null || current?.second?.providerId == providerId) snapshot = null
    }

    suspend fun warm(providerId: ProviderId): SearchPhaseResult = searchPhase(
        providerId = providerId,
        query = "",
        scope = SearchScope.Global,
        includeFuzzy = false,
        limitPerType = 0,
    ).also { logPerformance("warm", SearchScope.Global, it) }

    suspend fun recentQueries(providerId: ProviderId): List<String> = withContext(Dispatchers.IO) { historyStore.get(providerId) }

    suspend fun recordQuery(providerId: ProviderId, query: String) = withContext(Dispatchers.IO) {
        val display = query.trim().replace(Regex("\\s+"), " ")
        val normalized = normalizeSearchQuery(display)
        if (normalized.isBlank()) return@withContext
        val updated = listOf(display) + historyStore.get(providerId).filter { normalizeSearchQuery(it) != normalized }
        historyStore.put(providerId, updated.take(MAX_RECENTS))
    }

    suspend fun removeRecent(providerId: ProviderId, query: String) = withContext(Dispatchers.IO) {
        val normalized = normalizeSearchQuery(query)
        historyStore.put(providerId, historyStore.get(providerId).filter { normalizeSearchQuery(it) != normalized })
    }

    suspend fun clearRecents(providerId: ProviderId) = withContext(Dispatchers.IO) { historyStore.put(providerId, emptyList()) }

    suspend fun search(query: String, scope: SearchScope, limitPerType: Int = 40): SearchResults {
        val providerId = selectedProviderId() ?: return SearchResults()
        return search(providerId, query, scope, limitPerType)
    }

    suspend fun search(providerId: ProviderId, query: String, scope: SearchScope, limitPerType: Int = 40): SearchResults =
        searchPhase(providerId, query, scope, includeFuzzy = true, limitPerType = limitPerType).results

    suspend fun searchPhase(
        providerId: ProviderId,
        query: String,
        scope: SearchScope,
        includeFuzzy: Boolean,
        limitPerType: Int = 500,
        fuzzyOnly: Boolean = false,
    ): SearchPhaseResult {
        return generation.readCurrent { revision ->
            searchAtRevision(providerId, query, scope, includeFuzzy, limitPerType, fuzzyOnly, revision)
        }
    }

    private suspend fun searchAtRevision(
        providerId: ProviderId,
        query: String,
        scope: SearchScope,
        includeFuzzy: Boolean,
        limitPerType: Int,
        fuzzyOnly: Boolean,
        revision: Long,
    ): SearchPhaseResult {
        val indexed = if (mode != SearchBackendMode.Legacy && index != null) {
            try {
                searchIndexed(providerId, query, scope, includeFuzzy, fuzzyOnly, limitPerType, revision)
            } catch (_: SearchIndexUnavailable) {
                null
            }
        } else null
        val result = if (mode == SearchBackendMode.Indexed && indexed != null) indexed.phase
            else searchLegacy(providerId, query, scope, includeFuzzy, limitPerType, fuzzyOnly, revision)
        if (!generation.isCurrent(revision)) throw CatalogueChanged()
        if (mode == SearchBackendMode.Shadow && indexed != null) {
            val sameOrder = result.results == indexed.phase.results
            android.util.Log.d("WatchioSearchShadow", "matched=$sameOrder candidates=${indexed.phase.candidateCount}")
        }
        return result.copy(catalogueRevision = revision)
    }

    private suspend fun searchLegacy(
        providerId: ProviderId,
        query: String,
        scope: SearchScope,
        includeFuzzy: Boolean,
        limitPerType: Int,
        fuzzyOnly: Boolean,
        revision: Long,
    ): SearchPhaseResult = withContext(Dispatchers.Default) {
        val wasWarm = snapshot?.let { it.first == revision && it.second.providerId == providerId } == true
        lateinit var catalog: ProviderSearchSnapshot
        val preparationNs = measureNanoTime { catalog = getOrLoadSnapshot(providerId, revision) }
        val candidates = catalog.items(scope)
        val normalized = prepareSearchText(query)
        if (normalized.normalized.isBlank() || limitPerType == 0) {
            return@withContext SearchPhaseResult(
                results = SearchResults(),
                cacheWarm = wasWarm,
                candidateCount = candidates.size,
                preparationMs = preparationNs / 1_000_000.0,
                rankingMs = 0.0,
            )
        }
        lateinit var results: SearchResults
        val rankingNs = measureNanoTime {
            val ranked = rank(candidates, normalized, includeFuzzy, fuzzyOnly)
            results = SearchResults(
                live = liveOrder(providerId, revision, ranked.filter { it.result.contentType == ContentType.Live }.map(::displayResult)).take(limitPerType),
                movies = ranked.filter { it.result.contentType == ContentType.Movie }.take(limitPerType).map(::displayResult),
                series = ranked.filter { it.result.contentType == ContentType.Series }.take(limitPerType).map(::displayResult),
            )
        }
        SearchPhaseResult(
            results = results,
            cacheWarm = wasWarm,
            candidateCount = candidates.size,
            preparationMs = preparationNs / 1_000_000.0,
            rankingMs = rankingNs / 1_000_000.0,
        )
    }

    suspend fun searchProgressively(
        providerId: ProviderId,
        query: String,
        scope: SearchScope,
        limitPerType: Int = 500,
        onStrong: suspend (SearchPhaseResult) -> Unit,
    ): SearchPhaseResult = generation.readCurrent { revision ->
        val strong = searchAtRevision(providerId, query, scope, false, limitPerType, false, revision)
        logPerformance("strong", scope, strong)
        onStrong(strong)
        // StateFlow conflates back-to-back values. Leave one TV/phone frame so
        // Compose can draw strong matches before fuzzy completion replaces it.
        delay(PROGRESSIVE_FRAME_MS)
        val fuzzy = searchAtRevision(
            providerId = providerId,
            query = query,
            scope = scope,
            includeFuzzy = true,
            limitPerType = limitPerType,
            fuzzyOnly = true,
            revision = revision,
        )
        logPerformance("fuzzy", scope, fuzzy)
        fuzzy.copy(
            results = SearchResults(
                live = liveOrder(providerId, revision, (strong.results.live + fuzzy.results.live).distinctBy(WatchioSearchResult::contentId)).take(limitPerType),
                movies = (strong.results.movies + fuzzy.results.movies).distinctBy(WatchioSearchResult::contentId).take(limitPerType),
                series = (strong.results.series + fuzzy.results.series).distinctBy(WatchioSearchResult::contentId).take(limitPerType),
            ),
            cacheWarm = strong.cacheWarm,
            candidateCount = strong.candidateCount,
            preparationMs = strong.preparationMs + fuzzy.preparationMs,
            rankingMs = strong.rankingMs + fuzzy.rankingMs,
        )
    }

    private suspend fun getOrLoadSnapshot(providerId: ProviderId, revision: Long): ProviderSearchSnapshot {
        snapshot?.takeIf { it.first == revision && it.second.providerId == providerId }?.second?.let { return it }
        return snapshotMutex.withLock {
            snapshot?.takeIf { it.first == revision && it.second.providerId == providerId }?.second?.let { return@withLock it }
            val provider = database.providerDao().findById(providerId.value)
                ?: return@withLock ProviderSearchSnapshot(providerId, emptyList(), emptyList(), emptyList()).also { snapshot = revision to it }
            val providerType = ProviderType.fromPersisted(provider.type)
            val built = coroutineScope {
                val liveRows = async(Dispatchers.IO) { rows(providerId, providerType, ContentType.Live) }
                val movieRows = async(Dispatchers.IO) { rows(providerId, providerType, ContentType.Movie) }
                val seriesRows = async(Dispatchers.IO) { rows(providerId, providerType, ContentType.Series) }
                ProviderSearchSnapshot(
                    providerId = providerId,
                    live = prepare(providerId, ContentType.Live, liveRows.await(), providerType),
                    movies = prepare(providerId, ContentType.Movie, movieRows.await(), providerType),
                    series = prepare(providerId, ContentType.Series, seriesRows.await(), providerType),
                )
            }
            if (!generation.isCurrent(revision)) throw CatalogueChanged()
            snapshot = revision to built
            built
        }
    }

    private suspend fun rows(providerId: ProviderId, providerType: ProviderType, type: ContentType): List<CatalogSearchRow> =
        when (providerType) {
            ProviderType.Xtream -> when (type) {
                ContentType.Live -> database.liveStreamDao().getSearchRows(providerId.value)
                ContentType.Movie -> database.vodDao().getSearchRows(providerId.value)
                ContentType.Series -> database.seriesDao().getSearchRows(providerId.value)
                else -> emptyList()
            }
            ProviderType.M3uUrl, ProviderType.M3uFile -> database.m3uItemDao().getSearchRowsByType(providerId.value, type.persisted)
        }

    private suspend fun prepare(
        providerId: ProviderId,
        contentType: ContentType,
        rows: List<CatalogSearchRow>,
        providerType: ProviderType,
    ): List<IndexedSearchResult> {
        val sourceRows = if (contentType == ContentType.Series && providerType != ProviderType.Xtream) {
            rows.groupBy { row -> m3uSeriesTitle(row) }.values.mapNotNull { group -> group.minByOrNull(CatalogSearchRow::sourceOrder) }
        } else rows
        return sourceRows.mapIndexed { index, row ->
            if (index and 127 == 0) currentCoroutineContext().ensureActive()
            prepareRow(providerId, contentType, row, providerType)
        }
    }

    private fun prepareRow(
        providerId: ProviderId,
        contentType: ContentType,
        row: CatalogSearchRow,
        providerType: ProviderType,
    ): IndexedSearchResult {
        val rawTitle = if (contentType == ContentType.Series && providerType != ProviderType.Xtream) m3uSeriesTitle(row) else row.title
        val preparedTitle = if (
            contentType != ContentType.Live &&
            !(contentType == ContentType.Series && providerType != ProviderType.Xtream) &&
            row.normalizedTitle.isNotBlank()
        ) {
            PreparedSearchText(row.normalizedTitle, row.normalizedTitle.split(' ').filter(String::isNotBlank))
        } else {
            prepareSearchText(rawTitle)
        }
        val id = if (contentType == ContentType.Series && providerType != ProviderType.Xtream) {
            TextNormalizer.normalizeForSearch(rawTitle).replace(' ', '-').ifBlank { row.contentId }
        } else row.contentId
        val result = WatchioSearchResult(
            providerId = providerId,
            contentType = contentType,
            contentId = id,
            title = rawTitle,
            subtitle = row.subtitle,
            imageUrl = row.imageUrl,
            year = null,
            rating = row.rating,
        )
        return IndexedSearchResult(
            result = result,
            title = preparedTitle,
            subtitle = row.subtitle?.takeIf(String::isNotBlank)?.let(::prepareSearchText),
            sourceOrder = row.sourceOrder,
        )

    }

    internal data class Cursor(
        val provider: ProviderId,
        val revision: Long,
        val query: String,
        val scope: SearchScope,
        val groups: Map<ContentType, Group>,
    ) {
        data class Group(val after: SearchOrder, val emitted: Set<String>)
    }

    internal data class IndexedPage(val phase: SearchPhaseResult, val next: Cursor?)

    /** The existing screen consumes the first window; additional pages are opt-in callers only. */
    internal suspend fun indexedPage(
        providerId: ProviderId,
        query: String,
        scope: SearchScope,
        limit: Int,
        cursor: Cursor? = null,
    ): IndexedPage = searchIndexed(providerId, query, scope, true, false, limit, generation.idleRevision(), cursor)

    private suspend fun searchIndexed(
        providerId: ProviderId,
        query: String,
        scope: SearchScope,
        includeFuzzy: Boolean,
        fuzzyOnly: Boolean,
        limit: Int,
        revision: Long,
        cursor: Cursor? = null,
    ): IndexedPage {
        val store = checkNotNull(index)
        val prepared = prepareSearchText(query)
        require(cursor == null || (
            cursor.provider == providerId && cursor.query == prepared.normalized &&
                cursor.scope == scope && cursor.revision == revision
        )) { "Search continuation no longer matches the catalogue" }
        val provider = database.providerDao().findById(providerId.value)
        if (provider == null) {
            store.removeIfOwned(providerId)
            return IndexedPage(SearchPhaseResult(SearchResults(), false, 0, 0.0, 0.0), null)
        }
        val providerType = ProviderType.fromPersisted(provider.type)
        val start = System.nanoTime()
        fun indexEntry(type: ContentType, row: CatalogSearchRow): SearchIndexEntry {
            val entry = prepareRow(providerId, type, row, providerType)
            return SearchIndexEntry(
                key = if (type == ContentType.Series && providerType != ProviderType.Xtream) entry.result.title else row.contentId,
                sourceId = row.contentId,
                contentId = entry.result.contentId,
                title = entry.title.normalized,
                subtitle = entry.subtitle?.normalized,
                sourceOrder = row.sourceOrder,
                originalTitle = row.title,
            )
        }
        return store.use(
            providerId, revision, { generation.isCurrent(revision) },
            delta = { previous ->
                generation.completeChange(previous, revision)?.takeIf { providerType == ProviderType.Xtream }
            },
            load = { type, after, size ->
                indexedRows(providerId, providerType, type, after, size).map { indexEntry(type, it) }
            },
            loadChanged = { delta ->
                indexedRowsById(providerId, providerType, delta.type, delta.ids.toList()).map { indexEntry(delta.type, it) }
            },
        ) { db ->
            val buildMs = (System.nanoTime() - start) / 1_000_000.0
            if (limit <= 0 || prepared.normalized.isBlank()) {
                return@use IndexedPage(SearchPhaseResult(SearchResults(), false, 0, buildMs, 0.0), null)
            }
            val rankingStart = System.nanoTime()
            val grouped = mutableMapOf<ContentType, List<WatchioSearchResult>>()
            val continuation = mutableMapOf<ContentType, Cursor.Group>()
            var candidates = 0
            val types = when (scope) {
                SearchScope.Global -> searchableTypes
                SearchScope.Live -> listOf(ContentType.Live)
                SearchScope.Movies -> listOf(ContentType.Movie)
                SearchScope.Series -> listOf(ContentType.Series)
            }
            for (type in types) {
                val previous = cursor?.groups?.get(type)
                if (cursor != null && previous == null) continue
                val emitted = previous?.emitted.orEmpty()
                val size = limit.coerceAtMost((500 - emitted.size).coerceAtLeast(0))
                if (size == 0) continue
                val (hits, examined) = store.ranked(
                    db, type, prepared, includeFuzzy, fuzzyOnly, size, previous?.after, emitted,
                    eligible?.let { policy -> { id -> policy(providerId, type, id) } },
                )
                candidates += examined
                val page = hits.take(size)
                val sourceRows = page.map(SearchIndexHit::sourceId).chunked(250).flatMap { ids ->
                    indexedRowsById(providerId, providerType, type, ids)
                }.associateBy(CatalogSearchRow::contentId)
                grouped[type] = page.mapNotNull { hit ->
                    sourceRows[hit.sourceId]?.let { displayResult(prepareRow(providerId, type, it, providerType)) }
                }
                if (hits.size > size && emitted.size + page.size < 500) {
                    continuation[type] = Cursor.Group(page.last().order, emitted + page.map(SearchIndexHit::contentId))
                }
            }
            if (!generation.isCurrent(revision)) throw CatalogueChanged()
            val results = SearchResults(
                live = liveOrder(providerId, revision, grouped[ContentType.Live].orEmpty()),
                movies = grouped[ContentType.Movie].orEmpty(),
                series = grouped[ContentType.Series].orEmpty(),
            )
            IndexedPage(
                SearchPhaseResult(results, false, candidates, buildMs, (System.nanoTime() - rankingStart) / 1_000_000.0),
                continuation.takeIf { it.isNotEmpty() }?.let { Cursor(providerId, revision, prepared.normalized, scope, it) },
            )
        }
    }

    private suspend fun indexedRows(
        providerId: ProviderId, providerType: ProviderType, type: ContentType, after: SearchIndexEntry?, size: Int,
    ): List<CatalogSearchRow> {
        val id = providerId.value
        val order = after?.sourceOrder ?: Int.MIN_VALUE
        val name = after?.originalTitle.orEmpty()
        val sourceId = after?.sourceId.orEmpty()
        if (providerType != ProviderType.Xtream) return database.m3uItemDao().getSearchRowsByTypePage(id, type.persisted, size, order, name, sourceId)
        return when (type) {
            ContentType.Live -> database.liveStreamDao().getSearchRowsPage(id, size, order, name, sourceId)
            ContentType.Movie -> database.vodDao().getSearchRowsPage(id, size, order, name, sourceId)
            ContentType.Series -> database.seriesDao().getSearchRowsPage(id, size, order, name, sourceId)
            else -> emptyList()
        }
    }

    private suspend fun indexedRowsById(
        providerId: ProviderId, providerType: ProviderType, type: ContentType, ids: List<String>,
    ): List<CatalogSearchRow> {
        val id = providerId.value
        if (providerType != ProviderType.Xtream) return database.m3uItemDao().getSearchRowsByTypeAndIds(id, type.persisted, ids)
        return when (type) {
            ContentType.Live -> database.liveStreamDao().getSearchRowsByIds(id, ids)
            ContentType.Movie -> database.vodDao().getSearchRowsByIds(id, ids)
            ContentType.Series -> database.seriesDao().getSearchRowsByIds(id, ids)
            else -> emptyList()
        }
    }

    private suspend fun rank(
        candidates: List<IndexedSearchResult>,
        query: PreparedSearchText,
        includeFuzzy: Boolean,
        fuzzyOnly: Boolean,
    ): List<IndexedSearchResult> {
        val matched = ArrayList<Pair<IndexedSearchResult, SearchRank>>()
        candidates.forEachIndexed { index, item ->
            if (index and 127 == 0) currentCoroutineContext().ensureActive()
            if (eligible?.invoke(item.result.providerId, item.result.contentType, item.result.contentId) == false) return@forEachIndexed
            rankPreparedSearchText(item.title, item.subtitle, query, includeFuzzy)?.let { rank ->
                if (!fuzzyOnly || rank.type == SearchMatchType.Fuzzy) matched += item to rank
            }
        }
        return matched
            .sortedWith(compareBy<Pair<IndexedSearchResult, SearchRank>> { it.second.type.rank }
                .thenBy { it.second.distance }
                .thenBy { it.first.sourceOrder })
            .map { it.first }
            .distinctBy { Triple(it.result.providerId, it.result.contentType, it.result.contentId) }
    }

    private fun displayResult(item: IndexedSearchResult): WatchioSearchResult {
        if (item.result.contentType == ContentType.Live) return item.result
        val clean = MediaTitleNormalizer.cleanTitle(item.result.title)
        return item.result.copy(title = clean.displayTitle, year = clean.detectedYear)
    }

    private fun m3uSeriesTitle(row: CatalogSearchRow): String =
        row.seriesName?.takeIf(String::isNotBlank)
            ?: row.title.substringBefore(" S").substringBefore(" Season").trim()

    private fun logPerformance(stage: String, scope: SearchScope, result: SearchPhaseResult) {
        if (!com.iamskorpz.watchioiptv.BuildConfig.DEBUG) return
        android.util.Log.d(
            "WatchioSearchPerf",
            "stage=$stage scope=${scope.name} warm=${result.cacheWarm} candidates=${result.candidateCount} " +
                "prepareMs=${"%.1f".format(java.util.Locale.ROOT, result.preparationMs)} " +
                "rankMs=${"%.1f".format(java.util.Locale.ROOT, result.rankingMs)} " +
                "results=${result.results.live.size + result.results.movies.size + result.results.series.size}",
        )
    }

    private companion object {
        const val MAX_RECENTS = 10
        const val PROGRESSIVE_FRAME_MS = 120L
    }
}
