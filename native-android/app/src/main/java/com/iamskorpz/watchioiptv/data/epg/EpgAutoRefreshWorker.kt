package com.iamskorpz.watchioiptv.data.epg

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.iamskorpz.watchioiptv.WatchioNativeApplication
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import com.iamskorpz.watchioiptv.feature.backup.BackupRecoveryStatus

internal fun EpgRefreshSummary.needsRetry() = failedProviders > 0

class EpgAutoRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? WatchioNativeApplication ?: return Result.failure()
        val container = app.container
        if (container.backupRepository.recoveryStatus.first { it != BackupRecoveryStatus.RECOVERING } != BackupRecoveryStatus.READY) {
            return Result.retry()
        }
        if (!container.settingsRepository.epgAutoRefreshEnabled.first()) return Result.success()
        if (container.catalogAutoRefreshScheduler.isPlaybackCurrentlyActive() ||
            !container.contentSync.networkAllowed()
        ) return Result.retry()
        val summary = try {
            val cutoff = if (runAttemptCount == 0) null else {
                val days = container.settingsRepository.epgRefreshInterval.first().days
                System.currentTimeMillis() - java.util.concurrent.TimeUnit.DAYS.toMillis(days.toLong())
            }
            container.epgRefreshCoordinator.refreshDueProviders(cutoff)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            return Result.retry()
        } catch (_: Throwable) {
            return Result.failure()
        }
        return if (summary.needsRetry()) Result.retry() else Result.success()
    }
}
