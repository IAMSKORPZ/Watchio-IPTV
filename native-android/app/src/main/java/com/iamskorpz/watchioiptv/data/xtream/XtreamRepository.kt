package com.iamskorpz.watchioiptv.data.xtream

import androidx.room.withTransaction
import com.iamskorpz.watchioiptv.core.database.WatchioDatabase
import com.iamskorpz.watchioiptv.core.database.ProviderEntity
import com.iamskorpz.watchioiptv.core.database.CatalogueRowChanges
import com.iamskorpz.watchioiptv.data.library.SearchCatalogGeneration
import com.iamskorpz.watchioiptv.data.library.SearchCatalogueDelta
import com.iamskorpz.watchioiptv.core.database.toDomain
import com.iamskorpz.watchioiptv.core.database.toEntity
import com.iamskorpz.watchioiptv.core.diagnostics.QuickLoginBootstrapTrace
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.core.security.ProviderCredentialStore
import com.iamskorpz.watchioiptv.core.security.XtreamCredentials
import com.iamskorpz.watchioiptv.core.util.WatchioClock
import com.iamskorpz.watchioiptv.data.refresh.EmptyCatalogResponseException
import com.iamskorpz.watchioiptv.domain.model.ContentType
import com.iamskorpz.watchioiptv.domain.model.WatchioCategory
import com.iamskorpz.watchioiptv.domain.model.WatchioChannel
import com.iamskorpz.watchioiptv.domain.model.ProviderType
import com.iamskorpz.watchioiptv.domain.model.WatchioProvider
import com.iamskorpz.watchioiptv.domain.repository.SettingsRepository
import com.iamskorpz.watchioiptv.domain.repository.XtreamAccountMetadata
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import retrofit2.HttpException
import retrofit2.Retrofit

internal class ManagedLogin(
    val auth: XtreamAuthInfo,
    val categories: List<WatchioCategory>,
    val channels: List<WatchioChannel>,
)

internal suspend fun WatchioEndpointManager.resolveCatalogueAccount(
    providerId: ProviderId,
    current: String,
    authenticate: suspend (String) -> XtreamAuthInfo,
): EndpointSelection<XtreamAuthInfo> = resolveAccount(providerId.value, current) { authenticate(it.url) }

internal suspend fun WatchioEndpointManager.resolveManagedLogin(
    providerId: ProviderId,
    credentials: XtreamCredentials,
    now: () -> Long,
    apiFor: (String) -> XtreamApi,
): EndpointSelection<ManagedLogin> {
    val result = resolveManagedStartup(providerId, credentials, now, null, apiFor)
    return EndpointSelection(result.endpoint, checkNotNull(result.value.catalogue))
}

internal data class StartupAccount(val auth: XtreamAuthInfo, val catalogue: ManagedLogin?)

internal suspend fun WatchioEndpointManager.resolveManagedStartup(
    providerId: ProviderId,
    credentials: XtreamCredentials,
    now: () -> Long,
    cachedEndpoint: String?,
    apiFor: (String) -> XtreamApi,
): EndpointSelection<StartupAccount> = resolveAccount(providerId.value, null, configuredOrder = true) { endpoint ->
    val api = apiFor(endpoint.url)
    val (username, password) = credentials
    try {
        val response = startupAccountRequest { api.playerInfo(username, password) }
        if (response.userInfo?.auth !in listOf(0, 1)) {
            throw EndpointAttemptFailure.Unavailable(IllegalStateException("Invalid account response."))
        }
        val auth = response.toAuthInfo()
        when (val result = classifyAccountValidation(auth, now())) {
            is AccountValidationResult.Blocked -> throw EndpointAttemptFailure.Account(result.message, result.reason)
            is AccountValidationResult.Retryable -> throw EndpointAttemptFailure.Unavailable(IllegalStateException(result.message))
            AccountValidationResult.Active -> Unit
        }
        if (cachedEndpoint == endpoint.url) return@resolveAccount StartupAccount(auth, null)
        val categories = readXtreamCatalogue(XtreamCategoryDto.serializer(), { api.liveCategories(username, password) }) { index, dto ->
            dto.toDomain(providerId, ContentType.Live, index)
        }
        val channels = readXtreamCatalogue(XtreamLiveStreamDto.serializer(), { api.liveStreams(username, password) }) { index, dto ->
            dto.toDomain(providerId, index)
        }
        if (channels.isEmpty()) throw EndpointAttemptFailure.Unavailable(IllegalStateException("No usable live channels."))
        StartupAccount(auth, ManagedLogin(auth, categories, channels))
    } catch (_: kotlinx.serialization.SerializationException) {
        throw EndpointAttemptFailure.Unavailable(IllegalStateException("Invalid catalogue response."))
    } catch (failure: HttpException) {
        throw EndpointAttemptFailure.Unavailable(failure)
    } catch (failure: IOException) {
        throw EndpointAttemptFailure.Unavailable(failure)
    }
}

internal suspend fun startupAccountRequest(request: suspend () -> XtreamPlayerInfoResponseDto): XtreamPlayerInfoResponseDto =
    try {
        request()
    } catch (_: kotlinx.serialization.SerializationException) {
        // Decoder errors can contain response fragments. Keep them out of endpoint diagnostics.
        throw EndpointAttemptFailure.Unavailable(IllegalStateException("Invalid account response."))
    } catch (failure: HttpException) {
        if (failure.code() == 401 || failure.code() == 403) {
            throw EndpointAttemptFailure.Account("This account cannot sign in. Please renew your subscription or use another account.")
        }
        throw EndpointAttemptFailure.Unavailable(failure)
    }

internal suspend fun readStartupCredentials(read: suspend () -> XtreamCredentials?): Result<XtreamCredentials?> =
    try {
        Result.success(read())
    } catch (failure: Exception) {
        when (failure) {
            is CancellationException -> throw failure
            is java.security.GeneralSecurityException, is java.security.ProviderException,
            is SecurityException, is IOException, is IllegalStateException, is ClassCastException,
            is IllegalArgumentException -> Result.failure(failure)
            else -> throw failure
        }
    }

internal fun Throwable?.isConnectionFailure() =
    this is IOException || (this is HttpException && code() !in listOf(401, 403))

enum class CatalogSyncState { Idle, Syncing, Ready, Failed }

data class CatalogSyncKey(val providerId: ProviderId, val contentType: ContentType)

