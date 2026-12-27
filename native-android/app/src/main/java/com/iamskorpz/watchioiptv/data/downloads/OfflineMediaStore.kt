package com.iamskorpz.watchioiptv.data.downloads

import android.content.Context
import android.net.Uri
import android.os.StatFs
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import com.iamskorpz.watchioiptv.core.database.OfflineDownloadDao
import com.iamskorpz.watchioiptv.core.database.OfflineDownloadEntity
import com.iamskorpz.watchioiptv.data.movies.MoviesRepository
import com.iamskorpz.watchioiptv.data.series.SeriesRepository
import com.iamskorpz.watchioiptv.core.model.ProviderId
import kotlinx.coroutines.runBlocking
import java.io.File
import java.security.MessageDigest

@UnstableApi
class OfflineMediaStore(
    context: Context,
    private val dao: OfflineDownloadDao,
    private val sourceResolver: OfflineDownloadSourceResolver,
) {
    val rootDirectory: File = File(context.noBackupFilesDir, "offline-media").apply { mkdirs() }
    val databaseProvider = StandaloneDatabaseProvider(context)
    val cache = SimpleCache(rootDirectory, NoOpCacheEvictor(), databaseProvider)

    private val httpFactory = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
    private val remoteFactory = ResolvingDataSource.Factory(
        DataSource.Factory { ValidatedDownloadSource(httpFactory.createDataSource()) },
        ResolvingDataSource.Resolver(::resolveRemoteRequest),
    )

    val playbackDataSourceFactory: DataSource.Factory = CacheDataSource.Factory()
        .setCache(cache)
        .setUpstreamDataSourceFactory(null)

    val downloadDataSourceFactory = DataSource.Factory {
        val source = remoteFactory.createDataSource()
        object : DataSource by source {
            private var requestedUri: Uri? = null

            override fun open(dataSpec: DataSpec): Long = source.open(dataSpec).also {
                requestedUri = dataSpec.uri
            }

            // Cache identity remains the opaque URI even if the HTTP transport redirected.
            override fun getUri(): Uri? = requestedUri

            override fun close() {
                requestedUri = null
                source.close()
            }
        }
    }

    internal fun pruneAbandonedArtwork(now: Long) {
        val directory = File(rootDirectory, "artwork")
        if (!directory.isDirectory || directory.canonicalFile.parentFile != rootDirectory.canonicalFile) return
        directory.listFiles()?.forEach { file ->
            if (isAbandonedArtworkTemp(file.name, file.lastModified(), now) && file.isFile) file.delete()
        }
    }

    internal fun hasPublishedMedia(downloadId: String, length: Long): Boolean {
        val key = cacheKey(downloadId)
        val expected = length.takeIf { it > 0 } ?: ContentMetadata.getContentLength(cache.getContentMetadata(key))
        return expected > 0 && cache.isCached(key, 0, expected) &&
            cache.getCachedSpans(key).all { span -> validSpan(span.file, span.length) }
    }

    internal fun resetInvalidPartial(downloadId: String, invalidCompletion: Boolean = false) {
        val key = cacheKey(downloadId)
        if (invalidCompletion || cache.getContentMetadata(key).get(RESET_REQUIRED, 0L) == 1L) {
            cache.removeResource(key)
            cache.applyContentMetadataMutations(
                key,
                ContentMetadataMutations().remove(RESET_REQUIRED).remove(VALIDATOR).remove(RESOURCE_ID)
                    .remove(RESOURCE_LENGTH).remove(ContentMetadata.KEY_CONTENT_LENGTH),
            )
        }
    }

    private inner class ValidatedDownloadSource(private val upstream: HttpDataSource) : DataSource by upstream {
        private var remaining = -1L

        override fun open(dataSpec: DataSpec): Long {
            val key = requireNotNull(dataSpec.key)
            val metadata = cache.getContentMetadata(key)
            val appending = dataSpec.position != 0L || cache.getCachedSpans(key).isNotEmpty()
            val validator = metadata.get(VALIDATOR, null as String?)
            try {
                if (metadata.get(RESET_REQUIRED, 0L) == 1L || (appending && validator == null)) {
                    throw UnsafeDownloadResume()
                }
                val headers = dataSpec.httpRequestHeaders.filterKeys {
                    !it.equals("If-Range", true) && !it.equals("Accept-Encoding", true)
                }.toMutableMap()
                headers["Accept-Encoding"] = "identity"
                if (appending && validator != null) headers["If-Range"] = validator
                val length = upstream.open(dataSpec.buildUpon().setHttpRequestHeaders(headers).build())
                fun header(name: String): String? =
                    upstream.responseHeaders.entries.firstOrNull { it.key.equals(name, true) }?.value?.singleOrNull()

                DownloadHttpContract.requireBinaryMedia(header("Content-Type"))
                val tag = DownloadHttpContract.strongTag(header("ETag"))
                val resource = MessageDigest.getInstance("SHA-256").digest(upstream.uri.toString().toByteArray())
                    .joinToString("") { "%02x".format(it) }
                if (header("Content-Encoding")?.equals("identity", true) == false ||
                    (appending && (upstream.responseCode != 206 || tag != validator ||
                        resource != metadata.get(RESOURCE_ID, null as String?)))
                ) throw UnsafeDownloadResume()
                val total = DownloadHttpContract.validate(
                    upstream.responseCode, dataSpec.position, dataSpec.length,
                    header("Content-Range"), header("Content-Length"),
                    metadata.get(RESOURCE_LENGTH, -1L).takeIf { appending && it > 0 },
                )
                val available = StatFs(rootDirectory.absolutePath)
                val expected = length.takeIf { it > 0 } ?: total?.minus(dataSpec.position)
                if (!OfflineStoragePolicy.hasCapacity(available.totalBytes, available.availableBytes, expected)) {
                    throw java.io.IOException("No space available for download.")
                }
                if (!appending) {
                    val update = ContentMetadataMutations().remove(VALIDATOR).set(RESOURCE_ID, resource)
                        .set(RESOURCE_LENGTH, total ?: -1L)
                    if (tag != null) update.set(VALIDATOR, tag)
                    cache.applyContentMetadataMutations(key, update)
                }
                remaining = length
                return length
            } catch (error: Exception) {
                if (error is UnsafeDownloadResume ||
                    (appending && error is HttpDataSource.InvalidResponseCodeException && error.responseCode == 416)
                ) {
                    cache.applyContentMetadataMutations(key, ContentMetadataMutations().set(RESET_REQUIRED, 1L))
                }
                runCatching { upstream.close() }
                throw error
            }
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            val count = upstream.read(buffer, offset, length)
            if (count == -1 && remaining > 0) throw java.io.EOFException("Incomplete download body.")
            if (count > 0 && remaining >= 0) remaining -= count
            return count
        }
    }
    private fun resolveRemoteRequest(dataSpec: DataSpec): DataSpec {
        val downloadId = downloadIdFromUri(dataSpec.uri)
            ?: throw IllegalArgumentException("Invalid offline download source.")
        val record = dao.findByIdBlocking(downloadId)
            ?: throw IllegalStateException("Offline download metadata unavailable.")
        val playback = sourceResolver.resolve(record)
        return dataSpec.buildUpon()
            .setUri(playback.url)
            .setHttpRequestHeaders(playback.headers)
            .setKey(cacheKey(downloadId))
            .build()
    }

    companion object {
        internal fun validSpan(file: File?, length: Long) =
            file != null && file.isFile && file.length() == length

        private val artworkTemp = Regex(
            """[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}-(?:poster|backdrop|thumbnail)(?:-\d+)?\.tmp""",
        )

        internal fun isAbandonedArtworkTemp(name: String, modifiedMs: Long, nowMs: Long): Boolean =
            artworkTemp.matches(name) && modifiedMs > 0 && nowMs - modifiedMs >= 24 * 60 * 60 * 1_000L

        private const val VALIDATOR = "watchio-etag"
        private const val RESOURCE_ID = "watchio-resource"
        private const val RESOURCE_LENGTH = "watchio-length"
        private const val RESET_REQUIRED = "watchio-reset"
        private const val SCHEME = "watchio-offline"
        private const val AUTHORITY = "movie"

        fun opaqueUri(downloadId: String): Uri = Uri.Builder()
            .scheme(SCHEME)
            .authority(AUTHORITY)
            .appendPath(downloadId)
            .build()

        fun cacheKey(downloadId: String): String = "watchio-offline:$downloadId"

        fun downloadIdFromUri(uri: Uri): String? = uri
            .takeIf { it.scheme == SCHEME && it.authority == AUTHORITY }
            ?.pathSegments
            ?.singleOrNull()
            ?.takeIf { it.isNotBlank() }
    }
}

data class OfflineDownloadRemoteSource(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
)

fun interface OfflineDownloadSourceResolver {
    fun resolve(record: OfflineDownloadEntity): OfflineDownloadRemoteSource
}

class RepositoryOfflineDownloadSourceResolver(
    private val moviesRepository: MoviesRepository,
    private val seriesRepository: SeriesRepository,
) : OfflineDownloadSourceResolver {
    override fun resolve(record: OfflineDownloadEntity): OfflineDownloadRemoteSource {
        val providerId = record.providerId
            ?: throw IllegalStateException("Offline download source unavailable.")
        return runBlocking {
            if (record.contentType == "Episode") {
                val playback = seriesRepository.offlinePlayback(
                    providerId,
                    record.showId ?: throw IllegalStateException("Episode identity unavailable."),
                    record.contentId,
                )
                OfflineDownloadRemoteSource(playback.url, playback.headers)
            } else {
                val movie = moviesRepository.movie(ProviderId(providerId), record.contentId)
                    ?: throw IllegalStateException("Offline download source unavailable.")
                val playback = moviesRepository.playback(movie, resume = false)
                OfflineDownloadRemoteSource(playback.url, playback.headers)
            }
        }
    }
}
