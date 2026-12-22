package com.iamskorpz.watchioiptv.data.epg

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

class XmlTvParser(private val maxDecodedBytes: Long = 512L * 1024 * 1024) {
    init {
        require(maxDecodedBytes > 0)
    }
    suspend fun parse(
        inputStream: InputStream,
        onChannel: suspend (EpgChannel) -> Unit,
        onProgramme: suspend (EpgProgramme) -> Unit,
    ): Pair<Int, Int> {
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        val context = currentCoroutineContext()
        if (parser.getFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL)) {
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
        }
        parser.setInput(object : FilterInputStream(inputStream) {
            private var remaining = maxDecodedBytes

            override fun read(): Int {
                context.ensureActive()
                val byte = inputStream.read()
                if (byte >= 0) consume(1)
                return byte
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                context.ensureActive()
                val read = inputStream.read(buffer, offset, minOf(length.toLong(), remaining.coerceAtMost(Int.MAX_VALUE.toLong()) + 1).toInt())
                if (read > 0) consume(read)
                return read
            }

            private fun consume(count: Int) {
                remaining -= count
                if (remaining < 0) throw IOException("Decoded XMLTV exceeds the import size limit.")
            }
        }, null)
        var event = parser.eventType
        while (event != XmlPullParser.START_TAG && event != XmlPullParser.END_DOCUMENT) {
            event = parser.nextToken()
            if (event == XmlPullParser.DOCDECL) {
                // XMLTV feeds may declare the standard DTD. The parser must never load it.
                require(standardXmlTvDeclaration.matches(parser.text.orEmpty().trim())) {
                    "Unsupported XMLTV document type."
                }
            }
        }
        require(event == XmlPullParser.START_TAG && parser.name == "tv") { "Invalid XMLTV root." }
        val digest = MessageDigest.getInstance("SHA-256")
        var channels = 0
        var programmes = 0
        while (event != XmlPullParser.END_DOCUMENT) {
            currentCoroutineContext().ensureActive()
            if (event == XmlPullParser.START_TAG && parser.depth == 2) {
                when (parser.name) {
                    "channel" -> parseChannel(parser)?.let {
                        onChannel(it)
                        channels++
                    }
                    "programme" -> parseProgramme(parser, digest)?.let {
                        onProgramme(it)
                        programmes++
                    }
                }
            }
            event = parser.next()
        }
        return channels to programmes
    }

    private fun parseChannel(parser: XmlPullParser): EpgChannel? {
        val id = parser.getAttributeValue(null, "id")?.trim()?.takeIf { it.isNotBlank() } ?: return null
        var displayName: String? = null
        var icon: String? = null
        var event = parser.next()
        while (!(event == XmlPullParser.END_TAG && parser.depth == 2 && parser.name == "channel")) {
            if (event == XmlPullParser.START_TAG && parser.depth == 3) {
                when (parser.name) {
                    "display-name" -> if (displayName == null) displayName = parser.nextText().trim().takeIf { it.isNotBlank() }
                    "icon" -> icon = parser.getAttributeValue(null, "src")?.trim()?.takeIf { it.isNotBlank() }
                }
            }
            check(event != XmlPullParser.END_DOCUMENT) { "Truncated XMLTV entry." }
            event = parser.next()
        }
        return EpgChannel(id, displayName ?: id, icon)
    }

    private fun parseProgramme(parser: XmlPullParser, digest: MessageDigest): EpgProgramme? {
        val channel = parser.getAttributeValue(null, "channel")?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val start = parseXmlTvTime(parser.getAttributeValue(null, "start")) ?: return null
        val stop = parseXmlTvTime(parser.getAttributeValue(null, "stop")) ?: return null
        if (stop <= start) return null
        var title: String? = null
        var desc: String? = null
        var event = parser.next()
        while (!(event == XmlPullParser.END_TAG && parser.depth == 2 && parser.name == "programme")) {
            if (event == XmlPullParser.START_TAG && parser.depth == 3) {
                when (parser.name) {
                    "title" -> if (title == null) title = parser.nextText().collapse()
                    "desc" -> if (desc == null) desc = parser.nextText().collapse()
                    else -> skipTag(parser)
                }
            }
            check(event != XmlPullParser.END_DOCUMENT) { "Truncated XMLTV entry." }
            event = parser.next()
        }
        val safeTitle = title?.takeIf { it.isNotBlank() } ?: "Untitled"
        return EpgProgramme(
            channelId = channel,
            programmeId = programmeId(digest, channel, start, stop, safeTitle),
            title = safeTitle,
            description = desc?.takeIf { it.isNotBlank() },
            startEpochMs = start,
            endEpochMs = stop,
        )
    }

    private fun skipTag(parser: XmlPullParser) {
        var depth = 1
        while (depth != 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> error("Truncated XMLTV element.")
            }
        }
    }

    fun parseXmlTvTime(value: String?): Long? {
        val match = timestamp.matchEntire(value?.trim().orEmpty()) ?: return null
        val raw = match.groupValues[1]
        return try {
            val time = LocalDateTime.of(
                raw.substring(0, 4).toInt(), raw.substring(4, 6).toInt(), raw.substring(6, 8).toInt(),
                raw.substring(8, 10).toInt(), raw.substring(10, 12).toInt(), raw.substring(12, 14).toInt(),
            )
            val hours = match.groups[3]?.value?.toInt() ?: 0
            val minutes = match.groups[4]?.value?.toInt() ?: 0
            if (minutes > 59) return null
            val seconds = (hours * 3600 + minutes * 60) * if (match.groupValues[2] == "-") -1 else 1
            time.toEpochSecond(ZoneOffset.ofTotalSeconds(seconds)) * 1000
        } catch (_: DateTimeException) {
            null
        }
    }

    private fun programmeId(digest: MessageDigest, channel: String, start: Long, stop: Long, title: String): String {
        val hash = digest.digest("$channel|$start|$stop|${title.trim().lowercase()}".toByteArray(Charsets.UTF_8))
        return buildString(32) {
            for (index in 0 until 16) {
                val byte = hash[index].toInt() and 0xff
                append(hex[byte ushr 4])
                append(hex[byte and 15])
            }
        }
    }

    private fun String.collapse(): String = replace(whitespace, " ").trim()

    private companion object {
        val standardXmlTvDeclaration = Regex("""tv(?:\s+SYSTEM\s+(?:"xmltv\.dtd"|'xmltv\.dtd'))?""")
        val timestamp = Regex("""(\d{14})(?:\s*([+-])(\d{2}):?(\d{2})|\s*Z)?""")
        val whitespace = Regex("\\s+")
        const val hex = "0123456789abcdef"
    }
}
