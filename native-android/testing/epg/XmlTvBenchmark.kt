package com.iamskorpz.watchioiptv.epgbenchmark

import com.iamskorpz.watchioiptv.data.epg.XmlTvParser
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking

fun main(args: Array<String>) = runBlocking {
    val rows = args.first().toInt()
    val path = Files.createTempFile("watchio-xmltv", ".xml")
    try {
        Files.newBufferedWriter(path).use { writer ->
            writer.appendLine("<tv><channel id='news'><display-name>News</display-name></channel>")
            repeat(rows) { index ->
                writer.appendLine("<programme channel='news' start='20261101013000 -0400' stop='20261101013000 -0500'><title>News $index</title><desc>Headlines &amp; weather</desc></programme>")
            }
            writer.appendLine("</tv>")
        }
        val sampleHeap = args.getOrNull(1) == "heap"
        val runtime = Runtime.getRuntime()
        fun usedHeap(): Long = runtime.totalMemory() - runtime.freeMemory()
        repeat(3) { run ->
            if (sampleHeap) System.gc()
            val initialHeap = usedHeap()
            val sampling = AtomicBoolean(sampleHeap)
            var peakHeap = initialHeap
            val sampler = if (sampleHeap) thread(isDaemon = true) {
                while (sampling.get()) {
                    peakHeap = maxOf(peakHeap, usedHeap())
                    Thread.sleep(5)
                }
            } else null
            var count = 0
            var checksum = 0L
            val started = System.nanoTime()
            Files.newInputStream(path).buffered().use { input ->
                XmlTvParser().parse(input, {}, {
                    count++
                    checksum += it.programmeId.first().code
                })
            }
            check(count == rows)
            val parseMs = (System.nanoTime() - started) / 1e6
            sampling.set(false)
            sampler?.join()
            if (sampleHeap) System.gc()
            val memory = if (sampleHeap) " sampledPeakBytes=$peakHeap retainedDeltaBytes=${usedHeap() - initialHeap}" else ""
            println("rows=$rows bytes=${Files.size(path)} run=$run parseMs=$parseMs checksum=$checksum$memory")
        }
    } finally {
        Files.deleteIfExists(path)
    }
}
