package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.data.library.SearchCatalogGeneration
import com.iamskorpz.watchioiptv.data.library.SearchCatalogueDelta
import com.iamskorpz.watchioiptv.domain.model.ContentType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchCatalogueGenerationTest {
    private val change = SearchCatalogueDelta(ProviderId("provider"), ContentType.Series, setOf("key"))

    @Test fun publishesOnlyTheCommittedRevision() = runBlocking {
        val catalogue = SearchCatalogGeneration()
        val before = catalogue.idleRevision()
        catalogue.mutate(change) { assertNull(catalogue.completeChange(before, before + 2)) }
        assertEquals(change, catalogue.completeChange(before, catalogue.idleRevision()))
        catalogue.invalidate()
        assertNull(catalogue.completeChange(before, catalogue.idleRevision()))
    }

    @Test fun overlappingAndFailedWritesRequireReconciliation() = runBlocking {
        val catalogue = SearchCatalogGeneration()
        val before = catalogue.idleRevision()
        val finish = CompletableDeferred<Unit>()
        val first = async(start = CoroutineStart.UNDISPATCHED) {
            catalogue.mutate(change) { finish.await() }
        }
        catalogue.mutate(change) {}
        finish.complete(Unit)
        first.await()
        val after = catalogue.idleRevision()
        assertNull(catalogue.completeChange(before, after))
        runCatching { catalogue.mutate(change) { error("cancelled import") } }
        assertNull(catalogue.completeChange(after, catalogue.idleRevision()))
    }
}
