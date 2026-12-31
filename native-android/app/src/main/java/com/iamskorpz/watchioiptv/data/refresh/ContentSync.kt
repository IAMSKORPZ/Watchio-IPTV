package com.iamskorpz.watchioiptv.data.refresh

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.iamskorpz.watchioiptv.BuildConfig
import com.iamskorpz.watchioiptv.core.di.AppContainer
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.domain.model.ContentType
import com.iamskorpz.watchioiptv.data.xtream.EndpointAttemptFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal val syncSections = listOf(ContentType.Live, ContentType.Movie, ContentType.Series)
internal const val PREPARATION_STORE = "content_preparation"

internal fun needsImport(lastSuccess: Long?, installedAt: Long, manual: Boolean): Boolean =
    manual || lastSuccess == null || lastSuccess <= 0 || lastSuccess < installedAt

internal fun nextRefresh(lastSuccess: Long?, hours: Int): Long? =
    lastSuccess?.plus(hours * 3_600_000L)

internal fun sectionDue(last: Long?, now: Long, intervalMs: Long) =
    last == null || last <= 0L || now - last >= intervalMs

internal fun startupSections(times: List<Long?>, enabled: Boolean, now: Long, hours: Int) =
    syncSections.filterIndexed { index, _ ->
        enabled && sectionDue(times[index], now, hours * 3_600_000L)
    }

internal fun localCheckpoint(last: Long?, rows: Int, emptyReceipt: Long): Long =
    last?.takeIf { it > 0 && (rows > 0 || emptyReceipt == it) } ?: 0L

internal suspend fun guideAvailable(refresh: suspend () -> Unit): Boolean = try {
    refresh()
    true
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    false
}

internal fun hasSavedCatalogue(version: Int, counts: List<Int>, stamps: List<Long?>): Boolean =
    version > 0 && counts.size == syncSections.size && counts.any { it > 0 } &&
        counts.indices.all { counts[it] == 0 || (stamps.getOrNull(it) ?: 0L) > 0L }

// Diagnostics only. Slow progress never changes navigation or cancels an import.
internal suspend fun observePreparationWait(
    onWait: (overdue: Boolean) -> Unit,
    prepare: suspend () -> Unit,
) = coroutineScope {
    val timer = launch {
        delay(30_000L)
        onWait(false)
        delay(60_000L)
        onWait(true)
    }
    try {
        prepare()
    } finally {
        timer.cancel()
    }
}

data class Preparation(
    val stage: String = "Checking saved content",
    val completed: Int = 0,
    val counts: List<Int> = emptyList(),
    val failed: Boolean = false,
    val cached: Boolean = false,
    val ready: Boolean = false,
    val guideUnavailable: Boolean = false,
    val dueOnly: Boolean = false,
)

internal fun preparationFailure(error: Exception): String = when (error) {
    is EndpointAttemptFailure.Account -> "account"
    is EndpointAttemptFailure.Unavailable -> "unavailable"
    is retrofit2.HttpException -> "http-${error.code()}"
    is java.net.SocketTimeoutException -> "timeout"
    is java.net.UnknownHostException -> "dns"
    is java.net.ConnectException -> "connect"
    is javax.net.ssl.SSLException -> "tls"
    is java.net.ProtocolException -> "protocol"
    is java.net.SocketException -> "socket"
    is java.io.EOFException -> "eof"
    is java.io.InterruptedIOException -> "interrupted-io"
    is java.util.zip.ZipException -> "compression"
    is java.io.FileNotFoundException -> "file-unavailable"
    is kotlinx.serialization.SerializationException -> "malformed"
    is EmptyCatalogResponseException -> "empty"
    is android.database.sqlite.SQLiteException -> "database"
    is java.io.IOException -> "io"
    else -> "unexpected"
}

