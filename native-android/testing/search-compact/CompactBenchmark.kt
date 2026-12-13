package com.iamskorpz.watchioiptv.data.library

import java.util.concurrent.atomic.AtomicReference
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.sql.Connection
import java.sql.DriverManager
import java.util.concurrent.CancellationException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

private val queries = listOf(
    "cafe horizon", "moonl", "light archive", "solra news", "tidal", "king's",
    "missing programme", "\u7409\u7483", "\u0441\u043f\u0443\u0442\u043d\u0438\u043a", "night train",
)
private const val LIMIT = 500
private const val SCOPE = "fixture-provider/Movie"
private const val REVISION = 1L

// Stand-in required by the isolated compiler. The ranker is compiled from the Android source.
internal data class WatchioSearchResult(
    val title: String, val subtitle: String?, val providerId: String, val contentType: String, val contentId: String,
)

private fun connect(path: Path): Connection = DriverManager.getConnection("jdbc:sqlite:" + path.toAbsolutePath())

private fun build(fixture: Connection, staging: Path, count: Int) {
    val builder = CompactSegment.Builder(count)
    connect(staging.resolve("title.sqlite")).use { titleDb ->
        titleDb.createStatement().use { statement ->
            statement.execute("CREATE TABLE title_lookup(slot INTEGER PRIMARY KEY, title TEXT NOT NULL)")
        }
        titleDb.autoCommit = false
        titleDb.prepareStatement("INSERT INTO title_lookup(slot,title) VALUES (?,?)").use { insert ->
            fixture.createStatement().use { statement ->
                statement.executeQuery("SELECT ordinal,title,subtitle,source_order FROM entry ORDER BY ordinal").use { rows ->
                    var slot = 0
                    while (rows.next()) {
                        val title = rows.getString(2)
                        builder.add(CompactRow(rows.getLong(1), title, rows.getString(3), rows.getLong(4)))
                        insert.setInt(1, slot++)
                        insert.setString(2, title)
                        insert.addBatch()
                        if (slot % 1024 == 0) insert.executeBatch()
                    }
                    insert.executeBatch()
                }
            }
        }
        titleDb.createStatement().use { it.execute("CREATE INDEX title_order ON title_lookup(title)") }
        titleDb.commit()
    }
    builder.write(Files.newOutputStream(staging.resolve("segment.bin")), SCOPE, REVISION)
}

private fun head(db: Connection, segment: CompactSegment, query: PreparedSearchText): List<CompactHit> {
    val exact = ArrayList<Int>(LIMIT)
    val prefix = ArrayList<Int>(LIMIT)
    db.prepareStatement("SELECT slot FROM title_lookup WHERE title=? ORDER BY slot LIMIT ?").use { statement ->
        statement.setString(1, query.normalized)
        statement.setInt(2, LIMIT)
        statement.executeQuery().use { rows -> while (rows.next()) exact += rows.getInt(1) }
    }
    if (exact.size < LIMIT) {
        db.prepareStatement("SELECT slot FROM title_lookup WHERE title>=? AND title<? ORDER BY slot LIMIT ?").use { statement ->
            statement.setString(1, query.normalized + " ")
            statement.setString(2, query.normalized + "!")
            statement.setInt(3, LIMIT - exact.size)
            statement.executeQuery().use { rows -> while (rows.next()) prefix += rows.getInt(1) }
        }
    }
    return segment.headFromSlots(exact, prefix)
}

private fun hydrate(db: Connection, hits: List<CompactHit>): List<List<String>> {
    if (hits.isEmpty()) return emptyList()
    val payload = HashMap<Long, List<String>>()
    val placeholders = hits.joinToString(",") { "?" }
    db.prepareStatement("SELECT ordinal,source_id,title,subtitle FROM entry WHERE ordinal IN ($placeholders)").use { statement ->
        hits.forEachIndexed { index, hit -> statement.setLong(index + 1, hit.id) }
        statement.executeQuery().use { rows ->
            while (rows.next()) payload[rows.getLong(1)] = listOf(rows.getString(2), rows.getString(3), rows.getString(4))
        }
    }
    return hits.map { payload.getValue(it.id) }
}

