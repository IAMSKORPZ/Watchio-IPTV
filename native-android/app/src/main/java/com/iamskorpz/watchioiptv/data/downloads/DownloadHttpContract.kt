package com.iamskorpz.watchioiptv.data.downloads

import java.io.IOException

internal class UnsafeDownloadResume : IOException("Download requires a fresh transfer.")

internal object DownloadHttpContract {
    fun strongTag(value: String?): String? = value?.takeIf {
        it.length in 2..512 && it.first() == '"' && it.last() == '"' &&
            it.substring(1, it.lastIndex).all { character -> character in '!'..'~' && character != '"' }
    }

    fun requireBinaryMedia(contentType: String?) {
        val type = contentType?.substringBefore(';')?.trim()?.lowercase() ?: return
        if (type.startsWith("text/") || type in setOf("application/json", "application/xml", "application/problem+json")) {
            throw IOException("Provider did not return binary download media.")
        }
    }

    private val contentRange = Regex("""bytes (\d+)-(\d+)/(\d+)""")

    fun validate(
        status: Int,
        position: Long,
        length: Long,
        range: String?,
        contentLength: String?,
        total: Long?,
    ): Long? {
        val declared = contentLength?.let { it.toLongOrNull()?.takeIf { size -> size >= 0 } ?: throw UnsafeDownloadResume() }
        if (status == 200 && position == 0L && range == null) return declared
        if (status != 206) throw UnsafeDownloadResume()
        val match = contentRange.matchEntire(range.orEmpty()) ?: throw UnsafeDownloadResume()
        val start = match.groupValues[1].toLongOrNull() ?: throw UnsafeDownloadResume()
        val end = match.groupValues[2].toLongOrNull() ?: throw UnsafeDownloadResume()
        val size = match.groupValues[3].toLongOrNull() ?: throw UnsafeDownloadResume()
        if (start != position || end < start || end >= size || (total != null && size != total)) {
            throw UnsafeDownloadResume()
        }
        val count = end - start + 1
        val expected = if (length == -1L) size - start else minOf(length, size - start)
        if (count != expected || (declared != null && declared != count)) throw UnsafeDownloadResume()
        return size
    }
}
