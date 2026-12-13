package com.iamskorpz.watchioiptv.core.network

import com.iamskorpz.watchioiptv.core.model.ProviderId
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal class DetailRequests<T> {
    private data class Key(val provider: ProviderId, val contentId: String)

    private val active = ConcurrentHashMap<Key, CompletableDeferred<T>>()
    private val requests = Semaphore(4)

    suspend fun load(provider: ProviderId, contentId: String, block: suspend () -> T): T {
        val key = Key(provider, contentId)
        val result = CompletableDeferred<T>()
        active.putIfAbsent(key, result)?.let { return it.await() }
        try {
            return requests.withPermit { block() }.also { result.complete(it) }
        } catch (error: Throwable) {
            result.completeExceptionally(error)
            throw error
        } finally {
            active.remove(key, result)
        }
    }
}
