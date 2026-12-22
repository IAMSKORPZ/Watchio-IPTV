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
import retrofit2.HttpException

@OptIn(ExperimentalSerializationApi::class)
private val catalogueJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

/** Decode only one wire DTO at a time. A malformed or interrupted body cannot publish a partial list. */
@OptIn(ExperimentalSerializationApi::class)
internal suspend fun <D, T : Any> readXtreamCatalogue(
    serializer: KSerializer<D>,
    request: suspend () -> ResponseBody,
    transform: (Int, D) -> T?,
): List<T> = withContext(Dispatchers.IO) {
    val body = openCatalogue(request)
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
}

private suspend fun openCatalogue(request: suspend () -> ResponseBody): ResponseBody {
    try {
        return request()
    } catch (failure: HttpException) {
        if (failure.code() !in setOf(408, 500, 502, 503, 504)) throw failure
        failure.response()?.errorBody()?.close()
    } catch (_: SocketTimeoutException) {
        // Retry once before a response body has been accepted.
    } catch (_: ConnectException) {
        // Same policy for connection establishment failures.
    }
    delay(150)
    return request()
}