private fun scan(rows: List<CompactRow>, query: PreparedSearchText, limit: Int, eligible: (Long) -> Boolean = { true }) =
    rows.asSequence().filter { eligible(it.id) }.mapNotNull { row ->
        rankPreparedSearchText(row.title, row.title.split(' '), row.subtitle, query)?.let {
            CompactHit(row.id, it.type.rank, it.distance, row.order)
        }
    }.sortedWith(hitOrder).take(limit).toList()

private fun allRows(db: Connection): List<CompactRow> =
    db.createStatement().use { statement ->
        statement.executeQuery("SELECT ordinal,title,subtitle,source_order FROM entry ORDER BY ordinal").use { rows ->
            buildList {
                while (rows.next()) add(CompactRow(rows.getLong(1), rows.getString(2), rows.getString(3), rows.getLong(4)))
            }
        }
    }

private fun percentile(values: List<Double>, q: Double = .95) = values.sorted()[(ceil(values.size * q).toInt() - 1)]
private fun elapsed(start: Long) = (System.nanoTime() - start) / 1_000_000.0

private fun retained(): Long {
    repeat(3) { System.gc(); Thread.sleep(25) }
    return Runtime.getRuntime().run { totalMemory() - freeMemory() }
}

private fun trackedNativeKiB(): Long? = runCatching {
    val server = java.lang.management.ManagementFactory.getPlatformMBeanServer()
    val summary = server.invoke(
        javax.management.ObjectName("com.sun.management:type=DiagnosticCommand"),
        "vmNativeMemory", arrayOf(arrayOf("summary", "scale=KB")), arrayOf("[Ljava.lang.String;"),
    ) as String
    fun committed(label: String): Long =
        Regex(label + ".*?committed=(\\d+)KB").find(summary)!!.groupValues[1].toLong()
    committed("Total:") - committed("Java Heap")
}.getOrNull()
private fun verify(fixture: Connection) {
    val rows = allRows(fixture)
    val compact = CompactSegment.from(rows)
    val sampled = fixture.createStatement().use { statement ->
        statement.executeQuery("SELECT title FROM entry WHERE ordinal % 97=0 LIMIT 100").use { cursor ->
            buildList { while (cursor.next()) add(cursor.getString(1)) }
        }
    }
    val generated = sampled.flatMap {
        listOf(it, it.take(6), it.drop(1), it.replaceRange(2, 3, "0"), it.take(2))
    }
    for (input in (queries + generated).distinct()) {
        val query = prepareSearchText(input)
        val expected = scan(rows, query, LIMIT)
        check(expected == compact.search(query, compact.head(query, LIMIT) { true }, LIMIT, { true })) { input }
    }
    println("Ordered host parity: ${(queries + generated).distinct().size}")
}

