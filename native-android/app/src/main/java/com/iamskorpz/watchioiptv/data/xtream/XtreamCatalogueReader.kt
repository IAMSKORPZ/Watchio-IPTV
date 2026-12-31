package com.iamskorpz.watchioiptv.data.xtream

import com.iamskorpz.watchioiptv.core.network.withProviderCancellation
import java.net.ConnectException
import java.net.SocketTimeoutException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.DecodeSequenceMode
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeToSequence
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.asResponseBody
import okio.ForwardingSource
import okio.buffer
import retrofit2.HttpException

@OptIn(ExperimentalSerializationApi::class)
private val catalogueJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

/** Decode only one wire DTO at a time. A malformed or interrupted body cannot publish a partial list. */
internal suspend fun <D, T : Any> readXtreamCatalogue(
    serializer: KSerializer<D>,
    request: suspend () -> ResponseBody,
    retryInterruptedBody: Boolean = false,
    timing: ((String) -> Unit)? = null,
    transform: (Int, D) -> T?,
): List<T> = withContext(Dispatchers.IO) {
    var opened = false
    suspend fun read(): List<T> {
        opened = false
        val start = System.nanoTime()
        var bodyStart = start
        var readNs = 0L
        var failedAt = "open"
        try {
            val body = request()
            opened = true
            bodyStart = System.nanoTime()
            failedAt = "decode"
            val measured = if (timing == null) body else object : ForwardingSource(body.source()) {
                override fun read(sink: okio.Buffer, byteCount: Long): Long {
                    val before = System.nanoTime()
                    try {
                        return super.read(sink, byteCount)
                    } catch (error: java.io.IOException) {
                        failedAt = "body"
                        throw error
                    } finally {
                        readNs += System.nanoTime() - before
                    }
                }
            }.buffer().asResponseBody(body.contentType(), body.contentLength())
            return decodeCatalogue(measured, serializer, transform).also { failedAt = "none" }
        } finally {
            val end = System.nanoTime()
            if (!opened) bodyStart = end
            timing?.invoke("openMs=${(bodyStart-start)/1_000_000} readMs=${readNs/1_000_000} " +
                "decodeMs=${(end-bodyStart-readNs)/1_000_000} failedAt=$failedAt")
        }
    }
    try {
        read()
    } catch (failure: Exception) {
        currentCoroutineContext().ensureActive()
        if (opened) {
            if (!retryInterruptedBody || !interruptedCatalogue(failure)) throw failure
        } else when (failure) {
            is HttpException -> {
                if (failure.code() !in setOf(408, 500, 502, 503, 504)) throw failure
                failure.response()?.errorBody()?.close()
            }
            is SocketTimeoutException, is ConnectException -> Unit
            else -> throw failure
        }
        delay(150)
        read()
    }
}

internal fun interruptedCatalogue(error: Throwable): Boolean =
    error is SocketTimeoutException || error is ConnectException ||
        (error is java.net.SocketException && error.message in setOf("Connection reset", "Connection reset by peer", "Broken pipe")) ||
        error is java.io.EOFException ||
        (error is java.net.ProtocolException && error.message == "unexpected end of stream")

@OptIn(ExperimentalSerializationApi::class)
private suspend fun <D, T : Any> decodeCatalogue(
    body: ResponseBody,
    serializer: KSerializer<D>,
    transform: (Int, D) -> T?,
): List<T> =
    body.use { response ->
        withProviderCancellation(response::close) {
            val context = currentCoroutineContext()
            val source = response.source()
            source.request(4)
            val prefix = source.buffer
            fun matches(vararg bytes: Int) = prefix.size >= bytes.size &&
                bytes.indices.all { (prefix[it.toLong()].toInt() and 255) == bytes[it] }
            val declaredCharset = response.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
            val stream = when {
                matches(0xff, 0xfe) || matches(0xfe, 0xff) || matches(0, 0, 0xfe, 0xff) ||
                    declaredCharset != Charsets.UTF_8 ->
                    catalogueJson.decodeFromString(ListSerializer(serializer), response.string()).asSequence()
                else -> {
                    if (matches(0xef, 0xbb, 0xbf)) source.skip(3)
                    catalogueJson.decodeToSequence(source.inputStream(), serializer, DecodeSequenceMode.ARRAY_WRAPPED)
                }
            }
            buildList {
                stream.forEachIndexed { index, row ->
                    context.ensureActive()
                    transform(index, row)?.let(::add)
                }
                context.ensureActive()
            }
        }
    }
