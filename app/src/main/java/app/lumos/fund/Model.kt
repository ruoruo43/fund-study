package app.lumos.fund

import org.json.JSONArray

object Course {
    val names = mapOf(1 to "基金基础知识与法律法规", 3 to "私募股权投资基金基础知识")
    const val DAILY = "每日一练"
    val categories = listOf("经典母题", "历年真题", "章节练习", "模拟试卷", "知识点练习", "高频考点", "高频错题")
    fun label(s: Int) = if (s == 1) "科目一" else "科目三"
}
data class ExamPaper(val id: String, val title: String, val category: String, val count: Int, val listed: Int?)
data class Topic(val id: String, val title: String, val doc: String, val chapter: String, val section: String, val hint: String, val pages: String)
data class Book(val id: String, val title: String, val count: Int)
data class PagePart(val file: String, val begin: Float = 0f, val end: Float = 1f)
data class Lesson(val topic: Topic, val text: String, val sections:List<Passage> = listOf(Passage(text))) {
    val visibleSections = sections.filter { it.text.isNotBlank() }
}
data class Question(
    val qid: String, val source: String, val number: Int, val title: String,
    val stem: String, val options: List<String>, val answer: String, val note: String,
    val topic: String, val stemImages: List<PagePart>, val noteImages: List<PagePart>
)
data class Spot(val paper: String, val number: Int, val qid: String, val short: String, val hint: String = "", val previous: String = "")
data class Record(val times: Int = 0, val hits: Int = 0, val wrong: Int = 0, val streak: Int = 0, val pending: Boolean = false, val recent: String = "", val star: Boolean = false, val time: Long = 0) {
    fun answer(choice: String, key: String, now: Long): Record {
        require(choice in OPTIONS && key in OPTIONS)
        val ok = choice == key
        val run = if(ok) streak + 1 else 0
        return copy(times=times+1,hits=hits+if(ok)1 else 0,wrong=wrong+if(ok)0 else 1,
            streak=run,pending=!ok || pending && run<2,recent=choice,time=now)
    }
}
data class WrongItem(val spot: Spot, val record: String, val wrong: Int, val day: String, val high: Boolean)
data class ReviewData(val history: List<WrongItem> = emptyList(), val high: List<Spot> = emptyList())
data class SubjectData(
    val course: Int, val papers: List<ExamPaper>, val topics: List<Topic>, val books: List<Book>,
    val review: ReviewData, val earlier: ReviewData, val all: List<Spot>,
    val membership: Map<String, List<String>>, val highCount: Int, val keys: Map<String,String>, val flags:Map<String,String> = emptyMap(), val inferred:Set<String> = emptySet()
) {
    val eligible=all.filterNot{it.qid in flags}
    val byId:Map<String,Spot> = all.associateBy { it.qid }
    val topicById = topics.associateBy { it.id }
    val bookById = books.associateBy { it.id }
    val paperById = papers.associateBy { it.id }
    // One entry per slot, including duplicate questions in the same paper.
    val papersByQuestion: Map<String, List<String>> = buildMap<String, MutableList<String>> {
        membership.forEach { (paper, ids) ->
            if (paperById[paper]?.category !in Course.categories) return@forEach
            ids.forEach { id -> getOrPut(id) { mutableListOf() }.add(paper) }
        }
    }
    val byCategory = papers.filter { it.category in Course.categories && it.count > 0 }.groupBy { it.category }
    val archivedDailyTitles = papers.filter { it.category == Course.DAILY }.mapTo(hashSetOf()) { it.title }
    val byFocus=all.filter{it.hint.isNotBlank()}.groupBy { it.hint }
}
fun JSONArray.strings(): List<String> = List(length()) { getString(it) }
private val whitespace=Regex("\\s+")
fun String.compact(size:Int=78):String {
    // Most labels contain no whitespace. Avoid allocating a regex matcher on every label.
    val collapsed=if(none{it.isWhitespace()})this else replace(whitespace," ").trim()
    return if(collapsed.length>size)collapsed.take(size)+"…" else collapsed
}