class XtreamRepository(
    private val database: WatchioDatabase,
    private val credentialStore: ProviderCredentialStore,
    private val settingsRepository: SettingsRepository,
    private val retrofitFactory: (String) -> Retrofit,
    private val clock: WatchioClock,
    private val backgroundScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val endpointManager: WatchioEndpointManager? = null,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { block -> database.withTransaction { block() } },
    private val searchGeneration: SearchCatalogGeneration? = null,
) {
    var onLiveUpdated: ((ProviderId) -> Unit)? = null
    var onMoviesUpdated: ((ProviderId) -> Unit)? = null
    var onSeriesUpdated: ((ProviderId) -> Unit)? = null
    internal var onDeferredSyncStarted: ((ProviderId) -> Unit)? = null
    private val _state = MutableStateFlow<XtreamImportState>(XtreamImportState.Idle)
    val state: Flow<XtreamImportState> = _state
    private val _catalogSyncStates = MutableStateFlow<Map<CatalogSyncKey, CatalogSyncState>>(emptyMap())
    val catalogSyncStates: StateFlow<Map<CatalogSyncKey, CatalogSyncState>> = _catalogSyncStates.asStateFlow()
    private val deferredJobs = mutableMapOf<ProviderId, Job>()
    private val deferredMovieJobs = mutableMapOf<ProviderId, Deferred<Result<XtreamImportState.Success>>>()
    private val deferredSeriesJobs = mutableMapOf<ProviderId, Deferred<Result<XtreamImportState.Success>>>()

    suspend fun addProvider(input: XtreamCredentialsInput): XtreamImportState.Success {
        val name = input.displayName.trim().takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Provider name is required.")
        val username = input.username.trim().takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Username is required.")
        val password = input.password.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Password is required.")

        if (input.managed) return addManagedProvider(name, username, password)
        val normalizedUrl = XtreamUrlNormalizer.normalize(input.serverUrl.orEmpty())
            ?: throw IllegalArgumentException("Enter a valid server URL.")

        ensureNotDuplicate(normalizedUrl, username)

        val providerId = ProviderId("xtream-${UUID.randomUUID()}")
        return importProvider(
            providerId = providerId,
            displayName = name,
            serverUrl = normalizedUrl,
            username = username,
            password = password,
            saveProviderBeforeImport = true,
        )
    }

    private suspend fun addManagedProvider(name: String, username: String, password: String): XtreamImportState.Success {
        ensureNoManagedDuplicate(username)
        val manager = endpointManager
            ?: throw IllegalStateException("Watchio couldn't reach the service configuration. Please try again.")
        val id = ProviderId("$MANAGED_PROVIDER_PREFIX${UUID.randomUUID()}")
        val selected = manager.resolveManagedLogin(id, XtreamCredentials(username, password), clock::nowEpochMs, ::api)
        return importProvider(
            providerId = id,
            displayName = name,
            serverUrl = selected.endpoint.url,
            username = username,
            password = password,
            saveProviderBeforeImport = true,
            prepared = selected.value,
        )
    }

    suspend fun refreshProvider(providerId: ProviderId): XtreamImportState.Success {
        endpointManager?.refreshConfig()
        val provider = database.providerDao().findById(providerId.value)
            ?: throw IllegalArgumentException("Provider not found.")
        val credentials = credentialStore.getXtreamCredentials(providerId.value)
            ?: throw IllegalArgumentException("Provider credentials not found.")
        val resolved = resolveProviderEndpoint(provider.toDomain(), credentials)
        return importProvider(
            providerId = providerId,
            displayName = provider.displayName,
            serverUrl = resolved.first,
            username = credentials.username,
            password = credentials.password,
            saveProviderBeforeImport = false,
            authenticatedInfo = resolved.second,
        )
    }

    /** Verifies account access without refreshing or replacing any catalogue data. */
    private class StartupLive(val provider: ProviderEntity, val login: ManagedLogin)
    private val startupLive = java.util.concurrent.atomic.AtomicReference<StartupLive?>()

    suspend fun validateStartupAccount(
        providerId: ProviderId,
        hasCurrentCatalogue: suspend (ProviderId, Long) -> Boolean = { _, _ -> false },
    ): AccountValidationResult = validateAccount(providerId, true, hasCurrentCatalogue)

    suspend fun validateAccount(providerId: ProviderId): AccountValidationResult = validateAccount(providerId, false)

    private suspend fun validateAccount(
        providerId: ProviderId,
        startup: Boolean,
        hasCurrentCatalogue: suspend (ProviderId, Long) -> Boolean = { _, _ -> false },
    ): AccountValidationResult = withContext(Dispatchers.IO) {
        if (startup) startupLive.set(null)
        val provider = database.providerDao().findById(providerId.value)
            ?: return@withContext AccountValidationResult.Blocked("Sign in to continue.")
        if (!provider.enabled) {
            return@withContext AccountValidationResult.Blocked("This account is disabled. Sign in with another account.")
        }
        val credentials = readStartupCredentials { credentialStore.getXtreamCredentials(providerId.value) }
            .getOrElse {
                return@withContext AccountValidationResult.Retryable("Could not read saved sign-in details. Unlock your device and retry.")
            } ?: return@withContext AccountValidationResult.Blocked("Saved sign-in details are unavailable. Please sign in again.")

        try {
            val auth = if (provider.id.startsWith(MANAGED_PROVIDER_PREFIX)) {
                val manager = endpointManager
                    ?: return@withContext AccountValidationResult.Retryable("Watchio could not reach the service configuration. Please retry.")
                val prepared = if (startup) {
                    val cached = provider.serverUrl?.takeIf { hasCurrentCatalogue(providerId, provider.createdAtEpochMs) }
                    manager.resolveManagedStartup(providerId, credentials, clock::nowEpochMs, cached, ::api)
                } else null
                val selected = prepared?.let { EndpointSelection(it.endpoint, it.value.auth) }
                    ?: manager.resolveAccount(provider.id, provider.serverUrl) { endpoint ->
                        validateStartupEndpoint(endpoint.url, credentials.username, credentials.password)
                    }
                val current = if (selected.endpoint.url == provider.serverUrl) provider else {
                    provider.copy(serverUrl = selected.endpoint.url, updatedAtEpochMs = clock.nowEpochMs()).also {
                        database.providerDao().upsert(it)
                    }
                }
                if (prepared?.value?.catalogue != null) {
                    val handoff = StartupLive(current, prepared.value.catalogue)
                    startupLive.set(handoff)
                    backgroundScope.launch {
                        kotlinx.coroutines.delay(30_000)
                        startupLive.compareAndSet(handoff, null)
                    }
                }
                selected.value
            } else {
                validateStartupEndpoint(
                    provider.serverUrl ?: return@withContext AccountValidationResult.Retryable("Provider endpoint is unavailable."),
                    credentials.username,
                    credentials.password,
                )
            }
            settingsRepository.persistAccountMetadata(providerId, auth)
            classifyAccountValidation(auth, clock.nowEpochMs())
        } catch (failure: EndpointAttemptFailure.Account) {
            AccountValidationResult.Blocked(
                failure.message ?: "This account cannot sign in. Please use another account.",
                failure.reason,
            )
        } catch (failure: EndpointAttemptFailure.Unavailable) {
            AccountValidationResult.Retryable("Watchio could not reach the provider. Check the connection and retry.", failure.cause.isConnectionFailure())
        } catch (failure: HttpException) {
            if (failure.code() == 401 || failure.code() == 403) {
                AccountValidationResult.Blocked("This account cannot sign in. Please renew your subscription or use another account.")
            } else {
                AccountValidationResult.Retryable("Watchio could not verify this account. Check the connection and retry.", connectivityFailure = true)
            }
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: IOException) {
            AccountValidationResult.Retryable("Watchio could not reach the provider. Check the connection and retry.", connectivityFailure = true)
        } catch (failure: IllegalStateException) {
            AccountValidationResult.Retryable("Watchio could not reach the provider. Check the connection and retry.", failure.cause.isConnectionFailure())
        }
    }

    private suspend fun validateStartupEndpoint(serverUrl: String, username: String, password: String): XtreamAuthInfo {
        return try {
            val auth = startupAccountRequest {
                timedRequest("startup_account_validation") { api(serverUrl).playerInfo(username, password) }
            }.toAuthInfo()
            requireAuthorizedAccount(auth)
        } catch (failure: IOException) {
            throw EndpointAttemptFailure.Unavailable(failure)
        }
    }

    suspend fun refreshLive(providerId: ProviderId): XtreamImportState.Success =
        refreshSection(providerId, ContentType.Live)

    suspend fun refreshMovies(providerId: ProviderId): XtreamImportState.Success =
        refreshSection(providerId, ContentType.Movie)

    suspend fun refreshSeries(providerId: ProviderId): XtreamImportState.Success =
        refreshSection(providerId, ContentType.Series)

    private suspend fun refreshSection(providerId: ProviderId, contentType: ContentType): XtreamImportState.Success {
        when (contentType) {
            ContentType.Movie -> {
                val inFlightDeferred = synchronized(deferredJobs) {
                    deferredMovieJobs[providerId]?.takeIf { it.isActive }
                }
                if (inFlightDeferred != null) {
                    return inFlightDeferred.await().getOrThrow()
                }
            }
            ContentType.Series -> {
                val inFlightDeferred = synchronized(deferredJobs) {
                    deferredSeriesJobs[providerId]?.takeIf { it.isActive }
                }
                if (inFlightDeferred != null) {
                    return inFlightDeferred.await().getOrThrow()
                }
            }
            else -> Unit
        }
        val provider = database.providerDao().findById(providerId.value)
            ?: throw IllegalArgumentException("Provider not found.")
        val credentials = credentialStore.getXtreamCredentials(providerId.value)
            ?: throw IllegalArgumentException("Provider credentials not found.")
        val prepared = if (contentType == ContentType.Live) {
            startupLive.getAndSet(null)?.takeIf { it.provider == provider }?.login
        } else null
        val movieStart = System.nanoTime()
        fun movieStage(stage: String) {
            com.iamskorpz.watchioiptv.core.logging.WatchioLogger.debug(
                "WatchioPrep", "Movies stage=$stage elapsedMs=${(System.nanoTime() - movieStart) / 1_000_000}",
            )
        }
        if (contentType == ContentType.Movie) movieStage("authentication")
        val resolved = prepared?.let { requireNotNull(provider.serverUrl) to it.auth }
            ?: resolveProviderEndpoint(provider.toDomain(), credentials)
        val serverUrl = resolved.first
        val api = api(serverUrl)
        val auth = requireAuthorizedAccount(
            resolved.second ?: api.playerInfo(credentials.username, credentials.password).toAuthInfo(),
        )
        settingsRepository.persistAccountMetadata(providerId, auth)
        val now = clock.nowEpochMs()
        val baselineRefreshAt = provider.lastRefreshAtEpochMs
        when (contentType) {
            ContentType.Live -> {
                val categories = prepared?.categories ?: readXtreamCatalogue(XtreamCategoryDto.serializer(), { api.liveCategories(credentials.username, credentials.password) }) { index, dto -> dto.toDomain(providerId, ContentType.Live, index) }
                val live = prepared?.channels ?: readXtreamCatalogue(XtreamLiveStreamDto.serializer(), { api.liveStreams(credentials.username, credentials.password) }) { index, dto -> dto.toDomain(providerId, index) }
                val existingCount = database.liveStreamDao().countByProvider(providerId.value)
                if (live.isEmpty() && existingCount > 0) {
                    throw EmptyCatalogResponseException("Provider returned an empty Live TV catalogue while cached content exists.")
                }
                var changed = false
                publishSection(providerId, ContentType.Live) {
                    val current = requireCatalogueProvider(providerId, serverUrl)
                    val catChanged = database.categoryDao().replaceCategoriesWithDiff(
                        providerId.value,
                        ContentType.Live.persisted,
                        categories.map { it.toEntity() },
                    )
                    val streamsChanged = database.liveStreamDao().replaceLiveStreamsTracked(
                        providerId.value,
                        live.map { it.toEntity(now) },
                    )
                    changed = catChanged || streamsChanged.changed
                    database.providerDao().upsert(
                        current.copy(updatedAtEpochMs = now, lastRefreshAtEpochMs = now),
                    )
                    streamsChanged
                }
                if (changed) onLiveUpdated?.invoke(providerId)
                preserveBaselineForOtherSections(providerId, ContentType.Live, baselineRefreshAt)
                settingsRepository.setSectionRefreshEpochMs(providerId, ContentType.Live, now)
                return XtreamImportState.Success(
                    providerId = providerId,
                    liveCount = live.size,
                    movieCount = 0,
                    seriesCount = 0,
                    changedSections = if (changed) setOf(ContentType.Live) else emptySet(),
                )
            }
            ContentType.Movie -> {
                movieStage("categories")
                val categories = readXtreamCatalogue(XtreamCategoryDto.serializer(),
                    { api.vodCategories(credentials.username, credentials.password) },
                    timing = { movieStage("categories $it") },
                ) { index, dto -> dto.toDomain(providerId, ContentType.Movie, index) }
                movieStage("streams")
                val movies = readXtreamCatalogue(
                    XtreamVodStreamDto.serializer(),
                    { api.vodStreams(credentials.username, credentials.password) },
                    retryInterruptedBody = true,
                    timing = { movieStage("streams $it") },
                ) { index, dto -> dto.toDomain(providerId, index) }
                movieStage("database-check")
                val existingCount = database.vodDao().countByProvider(providerId.value)
                if (movies.isEmpty() && existingCount > 0) {
                    throw EmptyCatalogResponseException("Provider returned an empty Movies catalogue while cached content exists.")
                }
                var changed = false
                movieStage("database-write")
                publishSection(providerId, ContentType.Movie) {
                    val current = requireCatalogueProvider(providerId, serverUrl)
                    val catChanged = database.categoryDao().replaceCategoriesWithDiff(
                        providerId.value,
                        ContentType.Movie.persisted,
                        categories.map { it.toEntity() },
                    )
                    val moviesChanged = database.vodDao().replaceMoviesTracked(
                        providerId.value,
                        movies.map { it.toEntity(now) },
                    )
                    changed = catChanged || moviesChanged.changed
                    database.providerDao().upsert(
                        current.copy(updatedAtEpochMs = now, lastRefreshAtEpochMs = now),
                    )
                    moviesChanged
                }
                movieStage("database-committed")
                if (changed) onMoviesUpdated?.invoke(providerId)
                movieStage("checkpoint")
                preserveBaselineForOtherSections(providerId, ContentType.Movie, baselineRefreshAt)
                settingsRepository.setSectionRefreshEpochMs(providerId, ContentType.Movie, now)
                movieStage("checkpoint-saved")
                return XtreamImportState.Success(
                    providerId = providerId,
                    liveCount = 0,
                    movieCount = movies.size,
                    seriesCount = 0,
                    changedSections = if (changed) setOf(ContentType.Movie) else emptySet(),
                )
            }
            ContentType.Series -> {
                val categories = readXtreamCatalogue(XtreamCategoryDto.serializer(), { api.seriesCategories(credentials.username, credentials.password) }) { index, dto -> dto.toDomain(providerId, ContentType.Series, index) }
                val series = readXtreamCatalogue(XtreamSeriesDto.serializer(), { api.series(credentials.username, credentials.password) }) { index, dto -> dto.toDomain(providerId, index) }
                val existingCount = database.seriesDao().countByProvider(providerId.value)
                if (series.isEmpty() && existingCount > 0) {
                    throw EmptyCatalogResponseException("Provider returned an empty Series catalogue while cached content exists.")
                }
                val lastModifiedBySeriesId = series.mapNotNull { item ->
                    item.lastModifiedEpochMs?.let { item.seriesId.value to it }
                }.toMap()
                var changed = false
                runInTransaction {
                    val current = requireCatalogueProvider(providerId, serverUrl)
                    val catChanged = database.categoryDao().replaceCategoriesWithDiff(
                        providerId.value,
                        ContentType.Series.persisted,
                        categories.map { it.toEntity() },
                    )
                    val seriesChanged = database.seriesDao().replaceSeriesWithDiff(
                        providerId.value,
                        series.map { it.toEntity(now) },
                        lastModifiedBySeriesId,
                    )
                    changed = catChanged || seriesChanged
                    database.providerDao().upsert(
                        current.copy(updatedAtEpochMs = now, lastRefreshAtEpochMs = now),
                    )
                }
                onSeriesUpdated?.invoke(providerId)
                preserveBaselineForOtherSections(providerId, ContentType.Series, baselineRefreshAt)
                settingsRepository.setSectionRefreshEpochMs(providerId, ContentType.Series, now)
                return XtreamImportState.Success(
                    providerId = providerId,
                    liveCount = 0,
                    movieCount = 0,
                    seriesCount = series.size,
                    changedSections = if (changed) setOf(ContentType.Series) else emptySet(),
                )
            }
            ContentType.Episode -> throw IllegalArgumentException("Episode refresh is not a Home section.")
        }
    }

    private suspend fun preserveBaselineForOtherSections(
        providerId: ProviderId,
        refreshedType: ContentType,
        baselineRefreshAt: Long?,
    ) {
        if (baselineRefreshAt == null) return
        for (other in listOf(ContentType.Live, ContentType.Movie, ContentType.Series)) {
            if (other != refreshedType && settingsRepository.observeSectionRefreshEpochMs(providerId, other).first() == null) {
                settingsRepository.setSectionRefreshEpochMs(providerId, other, baselineRefreshAt)
            }
        }
    }

    private suspend fun publishSection(
        providerId: ProviderId,
        type: ContentType,
        block: suspend () -> CatalogueRowChanges,
    ) {
        val generation = searchGeneration
        if (generation == null) {
            runInTransaction { block() }
        } else {
            generation.mutateTracking(
                delta = { changes ->
                    changes.completeIds?.let { SearchCatalogueDelta(providerId, type, it) }
                },
            ) { database.withTransaction { block() } }
        }
    }

    private suspend fun requireCatalogueProvider(providerId: ProviderId, serverUrl: String? = null): ProviderEntity {
        val current = database.providerDao().findById(providerId.value)
        check(current != null && current.type == ProviderType.Xtream.persisted &&
            (serverUrl == null || current.serverUrl == serverUrl)) { "Provider changed during catalogue refresh." }
        return current
    }

    private suspend fun importProvider(
        providerId: ProviderId,
        displayName: String,
        serverUrl: String,
        username: String,
        password: String,
        saveProviderBeforeImport: Boolean,
        authenticatedInfo: XtreamAuthInfo? = null,
        prepared: ManagedLogin? = null,
    ): XtreamImportState.Success {
        var stage = XtreamImportStage.Authenticating
        fun updateImportState(newState: XtreamImportState) {
            if (saveProviderBeforeImport) {
                _state.value = newState
            }
        }
        try {
            updateImportState(XtreamImportState.Importing(stage, displayName))
            val api = api(serverUrl)
            var started = traceNow()
            QuickLoginBootstrapTrace.mark("quicklogin_auth_started")
            val auth = prepared?.auth ?: authenticatedInfo ?: timedRequest("player_api_authentication") { api.playerInfo(username, password) }.toAuthInfo()
            requireAuthorizedAccount(auth)
            QuickLoginBootstrapTrace.mark("quicklogin_auth_completed", started)

            stage = XtreamImportStage.LoadingLiveCategories
            updateImportState(XtreamImportState.Importing(stage, displayName))
            started = traceNow()
            QuickLoginBootstrapTrace.mark("quicklogin_live_sync_started")
            val liveCategories = prepared?.categories ?: timedRequest("live_categories") {
                readXtreamCatalogue(XtreamCategoryDto.serializer(), { api.liveCategories(username, password) }) { index, dto -> dto.toDomain(providerId, ContentType.Live, index) }
            }

            stage = XtreamImportStage.LoadingLiveStreams
            updateImportState(XtreamImportState.Importing(stage, displayName))
            val live = prepared?.channels ?: timedRequest("live_streams") {
                readXtreamCatalogue(XtreamLiveStreamDto.serializer(), { api.liveStreams(username, password) }) { index, dto -> dto.toDomain(providerId, index) }
            }
            updateImportState(XtreamImportState.Importing(stage, displayName, liveCount = live.size))
            QuickLoginBootstrapTrace.mark("quicklogin_live_sync_completed", started, "category_count=${liveCategories.size} item_count=${live.size}")

            stage = XtreamImportStage.LoadingVodCategories
            updateImportState(XtreamImportState.Importing(stage, displayName, liveCount = live.size))
            started = traceNow()
            QuickLoginBootstrapTrace.mark("quicklogin_movies_sync_started")
            val vodCategories = timedRequest("vod_categories") {
                readXtreamCatalogue(XtreamCategoryDto.serializer(), { api.vodCategories(username, password) }) { index, dto -> dto.toDomain(providerId, ContentType.Movie, index) }
            }

            stage = XtreamImportStage.LoadingVodStreams
            updateImportState(XtreamImportState.Importing(stage, displayName, liveCount = live.size))
            val movies = timedRequest("vod_streams") {
                readXtreamCatalogue(XtreamVodStreamDto.serializer(), { api.vodStreams(username, password) }) { index, dto -> dto.toDomain(providerId, index) }
            }
            updateImportState(XtreamImportState.Importing(stage, displayName, live.size, movies.size))
            QuickLoginBootstrapTrace.mark("quicklogin_movies_sync_completed", started, "category_count=${vodCategories.size} item_count=${movies.size}")

            stage = XtreamImportStage.LoadingSeriesCategories
            updateImportState(XtreamImportState.Importing(stage, displayName, live.size, movies.size))
            started = traceNow()
            QuickLoginBootstrapTrace.mark("quicklogin_series_sync_started")
            val seriesCategories = timedRequest("series_categories") {
                readXtreamCatalogue(XtreamCategoryDto.serializer(), { api.seriesCategories(username, password) }) { index, dto -> dto.toDomain(providerId, ContentType.Series, index) }
            }

            stage = XtreamImportStage.LoadingSeries
            updateImportState(XtreamImportState.Importing(stage, displayName, live.size, movies.size))
            val series = timedRequest("series_list") {
                readXtreamCatalogue(XtreamSeriesDto.serializer(), { api.series(username, password) }) { index, dto -> dto.toDomain(providerId, index) }
            }
            QuickLoginBootstrapTrace.mark("quicklogin_series_sync_completed", started, "category_count=${seriesCategories.size} item_count=${series.size}")

            if (!saveProviderBeforeImport) {
                val existingLiveCount = database.liveStreamDao().countByProvider(providerId.value)
                val existingMovieCount = database.vodDao().countByProvider(providerId.value)
                val existingSeriesCount = database.seriesDao().countByProvider(providerId.value)
                if (
                    (live.isEmpty() && existingLiveCount > 0) ||
                    (movies.isEmpty() && existingMovieCount > 0) ||
                    (series.isEmpty() && existingSeriesCount > 0)
                ) {
                    throw EmptyCatalogResponseException("Provider returned an empty catalogue section during refresh while cached content exists.")
                }
            }

            stage = XtreamImportStage.Saving
            updateImportState(XtreamImportState.Importing(stage, displayName, live.size, movies.size, series.size))
            val now = clock.nowEpochMs()
            val existingProvider = if (!saveProviderBeforeImport) {
                database.providerDao().findById(providerId.value)
            } else {
                null
            }
            val provider = WatchioProvider(
                id = providerId,
                displayName = displayName,
                type = ProviderType.Xtream,
                serverUrl = serverUrl,
                createdAtEpochMs = existingProvider?.createdAtEpochMs ?: now,
                updatedAtEpochMs = now,
                lastRefreshAtEpochMs = now,
                enabled = existingProvider?.enabled ?: true,
            )
            if (saveProviderBeforeImport) {
                started = traceNow()
                QuickLoginBootstrapTrace.mark("quicklogin_credentials_save_started")
                credentialStore.saveXtreamCredentials(providerId.value, XtreamCredentials(username, password))
                QuickLoginBootstrapTrace.mark("quicklogin_credentials_save_completed", started)
            }
            val lastModifiedBySeriesId = series.mapNotNull { item ->
                item.lastModifiedEpochMs?.let { item.seriesId.value to it }
            }.toMap()
            var liveChanged = false
            var movieChanged = false
            var seriesChanged = false
            started = traceNow()
            QuickLoginBootstrapTrace.mark("quicklogin_provider_save_started")
            runInTransaction {
                timedRoom("provider_upsert", 1) {
                    val next = if (saveProviderBeforeImport) provider.toEntity() else
                        requireCatalogueProvider(providerId, serverUrl).copy(updatedAtEpochMs = now, lastRefreshAtEpochMs = now)
                    database.providerDao().upsert(next)
                }
                val liveCatChanged = timedRoom("live_categories_replace", liveCategories.size) {
                    database.categoryDao().replaceCategoriesWithDiff(providerId.value, ContentType.Live.persisted, liveCategories.map { it.toEntity() })
                }
                val vodCatChanged = timedRoom("movie_categories_replace", vodCategories.size) {
                    database.categoryDao().replaceCategoriesWithDiff(providerId.value, ContentType.Movie.persisted, vodCategories.map { it.toEntity() })
                }
                val seriesCatChanged = timedRoom("series_categories_replace", seriesCategories.size) {
                    database.categoryDao().replaceCategoriesWithDiff(providerId.value, ContentType.Series.persisted, seriesCategories.map { it.toEntity() })
                }
                val liveStreamsChanged = timedRoom("live_replace", live.size) {
                    database.liveStreamDao().replaceLiveStreamsWithDiff(providerId.value, live.map { it.toEntity(now) })
                }
                val vodStreamsChanged = timedRoom("movies_replace", movies.size) {
                    database.vodDao().replaceMoviesWithDiff(providerId.value, movies.map { it.toEntity(now) })
                }
                val seriesRowsChanged = timedRoom("series_replace", series.size) {
                    database.seriesDao().replaceSeriesWithDiff(providerId.value, series.map { it.toEntity(now) }, lastModifiedBySeriesId)
                }
                liveChanged = liveCatChanged || liveStreamsChanged
                movieChanged = vodCatChanged || vodStreamsChanged
                seriesChanged = seriesCatChanged || seriesRowsChanged
            }
            QuickLoginBootstrapTrace.mark("quicklogin_provider_save_completed", started, "category_count=${liveCategories.size + vodCategories.size + seriesCategories.size} live_count=${live.size} movie_count=${movies.size} series_count=${series.size}")
            onLiveUpdated?.invoke(providerId)
            onMoviesUpdated?.invoke(providerId)
            onSeriesUpdated?.invoke(providerId)
            if (saveProviderBeforeImport) {
                started = traceNow()
                QuickLoginBootstrapTrace.mark("quicklogin_provider_select_started")
                settingsRepository.setSelectedProviderId(providerId)
                QuickLoginBootstrapTrace.mark("quicklogin_provider_select_completed", started)
                settingsRepository.setDeviceModeOnboardingCompleted(true)
            }
            settingsRepository.setProviderExpiryEpochMs(providerId, auth.expiration?.toLongOrNull()?.let { it * 1_000L })
            settingsRepository.persistAccountMetadata(providerId, auth)
            settingsRepository.setSectionRefreshEpochMs(providerId, ContentType.Live, now)
            settingsRepository.setSectionRefreshEpochMs(providerId, ContentType.Movie, now)
            settingsRepository.setSectionRefreshEpochMs(providerId, ContentType.Series, now)
            val changedSections = buildSet {
                if (liveChanged) add(ContentType.Live)
                if (movieChanged) add(ContentType.Movie)
                if (seriesChanged) add(ContentType.Series)
            }
            val success = XtreamImportState.Success(
                providerId = providerId,
                liveCount = live.size,
                movieCount = movies.size,
                seriesCount = series.size,
                changedSections = changedSections,
            )
            updateImportState(success)
            return success
        } catch (cancellation: CancellationException) {
            if (saveProviderBeforeImport) credentialStore.deleteProviderSecrets(providerId.value)
            throw cancellation
        } catch (throwable: Throwable) {
            if (saveProviderBeforeImport) credentialStore.deleteProviderSecrets(providerId.value)
            val failure = XtreamImportState.Failure(stage, throwable.safeMessage())
            updateImportState(failure)
            if (throwable is EmptyCatalogResponseException) {
                throw throwable
            }
            if (throwable is EndpointAttemptFailure) {
                throw throwable
            }
            throw IllegalStateException(failure.message, throwable)
        }
    }

    suspend fun counts(providerId: ProviderId): XtreamCatalogCounts = XtreamCatalogCounts(
        liveCount = database.liveStreamDao().countByProvider(providerId.value),
        movieCount = database.vodDao().countByProvider(providerId.value),
        seriesCount = database.seriesDao().countByProvider(providerId.value),
    )

    private suspend fun ensureNotDuplicate(serverUrl: String, username: String) {
        val candidates = database.providerDao().findByTypeAndServer(ProviderType.Xtream.persisted, serverUrl)
        val duplicate = candidates.any { provider ->
            credentialStore.getXtreamCredentials(provider.id)?.username == username
        }
        if (duplicate) throw DuplicateXtreamProviderException()
    }

    private suspend fun findExistingProvider(serverUrl: String, username: String) =
        database.providerDao().findByTypeAndServer(ProviderType.Xtream.persisted, serverUrl).firstOrNull { provider ->
            credentialStore.getXtreamCredentials(provider.id)?.username == username
        }

    private suspend fun ensureNoManagedDuplicate(username: String) {
        val duplicate = database.providerDao().getAll().asSequence()
            .filter { it.type == ProviderType.Xtream.persisted && it.id.startsWith(MANAGED_PROVIDER_PREFIX) }
            .any { provider -> credentialStore.getXtreamCredentials(provider.id)?.username.equals(username, ignoreCase = true) }
        if (duplicate) throw DuplicateXtreamProviderException()
    }

    private suspend fun resolveProviderEndpoint(provider: WatchioProvider, credentials: XtreamCredentials): Pair<String, XtreamAuthInfo?> {
        val current = provider.serverUrl ?: throw IllegalArgumentException("Provider has no server URL.")
        if (!provider.id.value.startsWith(MANAGED_PROVIDER_PREFIX)) return current to null
        val manager = endpointManager
            ?: throw IllegalStateException("Watchio couldn't reach the service configuration. Please try again.")
        val selected = manager.resolveCatalogueAccount(provider.id, current) { url ->
            authenticateEndpoint(url, credentials.username, credentials.password)
        }
        if (selected.endpoint.url != current) {
            runInTransaction {
                val currentRow = requireCatalogueProvider(provider.id, current)
                database.providerDao().upsert(currentRow.copy(serverUrl = selected.endpoint.url, updatedAtEpochMs = clock.nowEpochMs()))
            }
        }
        return selected.endpoint.url to selected.value
    }

    private suspend fun authenticateEndpoint(serverUrl: String, username: String, password: String): XtreamAuthInfo {
        return try {
            val auth = timedRequest("player_api_authentication") { api(serverUrl).playerInfo(username, password) }.toAuthInfo()
            requireAuthorizedAccount(auth)
        } catch (failure: EndpointAttemptFailure.Account) {
            throw failure
        } catch (failure: HttpException) {
            if (failure.code() == 401 || failure.code() == 403) throw EndpointAttemptFailure.Account("Username or password is incorrect.")
            throw EndpointAttemptFailure.Unavailable(failure)
        } catch (failure: IOException) {
            throw EndpointAttemptFailure.Unavailable(failure)
        }
    }

    private fun api(serverUrl: String): XtreamApi =
        retrofitFactory(serverUrl.toHttpUrl().newBuilder().addPathSegment("").build().toString())
            .create(XtreamApi::class.java)

    private companion object {
        const val MANAGED_PROVIDER_PREFIX = "xtream-managed-"
    }

    private suspend fun <T> timedRequest(type: String, block: suspend () -> T): T {
        val started = traceNow()
        QuickLoginBootstrapTrace.mark("quicklogin_network_request_started", metadata = "request_type=$type")
        return runCatching { block() }
            .onSuccess { result ->
                val count = (result as? Collection<*>)?.size?.let { " item_count=$it" }.orEmpty()
                QuickLoginBootstrapTrace.mark("quicklogin_network_request_completed", started, "request_type=$type success=true$count")
            }
            .onFailure {
                QuickLoginBootstrapTrace.mark("quicklogin_network_request_completed", started, "request_type=$type success=false")
            }
            .getOrThrow()
    }

    private fun requireAuthorizedAccount(auth: XtreamAuthInfo): XtreamAuthInfo =
        when (val result = classifyAccountValidation(auth, clock.nowEpochMs())) {
            AccountValidationResult.Active -> auth
            is AccountValidationResult.Blocked -> throw EndpointAttemptFailure.Account(result.message, result.reason)
            is AccountValidationResult.Retryable -> throw EndpointAttemptFailure.Unavailable(IllegalStateException(result.message))
        }

    suspend fun addProviderTwoPhase(input: XtreamCredentialsInput): XtreamImportState.Success =
        addProviderTwoPhaseInternal(input)

    private suspend fun addProviderTwoPhaseInternal(
        input: XtreamCredentialsInput,
    ): XtreamImportState.Success = withContext(Dispatchers.IO) {
        val name = input.displayName.trim().takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Provider name is required.")
        val username = input.username.trim().takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Username is required.")
        val password = input.password.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Password is required.")

        val managedId = if (input.managed) ProviderId("$MANAGED_PROVIDER_PREFIX${UUID.randomUUID()}") else null
        val managedSelection = if (managedId != null) {
            ensureNoManagedDuplicate(username)
            val manager = endpointManager
                ?: throw IllegalStateException("Watchio couldn't reach the service configuration. Please try again.")
            manager.resolveManagedLogin(managedId, XtreamCredentials(username, password), clock::nowEpochMs, ::api)
        } else null
        val normalizedUrl = managedSelection?.endpoint?.url ?: XtreamUrlNormalizer.normalize(input.serverUrl.orEmpty())
            ?: throw IllegalArgumentException("Enter a valid server URL.")
        val existing = if (input.managed) null else findExistingProvider(normalizedUrl, username)
        val providerId = managedId ?: existing?.let { ProviderId(it.id) } ?: ProviderId("xtream-${UUID.randomUUID()}")
        val previousCredentials = existing?.let { credentialStore.getXtreamCredentials(it.id) }
        var credentialsSaved = false
        var providerCreated = false
        try {
            val api = api(normalizedUrl)
            var started = traceNow()
            QuickLoginBootstrapTrace.mark("quicklogin_auth_started")
            val auth = managedSelection?.value?.auth ?: timedRequest("player_api_authentication") { api.playerInfo(username, password) }.toAuthInfo()
            requireAuthorizedAccount(auth)
            QuickLoginBootstrapTrace.mark("quicklogin_auth_completed", started)

            started = traceNow()
            QuickLoginBootstrapTrace.mark("quicklogin_credentials_save_started")
            credentialStore.saveXtreamCredentials(providerId.value, XtreamCredentials(username, password))
            credentialsSaved = true
            QuickLoginBootstrapTrace.mark("quicklogin_credentials_save_completed", started)

            val now = clock.nowEpochMs()
            val provider = WatchioProvider(
                id = providerId,
                displayName = name,
                type = ProviderType.Xtream,
                serverUrl = normalizedUrl,
                createdAtEpochMs = existing?.createdAtEpochMs ?: now,
                updatedAtEpochMs = now,
                lastRefreshAtEpochMs = existing?.lastRefreshAtEpochMs,
                enabled = true,
            )
            started = traceNow()
            QuickLoginBootstrapTrace.mark("quicklogin_provider_save_started")
            database.providerDao().upsert(provider.toEntity())
            providerCreated = existing == null
            QuickLoginBootstrapTrace.mark("quicklogin_provider_save_completed", started, "row_count=1 reused=${existing != null}")

            started = traceNow()
            QuickLoginBootstrapTrace.mark("quicklogin_live_sync_started")
            val liveCategories = managedSelection?.value?.categories ?: timedRequest("live_categories") {
                readXtreamCatalogue(XtreamCategoryDto.serializer(), { api.liveCategories(username, password) }) { index, dto -> dto.toDomain(providerId, ContentType.Live, index) }
            }
            val live = managedSelection?.value?.channels ?: timedRequest("live_streams") {
                readXtreamCatalogue(XtreamLiveStreamDto.serializer(), { api.liveStreams(username, password) }) { index, dto -> dto.toDomain(providerId, index) }
            }
            val existingLiveCount = database.liveStreamDao().countByProvider(providerId.value)
            if (live.isEmpty() && existingLiveCount > 0) {
                throw EmptyCatalogResponseException("Provider returned an empty Live TV catalogue while cached content exists.")
            }
            var liveChanged = false
            runInTransaction {
                val catChanged = database.categoryDao().replaceCategoriesWithDiff(providerId.value, ContentType.Live.persisted, liveCategories.map { it.toEntity() })
                val streamsChanged = database.liveStreamDao().replaceLiveStreamsWithDiff(providerId.value, live.map { it.toEntity(now) })
                liveChanged = catChanged || streamsChanged
                database.providerDao().upsert(provider.copy(lastRefreshAtEpochMs = now).toEntity())
            }
            onLiveUpdated?.invoke(providerId)
            QuickLoginBootstrapTrace.mark("quicklogin_live_sync_completed", started, "category_count=${liveCategories.size} item_count=${live.size}")

            started = traceNow()
            QuickLoginBootstrapTrace.mark("quicklogin_provider_select_started")
            settingsRepository.setProviderExpiryEpochMs(providerId, auth.expiration?.toLongOrNull()?.let { it * 1_000L })
            settingsRepository.persistAccountMetadata(providerId, auth)
            settingsRepository.setDeviceModeOnboardingCompleted(true)
            settingsRepository.setSectionRefreshEpochMs(providerId, ContentType.Live, now)
            startDeferredCatalogSync(providerId, api, username, password)
            settingsRepository.setSelectedProviderId(providerId)
            QuickLoginBootstrapTrace.mark("quicklogin_provider_select_completed", started)

            XtreamImportState.Success(
                providerId = providerId,
                liveCount = live.size,
                movieCount = 0,
                seriesCount = 0,
                changedSections = if (liveChanged) setOf(ContentType.Live) else emptySet(),
            ).also { _state.value = it }
        } catch (throwable: Throwable) {
            if (providerCreated) runInTransaction { database.providerDao().deleteProviderAndCatalog(providerId.value) }
            if (credentialsSaved) {
                if (previousCredentials == null) credentialStore.deleteProviderSecrets(providerId.value)
                else credentialStore.saveXtreamCredentials(providerId.value, previousCredentials)
            }
            throw throwable
        }
    }

    private fun startDeferredCatalogSync(providerId: ProviderId, api: XtreamApi, username: String, password: String) {
        synchronized(deferredJobs) {
            if (deferredJobs[providerId]?.isActive == true) return
            setCatalogSyncState(providerId, ContentType.Movie, CatalogSyncState.Syncing)
            setCatalogSyncState(providerId, ContentType.Series, CatalogSyncState.Syncing)
            deferredJobs[providerId] = backgroundScope.launch {
                onDeferredSyncStarted?.invoke(providerId)
                QuickLoginBootstrapTrace.mark("quicklogin_deferred_sync_started")
                try {
                    coroutineScope {
                        val movies = async { syncDeferredMovies(providerId, api, username, password) }
                        val series = async { syncDeferredSeries(providerId, api, username, password) }
                        synchronized(deferredJobs) {
                            deferredMovieJobs[providerId] = movies
                            deferredSeriesJobs[providerId] = series
                        }
                        movies.await()
                        series.await()
                    }
                } finally {
                    synchronized(deferredJobs) {
                        deferredMovieJobs.remove(providerId)
                        deferredSeriesJobs.remove(providerId)
                    }
                    QuickLoginBootstrapTrace.finishDeferredSync()
                }
            }
        }
    }

    internal suspend fun awaitDeferredCatalogSync(providerId: ProviderId) {
        synchronized(deferredJobs) { deferredJobs[providerId] }?.join()
    }

    private suspend fun syncDeferredMovies(
        providerId: ProviderId,
        api: XtreamApi,
        username: String,
        password: String,
    ): Result<XtreamImportState.Success> {
        val started = traceNow()
        QuickLoginBootstrapTrace.mark("quicklogin_movies_background_started")
        return runCatching {
            val categories = timedRequest("vod_categories") {
                readXtreamCatalogue(XtreamCategoryDto.serializer(), { api.vodCategories(username, password) }) { index, dto -> dto.toDomain(providerId, ContentType.Movie, index) }
            }
            val movies = timedRequest("vod_streams") {
                readXtreamCatalogue(XtreamVodStreamDto.serializer(), { api.vodStreams(username, password) }) { index, dto -> dto.toDomain(providerId, index) }
            }
            val existingCount = database.vodDao().countByProvider(providerId.value)
            if (movies.isEmpty() && existingCount > 0) {
                throw EmptyCatalogResponseException("Provider returned an empty Movies catalogue while cached content exists.")
            }
            val now = clock.nowEpochMs()
            var changed = false
            runInTransaction {
                val catChanged = database.categoryDao().replaceCategoriesWithDiff(providerId.value, ContentType.Movie.persisted, categories.map { it.toEntity() })
                val moviesChanged = database.vodDao().replaceMoviesWithDiff(providerId.value, movies.map { it.toEntity(now) })
                changed = catChanged || moviesChanged
            }
            onMoviesUpdated?.invoke(providerId)
            settingsRepository.setSectionRefreshEpochMs(providerId, ContentType.Movie, now)
            setCatalogSyncState(providerId, ContentType.Movie, CatalogSyncState.Ready)
            QuickLoginBootstrapTrace.mark("quicklogin_movies_background_completed", started, "success=true item_count=${movies.size}")
            XtreamImportState.Success(
                providerId = providerId,
                liveCount = 0,
                movieCount = movies.size,
                seriesCount = 0,
                changedSections = if (changed) setOf(ContentType.Movie) else emptySet(),
            )
        }.onFailure {
            setCatalogSyncState(providerId, ContentType.Movie, CatalogSyncState.Failed)
            QuickLoginBootstrapTrace.mark("quicklogin_movies_background_completed", started, "success=false")
        }
    }

    private suspend fun syncDeferredSeries(
        providerId: ProviderId,
        api: XtreamApi,
        username: String,
        password: String,
    ): Result<XtreamImportState.Success> {
        val started = traceNow()
        QuickLoginBootstrapTrace.mark("quicklogin_series_background_started")
        return runCatching {
            val categories = timedRequest("series_categories") {
                readXtreamCatalogue(XtreamCategoryDto.serializer(), { api.seriesCategories(username, password) }) { index, dto -> dto.toDomain(providerId, ContentType.Series, index) }
            }
            val series = timedRequest("series_list") {
                readXtreamCatalogue(XtreamSeriesDto.serializer(), { api.series(username, password) }) { index, dto -> dto.toDomain(providerId, index) }
            }
            val existingCount = database.seriesDao().countByProvider(providerId.value)
            if (series.isEmpty() && existingCount > 0) {
                throw EmptyCatalogResponseException("Provider returned an empty Series catalogue while cached content exists.")
            }
            val lastModifiedBySeriesId = series.mapNotNull { item ->
                item.lastModifiedEpochMs?.let { item.seriesId.value to it }
            }.toMap()
            val now = clock.nowEpochMs()
            var changed = false
            runInTransaction {
                val catChanged = database.categoryDao().replaceCategoriesWithDiff(providerId.value, ContentType.Series.persisted, categories.map { it.toEntity() })
                val seriesChanged = database.seriesDao().replaceSeriesWithDiff(providerId.value, series.map { it.toEntity(now) }, lastModifiedBySeriesId)
                changed = catChanged || seriesChanged
            }
            onSeriesUpdated?.invoke(providerId)
            settingsRepository.setSectionRefreshEpochMs(providerId, ContentType.Series, now)
            setCatalogSyncState(providerId, ContentType.Series, CatalogSyncState.Ready)
            QuickLoginBootstrapTrace.mark("quicklogin_series_background_completed", started, "success=true item_count=${series.size}")
            XtreamImportState.Success(
                providerId = providerId,
                liveCount = 0,
                movieCount = 0,
                seriesCount = series.size,
                changedSections = if (changed) setOf(ContentType.Series) else emptySet(),
            )
        }.onFailure {
            setCatalogSyncState(providerId, ContentType.Series, CatalogSyncState.Failed)
            QuickLoginBootstrapTrace.mark("quicklogin_series_background_completed", started, "success=false")
        }
    }

    private fun setCatalogSyncState(providerId: ProviderId, contentType: ContentType, state: CatalogSyncState) {
        _catalogSyncStates.update { it + (CatalogSyncKey(providerId, contentType) to state) }
    }

    private fun traceNow(): Long = try {
        QuickLoginBootstrapTrace.now()
    } catch (_: RuntimeException) {
        0L
    }

    private suspend fun <T> timedRoom(operation: String, rowCount: Int, block: suspend () -> T): T {
        val started = traceNow()
        return block().also {
            QuickLoginBootstrapTrace.mark("quicklogin_room_operation_completed", started, "operation=$operation row_count=$rowCount")
        }
    }

    private fun Throwable.safeMessage(): String = when (this) {
        is EndpointAttemptFailure.Account -> message ?: "This account cannot sign in."
        is EndpointAttemptFailure.Unavailable -> "Unable to connect to provider."
        is DuplicateXtreamProviderException -> "Provider appears to already exist."
        is EmptyCatalogResponseException -> message ?: "Provider returned an empty catalogue while cached content exists."
        is SocketTimeoutException -> "Connection timed out."
        is IOException -> "Unable to connect to provider."
        is HttpException -> when (code()) {
            401, 403 -> "Incorrect username or password."
            in 500..599 -> "Provider server error."
            else -> "Unable to connect to provider."
        }
        is IllegalArgumentException -> message ?: "Provider returned an invalid response."
        else -> "Provider returned an invalid response."
    }
}

