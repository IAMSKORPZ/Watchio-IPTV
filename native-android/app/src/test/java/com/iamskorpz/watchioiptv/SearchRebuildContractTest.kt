package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.data.library.SearchCatalogGeneration
import com.iamskorpz.watchioiptv.data.library.SearchMatchType
import com.iamskorpz.watchioiptv.data.library.SearchOrder
import com.iamskorpz.watchioiptv.data.library.SearchWindow
import com.iamskorpz.watchioiptv.data.library.fuzzySearchPieces
import com.iamskorpz.watchioiptv.data.library.normalizeSearchQuery
import com.iamskorpz.watchioiptv.data.library.rankSearchText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchRebuildContractTest {
    @Test fun rankingFixturesCoverAccentsScriptsSubstringAndSubtitle() {
        val cases = listOf(
            Triple("Café Horizon", "CAFE HORIZON", SearchMatchType.Exact),
            Triple("Moonlight Archive", "moonl", SearchMatchType.TokenPrefix),
            Triple("Moonlight Archive", "light archive", SearchMatchType.Contains),
            Triple("Solar News", "solra news", SearchMatchType.Fuzzy),
            Triple("琉璃电视", "琉璃", SearchMatchType.TokenPrefix),
            Triple("Спутник Орбита", "спутник", SearchMatchType.Prefix),
            Triple("King's Road", "Kings Road", SearchMatchType.Exact),
        )
        for ((title, query, kind) in cases) assertEquals(query, kind, rankSearchText(title, null, query)?.type)
        assertEquals(SearchMatchType.Contains, rankSearchText("Night Train", "Coastal Special", "astal special")?.type)
        assertEquals(null, rankSearchText("Night Train", null, ""))
        assertEquals(null, rankSearchText("Night Train", null, "missing programme"))
    }

    @Test fun fuzzyPieceFilterRetainsEveryFixtureAcceptedByRanker() {
        for (query in listOf("abcdef", "moonlight", "harry potter", "café horizon", "спутник")) {
            val normalized = normalizeSearchQuery(query)
            val pieces = fuzzySearchPieces(normalized)
            val variants = normalized.indices.flatMap { i ->
                listOf(normalized.removeRange(i, i + 1), normalized.replaceRange(i, i + 1, "x"), normalized.replaceRange(i, i, "x"))
            }
            val accepted = variants.flatMap { first ->
                listOf(first) + first.indices.flatMap { i ->
                    listOf(first.removeRange(i, i + 1), first.replaceRange(i, i + 1, "z"), first.replaceRange(i, i, "z"))
                }
            }.filter { rankSearchText(it, null, query)?.type == SearchMatchType.Fuzzy }
            assertTrue(query, accepted.isNotEmpty())
            assertTrue(query, accepted.all { candidate ->
                val title = normalizeSearchQuery(candidate)
                pieces.any(title::contains)
            })
        }
    }

    @Test fun boundedWindowKeepsBestDuplicateAndStableTieOrder() {
        val window = SearchWindow<String>(3)
        window.offer(SearchOrder(2, 0, 0, 0), "weaker duplicate", "a")
        window.offer(SearchOrder(1, 0, 0, 3), "third", "c")
        window.offer(SearchOrder(1, 0, 0, 2), "second", "b")
        window.offer(SearchOrder(3, 0, 0, 0), "worse", "d")
        window.offer(SearchOrder(1, 0, 0, 1), "first", "a")
        assertEquals(listOf("first", "second", "third"), window.sorted().map { it.second })
    }

    @Test fun overlappingMutationsAndCancellationNeverRevalidateAnOldGeneration() = runTest {
        val fence = SearchCatalogGeneration()
        val old = fence.idleRevision()
        val finish = CompletableDeferred<Unit>()
        val writer = async { fence.mutate { finish.await() } }
        runCurrent()
        val reader = async { fence.idleRevision() }
        runCurrent()
        assertFalse(fence.isCurrent(old))
        assertFalse(reader.isCompleted)
        fence.mutate { assertFalse(fence.isCurrent(old)) }
        runCurrent()
        assertFalse(reader.isCompleted)
        writer.cancelAndJoin()
        val fresh = reader.await()
        assertTrue(fence.isCurrent(fresh))
        assertFalse(fence.isCurrent(old))
        fence.invalidate()
        assertFalse(fence.isCurrent(fresh))
    }
}
