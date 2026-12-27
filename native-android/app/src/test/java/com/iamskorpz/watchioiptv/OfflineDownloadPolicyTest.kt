package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.data.downloads.DownloadAuthorization
import com.iamskorpz.watchioiptv.data.downloads.DownloadDenialReason
import com.iamskorpz.watchioiptv.data.downloads.DownloadEligibility
import com.iamskorpz.watchioiptv.data.downloads.OfflineDownloadPolicy
import com.iamskorpz.watchioiptv.data.downloads.OfflineMovieDownloadRepository
import com.iamskorpz.watchioiptv.data.downloads.OfflineMovieDownloadCandidate
import com.iamskorpz.watchioiptv.data.downloads.OfflineStoragePolicy
import com.iamskorpz.watchioiptv.data.downloads.OfflineMediaStore
import com.iamskorpz.watchioiptv.data.downloads.downloadStorageOrNull
import com.iamskorpz.watchioiptv.data.downloads.finishDownloadRemoval
import com.iamskorpz.watchioiptv.data.downloads.retryDownloadStorage
import com.iamskorpz.watchioiptv.data.downloads.PlaylistMovieDownloadAuthorizationResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineDownloadPolicyTest {
    @Test fun failedRetryReleasesGuardAndPermitsLaterSubmission() {
        val pending = mutableSetOf("failed", "other")
        retryDownloadStorage({ pending.remove("failed") }) { throw SecurityException() }
        assertEquals(setOf("other"), pending)
        assertTrue(pending.add("failed"))
        retryDownloadStorage({ pending.remove("failed") }) { true }
        assertTrue("failed" in pending)
    }

    @Test fun failedRemovalPreservesRecordAndArtworkUntilDeleteSucceeds() {
        val rows = mutableSetOf("selected", "other")
        val artwork = rows.toMutableSet()
        fun remove(delete: () -> Unit) = finishDownloadRemoval(
            read = { rows.firstOrNull { it == "selected" } },
            delete = delete,
            cleanup = { artwork.remove(it) },
        )
        remove { throw java.io.IOException() }
        remove { throw SecurityException() }
        assertEquals(setOf("selected", "other"), rows)
        assertEquals(rows, artwork)
        remove { rows.remove("selected") }
        assertEquals(setOf("other"), rows)
        assertEquals(rows, artwork)
    }

    @Test fun storageGuardsPropagateCancellationAndProgrammingErrors() {
        for (error in listOf(kotlinx.coroutines.CancellationException(), IllegalStateException())) {
            var released = false
            val retry = runCatching { retryDownloadStorage({ released = true }) { throw error } }
            assertTrue(released)
            assertTrue(retry.exceptionOrNull() === error)
            val removal = runCatching { finishDownloadRemoval({ "selected" }, { throw error }, {}) }
            assertTrue(removal.exceptionOrNull() === error)
        }
    }

    @Test fun indexFailureSkipsMutationWithoutBlockingLaterProgressOrCancellation() {
        var progress = 0
        fun observe(read: () -> Int) = downloadStorageOrNull { progress = read() }
        observe { throw java.io.IOException("storage unavailable") }
        assertEquals(0, progress)
        observe { 47 }
        assertEquals(47, progress)
        val failure = runCatching { observe { throw kotlinx.coroutines.CancellationException() } }
        assertTrue(failure.exceptionOrNull() is kotlinx.coroutines.CancellationException)
    }

    @get:org.junit.Rule val folder = org.junit.rules.TemporaryFolder()

    @Test fun missingAndTruncatedSpansFailWithoutInvalidatingNeighbour() {
        val span = folder.newFile()
        val other = folder.newFile()
        span.writeBytes(ByteArray(256))
        other.writeBytes(ByteArray(256))
        assertTrue(OfflineMediaStore.validSpan(span, 256))
        java.io.RandomAccessFile(span, "rw").use { it.setLength(127) }
        assertFalse(OfflineMediaStore.validSpan(span, 256))
        assertTrue(span.delete())
        assertFalse(OfflineMediaStore.validSpan(span, 256))
        assertTrue(OfflineMediaStore.validSpan(other, 256))
    }

    @Test
    fun globalDownloadQueueAllowsOnlyOneActiveTransfer() {
        assertEquals(1, OfflineMovieDownloadRepository.MAX_PARALLEL_DOWNLOADS)
    }
    @Test fun playlistMoviesAreApprovedAfterLogin() {
        assertEquals(
            DownloadAuthorization.ProviderApproved,
            PlaylistMovieDownloadAuthorizationResolver.authorizationFor("provider", "movie"),
        )
        assertEquals(
            DownloadAuthorization.NotEstablished,
            PlaylistMovieDownloadAuthorizationResolver.authorizationFor("", "movie"),
        )
    }

    @Test fun downloadsAreDeniedWithoutExplicitAuthorization() {
        val result = OfflineDownloadPolicy.evaluate(candidate(extension = "mp4"))
        assertEquals(DownloadEligibility.Denied(DownloadDenialReason.AuthorizationRequired), result)
    }

    @Test fun drmIsRejectedEvenWhenProviderApproved() {
        val result = OfflineDownloadPolicy.evaluate(
            candidate(extension = "mp4", authorization = DownloadAuthorization.ProviderApproved, drm = true)
        )
        assertEquals(DownloadEligibility.Denied(DownloadDenialReason.DrmProtected), result)
    }

    @Test fun onlyProgressiveMp4AndMkvAreAllowed() {
        listOf("mp4", "m4v", "mkv").forEach { extension ->
            assertTrue(
                OfflineDownloadPolicy.evaluate(
                    candidate(extension, DownloadAuthorization.ProviderApproved)
                ) is DownloadEligibility.Allowed
            )
        }
        listOf("m3u8", "mpd", "ts", "avi").forEach { extension ->
            assertEquals(
                DownloadEligibility.Denied(DownloadDenialReason.UnsupportedFormat),
                OfflineDownloadPolicy.evaluate(candidate(extension, DownloadAuthorization.ProviderApproved)),
            )
        }
    }

    @Test fun storageReserveProtectsAgainstExhaustion() {
        val total = 10L * 1024L * 1024L * 1024L
        val reserve = OfflineStoragePolicy.reserveBytes(total)
        assertFalse(OfflineStoragePolicy.hasCapacity(total, reserve + 99L, 100L))
        assertTrue(OfflineStoragePolicy.hasCapacity(total, reserve + 100L, 100L))
    }

    private fun candidate(
        extension: String,
        authorization: DownloadAuthorization = DownloadAuthorization.NotEstablished,
        drm: Boolean = false,
    ) = OfflineMovieDownloadCandidate(
        providerId = "provider",
        contentId = "movie",
        title = "Movie",
        containerExtension = extension,
        isDrmProtected = drm,
        authorization = authorization,
    )

    @Test
    fun oversizedServerLengthCannotWrapStorageReserve() {
        assertFalse(OfflineStoragePolicy.hasCapacity(Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE))
    }
}