private suspend fun SettingsRepository.persistAccountMetadata(providerId: ProviderId, auth: XtreamAuthInfo) {
    setProviderExpiryEpochMs(providerId, auth.expiration?.toLongOrNull()?.let { it * 1_000L })
    setXtreamAccountMetadata(
        providerId,
        XtreamAccountMetadata(
            status = auth.status?.trim()?.takeIf { it.isNotBlank() },
            maxConnections = auth.maxConnections?.trim()?.takeIf { it.isNotBlank() },
            activeConnections = auth.activeConnections?.trim()?.takeIf { it.isNotBlank() },
            allowedOutputFormats = auth.allowedOutputFormats.mapNotNull { it.trim().takeIf(String::isNotBlank) },
        ),
    )
}

internal fun classifyAccountValidation(auth: XtreamAuthInfo, nowEpochMs: Long): AccountValidationResult {
    val status = auth.status?.trim()?.lowercase().orEmpty()
    val expiryEpochMs = auth.expiration?.toLongOrNull()?.times(1_000L)
    val expired = expiryEpochMs != null && expiryEpochMs > 0L && expiryEpochMs <= nowEpochMs
    return when {
        !auth.authenticated -> AccountValidationResult.Blocked(
            "This account cannot sign in. Please renew your subscription or use another account.",
        )
        expired || "expired" in status -> AccountValidationResult.Blocked(
            "Your account has expired. Please renew your subscription or sign in with another account.",
            AccountBlockReason.Expired,
        )
        "disabled" in status -> AccountValidationResult.Blocked(
            "Your account is disabled. Please contact your provider or sign in with another account.",
            AccountBlockReason.Disabled,
        )
        "revoked" in status || "banned" in status -> AccountValidationResult.Blocked(
            "Your account access has been revoked. Please contact your provider or sign in with another account.",
            AccountBlockReason.Revoked,
        )
        auth.authenticated && (status.isBlank() || status == "active") -> AccountValidationResult.Active
        else -> AccountValidationResult.Retryable(
            "Watchio could not confirm this account's status. Please retry.",
        )
    }
}