private fun verifyEdges(directory: Path) {
    val rows = listOf(
        CompactRow(9, "solar news", "", 1),
        CompactRow(7, "solar news hd8", "", 2),
        CompactRow(6, "solar sunrise", "", 3),
        CompactRow(1, "moonlight archive", "", 4),
        CompactRow(8, "breaking story", "solar news", 5),
        CompactRow(2, "a \uD801\uDC37lex news", "", 6),
    )
    val compact = CompactSegment.from(rows)
    val query = prepareSearchText("solar news")
    val visible = { id: Long -> id != 9L }
    val head = compact.head(query, 4, visible)
    val complete = compact.search(query, head, 4, visible)
    check(complete.take(head.size) == head && complete == scan(rows, query, 4, visible))
    check(compact.search(query, compact.head(query, 1, visible), 1, visible) == complete.take(1))
    val cursor = complete.first()
    val after = { id: Long -> visible(id) && id != cursor.id }
    check(compact.search(query, compact.head(query, 3, after), 3, after) == complete.drop(1))
    for (raw in listOf("solra news", "light archive", "\uD801\uDC37lex nexs")) {
        val prepared = prepareSearchText(raw)
        check(compact.search(prepared, compact.head(prepared, 4, visible), 4, visible) == scan(rows, prepared, 4, visible))
    }

    val generations = CompactGenerations(SCOPE, REVISION, compact)
    val before = checkNotNull(generations.snapshot(SCOPE, REVISION))
    check(generations.snapshot("other-provider/Movie", REVISION) == null)
    check(!generations.publish(before, 2, false, mapOf(9L to null)))
    val added = CompactRow(10, "solar news", "", 0)
    check(generations.publish(before, 2, true, mapOf(9L to null, 10L to added)))
    check(generations.snapshot(SCOPE, REVISION) == null)
    check(!generations.publish(before, 3, true, emptyMap()))
    val next = checkNotNull(generations.snapshot(SCOPE, 2))
    val baseVisible = { id: Long -> id !in next.replacements }
    val baseHits = next.base.search(query, next.base.head(query, 4, baseVisible), 4, baseVisible)
    val overlay = checkNotNull(next.overlay)
    val overlayHits = overlay.search(query, overlay.head(query, 4) { true }, 4, { true })
    check((baseHits + overlayHits).sortedWith(hitOrder).take(4) == scan(rows.filter { it.id != 9L } + added, query, 4))

    val partial = directory.resolve("partial.segment")
    compact.write(Files.newOutputStream(partial), SCOPE, REVISION)
    val completePath = directory.resolve("verified.segment")
    Files.move(partial, completePath, ATOMIC_MOVE)
    check(runCatching { CompactSegment.read(Files.newInputStream(completePath), "other", REVISION) }.isFailure)
    check(runCatching { CompactSegment.read(Files.newInputStream(completePath), SCOPE, REVISION + 1) }.isFailure)
    val loaded = CompactSegment.read(Files.newInputStream(completePath), SCOPE, REVISION)
    check(loaded.search(query, loaded.head(query, 4, visible), 4, visible) == complete)
    val damaged = Files.readAllBytes(completePath).copyOf(40)
    Files.write(partial, damaged)
    check(runCatching { CompactSegment.read(Files.newInputStream(partial), SCOPE, REVISION) }.isFailure)
    check(CompactSegment.read(Files.newInputStream(completePath), SCOPE, REVISION).head(query, 4, visible) == head)
    val corrupted = Files.readAllBytes(completePath)
    corrupted[corrupted.lastIndex] = (corrupted.last().toInt() xor 1).toByte()
    Files.write(partial, corrupted)
    val fallback = try {
        val invalid = CompactSegment.read(Files.newInputStream(partial), SCOPE, REVISION)
        invalid.search(query, invalid.head(query, 4, visible), 4, visible)
    } catch (_: IllegalArgumentException) {
        scan(rows, query, 4, visible)
    }
    check(fallback == complete)
    connect(directory.resolve("quota.sqlite")).use { db ->
        db.createStatement().use { statement ->
            statement.execute("CREATE TABLE title_lookup(title TEXT)")
            val pages = statement.executeQuery("PRAGMA page_count").use { it.next(); it.getInt(1) }
            statement.execute("PRAGMA max_page_count=$pages")
        }
        val error = runCatching {
            db.prepareStatement("INSERT INTO title_lookup VALUES (?)").use {
                it.setString(1, "x".repeat(1024 * 1024))
                it.executeUpdate()
            }
        }.exceptionOrNull()
        check(error is java.sql.SQLException && error.errorCode == 13)
    }
    check(CompactSegment.read(Files.newInputStream(completePath), SCOPE, REVISION).head(query, 4, visible) == head)
    check(runCatching { compact.write(Files.newOutputStream(directory.resolve("missing").resolve("index")), SCOPE, REVISION + 1) }.isFailure)
    val cancelled = runCatching { compact.search(prepareSearchText("mystery"), emptyList(), 4, { true }, check = {
        throw CancellationException()
    }) }
    // Use a real posting if the missing query returned without needing a decoder.
    val interrupted = if (cancelled.isFailure) cancelled else runCatching {
        compact.search(prepareSearchText("light archive"), emptyList(), 4, { true }, check = { throw CancellationException() })
    }
    check(interrupted.exceptionOrNull() is CancellationException)
    println("Edges passed: visibility, page continuation, Unicode fuzzy, scope/generation, complete deltas, atomic move, invalid/truncated data, unwritable destination, cancellation")
}

