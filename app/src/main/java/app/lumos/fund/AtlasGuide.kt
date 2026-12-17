package app.lumos.fund

import java.text.Normalizer
import java.util.Locale

internal data class AtlasGuide(val scene: AtlasScene, val card: AtlasCard? = null)

/** The reverse lookup is conservative. It never compares a question's wording or private notes,
 * never uses a common prefix and never turns an ambiguous label into an exact goal claim. */
internal class AtlasGuides(book: AtlasBook) {
    private fun key(raw: String) = Normalizer.normalize(raw, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT).filterNot { it.isWhitespace() }

    private val labels: Map<String, AtlasGuide> = run {
        val candidates = mutableMapOf<String, MutableSet<AtlasGuide>>()
        fun add(label: String, match: AtlasGuide) { candidates.getOrPut(key(label)) { linkedSetOf() } += match }
        val abbreviation = Regex("[A-Z]{2,6}")
        book.cards.forEach { card ->
            val guide = AtlasGuide(card.scene, card)
            add(card.goal.label, guide)
            card.goal.label.split(' ').filter(abbreviation::matches).forEach { add(it, guide) }
        }
        book.scenes.forEach { add(it.title, AtlasGuide(it)) }
        // Selected local vocabulary with a clear link to exactly one topic or section.
        val aliases = if (book.course == 1) mapOf(
            "公募信息披露" to "5.1.h", "基金托管人职责" to "4.3.b", "托管职责" to "4.3.b",
            "基金服务机构" to "4.4", "公募募集" to "5.1.b", "基金申赎" to "5.1",
            "保密义务" to "7.7", "私募资产管理计划" to "5.2", "人员执业规范" to "4.5",
            "基金转换" to "5.1.c", "公募宣传推介" to "5.1.f"
        ) else mapOf(
            "内部收益率" to "9.3.e", "市盈率估值" to "5.3.b", "现金流折现" to "5.3.c",
            "基金托管人职责" to "9.2.c", "私募基金信息披露" to "9.7.a", "股权投资基金估值" to "9.3.c"
        )
        aliases.forEach { (label, code) ->
            val card = book.byCode[code]
            add(label, if (card != null) AtlasGuide(card.scene, card) else AtlasGuide(book.sceneIndex.getValue(code)))
        }
        buildMap {
            for ((label, matches) in candidates) {
                val scene = matches.map { it.scene }.distinct().singleOrNull() ?: continue
                put(label, AtlasGuide(scene, matches.mapNotNull { it.card }.distinct().singleOrNull()))
            }
        }
    }

    fun find(label: String): AtlasGuide? =
        if (label.isBlank() || label.length > 300) null else labels[key(tagTitle(label.replace('＞', '>')))]
}

internal data class WeakSection(val scene: AtlasScene, val questions: Int, val misses: Int, val last: Long)

/** Suggest a diagram for outstanding mistakes without touching either schedule. A flagged or
 * inferred source cannot become evidence that the learner is weak at any particular objective. */
internal fun pendingSections(data: SubjectData, book: AtlasBook, records: Map<String, Record>): List<WeakSection> {
    if (book.course != data.course) return emptyList()
    val result = mutableMapOf<String, WeakSection>()
    for ((qid, record) in records) {
        if (!record.pending || record.wrong <= 0 || qid in data.flags || qid in data.inferred) continue
        val spot = data.byId[qid] ?: continue
        val scene = book.guides.find(spot.hint)?.scene ?: continue
        val old = result[scene.code] ?: WeakSection(scene, 0, 0, 0)
        result[scene.code] = old.copy(questions = old.questions + 1, misses = old.misses + record.wrong,
            last = maxOf(old.last, record.time))
    }
    return result.values.sortedWith(compareByDescending<WeakSection> { it.misses }
        .thenByDescending { it.questions }.thenByDescending { it.last }.thenBy { it.scene.code })
}
