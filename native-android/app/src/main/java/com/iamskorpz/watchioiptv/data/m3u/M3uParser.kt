package com.iamskorpz.watchioiptv.data.m3u

import com.iamskorpz.watchioiptv.domain.model.ContentType
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.PushbackInputStream
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

class M3uParser(
    private val classifier: M3uContentClassifier = M3uContentClassifier(),
    private val seriesParser: M3uSeriesParser = M3uSeriesParser(),
) {
    suspend fun parse(
        inputStream: InputStream,
        onHeaderEpgUrl: suspend (String) -> Unit = {},
        onM3uHeader: suspend () -> Unit = {},
        onItem: suspend (ParsedM3uItem) -> Unit,
    ): Int {
        var count = 0
        val currentMeta = mutableMapOf<String, String?>()
        var currentName: String? = null
        var pendingItem = false
        var previousTitle: String? = null
        var previousMeta: Map<String, String?>? = null

        playlistReader(inputStream).use { reader ->
            while (true) {
                coroutineContext.ensureActive()
                val raw = reader.readLine() ?: break
                val line = raw.trim().removePrefix("\uFEFF")
                when {
                    line.startsWith("#EXTM3U", ignoreCase = true) -> {
                        onM3uHeader()
                        val attributes = readAttributes(line)
                        firstNonBlank(attributes["url-tvg"], attributes["x-tvg-url"], attributes["tvg-url"])
                            ?.let { onHeaderEpgUrl(it) }
                    }
                    line.startsWith("#EXT-X-TARGETDURATION", ignoreCase = true) ||
                        line.startsWith("#EXT-X-MEDIA-SEQUENCE", ignoreCase = true) ||
                        line.startsWith("#EXT-X-PLAYLIST-TYPE", ignoreCase = true) -> {
                        throw IllegalArgumentException("HLS media playlist is not an M3U channel list.")
                    }
                    line.startsWith("#EXTINF", ignoreCase = true) -> {
                        val comma = metadataEnd(line)
                        val oldComma = line.indexOf(',')
                        previousTitle = if (oldComma >= 0 && oldComma < comma) line.substring(oldComma + 1).trim() else null
                        previousMeta = previousTitle?.let { readAttributes(line.substring(0, oldComma)) }
                        val metadataPart = if (comma >= 0) line.substring(0, comma) else line
                        currentName = if (comma >= 0) line.substring(comma + 1).trim().takeIf(String::isNotBlank) else null
                        currentMeta.clear()
                        readAttributes(metadataPart, currentMeta)
                        pendingItem = true
                    }
                    line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                        currentMeta["group-name"] = line.substringAfter(':').trim().takeIf(String::isNotBlank)
                        pendingItem = true
                    }
                    line.isBlank() || line.startsWith("#") -> Unit
                    pendingItem -> {
                        pendingItem = false
                        val url = line
                        val name = firstNonBlank(
                            currentName,
                            currentMeta["tvg-name"],
                            currentMeta["tvg-id"],
                            filenameFromUrl(url),
                        )
                        if (name == null) {
                            currentMeta.clear()
                            currentName = null
                            continue
                        }
                        val groupTitle = firstNonBlank(
                            currentMeta["group-title"],
                            currentMeta["group-name"],
                            FALLBACK_GROUP,
                        ) ?: FALLBACK_GROUP
                        val older = previousMeta
                        val previousIdentity = older?.let {
                            M3uIdentity(
                                firstNonBlank(previousTitle, it["tvg-name"], it["tvg-id"], filenameFromUrl(url)) ?: name,
                                firstNonBlank(it["group-title"], currentMeta["group-name"], FALLBACK_GROUP) ?: FALLBACK_GROUP,
                                it["tvg-id"],
                            )
                        }
                        // Identity and classification used the pre-existing splitter on these records.
                        val contentType = classifier.classify(url, previousIdentity?.name ?: name)
                        val series = seriesParser.parse(name)
                        onItem(
                            ParsedM3uItem(
                                name = name,
                                url = url,
                                tvgId = currentMeta["tvg-id"],
                                tvgName = currentMeta["tvg-name"],
                                tvgLogo = currentMeta["tvg-logo"],
                                tvgUrl = currentMeta["tvg-url"],
                                tvgRec = currentMeta["tvg-rec"],
                                tvgShift = firstNonBlank(currentMeta["tvg-shift"], currentMeta["timeshift"]),
                                groupTitle = groupTitle,
                                groupName = currentMeta["group-name"],
                                userAgent = firstNonBlank(currentMeta["user-agent"], currentMeta["http-user-agent"]),
                                referrer = firstNonBlank(currentMeta["referrer"], currentMeta["http-referrer"]),
                                catchupType = currentMeta["catchup"],
                                catchupSource = currentMeta["catchup-source"],
                                catchupDays = currentMeta["catchup-days"]?.toIntOrNull(),
                                timeshiftHours = firstNonBlank(currentMeta["tvg-shift"], currentMeta["timeshift"])?.toDoubleOrNull(),
                                channelNumber = firstNonBlank(currentMeta["tvg-chno"], currentMeta["channel-number"]),
                                contentType = contentType,
                                seriesName = series?.name,
                                seasonNumber = series?.seasonNumber,
                                episodeNumber = series?.episodeNumber,
                                playlistOrder = count,
                                previousIdentity = previousIdentity,
                            ),
                        )
                        count += 1
                        currentMeta.clear()
                        currentName = null
                    }
                }
            }
        }
        return count
    }

    private fun playlistReader(input: InputStream): BufferedReader {
        val stream = PushbackInputStream(input, 3)
        val prefix = ByteArray(3)
        var length = 0
        while (length < prefix.size) {
            val next = stream.read()
            if (next < 0) break
            prefix[length++] = next.toByte()
        }
        fun matches(vararg bytes: Int) = length >= bytes.size &&
            bytes.indices.all { (prefix[it].toInt() and 255) == bytes[it] }
        val (charset, skip) = when {
            matches(0xef, 0xbb, 0xbf) -> Charsets.UTF_8 to 3
            matches(0xff, 0xfe) -> Charsets.UTF_16LE to 2
            matches(0xfe, 0xff) -> Charsets.UTF_16BE to 2
            else -> Charsets.UTF_8 to 0
        }
        stream.unread(prefix, skip, length - skip)
        return BufferedReader(InputStreamReader(stream, charset))
    }

    fun extractAttribute(line: String, attribute: String): String? =
        readAttributes(line)[attribute.lowercase()]

    private fun readAttributes(
        line: String,
        destination: MutableMap<String, String?> = LinkedHashMap(),
    ): Map<String, String?> {
        for (match in attributePattern.findAll(line)) {
            val key = match.groupValues[1].lowercase()
            if (!destination.containsKey(key)) {
                destination[key] = (match.groups[2]?.value ?: match.groups[3]?.value ?: match.groups[4]?.value)
                    ?.trim()?.takeIf(String::isNotBlank)
            }
        }
        return destination
    }

    private fun metadataEnd(line: String): Int {
        var quote: Char? = null
        var awaitingValue = false
        for ((index, character) in line.withIndex()) {
            if (quote != null) {
                if (character == quote) quote = null
            } else if (character == ',') {
                return index
            } else if (character == '=') {
                awaitingValue = true
            } else if (awaitingValue && !character.isWhitespace()) {
                if (character == '"' || character == '\'') quote = character
                awaitingValue = false
            }
        }
        return -1
    }

    companion object {
        private val attributePattern = Regex("""(?:^|\s)([\w-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s,]+))""")

        const val FALLBACK_GROUP = "Diğer"

        fun firstNonBlank(vararg values: String?): String? =
            values.firstNotNullOfOrNull { it?.trim()?.takeIf(String::isNotBlank) }

        fun filenameFromUrl(url: String): String? {
            val path = url.substringBefore('#').substringBefore('?').trimEnd('/')
            return path.substringAfterLast('/').trim().takeIf(String::isNotBlank)
        }
    }
}

class M3uContentClassifier {
    fun classify(url: String, name: String? = null): ContentType {
        val haystack = "${url.lowercase()} ${name.orEmpty().lowercase()}"
        return when {
            "movie" in haystack -> ContentType.Movie
            "series" in haystack -> ContentType.Series
            else -> ContentType.Live
        }
    }
}

data class M3uSeriesMatch(
    val name: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
)

class M3uSeriesParser {
    private val compact = Regex("^(.+?)\\s+S(\\d{1,2})\\s*E(\\d{1,3})", RegexOption.IGNORE_CASE)
    private val words = Regex("^(.+?)\\s+Season\\s+(\\d{1,2})\\s+Episode\\s+(\\d{1,3})", RegexOption.IGNORE_CASE)

    fun parse(name: String): M3uSeriesMatch? {
        val trimmed = name.trim()
        val match = compact.find(trimmed) ?: words.find(trimmed) ?: return null
        return M3uSeriesMatch(
            name = match.groupValues[1].trim(),
            seasonNumber = match.groupValues[2].toIntOrNull() ?: return null,
            episodeNumber = match.groupValues[3].toIntOrNull() ?: return null,
        )
    }
}
