package com.iamskorpz.watchioiptv.data.library

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/** Brackets canonical mutations. A search can publish only against an idle, unchanged generation. */
class SearchCatalogGeneration {
    data class State(val revision: Long = 0, val writers: Int = 0)

    private val lock = Any()
    private val state = MutableStateFlow(State())
    val changes = state.asStateFlow()

    private fun advance(writerDelta: Int) = synchronized(lock) {
        val current = state.value
        state.value = State(current.revision + 1, current.writers + writerDelta)
    }

    suspend fun <T> mutate(block: suspend () -> T): T {
        advance(1)
        try {
            return block()
        } finally {
            advance(-1)
        }
    }

    fun invalidate() = advance(0)
    suspend fun idleRevision(): Long = changes.first { it.writers == 0 }.revision
    fun isCurrent(revision: Long): Boolean = state.value == State(revision)
}

enum class SearchBackendMode { Legacy, Shadow, Indexed }

internal data class SearchOrder(val rank: Int, val distance: Int, val source: Int, val ordinal: Long) :
    Comparable<SearchOrder> {
    override fun compareTo(other: SearchOrder): Int =
        compareValuesBy(this, other, SearchOrder::rank, SearchOrder::distance, SearchOrder::source, SearchOrder::ordinal)
}

/** Keeps only the requested window, including a one-row lookahead for continuation. */
internal class SearchWindow<T>(private val limit: Int) {
    private data class Match<T>(val order: SearchOrder, val value: T, val identity: String)

    private val items = java.util.PriorityQueue<Match<T>>(compareByDescending { it.order })
    private val byIdentity = mutableMapOf<String, Match<T>>()

    fun offer(order: SearchOrder, value: T, identity: String) {
        val previous = byIdentity[identity]
        if (previous != null) {
            if (order >= previous.order) return
            items.remove(previous)
        }
        if (items.size == limit) {
            if (order >= items.peek()!!.order) return
            byIdentity.remove(items.remove().identity)
        }
        val hit = Match(order, value, identity)
        items.add(hit)
        byIdentity[identity] = hit
    }

    val size: Int get() = items.size

    fun sorted(): List<Pair<SearchOrder, T>> = items.sortedBy { it.order }.map { it.order to it.value }
}

/**
 * With at most k edits at least one of k+1 disjoint pieces survives unchanged.
 * Avoid cutting a UTF-16 surrogate pair, since SQLite searches Unicode text.
 */
internal fun fuzzySearchPieces(normalized: String): List<String> {
    if (normalized.length < 5 || normalized.any(Char::isSurrogate)) return emptyList()
    val pieces = if (normalized.length <= 7) 2 else 3
    return (0 until pieces).map {
        normalized.substring(it * normalized.length / pieces, (it + 1) * normalized.length / pieces)
    }.distinct()
}
