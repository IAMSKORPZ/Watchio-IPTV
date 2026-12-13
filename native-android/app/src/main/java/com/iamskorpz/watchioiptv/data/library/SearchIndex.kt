package com.iamskorpz.watchioiptv.data.library

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper
import com.iamskorpz.watchioiptv.core.model.ProviderId
import com.iamskorpz.watchioiptv.domain.model.ContentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class SearchIndexEntry(
    val key: String,
    val sourceId: String,
    val contentId: String,
    val title: String,
    val subtitle: String?,
    val sourceOrder: Int,
    val tieOrder: Int,
    val originalTitle: String,
)

internal data class SearchIndexHit(val contentId: String, val sourceId: String, val order: SearchOrder)

internal class SearchIndex(private val context: Context) {
    private val path = java.io.File(context.noBackupFilesDir, "watchio-search-sidecar-v2.db")
    private val helper = object : SQLiteOpenHelper(context, path.absolutePath, null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE entry (
                    ordinal INTEGER PRIMARY KEY, kind TEXT NOT NULL, item_key TEXT NOT NULL,
                    source_id TEXT NOT NULL, content_id TEXT NOT NULL, title TEXT NOT NULL,
                    subtitle TEXT NOT NULL, source_order INTEGER NOT NULL, tie_order INTEGER NOT NULL,
                    title_length INTEGER NOT NULL, word_lengths INTEGER NOT NULL,
                    UNIQUE(kind, item_key)
                )
            """.trimIndent())
            db.execSQL("CREATE INDEX entries_by_kind ON entry(kind, ordinal)")
            db.execSQL("CREATE INDEX entries_by_title ON entry(kind, title, source_order, tie_order, source_id, content_id)")
            db.execSQL("CREATE INDEX entries_by_length ON entry(kind, title_length)")
            db.execSQL("CREATE TABLE owner (provider TEXT PRIMARY KEY)")
            db.execSQL("CREATE VIRTUAL TABLE postings USING fts4(terms, tokenize=simple)")
            db.execSQL("""
                CREATE TRIGGER entry_remove_postings BEFORE DELETE ON entry BEGIN
                    DELETE FROM postings WHERE docid=old.ordinal;
                END
            """.trimIndent())
            db.execSQL("""
                CREATE TRIGGER entry_add_postings AFTER INSERT ON entry BEGIN
                    INSERT INTO postings(docid,terms) VALUES(new.ordinal,(SELECT terms FROM staged WHERE kind=new.kind AND item_key=new.item_key));
                END
            """.trimIndent())
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            error("Use a new file name for a new search index format")
        }
    }
    private val mutex = Mutex()
    // Across process death the canonical catalogue is always reconciled before the file can serve.
    private var ready: Pair<ProviderId, Long>? = null

    suspend fun <T> use(
        providerId: ProviderId,
        revision: Long,
        current: () -> Boolean,
        load: suspend (ContentType, SearchIndexEntry?, Int, Int) -> List<SearchIndexEntry>,
        operation: suspend (SQLiteDatabase) -> T,
    ): T = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                val db = helper.writableDatabase
                val version = providerId to revision
                if (ready != version) {
                    ready = null
                    reconcile(db, providerId, current, load)
                    if (!current()) throw CatalogueChanged()
                    ready = version
                }
                if (!current()) throw CatalogueChanged()
                operation(db)
            } catch (failure: SQLiteException) {
                ready = null
                // Only our disposable database is eligible for removal.
                helper.close()
                SQLiteDatabase.deleteDatabase(path)
                throw failure
            }
        }
    }

    private suspend fun reconcile(
        db: SQLiteDatabase,
        providerId: ProviderId,
        current: () -> Boolean,
        load: suspend (ContentType, SearchIndexEntry?, Int, Int) -> List<SearchIndexEntry>,
    ) {
        db.transaction {
            val owner = db.rawQuery("SELECT provider FROM owner", null).use { if (it.moveToFirst()) it.getString(0) else null }
            if (owner != providerId.value) {
                db.delete("entry", null, null)
                db.delete("owner", null, null)
                db.execSQL("INSERT INTO owner(provider) VALUES (?)", arrayOf(providerId.value))
            }
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS staged (
                    kind TEXT NOT NULL, item_key TEXT NOT NULL, source_id TEXT NOT NULL,
                    content_id TEXT NOT NULL, title TEXT NOT NULL, subtitle TEXT NOT NULL,
                    source_order INTEGER NOT NULL, tie_order INTEGER NOT NULL,
                    title_length INTEGER NOT NULL, word_lengths INTEGER NOT NULL, terms TEXT NOT NULL,
                    PRIMARY KEY(kind, item_key)
                )
            """.trimIndent())
            db.delete("staged", null, null)
        }
        for (type in searchableTypes) {
            var offset = 0
            var after: SearchIndexEntry? = null
            while (true) {
                currentCoroutineContext().ensureActive()
                if (!current()) throw CatalogueChanged()
                val page = load(type, after, offset, BATCH)
                db.transaction {
                    db.compileStatement("""
                        INSERT OR IGNORE INTO staged(kind,item_key,source_id,content_id,title,subtitle,source_order,tie_order,title_length,word_lengths,terms)
                        VALUES (?,?,?,?,?,?,?,?,?,?,?)
                    """.trimIndent()).use { statement ->
                        statement.bindString(1, type.persisted)
                        for (row in page) {
                            // The first row in a raw M3U title group is its representative.
                            statement.bindString(2, row.key)
                            statement.bindString(3, row.sourceId)
                            statement.bindString(4, row.contentId)
                            statement.bindString(5, row.title)
                            statement.bindString(6, row.subtitle.orEmpty())
                            statement.bindLong(7, row.sourceOrder.toLong())
                            statement.bindLong(8, row.tieOrder.toLong())
                            statement.bindLong(9, row.title.length.toLong())
                            statement.bindLong(10, wordLengthMask(row.title))
                            statement.bindString(11, SearchPostings.document(row.title, row.subtitle))
                            statement.executeInsert()
                        }
                    }
                }
                offset += page.size
                after = page.lastOrNull()
                if (page.size < BATCH) break
            }
        }
        if (!current()) throw CatalogueChanged()
        db.transaction {
            db.execSQL("""
                DELETE FROM entry WHERE NOT EXISTS (
                    SELECT 1 FROM staged s WHERE s.kind=entry.kind AND s.item_key=entry.item_key
                      AND s.source_id=entry.source_id AND s.content_id=entry.content_id AND s.title=entry.title
                      AND s.subtitle=entry.subtitle AND s.source_order=entry.source_order AND s.tie_order=entry.tie_order
                )
            """.trimIndent())
            db.execSQL("""
                INSERT INTO entry(kind,item_key,source_id,content_id,title,subtitle,source_order,tie_order,title_length,word_lengths)
                SELECT s.kind,s.item_key,s.source_id,s.content_id,s.title,s.subtitle,s.source_order,s.tie_order,s.title_length,s.word_lengths
                FROM staged s LEFT JOIN entry e ON e.kind=s.kind AND e.item_key=s.item_key
                WHERE e.ordinal IS NULL
            """.trimIndent())
            db.delete("staged", null, null)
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
        val window = SearchWindow<SearchIndexHit>(limit + 1)
        var examined = 0
        if (!fuzzyOnly && after == null && emitted.isEmpty() && eligible == null && type != ContentType.Series) {
            val sql = """
                SELECT tie_order, source_id, content_id, source_order, 0 AS score FROM entry
                WHERE kind=? AND title=?
                UNION ALL
                SELECT tie_order, source_id, content_id, source_order, 1 AS score FROM entry
                WHERE kind=? AND title>=? AND title<?
                ORDER BY score,source_order,tie_order LIMIT ${limit + 1}
            """.trimIndent()
            val fast = db.rawQuery(
                sql, arrayOf(type.persisted, query.normalized, type.persisted, query.normalized + " ", query.normalized + "!"),
            ).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        if (size and 127 == 0) currentCoroutineContext().ensureActive()
                        add(SearchIndexHit(cursor.getString(2), cursor.getString(1),
                            SearchOrder(cursor.getInt(4), 0, cursor.getInt(3), cursor.getLong(0))))
                    }
                }
            }
            if (fast.size > limit) return fast to fast.size
        }
        if (!fuzzyOnly) {
            val args = mutableListOf(query.normalized, query.normalized + " ")
            val words = query.words.joinToString(" AND ") {
                args += " $it"
                "instr(' ' || title, ?) > 0"
            }
            val substring = if (query.normalized.length >= 5) {
                args += query.normalized
                args += query.normalized
                "WHEN instr(title, ?) > 0 THEN 3 WHEN instr(subtitle, ?) > 0 THEN 4"
            } else ""
            args += type.persisted
            val matches = SearchPostings.strong(query)
            args += matches
            val candidates = matchUnion(matches.size)
            val limitSql = if (eligible == null && after == null && type != ContentType.Series) "LIMIT ${limit + 1}" else ""
            val sql = """
                SELECT tie_order, source_id, content_id, source_order, score FROM (
                    SELECT tie_order, source_id, content_id, source_order,
                        CASE WHEN title = ? THEN 0 WHEN instr(title, ?) = 1 THEN 1
                            WHEN ($words) THEN 2 $substring ELSE 5 END AS score
                    FROM entry NOT INDEXED WHERE kind=? AND ordinal IN ($candidates)
                ) WHERE score < 5 ORDER BY score, source_order, tie_order $limitSql
            """.trimIndent()
            db.rawQuery(sql, args.toTypedArray()).use { cursor ->
                while (cursor.moveToNext()) {
                    if (examined++ and 127 == 0) currentCoroutineContext().ensureActive()
                    val id = cursor.getString(2)
                    if (id in emitted || eligible?.invoke(id) == false) continue
                    val score = cursor.getInt(4)
                    val order = SearchOrder(score.coerceAtMost(3), if (score == 4) 1 else 0, cursor.getInt(3), cursor.getLong(0))
                    if (after != null && order <= after) continue
                    window.offer(order, SearchIndexHit(id, cursor.getString(1), order), id)
                    // The SQL order already matches the complete strong-result ordering.
                    if (window.size > limit) break
                }
            }
        }
        if (includeFuzzy && query.normalized.length >= 5 && window.size <= limit) {
            val length = query.normalized.length
            val threshold = if (length <= 7) 1 else 2
            val args = mutableListOf(type.persisted, (length - threshold).toString(), (length + threshold).toString())
            val tokenLengths = if (query.words.size == 1) {
                args += (length - threshold..length + threshold).fold(0L) { mask, n -> mask or (1L shl n.coerceAtMost(62)) }.toString()
                "OR (word_lengths & CAST(? AS INTEGER)) != 0"
            } else ""
            // Multi-word fuzzy matches compare only the entire title. Apply its length band first.
            val matches = if (query.words.size == 1) SearchPostings.fuzzy(query) else emptyList()
            args += matches
            val candidates = if (matches.isEmpty()) "" else "AND ordinal IN (${matchUnion(matches.size)})"
            val indexHint = when {
                matches.isNotEmpty() -> "NOT INDEXED"
                tokenLengths.isEmpty() -> "INDEXED BY entries_by_length"
                else -> ""
            }
            val pieces = fuzzySearchPieces(query.normalized)
            val pieceFilter = if (pieces.isEmpty()) "" else pieces.joinToString(" OR ", "AND (", ")") {
                args += it
                "instr(title, ?) > 0"
            }
            db.rawQuery(
                """
                SELECT tie_order, source_id, content_id, title, subtitle, source_order FROM entry $indexHint
                WHERE kind=? AND (title_length BETWEEN ? AND ? $tokenLengths) $candidates $pieceFilter
                """.trimIndent(), args.toTypedArray(),
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    if (examined++ and 127 == 0) currentCoroutineContext().ensureActive()
                    val id = cursor.getString(2)
                    if (id in emitted || eligible?.invoke(id) == false) continue
                    val title = cursor.getString(3)
                    val rank = rankPreparedSearchText(
                        title, title.split(' ').filter(String::isNotBlank), cursor.getString(4), query,
                    ) ?: continue
                    if (rank.type != SearchMatchType.Fuzzy) continue
                    val order = SearchOrder(rank.type.rank, rank.distance, cursor.getInt(5), cursor.getLong(0))
                    if (after == null || order > after) window.offer(order, SearchIndexHit(id, cursor.getString(1), order), id)
                }
            }
        }
        return window.sorted().map { it.second } to examined
    }

    // The enclosing IN tests membership, so duplicate docids do not need a separate union sort.
    private fun matchUnion(clauses: Int): String =
        List(clauses) { "SELECT docid FROM postings WHERE postings MATCH ?" }.joinToString(" UNION ALL ")

    private fun wordLengthMask(title: String): Long {
        var length = 0
        var mask = 0L
        for (char in title) {
            if (char == ' ') {
                if (length > 0) mask = mask or (1L shl length.coerceAtMost(62))
                length = 0
            } else length++
        }
        return if (length == 0) mask else mask or (1L shl length.coerceAtMost(62))
    }

    private fun SQLiteDatabase.transaction(block: () -> Unit) {
        beginTransaction()
        try {
            block()
            setTransactionSuccessful()
        } finally {
            endTransaction()
        }
    }

    private companion object {
        const val BATCH = 2048
    }
}

internal val searchableTypes = listOf(ContentType.Live, ContentType.Movie, ContentType.Series)
internal class CatalogueChanged : IllegalStateException("Search catalogue changed")
