package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.data.library.CatalogueChanged
import com.iamskorpz.watchioiptv.data.library.SearchCatalogGeneration
import com.iamskorpz.watchioiptv.data.refresh.needsImport
import com.iamskorpz.watchioiptv.data.refresh.hasSavedCatalogue
import com.iamskorpz.watchioiptv.data.refresh.observePreparationWait
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import com.iamskorpz.watchioiptv.data.refresh.nextRefresh
import com.iamskorpz.watchioiptv.data.refresh.startupSections
import com.iamskorpz.watchioiptv.data.refresh.guideAvailable
import com.iamskorpz.watchioiptv.data.refresh.localCheckpoint
import com.iamskorpz.watchioiptv.data.epg.EpgRefreshSummary
import com.iamskorpz.watchioiptv.data.epg.needsRetry
import com.iamskorpz.watchioiptv.data.epg.retryGuideDue
import com.iamskorpz.watchioiptv.domain.model.ContentType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ContentSyncTest {
    @Test fun upgradeRequiresNewCheckpointsButCanOfferLastGoodRows() {
        val counts = listOf(20, 0, 7)
        val times = listOf(100L, null, 200L)
        assertTrue(needsImport(times.first(), 300, false))
        assertTrue(hasSavedCatalogue(44, counts, times))
        assertFalse(hasSavedCatalogue(-1, counts, times))
        assertFalse(hasSavedCatalogue(44, listOf(0, 0, 0), times))
        assertFalse(hasSavedCatalogue(44, listOf(20, 5, 7), times))
        assertFalse(hasSavedCatalogue(44, counts, listOf(0L, null, 200L)))
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun stalledPreparationLogsWaitsWithoutCancellingOrRepeatingWork() = runTest {
        val gate = CompletableDeferred<Unit>()
        val waits = mutableListOf<Boolean>()
        var calls = 0
        val job = async {
            observePreparationWait({ waits.add(it) }) { calls++; gate.await() }
        }
        advanceTimeBy(29_999)
        assertTrue(waits.isEmpty())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(false), waits)
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(listOf(false, true), waits)
        assertTrue(job.isActive)
        gate.complete(Unit)
        job.await()
        assertEquals(1, calls)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun fastCompletionAndCancelledAttemptLeaveNoStaleTimers() = runTest {
        val waits = mutableListOf<Boolean>()
        val job = async { observePreparationWait({ waits.add(it) }) { CompletableDeferred<Unit>().await() } }
        runCurrent()
        job.cancelAndJoin()
        observePreparationWait({ waits.add(it) }) { }
        advanceTimeBy(100_000)
        assertTrue(waits.isEmpty())
    }

    @Test fun mixedGuideResultsRetryFailuresWithoutRefreshingSuccessfulProviders() {
        assertTrue(EpgRefreshSummary(1, 1).needsRetry())
        assertTrue(EpgRefreshSummary(0, 1).needsRetry())
        assertFalse(EpgRefreshSummary(1, 0).needsRetry())
        assertFalse(EpgRefreshSummary(0, 0).needsRetry())
        assertFalse(retryGuideDue(100, 120, 110))
        assertTrue(retryGuideDue(100, 120, 125))
        assertTrue(retryGuideDue(100, null, null))
        assertTrue(retryGuideDue(100, 99, null))
    }

    @Test fun coldStartupOnlyRefreshesDueSectionsOnce() {
        val now = 100_000_000L
        val stamps = listOf(now, now - 86_400_000L, now - 86_399_999L)
        assertEquals(listOf(ContentType.Movie), startupSections(stamps, true, now, 24))
        assertTrue(startupSections(stamps, false, now, 24).isEmpty())
        assertTrue(startupSections(listOf(now, now, now), true, now, 24).isEmpty())
        assertTrue(startupSections(listOf(0L, now, now), false, now, 24).isEmpty())
    }

    @Test fun restoredFreshnessRequiresLocalRowsOrAnExactEmptyReceipt() {
        assertTrue(needsImport(localCheckpoint(200, 0, -1), 100, false))
        assertTrue(needsImport(localCheckpoint(200, 0, 199), 100, false))
        assertTrue(needsImport(localCheckpoint(null, 2, 200), 100, false))
        assertFalse(needsImport(localCheckpoint(200, 0, 200), 100, false))
        assertFalse(needsImport(localCheckpoint(200, 1, -1), 100, false))
    }

    @Test fun unavailableGuideCanRecoverWithoutSwallowingCancellation() = runBlocking {
        assertFalse(guideAvailable { throw java.io.IOException("XMLTV offline") })
        assertTrue(guideAvailable { })
        try {
            guideAvailable { throw kotlinx.coroutines.CancellationException() }
            fail("Cancellation swallowed")
        } catch (_: kotlinx.coroutines.CancellationException) { }
    }

    @Test fun newInstallUpdateResumeAndManualRefresh() {
        assertTrue(needsImport(null, 100, false))
        assertTrue(needsImport(99, 100, false))
        assertFalse(needsImport(100, 100, false))
        assertFalse(needsImport(101, 100, false))
        assertTrue(needsImport(101, 100, true))
    }

    @Test fun scheduledFromLastSuccess() {
        assertNull(nextRefresh(null, 24))
        for (hours in listOf(6, 12, 24, 48)) {
            assertEquals(345L + hours * 3_600_000L, nextRefresh(345L, hours))
        }
    }

    @Test fun refreshDuringWarmupWaitsForWriterAndDiscardsStaleSnapshot() = runBlocking {
        val generation = SearchCatalogGeneration()
        val entered = CompletableDeferred<Unit>()
        val proceed = CompletableDeferred<Unit>()
        val attempts = mutableListOf<Long>()
        val reader = async(start = CoroutineStart.UNDISPATCHED) {
            generation.readCurrent { revision ->
                attempts += revision
                if (attempts.size == 1) {
                    proceed.await()
                    entered.complete(Unit)
                    throw CatalogueChanged()
                }
                revision
            }
        }
        generation.mutate {
            proceed.complete(Unit)
            entered.await()
            assertFalse(reader.isCompleted)
            assertEquals(1, attempts.size)
        }
        assertEquals(generation.idleRevision(), reader.await())
        assertEquals(2, attempts.distinct().size)
    }

    @Test fun invalidatedResultCannotEscapeEvenWithoutException() = runBlocking {
        val generation = SearchCatalogGeneration()
        val result = generation.readCurrent { revision ->
            if (revision == 0L) generation.invalidate()
            revision
        }
        assertEquals(generation.idleRevision(), result)
        assertTrue(result > 0)
    }

    @Test fun preservesCancellationAndUnexpectedFailures() = runBlocking {
        val generation = SearchCatalogGeneration()
        generation.mutate {
            val waiting = async(start = CoroutineStart.UNDISPATCHED) { generation.readCurrent { it } }
            waiting.cancelAndJoin()
            assertTrue(waiting.isCancelled)
        }
        val failure = IllegalArgumentException()
        assertSame(failure, runCatching { generation.readCurrent<Unit> { throw failure } }.exceptionOrNull())
    }
}
