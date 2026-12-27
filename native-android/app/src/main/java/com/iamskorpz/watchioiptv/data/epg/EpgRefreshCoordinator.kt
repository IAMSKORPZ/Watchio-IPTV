package com.iamskorpz.watchioiptv.data.epg

import com.iamskorpz.watchioiptv.core.database.WatchioDatabase
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException

data class EpgRefreshSummary(
    val refreshedProviders: Int,
    val failedProviders: Int,
)

internal fun retryGuideDue(cutoff: Long, success: Long?, error: Long?) =
    success == null || success <= cutoff || (error != null && error >= success)

open class EpgRefreshCoordinator(
    private val database: WatchioDatabase? = null,
    private val epgRepository: EpgRepository? = null,
) {
    private val active = ConcurrentHashMap<String, CompletableDeferred<EpgImportResult>>()

    open suspend fun refreshAllEnabledProviders(): EpgRefreshSummary = refreshDueProviders(null)

    internal suspend fun refreshDueProviders(retryCutoff: Long?): EpgRefreshSummary {
        val db = database ?: return EpgRefreshSummary(0, 0)
        val providers = db.providerDao().getAll().filter { it.enabled }
        var success = 0
        var failure = 0
        providers.forEach { provider ->
            try {
                if (retryCutoff != null) {
                    val sources = db.epgDao().getSources(provider.id).filter { it.enabled }
                    val success = sources.mapNotNull { it.lastSuccessAtEpochMs }.maxOrNull()
                    val error = sources.mapNotNull { it.lastErrorAtEpochMs }.maxOrNull()
                    if (!retryGuideDue(retryCutoff, success, error)) return@forEach
                }
                refreshProvider(provider.id)
                success++
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failure++
            }
        }
        return EpgRefreshSummary(success, failure)
    }

    open suspend fun refreshProvider(providerId: String): EpgImportResult {
        val shared = CompletableDeferred<EpgImportResult>()
        active.putIfAbsent(providerId, shared)?.let { return it.await() }
        try {
            val result = epgRepository?.refresh(providerId) ?: EpgImportResult(providerId, 0, 0)
            shared.complete(result)
            return result
        } catch (error: Throwable) {
            shared.completeExceptionally(error)
            throw error
        } finally {
            active.remove(providerId, shared)
        }
    }

    open suspend fun latestSuccessForProvider(providerId: String?): Long? =
        providerId?.let { database?.epgDao()?.latestSuccess(it) }

}
