package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.data.library.CatalogueChanged
import com.iamskorpz.watchioiptv.data.library.SearchCatalogGeneration
import com.iamskorpz.watchioiptv.data.refresh.needsImport
import com.iamskorpz.watchioiptv.data.refresh.nextRefresh
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ContentSyncTest {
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
