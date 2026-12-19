package app.lumos.fund

import kotlin.random.Random

/** Pick unseen questions first. The pool is already deduplicated and excludes flagged items. */
internal fun quickPractice(pool: List<Spot>, records: Map<String, Record>, random: Random = Random.Default): List<Spot> {
    val (fresh, seen) = pool.partition { (records[it.qid]?.times ?: 0) == 0 }
    val first = fresh.sample(10, random)
    return if (first.size == 10) first else first + seen.sample(10 - first.size, random)
}

enum class QuestionGroup(val label: String) {
    Mistakes("错题本"), Favorites("收藏"), Notes("笔记"), History("原站错题"),
    Repeated("重复错题"), High("高频错题"), Intersection("高频重合")
}

internal fun SubjectData.questionsFor(
    group: QuestionGroup, records: Map<String, Record>, notes: Set<String>, earlier: Boolean
): List<Spot> {
    val snapshot = if (earlier) this.earlier else review
    return when (group) {
        QuestionGroup.Mistakes -> all.filter { records[it.qid]?.pending == true }
            .sortedByDescending { records[it.qid]?.wrong }
        QuestionGroup.Favorites -> all.filter { records[it.qid]?.star == true }
        QuestionGroup.Notes -> all.filter { it.qid in notes }
        QuestionGroup.History -> snapshot.history.map { it.spot }
        QuestionGroup.Repeated -> snapshot.history.filter { it.wrong >= 2 }.map { it.spot }
        QuestionGroup.High -> review.high
        QuestionGroup.Intersection -> snapshot.history.filter { it.high }.map { it.spot }
    }
}

internal fun restoreAttempts(items:Map<Int,String>,length:Int)=items.filter { (i,k)->i in 0 until length && (k.isEmpty()||k.length==1&&k[0] in 'A'..'D') }
internal data class ResultSet(val queries:List<Spot>,val lessons:List<Topic>)

/** Show the current selection immediately. Persistent counters are only changed on success. */
internal inline fun <T> withFeedback(old:T,next:T,publish:(T)->Unit,write:()->Unit){
    publish(next)
    try{write()}catch(failure:Exception){
        publish(old)
        throw failure
    }
}