private fun sampleCancellation(segment: CompactSegment): Pair<Double, Int> {
    val pool = Executors.newSingleThreadExecutor()
    try {
        val samples = List(20) {
            val entering = CountDownLatch(1)
            val cancelled = AtomicBoolean()
            val task = pool.submit<Boolean> {
                try {
                    segment.search(prepareSearchText("light archive"), emptyList(), LIMIT, { true }, check = {
                        entering.countDown()
                        if (cancelled.get()) throw CancellationException()
                    })
                    false
                } catch (_: CancellationException) {
                    true
                }
            }
            check(entering.await(5, TimeUnit.SECONDS))
            val start = System.nanoTime()
            cancelled.set(true)
            val stopped = task.get(5, TimeUnit.SECONDS)
            elapsed(start).takeIf { stopped }
        }.filterNotNull()
        return percentile(samples) to samples.size
    } finally {
        pool.shutdownNow()
    }
}

private fun measureBuild(fixture: Connection, staging: Path, count: Int): Long {
    val active = AtomicBoolean(true)
    val heap = java.lang.management.ManagementFactory.getMemoryMXBean()
    var peak = 0L
    val observer = Thread {
        while (active.get()) {
            peak = maxOf(peak, heap.heapMemoryUsage.used)
            Thread.sleep(5)
        }
    }
    observer.start()
    try {
        build(fixture, staging, count)
    } finally {
        active.set(false)
        observer.join()
    }
    return peak
}

/** Warm host model of the repository's prepare-once, scan and stable-sort path. */
private fun legacyModel(fixture: Connection) {
    val baseline = retained()
    val start = System.nanoTime()
    val rows = allRows(fixture).map { row ->
        Triple(row, PreparedSearchText(row.title, row.title.split(' ')), row.subtitle)
    }
    val setupMs = elapsed(start)
    val retainedMiB = (retained() - baseline) / 1048576.0
    val samples = mutableListOf<Double>()
    repeat(50) { iteration ->
        val began = System.nanoTime()
        val query = prepareSearchText(queries[iteration % queries.size])
        val matches = rows.mapNotNull { (row, title, subtitle) ->
            rankPreparedSearchText(title.normalized, title.words, subtitle, query)?.let {
                CompactHit(row.id, it.type.rank, it.distance, row.order)
            }
        }.sortedWith(hitOrder).take(LIMIT)
        hydrate(fixture, matches)
        if (iteration >= 20) samples += elapsed(began)
    }
    println("legacyHostModel rows=${rows.size} p95=${percentile(samples)} setupMs=$setupMs retainedMiB=$retainedMiB")
}

