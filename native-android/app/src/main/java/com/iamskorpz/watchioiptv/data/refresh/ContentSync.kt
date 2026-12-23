package com.iamskorpz.watchioiptv.data.refresh

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.iamskorpz.watchioiptv.BuildConfig
import com.iamskorpz.watchioiptv.core.di.AppContainer
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.domain.model.ContentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal val syncSections = listOf(ContentType.Live, ContentType.Movie, ContentType.Series)

internal fun needsImport(lastSuccess: Long?, installedAt: Long, manual: Boolean): Boolean =
    manual || lastSuccess == null || lastSuccess <= 0 || lastSuccess < installedAt

internal fun nextRefresh(lastSuccess: Long?, hours: Int): Long? =
    lastSuccess?.plus(hours * 3_600_000L)

data class Preparation(
    val stage: String = "Checking saved content",
    val completed: Int = 0,
    val counts: List<Int> = emptyList(),
    val failed: Boolean = false,
    val cached: Boolean = false,
    val ready: Boolean = false,
)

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
    private val markers by lazy { context.getSharedPreferences("content_preparation", Context.MODE_PRIVATE) }
    private val installedAt by lazy { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime }

    private suspend fun key(id: ProviderId): String {
        val row = checkNotNull(database.providerDao().findById(id.value))
        check(row.enabled)
        return "${id.value}:${row.createdAtEpochMs}"
    }

    private fun completed(key: String) = markers.getInt(key, -1) == BuildConfig.VERSION_CODE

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
        report: (Preparation) -> Unit,
    ) = withContext(Dispatchers.IO) {
        lock.withLock {
            var state = Preparation()
            fun publish(next: Preparation) {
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
                if (!manual && completed(marker)) {
                    publish(state.copy(ready = true))
                    return@withLock
                }
                publish(state.copy(stage = "Finishing account import"))
                xtream.awaitDeferredCatalogSync(id)
                val existing = counts()
                publish(state.copy(counts = existing, cached = existing.any { it > 0 }))
                val labels = listOf("Live TV", "Movies", "TV Shows")
                for ((index, section) in syncSections.withIndex()) {
                    stillSelected()
                    publish(state.copy(stage = labels[index], completed = index))
                    val last = settings.observeSectionRefreshEpochMs(id, section).first()
                    if (needsImport(last, installedAt, manual)) {
                        catalog.refreshSection(id, section).getOrThrow()
                    }
                    val current = counts()
                    publish(state.copy(counts = current, cached = current.any { it > 0 }, completed = index + 1))
                }
                stillSelected()
                publish(state.copy(stage = "TV Guide", completed = 3))
                if (settings.epgAutoRefreshEnabled.first() || manual) {
                    val last = guide.latestSuccessForProvider(id.value)
                    if (needsImport(last, installedAt, manual)) guide.refreshProvider(id.value)
                }
                stillSelected()
                publish(state.copy(stage = "Preparing search", completed = 4))
                search.warm(id)
                stillSelected()
                check(marker == key(id))
                check(markers.edit().putInt(marker, BuildConfig.VERSION_CODE).commit())
                preparedThisLaunch = id
                publish(state.copy(stage = "Content ready", ready = true, completed = 5))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                publish(state.copy(failed = true))
            }
        }
    }
}
