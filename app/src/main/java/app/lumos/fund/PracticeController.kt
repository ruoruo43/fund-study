package app.lumos.fund

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.ArrayDeque
import kotlin.random.Random

/** Totals count unique questions for the subject, but individual slots for each paper. */
internal data class PracticeTotals(
    val answered: Int,
    val mistakes: Int,
    val favorites: Int,
    val papers: Map<String, Int>
) {
    fun changed(data: SubjectData, id: String, before: Record, after: Record): PracticeTotals {
        val first = before.times == 0 && after.times > 0
        val counts = if (!first) papers else papers.toMutableMap().apply {
            data.papersByQuestion[id].orEmpty().forEach { paper -> this[paper] = getOrDefault(paper, 0) + 1 }
        }
        return PracticeTotals(
            answered + if (first) 1 else 0,
            mistakes + after.pending.compareTo(before.pending),
            favorites + after.star.compareTo(before.star),
            counts
        )
    }

    companion object {
        fun build(data: SubjectData, records: Map<String, Record>): PracticeTotals {
            var answered = 0
            var mistakes = 0
            var favorites = 0
            val papers = mutableMapOf<String, Int>()
            records.forEach { (id, log) ->
                if (id !in data.byId) return@forEach
                if (log.star) favorites++
                if (log.pending) mistakes++
                if (log.times > 0) {
                    answered++
                    data.papersByQuestion[id].orEmpty().forEach { paper ->
                        papers[paper] = papers.getOrDefault(paper, 0) + 1
                    }
                }
            }
            return PracticeTotals(answered, mistakes, favorites, papers)
        }
    }
}

/**
 * One controller per loaded subject. The caller serializes actions on the UI thread.
 * New sessions are published after commit. An optimistic selection is rolled back on failure.
 * Side trips use an in-memory stack and never replace the parent's durable answer sheet.
 */
internal class PracticeController(
    private val data: SubjectData,
    saved: Training,
    private val store: PracticeStore,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    private val log = mutableStateMapOf<String, Record>().apply { putAll(saved.records) }
    val records: Map<String, Record> get() = log.toMap()
    var totals by mutableStateOf(PracticeTotals.build(data, saved.records))
        private set
    var session by mutableStateOf<Session?>(null)
        private set
    var marker by mutableStateOf(saved.marker)
        private set
    var positions by mutableStateOf(saved.last)
        private set
    var daily by mutableStateOf(saved.daily)
        private set
    private val parents = ArrayDeque<Session>()
    val nested get() = parents.isNotEmpty()

    private fun checkpoint(next: Session) {
        session = next
        if (nested) return
        if (next.day != null) {
            daily = next.resumeData()
            return
        }
        marker = Marker(next.title, next.pos + 1)
        next.paperId?.let { paper ->
            if (positions[paper] != next.spot.number) positions = positions + (paper to next.spot.number)
        }
    }

    suspend fun start(title: String, slots: List<Spot>, index: Int = 0, linked: Boolean = false) {
        if (index !in slots.indices) throw UserError("当前分组暂无可练习题目")
        open(Resume(title, slots, index), SaveAction.Start, linked)
    }

    suspend fun paper(paper: ExamPaper, restart: Boolean) {
        require(paper.id in data.paperById && paper.category in Course.categories)
        val position = (positions[paper.id] ?: 1) - 1
        val round = withContext(io) { store.paper(paper, restart, position) }
        open(round, if (restart) SaveAction.Restart else SaveAction.Start)
    }

    suspend fun today(day: Long, random: Random = Random.Default) {
        val previous = daily
        val round = withContext(io) { DailyPractice.forDay(day, data.eligible, previous, random) }
        open(round, if (previous === round) null else SaveAction.Start)
    }

    suspend fun resume() {
        val round = withContext(io) { store.resume() }
            ?: throw UserError("练习已变更，请从题库重新选题")
        open(round, null)
    }

    suspend fun restart() {
        val current = session ?: return
        open(current.resumeData().restart(), SaveAction.Restart, replacing = true)
    }

    private suspend fun open(
        round: Resume, action: SaveAction?, linked: Boolean = false, replacing: Boolean = false
    ) {
        val parent = if (linked) session else null
        if (parent != null && parents.size >= 6) throw UserError("请先返回上一组练习")
        val temporary = parent != null || (replacing && nested)
        val next = withContext(io) {
            val item = round.open(store.question(round.slots[round.pos]))
            if (!temporary && action != null) store.save(item, action, null)
            item
        }
        if (parent != null) parents.addLast(parent) else if (!replacing) parents.clear()
        checkpoint(next)
    }

    fun leave(): Boolean {
        session = parents.pollLast()
        return session != null
    }

    suspend fun move(index: Int, retryViewed: Boolean = false) {
        val current = session ?: return
        if (index !in current.slots.indices) return
        val clear = retryViewed && current.attempts[index] == ""
        if (index == current.pos && !clear) return
        val spot = current.slots[index]
        val question = store.cached(spot) ?: withContext(io) { store.question(spot) }
        val next = current.copy(pos = index, question = question)
        commit(current, if (clear) next.record(null) else next, if (clear) SaveAction.RetryAt else SaveAction.Move)
    }

    suspend fun answer(value: String, now: Long = System.currentTimeMillis()) {
        val current = session ?: return
        if (current.revealed || value !in OPTIONS) return
        val question = current.question
        val record = (log[question.qid] ?: Record()).answer(value, question.answer, now)
        commit(current, current.record(value), SaveAction.Select, record)
    }

    suspend fun toggleAnswer() {
        val current = session ?: return
        commit(current, current.record(if (current.revealed) null else ""), SaveAction.Select)
    }

    private suspend fun commit(before: Session, after: Session, action: SaveAction, record: Record? = null) {
        val save = if (nested) SaveAction.Nested else action
        withFeedback(before, after, { session = it }) {
            withContext(io) { store.save(after, save, record) }
        }
        if (record != null) publish(after.question.qid, record)
        checkpoint(after)
    }

    suspend fun favorite() {
        val id = session?.question?.qid ?: return
        val before = log[id] ?: Record()
        val next = before.copy(star = !before.star)
        withContext(io) { store.favorite(id, next) }
        publish(id, next)
    }

    private fun publish(id: String, record: Record) {
        totals = totals.changed(data, id, log[id] ?: Record(), record)
        log[id] = record
    }
}
