package com.iamskorpz.watchioiptv.epgbenchmark

import com.iamskorpz.watchioiptv.data.epg.XmlTvParser
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking

fun main() = runBlocking {
    val valid = """<?xml version="1.0" encoding="UTF-16"?><tv><channel id="x"><display-name>Émissions</display-name></channel><programme channel="x" start="20261101013000 -0400" stop="20261101013000 -0500"><title>Émission &amp; météo</title><desc>À midi</desc></programme></tv>"""
    val bytes = valid.toByteArray(Charsets.UTF_16)
    val compressed = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(bytes) } }.toByteArray()
    val parser = XmlTvParser()
    GZIPInputStream(compressed.inputStream()).use { input ->
        val counts = parser.parse(input, { check(it.displayName == "Émissions") }, {
            check(it.title == "Émission & météo" && it.description == "À midi")
            check(it.endEpochMs - it.startEpochMs == 3_600_000L)
        })
        check(counts == (1 to 1))
    }
    val standardDeclaration = """<!DOCTYPE tv SYSTEM "xmltv.dtd"><tv><channel id="x"><display-name>News</display-name></channel></tv>"""
    check(parser.parse(standardDeclaration.byteInputStream(), { check(it.displayName == "News") }, {}) == (1 to 0))
    val bad = listOf(
        """<!DOCTYPE tv [<!ENTITY bad SYSTEM "file:///invalid">]><tv><channel id="x"><display-name>&bad;</display-name></channel></tv>""",
        """<tv><channel id="x"><display-name>Truncated</display-name>""",
    )
    for (xml in bad) check(runCatching { parser.parse(xml.byteInputStream(), {}, {}) }.isFailure)
    check(runCatching {
        GZIPInputStream(compressed.inputStream()).use { XmlTvParser(128).parse(it, {}, {}) }
    }.isFailure)
    println("EPG XML regression passed: gzip, UTF-16, Unicode, DST, malformed input, external entity declaration, decoded-size limit.")
}
