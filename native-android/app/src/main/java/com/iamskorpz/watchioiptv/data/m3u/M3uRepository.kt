package com.iamskorpz.watchioiptv.data.m3u

import androidx.room.withTransaction
import com.iamskorpz.watchioiptv.core.database.CategoryEntity
import com.iamskorpz.watchioiptv.core.database.EpgSourceEntity
import com.iamskorpz.watchioiptv.core.database.M3uImportItemEntity
import com.iamskorpz.watchioiptv.core.database.ProviderEntity
import com.iamskorpz.watchioiptv.core.database.WatchioDatabase
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.core.network.awaitProviderResponse
import com.iamskorpz.watchioiptv.core.network.withProviderCancellation
import com.iamskorpz.watchioiptv.core.security.SensitiveUrlMasker
import com.iamskorpz.watchioiptv.core.util.TextNormalizer
import com.iamskorpz.watchioiptv.core.util.WatchioClock
import com.iamskorpz.watchioiptv.data.epg.EpgSourceType
import com.iamskorpz.watchioiptv.data.library.SearchCatalogGeneration
import com.iamskorpz.watchioiptv.data.refresh.CatalogRefreshCoordinator
import com.iamskorpz.watchioiptv.data.refresh.EmptyCatalogResponseException
import com.iamskorpz.watchioiptv.domain.model.ContentType
import com.iamskorpz.watchioiptv.domain.model.ProviderType
import com.iamskorpz.watchioiptv.domain.repository.SettingsRepository
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

