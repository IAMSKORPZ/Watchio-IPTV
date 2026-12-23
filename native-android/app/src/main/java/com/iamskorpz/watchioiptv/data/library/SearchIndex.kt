package com.iamskorpz.watchioiptv.data.library

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import android.os.CancellationSignal
import android.os.Process
import android.system.ErrnoException
import android.system.Os
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.domain.model.ContentType
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

internal data class SearchIndexEntry(
    val key: String,
    val sourceId: String,
    val contentId: String,
    val title: String,
    val subtitle: String?,
    val sourceOrder: Int,
    val originalTitle: String,
)

internal data class SearchIndexHit(val contentId: String, val sourceId: String, val order: SearchOrder)

internal class SearchIndexUnavailable(cause: Throwable? = null) : IOException("Compact search unavailable", cause)

/** A disposable, private SQLite directory of immutable compact posting blocks. */
internal class SearchIndex(context: Context) {
    private val path = File(context.noBackupFilesDir, FILE_NAME)
    private val staging = File(path.parentFile, "${path.name}.building")
    private val mutex = Mutex()
    private var database: SQLiteDatabase? = null
    private var ready: Pair<ProviderId, Long>? = null

    private data class Meta(val sourceId: String, val contentId: String, val source: Int, val title: String, val id: Long) {
        fun order(rank: Int, distance: Int = 0) = SearchOrder(rank, distance, source, id, title, sourceId)
    }

