package app.lumos.fund

import org.json.JSONArray

object Course {
    val names = mapOf(1 to "基金基础知识与法律法规", 3 to "私募股权投资基金基础知识")
    val categories = listOf("经典母题", "历年真题", "章节练习", "模拟试卷", "知识点练习", "高频考点", "高频错题", "每日一练")
    fun label(s: Int) = if (s == 1) "科目一" else "科目三"
}
data class ExamPaper(val id: String, val title: String, val category: String, val count: Int, val listed: Int?)
data class Topic(val id: String, val title: String, val doc: String, val chapter: String, val section: String, val hint: String, val pages: String)
data class Book(val id: String, val title: String, val count: Int)
data class PagePart(val file: String, val begin: Float = 0f, val end: Float = 1f)
data class Lesson(val topic: Topic, val text: String, val images: List<PagePart>)
data class Question(
    val qid: String, val source: String, val number: Int, val title: String,
    val stem: String, val options: List<String>, val answer: String, val note: String,
    val topic: String, val stemImages: List<PagePart>, val noteImages: List<PagePart>
)
data class Spot(val paper: String, val number: Int, val qid: String, val short: String, val hint: String = "", val previous: String = "")
data class Record(val times: Int = 0, val hits: Int = 0, val wrong: Int = 0, val streak: Int = 0, val pending: Boolean = false, val recent: String = "", val star: Boolean = false, val time: Long = 0) {
    fun answer(choice: String, key: String, now: Long): Record {
        require(choice in listOf("A","B","C","D") && key in listOf("A","B","C","D"))
        val ok = choice == key
        val run = if(ok) streak + 1 else 0
        return copy(times=times+1,hits=hits+if(ok)1 else 0,wrong=wrong+if(ok)0 else 1,
            streak=run,pending=!ok || pending && run<2,recent=choice,time=now)
    }
}
data class Stats(val questions: Int = 0, val topics: Int = 0, val answered: Int = 0, val tries: Int = 0, val hits: Int = 0, val today: Int = 0)
data class WrongItem(val spot: Spot, val record: String, val wrong: Int, val day: String, val high: Boolean)
data class ReviewData(val history: List<WrongItem> = emptyList(), val high: List<Spot> = emptyList(), val chapters: List<Pair<String, Int>> = emptyList())
data class Session(val title: String, val slots: List<Spot>, val pos: Int, val question: Question,
                   val choice: String? = null, val revealed: Boolean = false) {
    val spot get() = slots[pos]
}
data class SubjectData(
    val course: Int, val papers: List<ExamPaper>, val topics: List<Topic>, val books: List<Book>,
    val review: ReviewData, val earlier: ReviewData, val all: List<Spot>,
    val membership: Map<String, List<String>>, val highCount: Int
)
fun JSONArray.strings(): List<String> = List(length()) { getString(it) }
fun String.compact(size: Int = 78) = replace(Regex("\\s+")," ").trim().let { if(it.length>size) it.take(size)+"…" else it }
