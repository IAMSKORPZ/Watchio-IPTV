package com.iamskorpz.watchioiptv.data.downloads

import android.content.Context
import android.os.StatFs
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import com.iamskorpz.watchioiptv.core.database.OfflineDownloadDao
import com.iamskorpz.watchioiptv.core.database.OfflineDownloadEntity
import com.iamskorpz.watchioiptv.core.player.PlaybackMedia
import com.iamskorpz.watchioiptv.core.player.PlaybackSourceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.Executors
import java.net.HttpURLConnection
import java.net.URL
import java.io.File

interface OfflineDownloadsRepository {
    val downloads: Flow<List<OfflineDownloadEntity>>
    suspend fun enqueue(candidate: OfflineMovieDownloadCandidate): EnqueueResult
    suspend fun backfillMetadata(candidate: OfflineMovieDownloadCandidate)
    fun pause(downloadId: String)
    fun resume(downloadId: String)
    fun retry(downloadId: String)
    fun cancel(downloadId: String)
    fun remove(downloadId: String)
    suspend fun findById(downloadId: String): OfflineDownloadEntity?
    suspend fun completedPlayback(downloadId: String, startPositionMs: Long = 0L): PlaybackMedia?
    suspend fun hasPlayableDownloads(): Boolean
    suspend fun reconcile()
}

// A failed read is not evidence that an index entry was removed.
internal inline fun <T> downloadStorageOrNull(read: () -> T): T? = try {
    read()
} catch (_: java.io.IOException) {
    null
} catch (_: android.database.sqlite.SQLiteException) {
    null
} catch (_: SecurityException) {
    null
}

internal inline fun retryDownloadStorage(release: () -> Unit, submit: () -> Boolean) {
    // Index unavailable: retain the failed row for a subsequent retry.
    var submitted = false
    try {
        submitted = downloadStorageOrNull(submit) == true
    } finally {
        if (!submitted) release()
    }
}

internal inline fun <T : Any> finishDownloadRemoval(read: () -> T?, delete: () -> Unit, cleanup: (T) -> Unit) {
    downloadStorageOrNull {
        val record = read() ?: return@downloadStorageOrNull
        delete()
        cleanup(record)
    }
}

