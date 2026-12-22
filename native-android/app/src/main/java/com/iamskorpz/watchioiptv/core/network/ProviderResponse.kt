package com.iamskorpz.watchioiptv.core.network

import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import java.io.IOException

/** Keep the underlying socket or response body cancellable after headers have arrived. */
internal suspend fun <T> withProviderCancellation(cancel: () -> Unit, block: suspend () -> T): T =
    coroutineScope {
        val watch = launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                cancel()
            }
        }
        try {
            block()
        } catch (failure: Exception) {
            // Closing a body to unblock a cancelled read can report an I/O failure.
            ensureActive()
            throw failure
        } finally {
            watch.cancel()
        }
    }

internal suspend fun Call.awaitProviderResponse(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            continuation.resume(response) { _, value, _ -> value.close() }
        }
    })
}
