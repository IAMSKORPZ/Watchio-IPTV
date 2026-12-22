package com.iamskorpz.watchioiptv.providerbenchmark

import com.iamskorpz.watchioiptv.data.xtream.XtreamVodStreamDto
import com.iamskorpz.watchioiptv.data.xtream.readXtreamCatalogue
import java.io.InputStream
import java.lang.management.ManagementFactory
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.MediaType
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.Source
import okio.Timeout
import okio.buffer
import okio.source

private class FixtureBody(count: Int) : ResponseBody() {
    private val bytes = object : InputStream() {
        private var ordinal = -1
        private var cursor = 0
        private var row = ByteArray(0)
        override fun read(): Int = if (haveBytes()) row[cursor++].toInt() and 255 else -1
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            if (!haveBytes()) return -1
            val size = minOf(length, row.size - cursor)
            row.copyInto(buffer, offset, cursor, cursor + size)
            cursor += size
            return size
        }
        private fun haveBytes(): Boolean {
            if (cursor < row.size) return true
            if (ordinal > count) return false
            val prefix = if (ordinal == 0) "" else ","
            row = when (ordinal) {
                -1 -> "["
                count -> "]"
                else -> """$prefix{"stream_id":$ordinal,"name":"Synthetic Film $ordinal","category_id":"2","rating":"7.4","container_extension":"mp4","genre":"Drama","stream_icon":"https://fixture.invalid/poster/$ordinal"}"""
            }.toByteArray()
            ordinal++
            cursor = 0
            return true
        }
    }.source().buffer()

    override fun contentLength(): Long = -1
    override fun contentType(): MediaType? = null
    override fun source(): BufferedSource = bytes
}

private data class Mapped(val id: String, val title: String, val ordinal: Int)

private object Retention {
    @Volatile var output: List<Mapped>? = null
}

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

private suspend fun run(count: Int, streaming: Boolean): List<Mapped> = if (streaming) {
    readXtreamCatalogue(XtreamVodStreamDto.serializer(), { FixtureBody(count) }) { position, row ->
        Mapped(checkNotNull(row.streamId), checkNotNull(row.name), position)
    }
} else {
    val wire = FixtureBody(count).use { it.string() }
    json.decodeFromString(ListSerializer(XtreamVodStreamDto.serializer()), wire).mapIndexed { position, row ->
        Mapped(checkNotNull(row.streamId), checkNotNull(row.name), position)
    }
}

private suspend fun cancellationProbe(): List<Double> = kotlinx.coroutines.coroutineScope {
    List(10) {
        val reading = CountDownLatch(1)
        val closed = CountDownLatch(1)
        val blocked = object : Source {
            override fun read(sink: Buffer, byteCount: Long): Long {
                reading.countDown()
                check(closed.await(5, TimeUnit.SECONDS))
                throw IOException("Fixture body closed")
            }
            override fun timeout(): Timeout = Timeout.NONE
            override fun close() { closed.countDown() }
        }.buffer()
        val body = object : ResponseBody() {
            override fun contentLength(): Long = -1
            override fun contentType(): MediaType? = null
            override fun source(): BufferedSource = blocked
        }
        val pending = async(Dispatchers.IO) {
            readXtreamCatalogue(XtreamVodStreamDto.serializer(), { body }) { _, dto -> dto.streamId }
        }
        check(reading.await(5, TimeUnit.SECONDS))
        val start = System.nanoTime()
        pending.cancelAndJoin()
        check(pending.isCancelled && closed.count == 0L)
        (System.nanoTime() - start) / 1e6
    }.sorted()
}

fun main() = runBlocking {
    val heap = ManagementFactory.getMemoryMXBean()
    for (streaming in listOf(false, true)) {
        run(10_000, streaming)
        for (count in listOf(10_000, 100_000, 250_000, 500_000)) {
            val samples = List(3) {
                System.gc()
                val baseline = heap.heapMemoryUsage.used
                val running = AtomicBoolean(true)
                val peak = AtomicLong(baseline)
                val observer = Thread {
                    while (running.get()) {
                        peak.accumulateAndGet(heap.heapMemoryUsage.used, ::maxOf)
                        Thread.sleep(5)
                    }
                }.apply { start() }
                val start = System.nanoTime()
                val output = try { run(count, streaming) } finally { running.set(false); observer.join() }
                val elapsed = (System.nanoTime() - start) / 1e6
                check(output.size == count && output.last() == Mapped((count - 1).toString(), "Synthetic Film ${count - 1}", count - 1))
                Retention.output = output
                System.gc()
                val retained = heap.heapMemoryUsage.used / 1048576.0
                Retention.output = null
                Triple(elapsed, peak.get() / 1048576.0, retained)
            }.sortedBy { it.first }
            println("streaming=$streaming rows=$count decodeMapMs=${samples[1].first} peakMiB=${samples.maxOf { it.second }} postGcHeapMiB=${samples[1].third}")
        }
    }
    println("blockedBodyCancellationMaxMs=${cancellationProbe().last()} samples=10")
}
