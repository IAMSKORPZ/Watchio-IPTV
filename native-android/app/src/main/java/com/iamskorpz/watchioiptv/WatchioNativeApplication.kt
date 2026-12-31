package com.iamskorpz.watchioiptv

import android.annotation.SuppressLint
import android.app.Application
import coil.ImageLoader
import coil.imageLoader
import kotlinx.coroutines.flow.first
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.iamskorpz.watchioiptv.core.di.AppContainer
import com.iamskorpz.watchioiptv.ui.components.HeaderBranding
import com.iamskorpz.watchioiptv.feature.backup.BackupRecoveryStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@SuppressLint("UnsafeOptInUsageError")
class WatchioNativeApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    internal val branding by lazy {
        if (BuildConfig.UPDATE_CHANNEL in setOf("dev", "local", "stable")) {
            HeaderBranding(noBackupFilesDir, container.networkModule.okHttpClient)
        } else null
    }

    internal fun refreshBranding() {
        appScope.launch { branding?.refresh(foreground = true) }
    }

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch(Dispatchers.IO) {
            try {
                if (container.settingsRepository.playerSettings.first().general.autoClean) {
                    clearArtworkCache()
                }
            } catch (_: java.io.IOException) {
                // Optional cleanup can wait until the next launch if storage is unavailable.
            }
        }
        appScope.launch {
            val logos = branding ?: return@launch
            container.catalogRefreshCoordinator.updates.collect { logos.refresh(foreground = false) }
        }
        appScope.launch(Dispatchers.IO) {
            container.backupRepository.recoverInterruptedRestore()
            if (container.backupRepository.recoveryStatus.value == BackupRecoveryStatus.READY) {
                container.offlineMovieDownloadRepository.reconcile()
            }
        }
        appScope.launch {
            combine(
                container.settingsRepository.epgAutoRefreshEnabled,
                container.settingsRepository.epgRefreshInterval,
                container.backupRepository.recoveryStatus,
            ) { enabled, interval, recoveryStatus -> Triple(enabled, interval, recoveryStatus) }
                .distinctUntilChanged()
                .collect { (enabled, interval, recoveryStatus) ->
                    if (recoveryStatus == BackupRecoveryStatus.READY) {
                        container.epgAutoRefreshScheduler.apply(enabled, interval)
                    }
                }
        }
    }

    suspend fun clearArtworkCache() = kotlinx.coroutines.withContext(Dispatchers.IO) {
        imageLoader.memoryCache?.clear()
        imageLoader.diskCache?.clear()
        Unit
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            }
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
    }
}
