package com.iamskorpz.watchioiptv.epgbenchmark

import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.core.network.DetailRequests
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

fun main() = runBlocking {
    val provider = ProviderId("fixture")
    val requests = DetailRequests<Int>()
    for (coalesced in listOf(false, true)) {
        repeat(3) {
            var calls = 0
            val miss: suspend () -> Int = { calls++; delay(40); 42 }
            val start = System.nanoTime()
            val results = List(24) {
                async { if (coalesced) requests.load(provider, "movie", miss) else miss() }
            }.awaitAll()
            check(results.all { it == 42 })
            check(calls == if (coalesced) 1 else 24)
            println("coalesced=$coalesced waiters=24 simulatedRequests=$calls durationMs=${(System.nanoTime() - start) / 1e6}")
        }
    }
}
