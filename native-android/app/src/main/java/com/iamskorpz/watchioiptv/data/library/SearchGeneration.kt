package com.iamskorpz.watchioiptv.data.library

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.domain.model.ContentType

internal data class SearchCatalogueDelta(val provider: ProviderId, val type: ContentType, val ids: Set<String>)

/** Brackets canonical mutations. A search can publish only against an idle, unchanged generation. */
class SearchCatalogGeneration {
    data class State(val revision: Long = 0, val writers: Int = 0)

    private val lock = Any()
    private val state = MutableStateFlow(State())
    val changes = state.asStateFlow()

    private data class CommittedDelta(val from: Long, val to: Long, val change: SearchCatalogueDelta)
    private var committed: CommittedDelta? = null

    suspend fun <T> mutate(block: suspend () -> T): T = mutate(null, block)

    internal suspend fun <T> mutate(change: SearchCatalogueDelta?, block: suspend () -> T): T =
        mutateTracking({ change }, block)

    internal suspend fun <T> mutateTracking(delta: (T) -> SearchCatalogueDelta?, block: suspend () -> T): T {
        val before = synchronized(lock) {
            val value = state.value
            committed = null
            state.value = State(value.revision + 1, value.writers + 1)
            value
        }
        var change: SearchCatalogueDelta? = null
        try {
            return block().also { change = delta(it) }
        } finally {
            synchronized(lock) {
                val value = state.value
                val next = State(value.revision + 1, value.writers - 1)
                val committedChange = change
                committed = if (committedChange != null && before.writers == 0 &&
                    value.revision == before.revision + 1 && next.writers == 0) {
                    CommittedDelta(before.revision, next.revision, committedChange)
                } else null
                state.value = next
            }
        }
    }

    internal fun completeChange(from: Long, to: Long): SearchCatalogueDelta? = synchronized(lock) {
        committed?.takeIf { it.from == from && it.to == to && state.value == State(to) }?.change
    }

    fun invalidate() = synchronized(lock) {
        committed = null
        val value = state.value
        state.value = value.copy(revision = value.revision + 1)
    }

    suspend fun idleRevision(): Long = changes.first { it.writers == 0 }.revision

    /** A concurrent catalogue commit invalidates the work, not the user's request. */
    internal suspend fun <T> readCurrent(read: suspend (Long) -> T): T {
        while (true) {
            currentCoroutineContext().ensureActive()
            val revision = idleRevision()
            try {
                val result = read(revision)
                if (isCurrent(revision)) return result
            } catch (changed: CatalogueChanged) {
                if (isCurrent(revision)) throw changed
            }
        }
    }
    fun isCurrent(revision: Long): Boolean = state.value == State(revision)
}

enum class SearchBackendMode { Legacy, Shadow, Indexed }

internal data class SearchOrder(
    val rank: Int,
    val distance: Int,
    val source: Int,
    val ordinal: Long,
    val title: String = "",
    val sourceId: String = "",
) : Comparable<SearchOrder> {
    override fun compareTo(other: SearchOrder): Int {
        val rankOrder = rank.compareTo(other.rank)
        if (rankOrder != 0) return rankOrder
        val distanceOrder = distance.compareTo(other.distance)
        if (distanceOrder != 0) return distanceOrder
        val sourceOrder = source.compareTo(other.source)
        if (sourceOrder != 0) return sourceOrder
        val titleOrder = binaryOrder(title, other.title)
        if (titleOrder != 0) return titleOrder
        val idOrder = binaryOrder(sourceId, other.sourceId)
        return if (idOrder == 0) ordinal.compareTo(other.ordinal) else idOrder
    }

    // SQLite BINARY orders UTF-8 by code point. UTF-16 string comparison differs for supplementary characters.
    private fun binaryOrder(left: String, right: String): Int {
        var offset = 0
        while (offset < left.length && offset < right.length) {
            val a = left.codePointAt(offset)
            val b = right.codePointAt(offset)
            if (a != b) return a.compareTo(b)
            offset += Character.charCount(a)
        }
        return left.length.compareTo(right.length)
    }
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

internal val searchableTypes = listOf(ContentType.Live, ContentType.Movie, ContentType.Series)
internal class CatalogueChanged : IllegalStateException("Search catalogue changed")