fun main(args: Array<String>) {
    Class.forName("org.sqlite.JDBC")
    val source = Path.of(args[0])
    val target = Path.of(args[1])
    Files.createDirectories(target)
    connect(source).use { fixture ->
        if (args.size == 3 && args[2] == "verify") {
            verify(fixture)
            verifyEdges(target)
            return
        }
        if (args.getOrNull(2) == "legacy") {
            legacyModel(fixture)
            return
        }
        val count = fixture.createStatement().use { it.executeQuery("SELECT count(*) FROM entry").use { rows -> rows.next(); rows.getInt(1) } }
        val baseline = retained()
        val start = System.nanoTime()
        val staging = Files.createTempDirectory(target, ".building-")
        val buildPeak = measureBuild(fixture, staging, count)
        val published = target.resolve("generation-$REVISION")
        Files.move(staging, published, ATOMIC_MOVE)
        val construction = elapsed(start)
        val loadStart = System.nanoTime()
        val segment = CompactSegment.read(Files.newInputStream(published.resolve("segment.bin")), SCOPE, REVISION)
        val loadMs = elapsed(loadStart)
        val retained = (retained() - baseline) / 1048576.0
        val footprint = Files.size(published.resolve("title.sqlite")) + Files.size(published.resolve("segment.bin"))
        println("rows=$count footprintBytes=$footprint constructionMs=$construction segmentLoadMs=$loadMs buildPeakMiB=${buildPeak / 1048576.0} retainedMiB=$retained trackedJvmNativeKiB=${trackedNativeKiB()}")
        val executor = Executors.newSingleThreadExecutor()
        try {
            connect(published.resolve("title.sqlite")).use { btree ->
                for (progressive in listOf(false, true)) {
                    val first = mutableListOf<Double>()
                    val earlyTimes = mutableListOf<Double>()
                    val totals = mutableListOf<Double>()
                    var useful = 0
                    var stable = 0
                    repeat(50) { iteration ->
                        val raw = queries[iteration % queries.size]
                        val startSearch = System.nanoTime()
                        val query = prepareSearchText(raw)
                        val head = head(btree, segment, query)
                        val early = if (progressive && head.isNotEmpty()) {
                            hydrate(fixture, head)
                            elapsed(startSearch)
                        } else null
                        val complete = if (progressive) executor.submit<List<CompactHit>> {
                            segment.search(query, head, LIMIT, { true })
                        }.get() else segment.search(query, head, LIMIT, { true })
                        hydrate(fixture, if (early == null) complete else complete.drop(head.size))
                        val done = elapsed(startSearch)
                        if (iteration >= 20) {
                            totals += done
                            if (complete.isNotEmpty()) {
                                useful++
                                first += early ?: done
                                if (early != null) earlyTimes += early
                            }
                            if (complete.take(head.size) == head) stable++
                        }
                    }
                    println("progressive=$progressive firstP95=${percentile(first)} completeP95=${percentile(totals)} earlyP95=${earlyTimes.takeIf { it.isNotEmpty() }?.let { percentile(it) }} early=${earlyTimes.size} useful=$useful stable=$stable/${totals.size}")
                }
                val cancellation = sampleCancellation(segment)
                println("cancellationP95Ms=${cancellation.first} cancelled=${cancellation.second}/20")
                val editQuery = prepareSearchText("solar news")
                val readTimes = mutableListOf<Double>()
                val times = List(25) {
                    val generations = CompactGenerations(SCOPE, REVISION, segment)
                    val snapshot = checkNotNull(generations.snapshot(SCOPE, REVISION))
                    val update = executor.submit<Double> {
                        val updateStart = System.nanoTime()
                        check(generations.publish(snapshot, 2, true,
                            mapOf(1L to null, 2L to null, 3L to null, 4L to CompactRow(4L, "solar news", "", 3L))))
                        elapsed(updateStart)
                    }
                    val readStart = System.nanoTime()
                    val first = head(btree, snapshot.base, editQuery)
                    hydrate(fixture, snapshot.base.search(editQuery, first, LIMIT, { true }))
                    readTimes += elapsed(readStart)
                    val publishMs = update.get()
                    check(generations.snapshot(SCOPE, 2) != null)
                    check(generations.snapshot(SCOPE, REVISION) == null)
                    publishMs
                }
                println("fourEditPublishP95Ms=${percentile(times)} pinnedReaderP95Ms=${percentile(readTimes)}")
            }
        } finally {
            executor.shutdownNow()
        }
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