@UnstableApi
class OfflineMovieDownloadRepository(
    private val context: Context,
    private val dao: OfflineDownloadDao,
    val mediaStore: OfflineMediaStore,
) : OfflineDownloadsRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val enqueueMutex = Mutex()
    private val progressMutex = Mutex()
    private val pendingRetries = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    override val downloads: Flow<List<OfflineDownloadEntity>> = dao.observeAll()

    val downloadManager: DownloadManager = DownloadManager(
        context,
        mediaStore.databaseProvider,
        mediaStore.cache,
        mediaStore.downloadDataSourceFactory,
        Executors.newFixedThreadPool(MAX_PARALLEL_DOWNLOADS),
    ).apply {
        maxParallelDownloads = MAX_PARALLEL_DOWNLOADS
        minRetryCount = 2
        addListener(object : DownloadManager.Listener {
            override fun onInitialized(downloadManager: DownloadManager) {
                scope.launch { reconcile() }
            }

            override fun onDownloadChanged(
                downloadManager: DownloadManager,
                download: Download,
                finalException: Exception?,
            ) {
                pendingRetries.remove(download.request.id)
                scope.launch { persistProgress(download, finalException) }
            }

            override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) {
                pendingRetries.remove(download.request.id)
                scope.launch {
                    progressMutex.withLock {
                        finishDownloadRemoval(
                            read = { dao.findById(download.request.id) },
                            delete = { dao.delete(download.request.id) },
                        ) { record ->
                            val directory = File(mediaStore.rootDirectory, "artwork")
                            listOf("poster", "backdrop", "thumbnail").forEach { kind ->
                                if (runCatching { UUID.fromString(record.downloadId).toString() == record.downloadId }.getOrDefault(false)) {
                                    File(directory, "${record.downloadId}-$kind.img").delete()
                                }
                            }
                        }
                    }
                }
            }
        })
    }

    init {
        scope.launch { runCatching { mediaStore.pruneAbandonedArtwork(System.currentTimeMillis()) } }
        scope.launch {
            while (isActive) {
                val active = withContext(Dispatchers.Main.immediate) { downloadManager.currentDownloads }
                active.forEach { download ->
                    if (download.state == Download.STATE_DOWNLOADING) persistProgress(download, null)
                }
                delay(PROGRESS_POLL_INTERVAL_MS)
            }
        }
    }

    override suspend fun enqueue(candidate: OfflineMovieDownloadCandidate): EnqueueResult = withContext(Dispatchers.IO) {
        enqueueMutex.withLock {
        val eligibility = OfflineDownloadPolicy.evaluate(candidate)
        if (eligibility is DownloadEligibility.Denied) return@withLock EnqueueResult.Denied(eligibility.reason)
        eligibility as DownloadEligibility.Allowed

        if (candidate.providerId.isNullOrBlank() || candidate.contentId.isBlank()) {
            return@withLock EnqueueResult.Denied(DownloadDenialReason.SourceUnavailable)
        }
        dao.findByIdentity(candidate.providerId, candidate.contentId, candidate.contentType, candidate.showId)?.let {
            return@withLock EnqueueResult.AlreadyExists(it.downloadId)
        }

        val stat = StatFs(mediaStore.rootDirectory.absolutePath)
        if (!OfflineStoragePolicy.hasCapacity(stat.totalBytes, stat.availableBytes, candidate.expectedContentLength)) {
            return@withLock EnqueueResult.Denied(DownloadDenialReason.InsufficientStorage)
        }
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        dao.upsert(
            OfflineDownloadEntity(
                downloadId = id,
                providerId = candidate.providerId,
                contentId = candidate.contentId,
                title = candidate.title,
                localPosterPath = null,
                containerExtension = eligibility.extension,
                mimeType = eligibility.mimeType,
                state = OfflineDownloadState.Queued.name,
                bytesDownloaded = 0L,
                contentLength = candidate.expectedContentLength ?: -1L,
                percentDownloaded = 0f,
                failureReason = null,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
                completedAtEpochMs = null,
                contentType = candidate.contentType,
                showId = candidate.showId,
                showTitle = candidate.showTitle,
                seasonNumber = candidate.seasonNumber,
                episodeNumber = candidate.episodeNumber,
                synopsis = candidate.synopsis,
                releaseYear = candidate.releaseYear,
                genre = candidate.genre,
                rating = candidate.rating,
                runtime = candidate.runtime,
                episodeTitle = candidate.episodeTitle,
            )
        )
        val request = request(id, eligibility.mimeType)
        WatchioDownloadService.add(context, request)
        candidate.posterUrl?.takeIf { it.isNotBlank() }?.let { posterUrl ->
            scope.launch { snapshotArtwork(id, "poster", posterUrl, dao::updateLocalPoster) }
        }
        candidate.backdropUrl?.takeIf { it.isNotBlank() }?.let { backdropUrl ->
            scope.launch { snapshotArtwork(id, "backdrop", backdropUrl, dao::updateLocalBackdrop) }
        }
        candidate.thumbnailUrl?.takeIf { it.isNotBlank() }?.let { thumbnailUrl ->
            scope.launch { snapshotArtwork(id, "thumbnail", thumbnailUrl, dao::updateLocalThumbnail) }
        }
        EnqueueResult.Accepted(id)
        }
    }

    override suspend fun backfillMetadata(candidate: OfflineMovieDownloadCandidate) = withContext(Dispatchers.IO) {
        val providerId = candidate.providerId ?: return@withContext
        val record = dao.findByIdentity(providerId, candidate.contentId, candidate.contentType, candidate.showId) ?: return@withContext
        dao.updateOfflineMetadata(
            downloadId = record.downloadId,
            title = candidate.title,
            synopsis = candidate.synopsis ?: record.synopsis,
            releaseYear = candidate.releaseYear ?: record.releaseYear,
            genre = candidate.genre ?: record.genre,
            rating = candidate.rating ?: record.rating,
            runtime = candidate.runtime ?: record.runtime,
            showTitle = candidate.showTitle ?: record.showTitle,
            episodeTitle = candidate.episodeTitle ?: record.episodeTitle,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        if (record.localPosterPath == null) candidate.posterUrl?.takeIf(String::isNotBlank)?.let {
            snapshotArtwork(record.downloadId, "poster", it, dao::updateLocalPoster)
        }
        if (record.localBackdropPath == null) candidate.backdropUrl?.takeIf(String::isNotBlank)?.let {
            snapshotArtwork(record.downloadId, "backdrop", it, dao::updateLocalBackdrop)
        }
        if (record.localThumbnailPath == null) candidate.thumbnailUrl?.takeIf(String::isNotBlank)?.let {
            snapshotArtwork(record.downloadId, "thumbnail", it, dao::updateLocalThumbnail)
        }
    }

    override fun pause(downloadId: String) {
        downloadManager.setStopReason(downloadId, STOP_REASON_USER_PAUSED)
    }

    override fun resume(downloadId: String) {
        downloadManager.setStopReason(downloadId, Download.STOP_REASON_NONE)
        downloadManager.resumeDownloads()
    }

    override fun retry(downloadId: String) {
        if (!pendingRetries.add(downloadId)) return
        scope.launch {
            retryDownloadStorage(release = { pendingRetries.remove(downloadId) }) {
                var submitted = false
                progressMutex.withLock {
                    if (dao.findById(downloadId)?.state != OfflineDownloadState.Failed.name) return@withLock
                    val index = downloadManager.downloadIndex
                    val failed = index.getDownload(downloadId) ?: return@withLock
                    val damaged = failed.state == Download.STATE_COMPLETED &&
                        !mediaStore.hasPublishedMedia(downloadId, failed.contentLength)
                    if (!damaged && failed.state != Download.STATE_FAILED) return@withLock
                    mediaStore.resetInvalidPartial(downloadId, invalidCompletion = damaged)
                    val latest = index.getDownload(downloadId) ?: return@withLock
                    if (latest.state != failed.state || latest.updateTimeMs != failed.updateTimeMs) return@withLock
                    withContext(Dispatchers.Main.immediate) {
                        if (downloadManager.currentDownloads.any { it.request.id == downloadId }) return@withContext
                        downloadManager.addDownload(failed.request, Download.STOP_REASON_NONE)
                        submitted = true
                        downloadManager.resumeDownloads()
                    }
                }
                submitted
            }
        }
    }

    override fun cancel(downloadId: String) = WatchioDownloadService.remove(context, downloadId)

    override fun remove(downloadId: String) = WatchioDownloadService.remove(context, downloadId)

    override suspend fun findById(downloadId: String): OfflineDownloadEntity? = withContext(Dispatchers.IO) {
        dao.findById(downloadId)
    }

    override suspend fun completedPlayback(downloadId: String, startPositionMs: Long): PlaybackMedia? =
        withContext(Dispatchers.IO) {
            val record = dao.findById(downloadId) ?: return@withContext null
            if (record.state != OfflineDownloadState.Completed.name || !verifiedMedia(downloadId)) {
                return@withContext null
            }
            PlaybackMedia(
                url = OfflineMediaStore.opaqueUri(downloadId).toString(),
                title = record.title,
                startPositionMs = startPositionMs,
                isLive = false,
                sourceType = PlaybackSourceType.OfflineCache,
                cacheKey = OfflineMediaStore.cacheKey(downloadId),
                mimeType = record.mimeType,
            )
        }

    override suspend fun hasPlayableDownloads(): Boolean = withContext(Dispatchers.IO) {
        downloadStorageOrNull { dao.getAll() }.orEmpty().asSequence()
            .filter { it.state == OfflineDownloadState.Completed.name }
            .any { verifiedMedia(it.downloadId) }
    }

    private fun verifiedMedia(id: String) = downloadStorageOrNull {
        downloadManager.downloadIndex.getDownload(id)?.let {
            it.state == Download.STATE_COMPLETED && mediaStore.hasPublishedMedia(id, it.contentLength)
        }
    } == true

    override suspend fun reconcile() = withContext(Dispatchers.IO) {
        if (!withContext(Dispatchers.Main.immediate) { downloadManager.isInitialized }) return@withContext
        enqueueMutex.withLock {
            val shouldResume = withContext(Dispatchers.Main.immediate) {
                downloadManager.downloadsPaused && downloadManager.currentDownloads.any { it.state == Download.STATE_QUEUED }
            }
            if (shouldResume) {
                try {
                    WatchioDownloadService.resumeQueued(context)
                } catch (_: IllegalStateException) {
                    // The foreground Downloads screen can resume the queue later.
                }
            }
            downloadStorageOrNull { dao.getAll() }.orEmpty().forEach { record ->
                downloadStorageOrNull {
                    val download = downloadManager.downloadIndex.getDownload(record.downloadId)
                    if (download != null) {
                        persistProgress(download, null)
                    } else if (record.state == OfflineDownloadState.Queued.name) {
                        // Room may have committed before the service accepted the request.
                        try {
                            WatchioDownloadService.add(context, request(record.downloadId, record.mimeType))
                        } catch (_: IllegalStateException) {
                            // A foreground UI reconciliation can submit it again if Android blocks startup.
                        }
                    }
                }
            }
        }
    }

    private suspend fun persistProgress(observed: Download, exception: Exception?) {
        downloadStorageOrNull { persistIndexedProgress(observed, exception) }
    }

    private suspend fun persistIndexedProgress(observed: Download, exception: Exception?) = progressMutex.withLock {
        val id = observed.request.id
        val active = withContext(Dispatchers.Main.immediate) {
            downloadManager.currentDownloads.firstOrNull { it.request.id == id }
        }
        val download = active ?: downloadManager.downloadIndex.getDownload(id) ?: return@withLock
        val existing = dao.findById(id) ?: return@withLock
        val invalidCache = download.state == Download.STATE_COMPLETED &&
            !mediaStore.hasPublishedMedia(id, download.contentLength)
        val state = if (invalidCache) OfflineDownloadState.Failed else download.toOfflineState()
        val failure = when {
            invalidCache -> OfflineDownloadFailure.SourceUnavailable.name
            state != OfflineDownloadState.Failed -> null
            observed.updateTimeMs == download.updateTimeMs && exception != null -> exception.toSafeFailure().name
            else -> existing.failureReason
        }
        val bytes = download.bytesDownloaded
        val length = download.contentLength
        val percent = download.percentDownloaded.takeIf { it >= 0f } ?: existing.percentDownloaded
        if (existing.state == state.name && existing.bytesDownloaded == bytes && existing.contentLength == length &&
            existing.percentDownloaded == percent && existing.failureReason == failure
        ) return@withLock
        val now = System.currentTimeMillis()
        dao.updateProgress(
            downloadId = id,
            state = state.name,
            bytesDownloaded = bytes,
            contentLength = length,
            percentDownloaded = percent,
            failureReason = failure,
            updatedAtEpochMs = now,
            completedAtEpochMs = if (state == OfflineDownloadState.Completed) existing.completedAtEpochMs ?: now else null,
        )
    }

    private suspend fun snapshotArtwork(
        downloadId: String,
        kind: String,
        artworkUrl: String,
        persistPath: suspend (String, String, Long) -> Unit,
    ) = withContext(Dispatchers.IO) {
        if (!runCatching { UUID.fromString(downloadId).toString() == downloadId }.getOrDefault(false)) return@withContext
        val uri = runCatching { android.net.Uri.parse(artworkUrl) }.getOrNull() ?: return@withContext
        if (uri.scheme !in setOf("http", "https")) return@withContext
        val directory = File(mediaStore.rootDirectory, "artwork").apply { mkdirs() }
        val destination = File(directory, "$downloadId-$kind.img")
        val temporary = runCatching { File.createTempFile("$downloadId-$kind-", ".tmp", directory) }
            .getOrNull() ?: return@withContext
        try {
            val connection = URL(artworkUrl).openConnection() as HttpURLConnection
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.instanceFollowRedirects = true
            try {
                connection.inputStream.use { input ->
                    temporary.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            require(total <= MAX_ARTWORK_BYTES) { "Artwork is too large." }
                            output.write(buffer, 0, count)
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }
            progressMutex.withLock {
                if (dao.findById(downloadId) != null) {
                    check(temporary.renameTo(destination)) { "Artwork could not be stored." }
                    persistPath(downloadId, destination.absolutePath, System.currentTimeMillis())
                }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Artwork is optional.
        } finally {
            temporary.delete()
        }
    }

    private fun Download.toOfflineState(): OfflineDownloadState = when (state) {
        Download.STATE_QUEUED, Download.STATE_RESTARTING -> OfflineDownloadState.Queued
        Download.STATE_DOWNLOADING -> OfflineDownloadState.Downloading
        Download.STATE_STOPPED -> OfflineDownloadState.Paused
        Download.STATE_COMPLETED -> OfflineDownloadState.Completed
        Download.STATE_FAILED -> OfflineDownloadState.Failed
        Download.STATE_REMOVING -> OfflineDownloadState.Removing
        else -> OfflineDownloadState.Failed
    }

    private fun Throwable.toSafeFailure(): OfflineDownloadFailure {
        val chain = generateSequence(this as Throwable?) { it.cause }
            .mapNotNull { it.message?.lowercase() }
            .joinToString(" ")
        return when {
            "no space" in chain || "enospc" in chain -> OfflineDownloadFailure.StorageExhausted
            this is java.io.IOException -> OfflineDownloadFailure.Network
            else -> OfflineDownloadFailure.Unknown
        }
    }

    companion object {
        internal const val MAX_PARALLEL_DOWNLOADS = 1
        private const val PROGRESS_POLL_INTERVAL_MS = 500L
        private const val STOP_REASON_USER_PAUSED = 1
        private const val MAX_ARTWORK_BYTES = 8L * 1024L * 1024L

        internal fun request(downloadId: String, mimeType: String): DownloadRequest = DownloadRequest.Builder(
            downloadId,
            OfflineMediaStore.opaqueUri(downloadId),
        )
            .setMimeType(mimeType)
            .setCustomCacheKey(OfflineMediaStore.cacheKey(downloadId))
            .build()
    }
}

sealed interface EnqueueResult {
    data class Accepted(val downloadId: String) : EnqueueResult
    data class AlreadyExists(val downloadId: String) : EnqueueResult
    data class Denied(val reason: DownloadDenialReason) : EnqueueResult
}