    suspend fun <T> use(
        providerId: ProviderId,
        revision: Long,
        current: () -> Boolean,
        delta: (Long) -> SearchCatalogueDelta?,
        load: suspend (ContentType, SearchIndexEntry?, Int) -> List<SearchIndexEntry>,
        loadChanged: suspend (SearchCatalogueDelta) -> List<SearchIndexEntry>,
        operation: suspend (SQLiteDatabase) -> T,
    ): T = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                val requested = providerId to revision
                val previous = ready
                if (previous != requested) {
                    if (database == null) SQLiteDatabase.deleteDatabase(staging)
                    val existing = database ?: if (path.isFile) open(path).also { database = it } else null
                    val stamp = existing?.rawQuery("SELECT provider, fingerprint FROM owner", null)?.use {
                        if (it.moveToFirst()) it.getString(0) to it.getString(1) else null
                    }
                    val change = previous?.takeIf { it.first == providerId }?.let { delta(it.second) }
                    when {
                        existing != null && change?.provider == providerId && overlayRoom(existing, change.ids.size) -> {
                            val changed = loadChanged(change)
                            if (changed.any { entrySize(it) > MAX_TEXT_PER_ROW }) throw SearchIndexUnavailable()
                            if (!current()) throw CatalogueChanged()
                            indexBackground {
                                existing.transaction {
                                    for (id in change.ids) delete("entry", "kind=? AND source_id=?", arrayOf(change.type.persisted, id))
                                    writeBlock(this, change.type, changed.sortedWith(entryOrder), overlay = true)
                                    execSQL("UPDATE owner SET fingerprint=NULL")
                                }
                            }
                        }
                        existing != null && stamp?.first == providerId.value &&
                            previous == null &&
                            (stamp.second ?: storedFingerprint(existing)) == fingerprint(load, current) -> Unit
                        else -> rebuild(providerId, load, current)
                    }
                    if (!current()) throw CatalogueChanged()
                    ready = requested
                }
                if (!current()) throw CatalogueChanged()
                operation(checkNotNull(database))
            } catch (failure: SQLiteFullException) {
                throw SearchIndexUnavailable(failure)
            } catch (failure: SQLiteException) {
                retire()
                throw SearchIndexUnavailable(failure)
            } catch (failure: SearchIndexUnavailable) {
                // Leave the published generation intact if a rebuild ran out of free space.
                throw failure
            } catch (failure: IOException) {
                retire()
                throw SearchIndexUnavailable(failure)
            }
        }
    }

    suspend fun removeIfOwned(providerId: ProviderId) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val owned = ready?.first == providerId || (path.isFile && runCatching {
                val db = database ?: open(path).also { database = it }
                db.rawQuery("SELECT provider FROM owner", null).use { it.moveToFirst() && it.getString(0) == providerId.value }
            }.getOrDefault(false))
            if (owned) retire()
        }
    }

    private fun open(file: File): SQLiteDatabase =
        SQLiteDatabase.openOrCreateDatabase(file, null).also { db ->
            db.rawQuery("PRAGMA journal_mode=DELETE", null).use { it.moveToFirst() }
        }

    private fun retire() {
        ready = null
        database?.close()
        database = null
        SQLiteDatabase.deleteDatabase(path)
    }

    private fun overlayRoom(db: SQLiteDatabase, changes: Int): Boolean =
        changes <= MAX_DELTA && db.rawQuery("SELECT count(*) FROM block WHERE overlay=1", null).use {
            it.moveToFirst() && it.getInt(0) < MAX_OVERLAYS
        }

    private suspend fun rebuild(
        provider: ProviderId,
        load: suspend (ContentType, SearchIndexEntry?, Int) -> List<SearchIndexEntry>,
        current: () -> Boolean,
    ) {
        SQLiteDatabase.deleteDatabase(staging)
        try {
            open(staging).use { db ->
                db.execSQL("CREATE TABLE owner(provider TEXT NOT NULL, fingerprint TEXT)")
                db.execSQL("CREATE TABLE block(id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, overlay INTEGER NOT NULL)")
                db.execSQL("""
                    CREATE TABLE entry(id INTEGER PRIMARY KEY AUTOINCREMENT, block_id INTEGER NOT NULL,
                        kind TEXT NOT NULL, item_key TEXT NOT NULL, source_id TEXT NOT NULL, content_id TEXT NOT NULL,
                        title TEXT NOT NULL, subtitle TEXT NOT NULL, original TEXT NOT NULL, source_order INTEGER NOT NULL,
                        UNIQUE(kind, item_key))
                """.trimIndent())
                db.execSQL("CREATE INDEX entry_titles ON entry(kind, title, source_order, original, source_id)")
                db.execSQL("CREATE INDEX entry_blocks ON entry(block_id)")
                db.execSQL("CREATE INDEX entry_sources ON entry(kind, source_id)")
                db.execSQL("CREATE TABLE chunk(block_id INTEGER NOT NULL, part INTEGER NOT NULL, bytes BLOB NOT NULL, PRIMARY KEY(block_id, part))")
                val fingerprint = fingerprint(load, current) { type, rows ->
                    if (staging.parentFile?.usableSpace?.let { it < MIN_FREE_BYTES } != false) {
                        throw SearchIndexUnavailable()
                    }
                    indexBackground { db.transaction { writeBlock(this, type, rows, overlay = false) } }
                    // Leave the dispatcher between bounded blocks, including during catalogue warm-up.
                    yield()
                }
                db.execSQL("INSERT INTO owner VALUES (?,?)", arrayOf(provider.value, fingerprint))
            }
            if (!current()) throw CatalogueChanged()
            database?.close()
            database = null
            ready = null
            try {
                // Same private directory, closed rollback-journal databases, one atomic rename.
                Os.rename(staging.absolutePath, path.absolutePath)
            } catch (failure: ErrnoException) {
                throw SearchIndexUnavailable(failure)
            }
            database = open(path)
        } finally {
            SQLiteDatabase.deleteDatabase(staging)
        }
    }

    private suspend fun fingerprint(
        load: suspend (ContentType, SearchIndexEntry?, Int) -> List<SearchIndexEntry>,
        current: () -> Boolean,
        consume: suspend (ContentType, List<SearchIndexEntry>) -> Unit = { _, _ -> },
    ): String {
        val digest = CatalogueFingerprint()
        for (type in searchableTypes) {
            digest.add(type.persisted)
            var after: SearchIndexEntry? = null
            while (true) {
                currentCoroutineContext().ensureActive()
                if (!current()) throw CatalogueChanged()
                val page = load(type, after, BLOCK_ROWS)
                if (page.isEmpty()) break
                var chars = 0
                var start = 0
                for ((i, row) in page.withIndex()) {
                    val size = entrySize(row)
                    if (size > MAX_TEXT_PER_ROW) throw SearchIndexUnavailable()
                    if (chars + size > BLOCK_CHARS) {
                        consume(type, page.subList(start, i))
                        chars = 0
                        start = i
                    }
                    chars += size
                    digest.add(row)
                }
                consume(type, page.subList(start, page.size))
                after = page.last()
                if (page.size < BLOCK_ROWS) break
            }
            // Delimit types even when a provider has no rows of this type.
            digest.add("")
        }
        return digest.finish()
    }

    // Delta overlays preserve all fields needed to certify the persistent index after process death.
    private suspend fun storedFingerprint(db: SQLiteDatabase): String {
        val digest = CatalogueFingerprint()
        val context = currentCoroutineContext()
        for (type in searchableTypes) {
            digest.add(type.persisted)
            db.rawQuery("""
                SELECT item_key,source_id,content_id,title,subtitle,source_order,original
                FROM entry WHERE kind=? ORDER BY source_order,original,source_id
            """.trimIndent(), arrayOf(type.persisted)).use { rows ->
                while (rows.moveToNext()) {
                    if (rows.position and 127 == 0) context.ensureActive()
                    digest.add(SearchIndexEntry(
                        rows.getString(0), rows.getString(1), rows.getString(2), rows.getString(3),
                        rows.getString(4), rows.getInt(5), rows.getString(6),
                    ))
                }
            }
            digest.add("")
        }
        return digest.finish()
    }

    private class CatalogueFingerprint {
        private val digest = MessageDigest.getInstance("SHA-256")
        private val length = ByteBuffer.allocate(Int.SIZE_BYTES)

        fun add(value: String) {
            val bytes = value.toByteArray(Charsets.UTF_8)
            length.clear()
            digest.update(length.putInt(bytes.size).array())
            digest.update(bytes)
        }

        fun add(row: SearchIndexEntry) {
            add(row.key)
            add(row.sourceId)
            add(row.contentId)
            add(row.title)
            add(row.subtitle.orEmpty())
            add(row.originalTitle)
            add(row.sourceOrder.toString())
        }

        fun finish() = digest.digest().joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }
    }

    private inline fun indexBackground(block: () -> Unit) {
        val previous = Process.getThreadPriority(Process.myTid())
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        try {
            block()
        } finally {
            Process.setThreadPriority(previous)
        }
    }

    private fun entrySize(row: SearchIndexEntry) =
        row.title.length + row.subtitle.orEmpty().length + row.originalTitle.length +
            row.sourceId.length + row.contentId.length + row.key.length

    private fun writeBlock(db: SQLiteDatabase, type: ContentType, rows: List<SearchIndexEntry>, overlay: Boolean) {
        if (rows.isEmpty()) return
        val block = db.compileStatement("INSERT INTO block(kind,overlay) VALUES (?,?)").use {
            it.bindString(1, type.persisted)
            it.bindLong(2, if (overlay) 1 else 0)
            it.executeInsert()
        }
        val accepted = ArrayList<CompactRow>(rows.size)
        db.compileStatement("""
            INSERT OR IGNORE INTO entry(block_id,kind,item_key,source_id,content_id,title,subtitle,original,source_order)
            VALUES (?,?,?,?,?,?,?,?,?)
        """.trimIndent()).use { statement ->
            for (row in rows) {
                statement.bindLong(1, block)
                statement.bindString(2, type.persisted)
                statement.bindString(3, row.key)
                statement.bindString(4, row.sourceId)
                statement.bindString(5, row.contentId)
                statement.bindString(6, row.title)
                statement.bindString(7, row.subtitle.orEmpty())
                statement.bindString(8, row.originalTitle)
                statement.bindLong(9, row.sourceOrder.toLong())
                val id = statement.executeInsert()
                if (id > 0) accepted += CompactRow(id, row.title, row.subtitle.orEmpty())
            }
        }
        if (accepted.isEmpty()) {
            db.delete("block", "id=?", arrayOf(block.toString()))
            return
        }
        val builder = CompactSegment.Builder(accepted.size)
        accepted.forEach(builder::add)
        db.compileStatement("INSERT INTO chunk VALUES (?,?,?)").use { statement ->
            var part = 0L
            val output = object : OutputStream() {
                override fun write(value: Int) = write(byteArrayOf(value.toByte()), 0, 1)
                override fun write(bytes: ByteArray, start: Int, count: Int) {
                    if (count == 0) return
                    statement.bindLong(1, block)
                    statement.bindLong(2, part++)
                    statement.bindBlob(3, bytes.copyOfRange(start, start + count))
                    statement.executeInsert()
                }
            }
            builder.write(output, type.persisted, block)
        }
    }

    private fun loadBlock(db: SQLiteDatabase, type: ContentType, block: Long, check: () -> Unit): CompactSegment {
        val output = ByteArrayOutputStream()
        db.rawQuery("SELECT bytes FROM chunk WHERE block_id=? ORDER BY part", arrayOf(block.toString())).use {
            while (it.moveToNext()) {
                check()
                val bytes = it.getBlob(0)
                if (output.size() + bytes.size > MAX_BLOCK_BYTES) throw IOException("Oversized compact block")
                output.write(bytes)
            }
        }
        return try {
            CompactSegment.read(output.toByteArray(), type.persisted, block, BLOCK_ROWS, MAX_BLOCK_BYTES)
        } catch (failure: IllegalArgumentException) {
            throw IOException("Invalid compact block", failure)
        }
    }

    suspend fun ranked(
        db: SQLiteDatabase,
        type: ContentType,
        query: PreparedSearchText,
        includeFuzzy: Boolean,
        fuzzyOnly: Boolean,
        limit: Int,
        after: SearchOrder?,
        emitted: Set<String>,
        eligible: ((String) -> Boolean)?,
    ): Pair<List<SearchIndexHit>, Int> {
        val job = currentCoroutineContext()
        return suspendCancellableCoroutine { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            continuation.resumeWith(runCatching {
                rankBlocks(db, type, query, includeFuzzy, fuzzyOnly, limit, after, emitted, eligible, signal) {
                    job.ensureActive()
                }
            })
        }
    }

    private fun rankBlocks(
        db: SQLiteDatabase,
        type: ContentType,
        query: PreparedSearchText,
        includeFuzzy: Boolean,
        fuzzyOnly: Boolean,
        limit: Int,
        after: SearchOrder?,
        emitted: Set<String>,
        eligible: ((String) -> Boolean)?,
        signal: CancellationSignal,
        check: () -> Unit,
    ): Pair<List<SearchIndexHit>, Int> {
        val window = SearchWindow<SearchIndexHit>(limit + 1)
        var examined = 0
        fun visible(meta: Meta) = meta.contentId !in emitted && eligible?.invoke(meta.contentId) != false
        fun offer(meta: Meta, order: SearchOrder) {
            if (after == null || order > after) {
                window.offer(order, SearchIndexHit(meta.contentId, meta.sourceId, order), meta.contentId)
            }
        }
        if (!fuzzyOnly) {
            for (rank in 0..1) {
                val condition = if (rank == 0) "title=?" else "title>=? AND title<?"
                val args = if (rank == 0) arrayOf(type.persisted, query.normalized)
                    else arrayOf(type.persisted, query.normalized + " ", query.normalized + "!")
                val sqlLimit = if (after == null && eligible == null && emitted.isEmpty() &&
                    type != ContentType.Series) "LIMIT ${limit + 1}" else ""
                // Exact and prefix streams are already ordered within each rank.
                db.rawQuery("""
                    SELECT source_id,content_id,source_order,original,id FROM entry
                    WHERE kind=? AND $condition ORDER BY source_order,original,source_id $sqlLimit
                """.trimIndent(), args, signal).use { rows ->
                    while (window.size <= limit && rows.moveToNext()) {
                        if (examined++ and 127 == 0) check()
                        val meta = Meta(rows.getString(0), rows.getString(1), rows.getInt(2), rows.getString(3), rows.getLong(4))
                        if (visible(meta)) offer(meta, meta.order(rank))
                    }
                }
                if (window.size > limit) return window.sorted().map { it.second } to examined
            }
        }
        val blocks = db.rawQuery("SELECT id FROM block WHERE kind=? ORDER BY id", arrayOf(type.persisted)).use {
            buildList { while (it.moveToNext()) add(it.getLong(0)) }
        }
        for (block in blocks) {
            check()
            val metadata by lazy(LazyThreadSafetyMode.NONE) {
                db.rawQuery("""
                    SELECT source_id,content_id,source_order,original,id FROM entry WHERE block_id=?
                """.trimIndent(), arrayOf(block.toString()), signal).use { rows ->
                    buildMap {
                        while (rows.moveToNext()) {
                            if (rows.position and 127 == 0) check()
                            val meta = Meta(rows.getString(0), rows.getString(1), rows.getInt(2), rows.getString(3), rows.getLong(4))
                            if (visible(meta)) put(meta.id, meta)
                        }
                    }
                }
            }
            val segment = loadBlock(db, type, block, check)
            val hits = segment.search(query, emptyList(), limit + 1,
                eligible = { examined++; it in metadata },
                check = check,
                includeFuzzy = includeFuzzy,
                fuzzyOnly = fuzzyOnly,
                identity = { metadata.getValue(it).contentId },
                accept = { hit ->
                    val meta = metadata.getValue(hit.id)
                    after == null || meta.order(hit.rank, hit.distance) > after
                },
            )
            for (hit in hits) {
                val meta = metadata.getValue(hit.id)
                offer(meta, meta.order(hit.rank, hit.distance))
            }
        }
        return window.sorted().map { it.second } to examined
    }

    private fun SQLiteDatabase.transaction(block: SQLiteDatabase.() -> Unit) {
        beginTransaction()
        try {
            block()
            setTransactionSuccessful()
        } finally {
            endTransaction()
        }
    }

    companion object {
        internal const val FILE_NAME = "watchio-search-compact-v1.db"
        private const val BLOCK_ROWS = 2048
        private const val BLOCK_CHARS = 128 * 1024
        private const val MAX_TEXT_PER_ROW = 4096
        private const val MAX_BLOCK_BYTES = 4 * 1024 * 1024
        private const val MIN_FREE_BYTES = 24L * 1024L * 1024L
        private const val MAX_DELTA = 24
        private const val MAX_OVERLAYS = 24
        private val entryOrder = Comparator<SearchIndexEntry> { left, right ->
            SearchOrder(0, 0, left.sourceOrder, 0, left.originalTitle, left.sourceId)
                .compareTo(SearchOrder(0, 0, right.sourceOrder, 0, right.originalTitle, right.sourceId))
        }
    }
}
