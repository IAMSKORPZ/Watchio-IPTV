package com.iamskorpz.watchioiptv.data.library

/**
 * ASCII-only terms avoid tokenizer-dependent case folding and word boundaries. Match expressions
 * select a superset; the existing ranker still decides whether an item matches.
 */
internal object SearchPostings {
    fun document(title: String, subtitle: String?): String = buildString {
        for (word in title.split(' ')) if (word.isNotEmpty()) appendTerm('w', word)
        for (i in 0 until title.length - 1) appendTerm('b', title.substring(i, i + 2))
        for (text in listOf(title, subtitle.orEmpty())) {
            for (i in 0 until text.length - 2) appendTerm('g', text.substring(i, i + 3))
        }
    }

    fun strong(query: PreparedSearchText): List<String> = buildList {
        if (query.words.isNotEmpty()) add(query.words.distinct().joinToString(" ") { term('w', it) + "*" })
        if (query.normalized.length >= 5) add(grams(query.normalized))
    }

    fun fuzzy(query: PreparedSearchText): List<String> =
        fuzzySearchPieces(query.normalized).map { if (it.length == 2) term('b', it) else grams(it) }.distinct()

    private fun grams(text: String): String =
        listOf(text.take(3), text.takeLast(3)).distinct().joinToString(" ") { term('g', it) }

    private fun term(prefix: Char, value: String): String = buildString { appendTerm(prefix, value) }.trimEnd()

    private fun StringBuilder.appendTerm(prefix: Char, value: String) {
        append(prefix)
        if (prefix != 'w') {
            // Collisions admit extra candidates. Final matching still checks the original text.
            val hash = value.hashCode() and 0xffff
            append(HEX[(hash ushr 12) and 15])
            append(HEX[(hash ushr 8) and 15])
            append(HEX[(hash ushr 4) and 15])
            append(HEX[hash and 15])
            append(' ')
            return
        }
        for (char in value) {
            val code = char.code
            append(HEX[(code ushr 12) and 15])
            append(HEX[(code ushr 8) and 15])
            append(HEX[(code ushr 4) and 15])
            append(HEX[code and 15])
        }
        append(' ')
    }

    private const val HEX = "0123456789abcdef"
}