/** Section timestamps are durable checkpoints. The completion marker belongs only to this installation. */
class ContentSync internal constructor(
    private val context: Context,
    private val database: com.iamskorpz.watchioiptv.core.database.WatchioDatabase,
    private val settings: com.iamskorpz.watchioiptv.core.datastore.WatchioSettingsRepository,
    private val xtream: com.iamskorpz.watchioiptv.data.xtream.XtreamRepository,
    private val catalog: CatalogRefreshCoordinator,
    private val guide: com.iamskorpz.watchioiptv.data.epg.EpgRefreshCoordinator,
    private val search: com.iamskorpz.watchioiptv.data.library.SearchRepository,
) {
    constructor(context: Context, app: AppContainer) : this(
        context, app.database, app.settingsRepository, app.xtreamRepository,
        app.catalogRefreshCoordinator, app.epgRefreshCoordinator, app.searchRepository,
    )
    private val lock = Mutex()
    @Volatile private var preparedThisLaunch: ProviderId? = null
    fun needsStartupRefresh(id: ProviderId) = id != preparedThisLaunch
    private val markers by lazy { context.getSharedPreferences(PREPARATION_STORE, Context.MODE_PRIVATE) }
    private val installedAt by lazy { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime }

    private suspend fun key(id: ProviderId): String {
        val row = checkNotNull(database.providerDao().findById(id.value))
        check(row.enabled)
        return "${id.value}:${row.createdAtEpochMs}"
    }

    private fun completed(key: String) = markers.getInt(key, -1) == BuildConfig.VERSION_CODE

    internal suspend fun hasCurrentCatalogue(id: ProviderId, createdAt: Long): Boolean =
        completed("${id.value}:$createdAt") && database.liveStreamDao().countByProvider(id.value) > 0 &&
            (settings.observeSectionRefreshEpochMs(id, ContentType.Live).first() ?: 0L) > 0L

    suspend fun networkAllowed(): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            (!caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) || settings.refreshOnMobile.first())
    }

    suspend fun canRefreshAutomatically(id: ProviderId): Boolean = withContext(Dispatchers.IO) {
        val row = database.providerDao().findById(id.value) ?: return@withContext false
        !lock.isLocked && row.enabled && completed("${id.value}:${row.createdAtEpochMs}") && networkAllowed()
    }

    suspend fun prepare(
        id: ProviderId,
        manual: Boolean = false,
        retryGuide: Boolean = false,
        report: (Preparation) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val started = android.os.SystemClock.elapsedRealtime()
        fun trace(stage: String) {
            android.util.Log.i("WatchioPrep", "stage=$stage elapsedMs=${android.os.SystemClock.elapsedRealtime() - started}")
        }
        trace("queued")
        lock.withLock {
            var state = Preparation()
            fun publish(next: Preparation) {
                if (next.stage != state.stage || next.ready || next.failed) {
                    trace(when {
                        next.ready -> "ready"
                        next.failed -> "failed:${next.stage}"
                        else -> next.stage
                    })
                }
                state = next
                report(next)
            }
            suspend fun stillSelected() {
                check(settings.selectedProviderId.first() == id)
            }
            suspend fun counts(): List<Int> {
                val current = xtream.counts(id)
                return listOf(current.liveCount, current.movieCount, current.seriesCount)
            }
            try {
                stillSelected()
                val marker = key(id)
                val returning = !manual && completed(marker)
                val due = if (returning) {
                    val enabled = needsStartupRefresh(id) && settings.automaticContentRefreshEnabled.first() &&
                        settings.refreshOnStart.first() && networkAllowed()
                    val times = syncSections.map { settings.observeSectionRefreshEpochMs(id, it).first() }
                    startupSections(times, enabled, System.currentTimeMillis(), settings.refreshHours.first())
                } else emptyList()
                val pendingGuide = "$marker:guidePending"
                val guideEnabled = manual || retryGuide || settings.epgAutoRefreshEnabled.first()
                val guideLast = if (guideEnabled) guide.latestSuccessForProvider(id.value) else null
                val importGuide = guideEnabled && (retryGuide || markers.getBoolean(pendingGuide, false) ||
                    (!returning && needsImport(guideLast, installedAt, manual)))
                if (returning && due.isEmpty() && !importGuide) {
                    preparedThisLaunch = id
                    publish(state.copy(ready = true))
                    return@withLock
                }
                val existing = counts()
                val version = markers.getInt(marker, -1)
                val saved = version > 0 && hasSavedCatalogue(version, existing, syncSections.map {
                    settings.observeSectionRefreshEpochMs(id, it).first()
                })
                stillSelected()
                publish(state.copy(stage = "Finishing account import", counts = existing, cached = saved, dueOnly = returning))
                xtream.awaitDeferredCatalogSync(id)
                val labels = listOf("Live TV", "Movies", "TV Shows")
                for ((index, section) in syncSections.withIndex()) {
                    if (returning && section !in due) continue
                    stillSelected()
                    publish(state.copy(stage = labels[index], completed = index))
                    val refresh = returning || needsImport(settings.observeSectionRefreshEpochMs(id, section).first(), installedAt, manual)
                    if (refresh) {
                        val trigger = if (returning) RefreshTrigger.AutomaticStartup else RefreshTrigger.Manual
                        catalog.refreshSection(id, section, trigger).getOrThrow()
                    }
                    val current = counts()
                    publish(state.copy(counts = current, cached = saved && current.any { it > 0 }, completed = index + 1))
                }
                stillSelected()
                if (returning && !importGuide) {
                    preparedThisLaunch = id
                    publish(state.copy(stage = "Content ready", ready = true))
                    return@withLock
                }
                publish(state.copy(stage = "TV Guide", completed = 3))
                val guideOk = !importGuide || guideAvailable { guide.refreshProvider(id.value) }
                stillSelected()
                publish(state.copy(stage = "Preparing search", completed = 4))
                search.warm(id)
                stillSelected()
                check(marker == key(id))
                val editor = markers.edit().putInt(marker, BuildConfig.VERSION_CODE)
                    .putBoolean(pendingGuide, !guideOk)
                // A zero-row response is valid only when this installation imported it.
                syncSections.forEachIndexed { index, section ->
                    val receipt = "$marker:empty:${section.persisted}"
                    val last = settings.observeSectionRefreshEpochMs(id, section).first()
                    if (state.counts[index] == 0 && last != null) editor.putLong(receipt, last)
                    else editor.remove(receipt)
                }
                check(editor.commit())
                preparedThisLaunch = id
                if (guideOk) {
                    publish(state.copy(stage = "Content ready", ready = true, completed = 5))
                } else {
                    publish(state.copy(stage = "TV Guide", failed = true, guideUnavailable = true, completed = 4))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                trace("${state.stage}:${preparationFailure(error)}")
                publish(state.copy(failed = true, cached = state.cached && error !is EndpointAttemptFailure.Account))
            }
        }
    }
}
