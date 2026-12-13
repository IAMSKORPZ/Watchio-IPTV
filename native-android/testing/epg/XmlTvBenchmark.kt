package com.iamskorpz.watchioiptv.epgbenchmark

import com.iamskorpz.watchioiptv.data.epg.XmlTvParser
import java.nio.file.Files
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
        repeat(3) { run ->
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
            println("rows=$rows bytes=${Files.size(path)} run=$run parseMs=${(System.nanoTime() - started) / 1e6} checksum=$checksum")
        }
    } finally {
        Files.deleteIfExists(path)
    }
}
