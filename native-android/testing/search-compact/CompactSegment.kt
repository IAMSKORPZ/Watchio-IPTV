package com.iamskorpz.watchioiptv.data.library

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.Files
import java.nio.file.Path
import java.util.BitSet
import java.util.concurrent.atomic.AtomicReference
import java.util.zip.CRC32
import java.util.zip.CheckedInputStream
import java.util.zip.CheckedOutputStream

internal data class CompactRow(val id: Long, val title: String, val subtitle: String, val order: Long = id)
internal data class CompactHit(val id: Long, val rank: Int, val distance: Int, val order: Long)

internal val hitOrder = compareBy(CompactHit::rank, CompactHit::distance, CompactHit::order, CompactHit::id)

private const val BUCKETS = 1 shl 17
private const val MAGIC = 0x57435031
private const val MAX_ROWS = 1_000_000
private const val MAX_PAYLOAD = 128 * 1024 * 1024

/**
 * Host prototype. Each provider and content type owns a separate immutable segment.
 * A segment's slot order is canonical rank tie order. Slots never leave the engine.
 * Postings contain positive varint deltas; bucket collisions only add candidates.
 */
internal class CompactSegment private constructor(
    private val ids: LongArray,
    private val orders: LongArray,
    private val offsets: IntArray,
    private val text: ByteArray,
    private val lists: Array<ByteArray?>,
) {
    private fun textAt(slot: Int, field: Int): String {
        val index = 2 * slot + field
        val start = offsets[index]
        return String(text, start, offsets[index + 1] - start, UTF_8)
    }

    private fun title(slot: Int) = textAt(slot, 0)
    private fun subtitle(slot: Int) = textAt(slot, 1)
    private fun hit(slot: Int, rank: Int, distance: Int = 0) =
        CompactHit(ids[slot], rank, distance, orders[slot])

    private fun postings(keys: List<Int>, check: () -> Unit): BitSet {
        val selected = keys.distinct().map { lists[it] ?: return BitSet() }.sortedBy { it.size }
        val result = BitSet(ids.size)
        for ((position, bytes) in selected.withIndex()) {
            val intersection = if (position == 0) result else BitSet(ids.size)
            var slot = -1
            var cursor = 0
            var decoded = 0
            while (cursor < bytes.size) {
                if (decoded++ and 127 == 0) check()
                var delta = 0
                var shift = 0
                do {
                    val digit = bytes[cursor++].toInt() and 255
                    delta = delta or ((digit and 127) shl shift)
                    shift += 7
                } while (digit and 128 != 0)
                slot += delta
                if (position == 0 || result[slot]) intersection.set(slot)
            }
            if (position > 0) result.and(intersection)
            if (result.isEmpty) break
        }
        return result
    }

    internal fun headFromSlots(exact: List<Int>, prefix: List<Int>): List<CompactHit> =
        exact.map { hit(it, 0) } + prefix.map { hit(it, 1) }

    internal fun head(query: PreparedSearchText, limit: Int, eligible: (Long) -> Boolean): List<CompactHit> {
        val exact = ArrayList<CompactHit>(limit)
        val prefix = ArrayList<CompactHit>(limit)
        val word = query.normalized + " "
        for (slot in ids.indices) {
            if (!eligible(ids[slot])) continue
            val value = title(slot)
            if (value == query.normalized && exact.size < limit) exact += hit(slot, 0)
            else if (value.startsWith(word) && prefix.size < limit) prefix += hit(slot, 1)
        }
        return (exact + prefix).take(limit)
    }

    internal fun search(
        query: PreparedSearchText,
        first: List<CompactHit>,
        limit: Int,
        eligible: (Long) -> Boolean,
        check: () -> Unit = {},
    ): List<CompactHit> {
        check()
        if (query.words.isEmpty()) return emptyList()
        val result = first.toMutableList()
        if (result.size == limit) return result
        val value = query.normalized
        val used = first.mapTo(mutableSetOf(), CompactHit::id)
        fun collect(candidates: BitSet, rank: Int, distance: Int = 0, matches: (Int) -> Boolean) {
            var slot = candidates.nextSetBit(0)
            var visited = 0
            while (slot >= 0 && result.size < limit) {
                if (visited++ and 127 == 0) check()
                val id = ids[slot]
                if (id !in used && eligible(id) && matches(slot)) {
                    result += hit(slot, rank, distance)
                    used += id
                }
                slot = candidates.nextSetBit(slot + 1)
            }
        }

        // A word's first three UTF-16 units are a necessary token-prefix condition.
        collect(postings(query.words.map { bucket(1, it.take(3)) }, check), 2) { slot ->
            val words = title(slot).split(' ')
            query.words.all { part -> words.any { it.startsWith(part) } }
        }
        if (result.size == limit || value.length < 5) return result

        collect(postings(grams(2, value, 3), check), 3) { title(it).contains(value) }
        if (result.size < limit) {
            collect(postings(grams(3, value, 3), check), 3, 1) { subtitle(it).contains(value) }
        }
        if (result.size == limit) return result

        val pieces = fuzzySearchPieces(value)
        val fuzzy = BitSet(ids.size)
        if (pieces.isEmpty()) {
            fuzzy.set(0, ids.size)
        } else {
            for (piece in pieces) {
                fuzzy.or(postings(grams(if (piece.length == 2) 4 else 2, piece, minOf(3, piece.length)), check))
            }
        }
        val threshold = if (value.length <= 7) 1 else 2
        val remaining = limit - result.size
        val window = SearchWindow<CompactHit>(remaining)
        var slot = fuzzy.nextSetBit(0)
        var visited = 0
        while (slot >= 0) {
            if (visited++ and 127 == 0) check()
            val id = ids[slot]
            if (id !in used && eligible(id)) {
                val title = title(slot)
                if ((query.words.size == 1 || kotlin.math.abs(title.length - value.length) <= threshold) &&
                    (pieces.isEmpty() || pieces.any(title::contains))) {
                    val match = rankPreparedSearchText(title, title.split(' '), subtitle(slot), query)
                    if (match?.type == SearchMatchType.Fuzzy) {
                        val hit = hit(slot, 4, match.distance)
                        // Slot is the stable tie breaker within this canonically sorted segment.
                        window.offer(SearchOrder(hit.rank, hit.distance, 0, slot.toLong()), hit, id.toString())
                    }
                }
            }
            slot = fuzzy.nextSetBit(slot + 1)
        }
        return result + window.sorted().map { it.second }
    }

    internal fun write(path: Path, scope: String, generation: Long) {
        writeArchive(path, scope, generation, ids, orders, offsets) { out ->
            out.writeInt(text.size)
            out.write(text)
            for (posting in lists) {
                out.writeInt(posting?.size ?: 0)
                if (posting != null) out.write(posting)
            }
        }
    }

    internal class Builder(rows: Int) {
        private val ids = LongArray(rows)
        private val orders = LongArray(rows)
        private val offsets = IntArray(2 * rows + 1)
        private val text = ByteArrayOutputStream()
        private val bytes = arrayOfNulls<ByteArrayOutputStream>(BUCKETS)
        private val lastSlot = IntArray(BUCKETS) { -1 }
        private var slot = 0

        private fun append(key: Int) {
            if (lastSlot[key] == slot) return
            val posting = bytes[key] ?: ByteArrayOutputStream(8).also { bytes[key] = it }
            var delta = slot - lastSlot[key]
            while (delta >= 128) {
                posting.write((delta and 127) or 128)
                delta = delta ushr 7
            }
            posting.write(delta)
            lastSlot[key] = slot
        }

        fun add(row: CompactRow) {
            require(slot == 0 || orders[slot - 1] < row.order ||
                (orders[slot - 1] == row.order && ids[slot - 1] < row.id))
            ids[slot] = row.id
            orders[slot] = row.order
            offsets[2 * slot] = text.size()
            text.write(row.title.toByteArray(UTF_8))
            offsets[2 * slot + 1] = text.size()
            text.write(row.subtitle.toByteArray(UTF_8))
            for (word in row.title.split(' ')) {
                for (length in 1..minOf(word.length, 3)) append(bucket(1, word.substring(0, length)))
            }
            addGrams(2, row.title, 3)
            addGrams(3, row.subtitle, 3)
            addGrams(4, row.title, 2)
            slot++
        }

        private fun addGrams(kind: Int, value: String, size: Int) {
            for (start in 0..value.length - size) append(bucket(kind, value, start, size))
        }

        private fun sealOffsets() {
            require(slot == ids.size)
            offsets[2 * slot] = text.size()
        }

        fun write(path: Path, scope: String, generation: Long) {
            sealOffsets()
            writeArchive(path, scope, generation, ids, orders, offsets) { out ->
                out.writeInt(text.size())
                text.writeTo(out)
                for (posting in bytes) {
                    out.writeInt(posting?.size() ?: 0)
                    posting?.writeTo(out)
                }
            }
        }

        fun finish(): CompactSegment {
            sealOffsets()
            return CompactSegment(ids, orders, offsets, text.toByteArray(), Array(BUCKETS) { bytes[it]?.toByteArray() })
        }
    }

    companion object {
        private fun writeArchive(
            path: Path,
            scope: String,
            generation: Long,
            ids: LongArray,
            orders: LongArray,
            offsets: IntArray,
            body: (DataOutputStream) -> Unit,
        ) {
            val crc = CRC32()
            DataOutputStream(CheckedOutputStream(Files.newOutputStream(path).buffered(), crc)).use { out ->
                out.writeInt(MAGIC)
                out.writeUTF(scope)
                out.writeLong(generation)
                out.writeInt(ids.size)
                for (i in ids.indices) {
                    out.writeLong(ids[i])
                    out.writeLong(orders[i])
                }
                offsets.forEach(out::writeInt)
                body(out)
                out.writeLong(crc.value)
            }
        }

        internal fun read(path: Path, scope: String, generation: Long): CompactSegment {
            val crc = CRC32()
            return DataInputStream(CheckedInputStream(Files.newInputStream(path).buffered(), crc)).use { input ->
                require(input.readInt() == MAGIC)
                require(input.readUTF() == scope && input.readLong() == generation)
                val rows = input.readInt()
                require(rows in 0..MAX_ROWS)
                val ids = LongArray(rows)
                val orders = LongArray(rows)
                for (i in ids.indices) {
                    ids[i] = input.readLong()
                    orders[i] = input.readLong()
                }
                val offsets = IntArray(2 * rows + 1) { input.readInt() }
                val text = input.readNBytes(input.readInt().also { require(it in 0..MAX_PAYLOAD) })
                require(offsets.first() == 0 && offsets.last() == text.size)
                require((1 until offsets.size).all { offsets[it] >= offsets[it - 1] })
                var postingsBytes = 0L
                val lists = Array<ByteArray?>(BUCKETS) {
                    val length = input.readInt()
                    require(length >= 0)
                    postingsBytes += length
                    require(postingsBytes <= MAX_PAYLOAD)
                    if (length == 0) null else input.readNBytes(length).also { require(it.size == length) }
                }
                val expected = crc.value
                require(input.readLong() == expected && input.read() == -1)
                CompactSegment(ids, orders, offsets, text, lists)
            }
        }

        internal fun from(rows: List<CompactRow>): CompactSegment =
            Builder(rows.size).apply { rows.sortedWith(compareBy(CompactRow::order, CompactRow::id)).forEach(::add) }.finish()

        private fun bucket(kind: Int, value: String, from: Int = 0, size: Int = value.length): Int {
            var hash = kind
            for (index in from until from + size) hash = 31 * hash + value[index].code
            hash = hash xor (hash ushr 16)
            return (hash * -1640531527 ushr 15) and (BUCKETS - 1)
        }

        private fun grams(kind: Int, value: String, size: Int): List<Int> =
            (0..value.length - size).map { bucket(kind, value, it, size) }.distinct()
    }
}

/** In-memory delta experiment. A crash discards the overlay and requires a canonical rebuild. */
internal class CompactGenerations(scope: String, revision: Long, base: CompactSegment) {
    internal data class Snapshot(
        val scope: String,
        val revision: Long,
        val base: CompactSegment,
        val replacements: Map<Long, CompactRow?> = emptyMap(),
        val overlay: CompactSegment? = null,
    )
    private val current = AtomicReference(Snapshot(scope, revision, base))

    fun snapshot(scope: String, revision: Long): Snapshot? =
        current.get().takeIf { it.scope == scope && it.revision == revision }

    fun publish(previous: Snapshot, revision: Long, complete: Boolean, edits: Map<Long, CompactRow?>): Boolean {
        if (!complete || revision <= previous.revision) return false
        require(edits.all { (id, row) -> row == null || row.id == id })
        val replacements = previous.replacements + edits
        val overlay = CompactSegment.from(replacements.values.filterNotNull())
        return current.compareAndSet(previous, previous.copy(revision = revision, replacements = replacements, overlay = overlay))
    }
}