class M3uRepository(
    private val database: WatchioDatabase,
    private val okHttpClient: OkHttpClient,
    private val settingsRepository: SettingsRepository,
    private val clock: WatchioClock,
    private val openLocalInputStream: suspend (String) -> InputStream?,
    private val parser: M3uParser = M3uParser(),
    private val batchSize: Int = 1_000,
    private val searchGeneration: SearchCatalogGeneration? = null,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { block -> database.withTransaction { block() } },
) {
    var onLiveUpdated: ((ProviderId) -> Unit)? = null
    var onMoviesUpdated: ((ProviderId) -> Unit)? = null
    var onSeriesUpdated: ((ProviderId) -> Unit)? = null
    private val importMutex = Mutex()
    private var stagingRecovered = false
    private val receipts = LinkedHashMap<String, PlaylistReceipt>()

    private data class PlaylistReceipt(val url: String, val etag: String, val revision: Long)

    private suspend fun recoverStaging() {
        if (!stagingRecovered) {
            database.m3uItemDao().deleteAbandonedStaging()
            stagingRecovered = true
        }
    }
    private val _state = MutableStateFlow<M3uImportState>(M3uImportState.Idle)
    val state: StateFlow<M3uImportState> = _state.asStateFlow()

    suspend fun addUrlProvider(input: M3uUrlInput): String = withContext(Dispatchers.IO) {
        validateName(input.displayName)
        val normalizedUrl = normalizePlaylistUrl(input.playlistUrl)
        if (database.providerDao().findByTypeAndServer(ProviderType.M3uUrl.persisted, normalizedUrl).isNotEmpty()) {
            throw IllegalStateException("Provider appears to already exist.")
        }
        val providerId = UUID.randomUUID().toString()
        importUrlProvider(providerId, input.displayName.trim(), normalizedUrl, input.userAgent, createProvider = true)
        providerId
    }

    suspend fun addFileProvider(input: M3uFileInput): String = withContext(Dispatchers.IO) {
        validateName(input.displayName)
        val uri = input.uri.trim()
        require(uri.isNotBlank()) { "Choose a playlist file." }
        if (database.providerDao().findByTypeAndServer(ProviderType.M3uFile.persisted, uri).isNotEmpty()) {
            throw IllegalStateException("Provider appears to already exist.")
        }
        val providerId = UUID.randomUUID().toString()
        importFileProvider(providerId, input.displayName.trim(), uri, createProvider = true)
        providerId
    }

    suspend fun refresh(providerId: String): M3uImportState.Success = withContext(Dispatchers.IO) {
        val provider = database.providerDao().findById(providerId) ?: throw IllegalArgumentException("Provider not found.")
        when (provider.type) {
            ProviderType.M3uUrl.persisted -> importUrlProvider(provider.id, provider.displayName, provider.serverUrl.orEmpty(), null, createProvider = false)
            ProviderType.M3uFile.persisted -> importFileProvider(provider.id, provider.displayName, provider.serverUrl.orEmpty(), createProvider = false)
            else -> throw IllegalArgumentException("Provider is not an M3U provider.")
        }
    }

    suspend fun refreshSection(providerId: String, contentType: ContentType): M3uImportState.Success = withContext(Dispatchers.IO) {
        require(contentType == ContentType.Live || contentType == ContentType.Movie || contentType == ContentType.Series) {
            "Unsupported M3U refresh section."
        }
        val provider = database.providerDao().findById(providerId) ?: throw IllegalArgumentException("Provider not found.")
        when (provider.type) {
            ProviderType.M3uUrl.persisted -> importUrlProvider(provider.id, provider.displayName, provider.serverUrl.orEmpty(), null, createProvider = false, replaceTypes = setOf(contentType))
            ProviderType.M3uFile.persisted -> importFileProvider(provider.id, provider.displayName, provider.serverUrl.orEmpty(), createProvider = false, replaceTypes = setOf(contentType))
            else -> throw IllegalArgumentException("Provider is not an M3U provider.")
        }
    }

    suspend fun counts(providerId: String): M3uCounts = M3uCounts(
        liveCount = database.m3uItemDao().countByProviderAndType(providerId, ContentType.Live.persisted),
        movieCount = database.m3uItemDao().countByProviderAndType(providerId, ContentType.Movie.persisted),
        seriesCount = database.m3uItemDao().countByProviderAndType(providerId, ContentType.Series.persisted),
    )

    private suspend fun importUrlProvider(
        providerId: String,
        displayName: String,
        playlistUrl: String,
        userAgent: String?,
        createProvider: Boolean,
        replaceTypes: Set<ContentType> = setOf(ContentType.Live, ContentType.Movie, ContentType.Series),
    ): M3uImportState.Success = importMutex.withLock {
        if (createProvider) {
            check(database.providerDao().findByTypeAndServer(ProviderType.M3uUrl.persisted, playlistUrl).isEmpty()) {
                "Provider appears to already exist."
            }
            _state.value = M3uImportState.Importing(M3uImportStage.OpeningPlaylist)
        }
        recoverStaging()
        val effectiveAgent = userAgent?.trim()?.takeIf { it.isNotEmpty() }
            ?: settingsRepository.playerSettings.first().general.playlistAgent.ifBlank { null }
        val receipt = receipts.remove(providerId)?.takeIf {
            !createProvider && replaceTypes == CatalogRefreshCoordinator.ALL_SECTIONS &&
                effectiveAgent == null &&
                it.url == playlistUrl && searchGeneration?.isCurrent(it.revision) == true
        }
        for (validator in listOfNotNull(receipt) + listOf(null)) {
            val result = downloadPlaylist(
                providerId, displayName, playlistUrl, effectiveAgent, createProvider, replaceTypes, validator,
            )
            if (result != null) return@withLock result
        }
        error("Unable to validate playlist.")
    }

    private suspend fun downloadPlaylist(
        providerId: String,
        displayName: String,
        playlistUrl: String,
        userAgent: String?,
        createProvider: Boolean,
        replaceTypes: Set<ContentType>,
        receipt: PlaylistReceipt?,
    ): M3uImportState.Success? {
        val requestBuilder = Request.Builder().url(playlistUrl)
        receipt?.let { requestBuilder.header("If-None-Match", it.etag) }
        userAgent?.trim()?.takeIf { it.isNotBlank() }?.let { requestBuilder.header("User-Agent", it) }
        val call = okHttpClient.newCall(requestBuilder.build())
        return withProviderCancellation(call::cancel) {
            val response = try {
                call.awaitProviderResponse()
            } catch (e: IOException) {
                fail(M3uImportStage.OpeningPlaylist, "Unable to download playlist.", e, updateState = createProvider)
            }
            response.use {
                if (it.code == 304 && receipt != null) {
                    val responseTag = it.header("ETag")
                    if (it.request.url == playlistUrl.toHttpUrlOrNull() &&
                        (responseTag == null || responseTag == receipt.etag)
                    ) {
                        return@withProviderCancellation confirmUnchanged(providerId, receipt)
                    }
                    return@withProviderCancellation null
                }
                if (!it.isSuccessful) {
                    val rateLimitCause = if (it.code == 429) {
                        val retryAfter = it.header("Retry-After")?.trim()?.toLongOrNull()
                        com.iamskorpz.watchioiptv.data.refresh.ProviderRateLimitException(retryAfterSeconds = retryAfter)
                    } else {
                        null
                    }
                    fail(M3uImportStage.OpeningPlaylist, "Unable to download playlist.", cause = rateLimitCause, updateState = createProvider)
                }
                val body = it.body ?: fail(M3uImportStage.OpeningPlaylist, "Playlist is empty.", updateState = createProvider)
                val before = searchGeneration?.changes?.value
                val result = body.byteStream().use { stream ->
                    importStream(providerId, displayName, ProviderType.M3uUrl, playlistUrl, stream, createProvider, replaceTypes)
                }
                val etag = it.header("ETag")?.takeIf { tag ->
                    tag.length in 2..512 && tag.first() == '"' && tag.last() == '"' &&
                        tag.substring(1, tag.lastIndex).all { char -> char in '!'..'~' && char != '"' }
                }
                if (etag != null && it.code == 200 && !it.cacheControl.noStore &&
                    it.request.url == playlistUrl.toHttpUrlOrNull() &&
                    it.headers.values("Vary").flatMap { vary -> vary.split(',') }
                        .all { field -> field.trim().equals("Accept-Encoding", ignoreCase = true) } &&
                    replaceTypes == CatalogRefreshCoordinator.ALL_SECTIONS && userAgent.isNullOrBlank() &&
                    before != null && before.writers == 0 && searchGeneration?.isCurrent(before.revision + 2) == true
                ) {
                    if (receipts.size >= 32) receipts.remove(receipts.keys.first())
                    receipts[providerId] = PlaylistReceipt(playlistUrl, etag, before.revision + 2)
                }
                result
            }
        }
    }

    private suspend fun confirmUnchanged(providerId: String, receipt: PlaylistReceipt): M3uImportState.Success? {
        val generation = searchGeneration ?: return null
        val now = clock.nowEpochMs()
        val counts = database.withTransaction {
            val existing = database.providerDao().findById(providerId) ?: return@withTransaction null
            if (existing.type != ProviderType.M3uUrl.persisted || existing.serverUrl != receipt.url ||
                !generation.isCurrent(receipt.revision)
            ) return@withTransaction null
            val counts = counts(providerId)
            if (!generation.isCurrent(receipt.revision)) return@withTransaction null
            database.providerDao().upsert(existing.copy(updatedAtEpochMs = now, lastRefreshAtEpochMs = now))
            counts
        } ?: return null
        CatalogRefreshCoordinator.ALL_SECTIONS.forEach {
            settingsRepository.setSectionRefreshEpochMs(ProviderId(providerId), it, now)
        }
        receipts[providerId] = receipt
        return M3uImportState.Success(providerId, counts.liveCount, counts.movieCount, counts.seriesCount, emptySet())
    }

    private suspend fun importFileProvider(
        providerId: String,
        displayName: String,
        uri: String,
        createProvider: Boolean,
        replaceTypes: Set<ContentType> = setOf(ContentType.Live, ContentType.Movie, ContentType.Series),
    ): M3uImportState.Success = importMutex.withLock {
        if (createProvider) {
            check(database.providerDao().findByTypeAndServer(ProviderType.M3uFile.persisted, uri).isEmpty()) {
                "Provider appears to already exist."
            }
            _state.value = M3uImportState.Importing(M3uImportStage.OpeningPlaylist)
        }
        recoverStaging()
        val stream = openLocalInputStream(uri)
            ?: fail(M3uImportStage.OpeningPlaylist, "Playlist file is no longer available. Please select it again.", updateState = createProvider)
        stream.use {
            importStream(providerId, displayName, ProviderType.M3uFile, uri, it, createProvider, replaceTypes)
        }
    }

    private suspend fun importStream(
        providerId: String,
        displayName: String,
        providerType: ProviderType,
        source: String,
        inputStream: InputStream,
        createProvider: Boolean,
        replaceTypes: Set<ContentType>,
    ): M3uImportState.Success {
        val sessionId = UUID.randomUUID().toString()
        val categoryTracker = LinkedHashMap<String, CategoryEntity>()
        val categoryKeys = HashMap<Pair<String, String>, String>()
        var live = 0
        var movies = 0
        var series = 0
        var headerEpgUrl: String? = null
        var sawM3uHeader = false
        val stagedBatch = ArrayList<M3uImportItemEntity>(batchSize)
        val now = clock.nowEpochMs()

        fun updateImportState(newState: M3uImportState) {
            if (createProvider) {
                _state.value = newState
            }
        }

        try {
            updateImportState(M3uImportState.Importing(M3uImportStage.ReadingPlaylist))
            val parsedCount = parser.parse(
                inputStream,
                onHeaderEpgUrl = { headerEpgUrl = it },
                onM3uHeader = { sawM3uHeader = true },
            ) { item ->
                currentCoroutineContext().ensureActive()
                when (item.contentType) {
                    ContentType.Live -> live += 1
                    ContentType.Movie -> movies += 1
                    ContentType.Series -> series += 1
                    ContentType.Episode -> Unit
                }
                val groupKey = item.contentType.persisted to item.groupTitle
                val categoryId = categoryKeys.getOrPut(groupKey) { categoryId(item.contentType, item.groupTitle) }
                val category = categoryTracker.getOrPut("${item.contentType.persisted}:$categoryId") {
                    CategoryEntity(
                        providerId = providerId,
                        categoryId = categoryId,
                        name = item.groupTitle,
                        normalizedName = TextNormalizer.normalizeForSearch(item.groupTitle),
                        parentId = null,
                        contentType = item.contentType.persisted,
                        serverOrder = categoryTracker.size,
                    )
                }
                if (item.contentType !in replaceTypes) return@parse
                stagedBatch += item.toStaged(providerId, sessionId, category.categoryId, now)
                if (stagedBatch.size >= batchSize) {
                    database.m3uItemDao().upsertStaged(stagedBatch.toList())
                    stagedBatch.clear()
                    updateImportState(M3uImportState.Importing(M3uImportStage.ReadingPlaylist, live, movies, series))
                }
            }
            if (stagedBatch.isNotEmpty()) database.m3uItemDao().upsertStaged(stagedBatch.toList())

            val existingCounts = if (!createProvider) counts(providerId) else M3uCounts(0, 0, 0)
            val existingTotal = existingCounts.liveCount + existingCounts.movieCount + existingCounts.seriesCount

            if (parsedCount == 0) {
                if (!createProvider && existingTotal > 0) {
                    throw EmptyCatalogResponseException("Provider returned an empty M3U playlist while cached content exists.")
                }
                if (!sawM3uHeader) {
                    fail(M3uImportStage.ReadingPlaylist, "Playlist does not contain any supported items.", updateState = createProvider)
                }
            } else if (!createProvider && replaceTypes.size == 1) {
                val section = replaceTypes.single()
                val existingSectionCount = when (section) {
                    ContentType.Live -> existingCounts.liveCount
                    ContentType.Movie -> existingCounts.movieCount
                    ContentType.Series -> existingCounts.seriesCount
                    ContentType.Episode -> 0
                }
                val newSectionCount = when (section) {
                    ContentType.Live -> live
                    ContentType.Movie -> movies
                    ContentType.Series -> series
                    ContentType.Episode -> 0
                }
                if (newSectionCount == 0 && existingSectionCount > 0) {
                    throw EmptyCatalogResponseException("Provider returned an empty M3U section while cached content exists.")
                }
            }

            updateImportState(M3uImportState.Importing(M3uImportStage.Saving, live, movies, series))
            val baselineRefreshAt = if (!createProvider) database.providerDao().findById(providerId)?.lastRefreshAtEpochMs else null
            val changedSections = LinkedHashSet<ContentType>()
            runInTransaction {
                if (createProvider) {
                    database.providerDao().upsert(
                        ProviderEntity(
                            id = providerId,
                            displayName = displayName,
                            type = providerType.persisted,
                            serverUrl = source,
                            createdAtEpochMs = now,
                            updatedAtEpochMs = now,
                            lastRefreshAtEpochMs = now,
                            enabled = true,
                        ),
                    )
                    if (live > 0) changedSections += ContentType.Live
                    if (movies > 0) changedSections += ContentType.Movie
                    if (series > 0) changedSections += ContentType.Series
                } else {
                    val existing = database.providerDao().findById(providerId)
                        ?: throw IllegalArgumentException("Provider not found.")
                    check(existing.type == providerType.persisted && existing.serverUrl == source) {
                        "Provider changed during playlist import."
                    }
                    database.providerDao().upsert(
                        existing.copy(
                            updatedAtEpochMs = now,
                            lastRefreshAtEpochMs = now,
                            enabled = existing.enabled,
                        ),
                    )
                }
                val newCategoriesByType = categoryTracker.values.groupBy { ContentType.fromPersisted(it.contentType) }
                replaceTypes.forEach { type ->
                    val catChanged = database.categoryDao().replaceCategoriesWithDiff(
                        providerId = providerId,
                        contentType = type.persisted,
                        categories = newCategoriesByType[type].orEmpty(),
                    )
                    if (catChanged) {
                        changedSections += type
                    }
                }
                val items = database.m3uItemDao()
                replaceTypes.forEach { type ->
                    val removed = items.deleteMissingStagedItems(providerId, sessionId, type.persisted)
                    val written = items.upsertChangedStagedItems(providerId, sessionId, type.persisted)
                    if (removed > 0 || written != -1L) changedSections += type
                }
                items.deleteStaged(sessionId)
                headerEpgUrl?.trim()?.takeIf { it.isNotBlank() }?.let { epgUrl ->
                    val epg = database.epgDao()
                    val previous = epg.getSources(providerId).firstOrNull { it.sourceId == "m3u_header" }
                    if (previous?.url != epgUrl) epg.upsertSource(
                        EpgSourceEntity(
                            providerId = providerId,
                            sourceId = "m3u_header",
                            sourceType = EpgSourceType.M3uHeader.persisted,
                            url = epgUrl,
                            enabled = previous?.enabled ?: true,
                            priority = previous?.priority ?: 10,
                            lastRefreshAtEpochMs = null,
                            lastSuccessAtEpochMs = null,
                            lastErrorAtEpochMs = null,
                            lastError = null,
                            etag = null,
                            lastModified = null,
                            channelCount = 0,
                            programmeCount = 0,
                            createdAtEpochMs = previous?.createdAtEpochMs ?: now,
                            updatedAtEpochMs = now,
                        ),
                    )
                }
            }
            if (changedSections.contains(ContentType.Live)) {
                onLiveUpdated?.invoke(ProviderId(providerId))
            }
            if (changedSections.contains(ContentType.Movie)) {
                onMoviesUpdated?.invoke(ProviderId(providerId))
            }
            if (changedSections.contains(ContentType.Series)) {
                onSeriesUpdated?.invoke(ProviderId(providerId))
            }
            if (createProvider) {
                settingsRepository.setSelectedProviderId(ProviderId(providerId))
                settingsRepository.setDeviceModeOnboardingCompleted(true)
            }
            if (baselineRefreshAt != null) {
                for (other in listOf(ContentType.Live, ContentType.Movie, ContentType.Series)) {
                    if (other !in replaceTypes && settingsRepository.observeSectionRefreshEpochMs(ProviderId(providerId), other).first() == null) {
                        settingsRepository.setSectionRefreshEpochMs(ProviderId(providerId), other, baselineRefreshAt)
                    }
                }
            }
            replaceTypes.forEach { type -> settingsRepository.setSectionRefreshEpochMs(ProviderId(providerId), type, now) }
            val success = M3uImportState.Success(
                providerId = providerId,
                liveCount = live,
                movieCount = movies,
                seriesCount = series,
                changedSections = changedSections,
            )
            updateImportState(success)
            return success
        } catch (throwable: Exception) {
            withContext(NonCancellable) {
                try {
                    database.m3uItemDao().deleteStaged(sessionId)
                } catch (cleanup: Exception) {
                    stagingRecovered = false
                    throwable.addSuppressed(cleanup)
                }
            }
            currentCoroutineContext().ensureActive()
            if (throwable is CancellationException) throw throwable
            if (throwable is EmptyCatalogResponseException) {
                throw throwable
            }
            if (throwable is M3uImportException) {
                updateImportState(M3uImportState.Failure(throwable.stage, throwable.safeMessage))
                throw IllegalStateException(throwable.safeMessage, throwable)
            }
            updateImportState(M3uImportState.Failure(M3uImportStage.ReadingPlaylist, "Playlist format is invalid."))
            throw throwable
        }
    }

    private fun ParsedM3uItem.toStaged(
        providerId: String,
        sessionId: String,
        categoryId: String,
        now: Long,
    ): M3uImportItemEntity {
        val itemId = stableItemId(providerId, this)
        return M3uImportItemEntity(
            sessionId = sessionId,
            providerId = providerId,
            itemId = itemId,
            directUrl = url,
            name = name,
            normalizedName = TextNormalizer.normalizeForSearch(name),
            tvgId = tvgId,
            tvgName = tvgName,
            tvgLogo = tvgLogo,
            tvgUrl = tvgUrl,
            tvgRec = tvgRec,
            tvgShift = tvgShift,
            groupTitle = groupTitle,
            groupName = groupName,
            categoryId = categoryId,
            userAgent = userAgent,
            referrer = referrer,
            catchupType = catchupType,
            catchupSource = catchupSource,
            catchupDays = catchupDays,
            timeshiftHours = timeshiftHours,
            channelNumber = channelNumber,
            contentType = contentType.persisted,
            seriesName = seriesName,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            playlistOrder = playlistOrder,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
    }

    private fun validateName(name: String) {
        require(name.isNotBlank()) { "Provider name is required." }
    }

    fun normalizePlaylistUrl(value: String): String {
        val candidate = value.trim()
        require(candidate.isNotBlank()) { "Playlist URL is required." }
        val withScheme = if ("://" in candidate) candidate else "http://$candidate"
        val parsed = withScheme.toHttpUrlOrNull() ?: throw IllegalArgumentException("Playlist URL is invalid.")
        return parsed.toString()
    }

    private fun categoryId(contentType: ContentType, group: String): String =
        sha256("${contentType.persisted}|${TextNormalizer.normalizeForSearch(group)}").take(24)

    private fun stableItemId(providerId: String, item: ParsedM3uItem): String {
        val identity = item.previousIdentity ?: M3uIdentity(item.name, item.groupTitle, item.tvgId)
        val name = TextNormalizer.normalizeForSearch(identity.name)
        val group = TextNormalizer.normalizeForSearch(identity.groupTitle)
        val base = if (!identity.tvgId.isNullOrBlank()) {
            "${item.contentType.persisted}|${identity.tvgId}|$name|$group"
        } else {
            "${item.contentType.persisted}|$name|$group|${item.url.trim()}"
        }
        return sha256("$providerId|$base").take(32)
    }

    private fun fail(stage: M3uImportStage, message: String, cause: Throwable? = null, updateState: Boolean = true): Nothing {
        if (updateState) {
            _state.value = M3uImportState.Failure(stage, message)
        }
        throw M3uImportException(stage, message, cause)
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private class M3uImportException(
        val stage: M3uImportStage,
        val safeMessage: String,
        cause: Throwable?,
    ) : RuntimeException("$safeMessage ${SensitiveUrlMasker.mask(cause?.message.orEmpty())}", cause)
}
