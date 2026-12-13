package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.core.network.DetailRequests
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class DetailRequestsTest {
    @Test
    fun duplicateWaitersShareWorkAndCancellationDoesNotCancelOwner() = runBlocking {
        val requests = DetailRequests<Int>()
        val provider = ProviderId("one")
        val gate = CompletableDeferred<Unit>()
        val owner = async(start = CoroutineStart.UNDISPATCHED) {
            requests.load(provider, "42") { gate.await(); 7 }
        }
        val cancelled = async(start = CoroutineStart.UNDISPATCHED) {
            requests.load(provider, "42") { error("duplicate request") }
        }
        val waiter = async(start = CoroutineStart.UNDISPATCHED) {
            requests.load(provider, "42") { error("duplicate request") }
        }
        cancelled.cancelAndJoin()
        assertEquals(8, requests.load(ProviderId("two"), "42") { 8 })
        gate.complete(Unit)
        assertEquals(7, owner.await())
        assertEquals(7, waiter.await())
        assertEquals(9, requests.load(provider, "42") { 9 })
    }
}
