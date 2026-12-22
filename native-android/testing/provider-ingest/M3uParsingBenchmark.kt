package com.iamskorpz.watchioiptv.providerbenchmark

import com.iamskorpz.watchioiptv.data.m3u.M3uParser
import java.io.InputStream
import kotlinx.coroutines.runBlocking

private class Playlist(private val rows: Int) : InputStream() {
    private var index = -1
    private var cursor = 0
    private var bytes = byteArrayOf()
    override fun read(): Int {
        if (!availableRow()) return -1
        return bytes[cursor++].toInt() and 255
    }
    override fun read(destination: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (!availableRow()) return -1
        val size = minOf(length, bytes.size - cursor)
        bytes.copyInto(destination, offset, cursor, cursor + size)
        cursor += size
        return size
    }
    private fun availableRow(): Boolean {
        if (cursor < bytes.size) return true
        if (index >= rows) return false
        bytes = if (index < 0) "#EXTM3U\n".toByteArray() else
            "#EXTINF:-1 tvg-id=\"$index\" tvg-logo=\"https://fixture.invalid/logo.png\" group-title=\"Café\",News $index\nhttps://fixture.invalid/live/$index.ts\n".toByteArray()
        index++
        cursor = 0
        return true
    }
}

fun main() = runBlocking {
    val heap = java.lang.management.ManagementFactory.getMemoryMXBean()
    val parser = M3uParser()
    parser.parse(Playlist(20_000)) {}
    for (size in listOf(10_000, 100_000, 250_000, 500_000)) {
        val times = List(3) {
            System.gc()
            val retainedBefore = heap.heapMemoryUsage.used
            val max = java.util.concurrent.atomic.AtomicLong(retainedBefore)
            val sampling = java.util.concurrent.atomic.AtomicBoolean(true)
            val thread = Thread {
                while (sampling.get()) {
                    max.accumulateAndGet(heap.heapMemoryUsage.used, ::maxOf)
                    Thread.sleep(5)
                }
            }.apply { start() }
            val start = System.nanoTime()
            var checksum = 0L
            try {
                check(parser.parse(Playlist(size)) { checksum += it.playlistOrder } == size)
            } finally {
                sampling.set(false)
                thread.join()
            }
            val elapsed = (System.nanoTime() - start) / 1e6
            check(checksum == size.toLong() * (size - 1) / 2)
            System.gc()
            Triple(elapsed, max.get() / 1048576.0, (heap.heapMemoryUsage.used - retainedBefore) / 1048576.0)
        }.sortedBy { it.first }
        println("rows=$size parseMs=${times[1].first} peakMiB=${times.maxOf { it.second }} retainedDeltaMiB=${times[1].third}")
    }
}
