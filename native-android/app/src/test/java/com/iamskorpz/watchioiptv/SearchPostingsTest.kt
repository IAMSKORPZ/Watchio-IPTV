package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.data.library.SearchMatchType
import com.iamskorpz.watchioiptv.data.library.CompactRow
import com.iamskorpz.watchioiptv.data.library.CompactSegment
import com.iamskorpz.watchioiptv.data.library.SearchPostings
import com.iamskorpz.watchioiptv.data.library.prepareSearchText
import com.iamskorpz.watchioiptv.data.library.rankPreparedSearchText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchPostingsTest {
    @Test
    fun compactBlockChecksIntegrityAndFiltersMatchesBeforeLimiting() {
        val rows = listOf(CompactRow(1, "red moonlight", ""), CompactRow(2, "blue moonlight", ""))
        val out = java.io.ByteArrayOutputStream()
        CompactSegment.from(rows).write(out, "movies", 3)
        val bytes = out.toByteArray()
        val fast = CompactSegment.read(bytes, "movies", 3)
        val streamed = CompactSegment.read(bytes.inputStream(), "movies", 3)
        for (block in listOf(fast, streamed)) {
            val hits = block.search(prepareSearchText("moonlight"), emptyList(), 1, { it != 1L })
            assertEquals(listOf(2L), hits.map { it.id })
        }
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            CompactSegment.read(bytes, "movies", 3)
        }
    }

    private data class Row(val id: String, val title: String, val subtitle: String = "")

    private val catalogue = listOf(
        Row("uk", "UK | Sky Sports Main Event FHD"),
        Row("us", "US Sky Sports Main Event 4K"),
        Row("news", "Sky Sports News HD"),
        Row("racing", "Sky Sports Racing"),
        Row("one", "Dune 1984"),
        Row("two", "Dune 2021"),
        Row("duplicate", "Dune 2021"),
        Row("series", "The Expanse"),
        Row("mid", "Moonlight Archive"),
        Row("accent", "Caf\u00e9 Horizon"),
        Row("punctuation", "Spider-Man"),
        Row("subtitle", "Orbital Stories", "Coastal Special"),
        Row("chinese", "\u7409\u7483\u7535\u89c6"),
    )

    @Test fun postingsPreserveRankerRecallAndIndependentExpectedOrder() {
        val cases = linkedMapOf(
            "sky sports main event" to listOf("uk", "us"),
            "dune 2021" to listOf("two", "duplicate"),
            "expan" to listOf("series"),
            "light archive" to listOf("mid"),
            "cafe horizon" to listOf("accent"),
            "spider man" to listOf("punctuation"),
            "astal special" to listOf("subtitle"),
            "\u7409\u7483" to listOf("chinese"),
            "d" to listOf("one", "two", "duplicate"),
            "moonligt archive" to listOf("mid"),
            "nothing here" to emptyList(),
        )
        for ((raw, expected) in cases) {
            val query = prepareSearchText(raw)
            val legacy = catalogue.mapIndexedNotNull { order, row ->
                val title = prepareSearchText(row.title)
                val subtitle = prepareSearchText(row.subtitle)
                val rank = rankPreparedSearchText(title, subtitle, query) ?: return@mapIndexedNotNull null
                val terms = SearchPostings.document(title.normalized, subtitle.normalized).split(' ').toSet()
                val clauses = if (rank.type == SearchMatchType.Fuzzy) SearchPostings.fuzzy(query) else SearchPostings.strong(query)
                assertTrue("$raw lost ${row.id}", clauses.any { clause ->
                    clause.split(' ').all { term ->
                        if (term.endsWith('*')) terms.any { it.startsWith(term.dropLast(1)) } else term in terms
                    }
                })
                Triple(row.id, rank, order)
            }.sortedWith(compareBy({ it.second.type.rank }, { it.second.distance }, { it.third })).map { it.first }
            assertEquals(raw, expected, legacy)
        }
    }

    @Test fun deterministicTitleVariantsPreserveExpectedMatchAndCandidateRecall() {
        val random = kotlin.random.Random(12)
        repeat(128) {
            val code = CharArray(10) { ('a'.code + random.nextInt(26)).toChar() }.concatToString()
            val title = prepareSearchText("UK | Xylophone $code Archive FHD")
            val subtitle = prepareSearchText("Coastal $code Collection")
            val cases = listOf(
                Triple("Xylophone $code Archive", SearchMatchType.Exact, 0),
                Triple("Xylophone $code", SearchMatchType.Prefix, 0),
                Triple("arch $code", SearchMatchType.TokenPrefix, 0),
                Triple("lopho", SearchMatchType.Contains, 0),
                Triple("astal $code", SearchMatchType.Contains, 1),
                Triple("x", SearchMatchType.TokenPrefix, 0),
                Triple(code.replaceRange(2, 3, "0"), SearchMatchType.Fuzzy, 1),
                Triple("xyloph0ne $code archive", SearchMatchType.Fuzzy, 1),
                Triple("xyloph0ne $code arch1ve", SearchMatchType.Fuzzy, 2),
            )
            val terms = SearchPostings.document(title.normalized, subtitle.normalized).split(' ').toSet()
            for ((raw, type, distance) in cases) {
                val query = prepareSearchText(raw)
                val ranked = rankPreparedSearchText(title, subtitle, query)
                assertEquals(raw, type, ranked?.type)
                assertEquals(raw, distance, ranked?.distance)
                if (type == SearchMatchType.Fuzzy && query.words.size > 1) {
                    assertTrue(raw, kotlin.math.abs(title.normalized.length - query.normalized.length) <= 2)
                    assertTrue(raw, com.iamskorpz.watchioiptv.data.library.fuzzySearchPieces(query.normalized)
                        .any(title.normalized::contains))
                } else {
                    val clauses = if (type == SearchMatchType.Fuzzy) SearchPostings.fuzzy(query) else SearchPostings.strong(query)
                    assertTrue(raw, clauses.any { clause ->
                        clause.split(' ').all { term ->
                            if (term.endsWith('*')) terms.any { it.startsWith(term.dropLast(1)) } else term in terms
                        }
                    })
                }
            }
        }
    }
}
