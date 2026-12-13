package com.iamskorpz.watchioiptv.data.epg

import com.iamskorpz.watchioiptv.core.database.EpgChannelEntity
import com.iamskorpz.watchioiptv.core.database.LiveStreamEntity
import com.iamskorpz.watchioiptv.core.database.M3uItemEntity
import com.iamskorpz.watchioiptv.core.util.TextNormalizer

class EpgChannelMatcher {
    fun matchXtream(stream: LiveStreamEntity, channels: List<EpgChannelEntity>): String? =
        match(stream.epgChannelId, stream.name, channels)

    fun matchM3u(item: M3uItemEntity, channels: List<EpgChannelEntity>): String? =
        match(item.tvgId, item.name, channels)

    fun match(primaryId: String?, displayName: String, channels: List<EpgChannelEntity>): String? {
        val id = primaryId?.trim()?.takeIf { it.isNotBlank() }
        if (id != null) {
            channels.firstOrNull { it.epgChannelId == id }?.let { return it.epgChannelId }
            val ids = channels.filter { it.epgChannelId.equals(id, ignoreCase = true) }
            if (ids.isNotEmpty()) return ids.singleOrNull()?.epgChannelId
        }
        val exact = channels.filter { it.displayName == displayName }
        if (exact.isNotEmpty()) return exact.singleOrNull()?.epgChannelId
        val folded = channels.filter { it.displayName.equals(displayName, ignoreCase = true) }
        if (folded.isNotEmpty()) return folded.singleOrNull()?.epgChannelId
        val normalized = TextNormalizer.normalizeForSearch(displayName)
        val normalizedMatches = channels.filter { it.normalizedName == normalized }
        if (normalizedMatches.isNotEmpty()) return normalizedMatches.singleOrNull()?.epgChannelId
        val compact = compact(displayName)
        if (compact.isEmpty()) return null
        val names = channels.filter { compact(it.displayName) == compact }
        if (names.isNotEmpty()) return names.singleOrNull()?.epgChannelId
        return channels.singleOrNull { compactId(it.epgChannelId) == compact }?.epgChannelId
    }
    fun compact(value: String): String =
        TextNormalizer.normalizeForSearch(value)
            .replace(Regex("\\b(uk|us|ca|fr|de|es|it|tr|ar|ie|au|nz|pl|ex|al|nl|be|pt|gr)\\b"), "")
            .replace(Regex("\\b(fhd|uhd|hd|sd|vip|vm|4k|backup|raw|1080p|720p|50fps|h265|hevc|reloc)\\b"), "")
            .replace(Regex("[^a-z0-9]"), "")

    fun compactId(value: String): String =
        value.lowercase()
            .replace(Regex("\\.(uk|us|ca|fr|de|es|it|tr|ar|ie|au|nz|pl|ex|al|nl|be|pt|gr)$"), "")
            .replace(Regex("[^a-z0-9]"), "")
}

class EpgMatchIndex(
    channels: List<EpgChannelEntity>,
    private val matcher: EpgChannelMatcher = EpgChannelMatcher(),
) {
    private val byExactId = channels.associateBy { it.epgChannelId }
    private val byLowerId = uniqueIds(channels) { it.epgChannelId.lowercase() }
    private val byExactName = uniqueIds(channels) { it.displayName }
    private val byLowerName = uniqueIds(channels) { it.displayName.lowercase() }
    private val byNormalizedName = uniqueIds(channels) { it.normalizedName }
    private val byCompactName = uniqueIds(channels) { matcher.compact(it.displayName) }
    private val byCompactId = uniqueIds(channels) { matcher.compactId(it.epgChannelId) }

    private fun uniqueIds(channels: List<EpgChannelEntity>, key: (EpgChannelEntity) -> String): Map<String, String?> =
        buildMap {
            for (channel in channels) {
                val name = key(channel)
                put(name, if (containsKey(name)) null else channel.epgChannelId)
            }
        }
    fun match(primaryId: String?, displayName: String): String? {
        val id = primaryId?.trim()?.takeIf { it.isNotBlank() }
        if (id != null) {
            byExactId[id]?.let { return it.epgChannelId }
            val foldedId = id.lowercase()
            if (foldedId in byLowerId) return byLowerId[foldedId]
        }
        if (displayName in byExactName) return byExactName[displayName]
        val folded = displayName.lowercase()
        if (folded in byLowerName) return byLowerName[folded]
        val normalized = TextNormalizer.normalizeForSearch(displayName)
        if (normalized in byNormalizedName) return byNormalizedName[normalized]
        val compact = matcher.compact(displayName)
        if (compact.isNotBlank()) {
            if (compact in byCompactName) return byCompactName[compact]
            byCompactId[compact]?.let { return it }
        }
        return null
    }
}
