package app.lumos.fund

import java.util.LinkedHashMap

/** Fold ASCII width, whitespace and case without changing UTF-16 offsets used to draw matches. */
private fun fold(value: String): String = buildString(value.length) {
    value.forEach { ch ->
        append(when {
            ch.isWhitespace() -> ' '
            ch in '！'..'～' -> (ch.code - 0xfee0).toChar().lowercaseChar()
            else -> ch.lowercaseChar()
        })
    }
}

internal class SearchQuery(raw: String) {
    val terms = fold(raw).split(' ').filter(String::isNotEmpty).distinct().sorted()
    val empty get() = terms.isEmpty()
    fun matches(value: String) = empty || matchesFolded(fold(value))
    fun matchesFolded(value: String) = terms.all(value::contains)

    /** Every document matching this query must also have matched [earlier]. */
    fun narrows(earlier: SearchQuery): Boolean = earlier.terms.all { previous ->
        terms.any { it.contains(previous) }
    }

    /** Sorted, non-overlapping ranges. Searching never modifies the source or its marks. */
    fun ranges(value: String): List<IntRange> {
        if (empty || value.isEmpty()) return emptyList()
        val text = fold(value)
        val hits = mutableListOf<IntRange>()
        for (term in terms) {
            var offset = 0
            while (offset < text.length) {
                val at = text.indexOf(term, offset)
                if (at < 0) break
                hits += at until at + term.length
                offset = at + term.length
            }
        }
        if (hits.size < 2) return hits
        hits.sortBy { it.first }
        val merged = mutableListOf<IntRange>()
        for (hit in hits) {
            val previous = merged.lastOrNull()
            if (previous != null && hit.first <= previous.last) {
                merged[merged.lastIndex] = previous.first..maxOf(previous.last, hit.last)
            } else merged.add(hit)
        }
        return merged
    }
}

/** Index immutable learning text only. Personal notes never enter this cache. */
internal class StudyIndex(source: List<Pair<String, String>>) {
    private data class Row(val id: String, val body: String)
    private data class Matches(val query: SearchQuery, val rows: List<Row>, val ids: Set<String>)

    private val rows = source.map { (id, text) -> Row(id, fold(text)) }
    private val cache = object : LinkedHashMap<List<String>, Matches>(12, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<List<String>, Matches>?) = size > 12
    }

    fun match(text: String, checkActive: () -> Unit = {}): Set<String> {
        val query = SearchQuery(text)
        if (query.empty) return emptySet()
        checkActive()
        val candidates = synchronized(cache) {
            cache[query.terms]?.let { return it.ids }
            cache.values.filter { query.narrows(it.query) }.minByOrNull { it.rows.size }?.rows ?: rows
        }
        val matched = ArrayList<Row>()
        val ids = LinkedHashSet<String>()
        candidates.forEachIndexed { index, row ->
            if (index % 64 == 0) checkActive()
            if (query.matchesFolded(row.body)) {
                matched += row
                ids += row.id
            }
        }
        checkActive()
        synchronized(cache) { cache[query.terms] = Matches(query, matched, ids) }
        return ids
    }
}

internal data class NoteHit(val id: String, val text: String, val question: Spot?, val topic: Topic?)

internal fun SubjectData.findNotes(notes: Map<String, String>, query: SearchQuery): List<NoteHit> =
    notes.mapNotNull { (id, note) ->
        val spot = byId[id]
        val topic = topicById[id]
        val heading = spot?.short ?: topic?.title ?: return@mapNotNull null
        if (query.matches("$heading $note")) NoteHit(id, note, spot, topic) else null
    }.sortedWith(compareBy<NoteHit> { it.question == null }.thenBy { it.id })

internal data class SearchResults(
    val questions: List<Spot>, val lessons: List<Topic>, val notes: List<NoteHit>
) {
    val counts get() = listOf(questions.size, lessons.size, notes.size)
    val firstTab get() = counts.indexOfFirst { it > 0 }.coerceAtLeast(0)
}

/** Preview the first actual hit even in a long, multi-line note. */
internal fun SearchQuery.excerpt(text: String): String {
    val at = ranges(text).firstOrNull()?.first ?: return text.compact(90)
    val start = (at - 12).coerceAtLeast(0)
    return (if (start > 0) "…" else "") + text.substring(start).compact(90)
}

/** Section numbers refer to rendered items, including tables but excluding empty passages. */
internal fun Lesson.locate(query: SearchQuery): List<Int> {
    if (query.empty) return emptyList()
    return visibleSections.indices.filter { i ->
        val section = visibleSections[i]
        if (section.grid == null) query.ranges(section.text).isNotEmpty()
        else section.grid.cells.any { query.ranges(it.value).isNotEmpty() }
    }
}
