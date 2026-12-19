package app.lumos.fund

import java.io.IOException
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class PracticeControllerTest {
    private val pool = List(40) { Spot("p", it + 1, "q$it", "示例$it") }
    private val paper = ExamPaper("p", "原卷", "章节练习", pool.size, null)
    private val data = SubjectData(
        1, listOf(paper, ExamPaper("r", "日期", Course.DAILY, 10, 10), ExamPaper("b", "复用", "模拟试卷", 2, 2)),
        emptyList(), emptyList(), ReviewData(), ReviewData(), pool,
        mapOf("p" to pool.map { it.qid }, "r" to pool.take(10).map { it.qid }, "b" to listOf("q0", "q0")),
        0, pool.associate { it.qid to "A" }, mapOf("q1" to "异常")
    )

    private inner class Store : PracticeStore {
        var fail = false
        var saved: Resume? = null
        var daily: Resume? = null
        var cached = false
        var writes = 0
        var last: SaveAction? = null
        var choices = mapOf<Int, String>()
        val log = mutableMapOf<String, Record>()

        override fun question(spot: Spot) = Question(
            spot.qid, spot.paper, spot.number, "原卷", spot.short, OPTIONS.toList(), "A", "", "", emptyList(), emptyList()
        )
        override fun cached(spot: Spot) = if (cached) question(spot) else null
        override fun resume() = saved
        override fun paper(paper: ExamPaper, restart: Boolean, position: Int) =
            Resume(paper.title, pool, if (restart) 0 else position, if (restart) emptyMap() else choices, "p")
        override fun save(session: Session, action: SaveAction, record: Record?) {
            if (fail) throw IOException("not committed")
            val plan = action.plan(session)
            writes++
            last = action
            if (plan.resetPaper) choices = emptyMap()
            if (plan.choice && session.paperId != null) choices = session.attempts
            if (plan.daily) daily = DailyPractice.decode(
                session.day!!, DailyPractice.encode(session.resumeData()), data
            ) else if (plan.persistent) saved = session.resumeData()
            if (record != null) log[session.question.qid] = record
        }
        override fun favorite(id: String, record: Record) {
            if (fail) throw IOException("not committed")
            log[id] = record
        }
        fun controller() = PracticeController(data, Training(log.toMap(), saved?.let { Marker(it.title, it.pos + 1) },
            saved?.let { mapOf("p" to it.pos + 1) }.orEmpty(), daily), this, Dispatchers.Unconfined)
    }

    @Test fun dailyUsesUniqueValidQuestionsAndAStableSetPerDay() {
        assertFalse(Course.DAILY in Course.categories)
        assertFalse(Course.DAILY in data.byCategory)
        assertEquals(setOf("日期"), data.archivedDailyTitles)
        val day = DailyPractice.forDay(1, data.eligible + data.eligible, null, Random(1))
        assertEquals(10, day.slots.size)
        assertEquals(10, day.slots.distinctBy { it.qid }.size)
        assertFalse(day.slots.any { it.qid in data.flags })
        assertSame(day, DailyPractice.forDay(1, data.eligible, day, Random(2)))
        assertNotEquals(day.slots, DailyPractice.forDay(1, data.eligible, null, Random(7)).slots)
        val next = DailyPractice.forDay(2, data.eligible, day, Random(2))
        assertTrue(day.slots.intersect(next.slots.toSet()).isEmpty())
        assertTrue(next.attempts.isEmpty())
    }

    @Test fun smallDailyPoolsUseAllAvailableQuestionsWithoutDuplicates() {
        for (size in 1..21) {
            val valid = pool.take(size)
            val first = DailyPractice.forDay(1, valid, null, Random(size))
            val next = DailyPractice.forDay(2, valid, first, Random(size + 1))
            assertEquals(minOf(10, size), next.slots.toSet().size)
            assertEquals(minOf(10, size), next.slots.size)
            assertEquals((size - 10).coerceIn(0, 10), (next.slots - first.slots.toSet()).size)
        }
        assertThrows(UserError::class.java) { DailyPractice.forDay(1, emptyList(), null) }
    }

    @Test fun dailyCodecRejectsUnknownDuplicateFlaggedOrBrokenSlots() {
        fun decode(ids: String, pos: Int = 0) = DailyPractice.decode(44,
            """{"ids":[$ids],"position":$pos,"choices":{"0":"A","1":"XX","3":"","8":"C"}}""", data)
        assertNull(decode(""))
        assertNull(decode("\"q0\",\"q0\""))
        assertNull(decode("\"q1\""))
        assertNull(decode("\"other\""))
        assertNull(decode("\"q0\"", 1))
        assertNull(DailyPractice.decode(0, "truncated", data))
        val saved = decode("\"q0\",\"q2\",\"q3\",\"q4\"")!!
        assertEquals(mapOf(0 to "A", 3 to ""), saved.attempts)
        assertEquals(saved, DailyPractice.decode(44, DailyPractice.encode(saved), data))
        assertNull(DailyPractice.decode(44, DailyPractice.encode(saved), data.copy(all = emptyList())))
    }

    @Test fun papersAndDailySurviveRestartsWithoutClobberingEachOther() = runBlocking {
        val store = Store()
        val first = store.controller()
        first.paper(paper, false)
        first.answer("A", 1)
        first.move(3)
        first.leave()
        first.today(900, Random(5))
        val ordered = first.session!!.slots
        first.answer("B", 2)
        first.move(4)
        first.toggleAnswer()
        first.leave()
        val after = store.controller()
        after.resume()
        assertEquals("p", after.session!!.paperId)
        assertEquals(3, after.session!!.pos)
        assertEquals(mapOf(0 to "A"), after.session!!.attempts)
        after.leave()
        after.today(900, Random(8))
        assertEquals(ordered, after.session!!.slots)
        assertEquals(4, after.session!!.pos)
        assertEquals(mapOf(0 to "B", 4 to ""), after.session!!.attempts)
        after.leave()
        after.today(901, Random(9))
        assertTrue(after.session!!.slots.none { it in ordered })
        assertEquals(0, after.session!!.pos)
        assertEquals(2, store.log.values.sumOf { it.times })
        assertEquals(3, store.saved!!.pos)
    }

    @Test fun linkedPracticeAndMistakeDrillsKeepTheParentCheckpoint() = runBlocking {
        val store = Store()
        val controller = store.controller()
        controller.today(10, Random(1))
        controller.answer("B")
        val original = controller.session!!
        controller.start("巩固练习", listOf(original.spot), linked = true)
        controller.answer("A")
        assertEquals(SaveAction.Nested, store.last)
        controller.start("同考点", pool.take(3), linked = true)
        controller.move(2)
        controller.restart()
        assertTrue(controller.leave())
        assertEquals("A", controller.session!!.choice)
        assertTrue(controller.leave())
        assertEquals(original, controller.session)
        assertFalse(controller.leave())
        assertNull(store.saved)
        assertEquals(original.resumeData(), store.daily)
        assertEquals(2, store.log[original.spot.qid]?.times)
    }

    @Test fun restartClearsOnlyTheCurrentPaperChoicesAndStaysInItsOriginalScope() = runBlocking {
        val store = Store()
        val controller = store.controller()
        controller.paper(paper, false)
        controller.answer("A")
        controller.favorite()
        controller.move(4)
        controller.restart()
        assertEquals(SaveAction.Restart, store.last)
        assertEquals("p", controller.session!!.paperId)
        assertFalse(controller.nested)
        assertTrue(store.choices.isEmpty())
        assertEquals(1, controller.positions["p"])
        assertTrue(controller.records.getValue("q0").star)
        assertEquals(1, controller.totals.answered)
        controller.answer("C")
        assertEquals(mapOf(0 to "C"), store.choices)
        assertEquals(2, controller.records.getValue("q0").times)
        assertEquals(1, controller.totals.answered)
        assertEquals(1, controller.totals.mistakes)
        assertFalse(controller.leave())
    }

    @Test fun fillGapsPrefersUnseenThenMakesViewedSlotsAnswerableAtomically() = runBlocking {
        val store = Store()
        val controller = store.controller()
        controller.start("three", pool.take(3))
        controller.toggleAnswer()
        controller.move(2)
        controller.answer("A")
        val sheet = controller.session!!.summary(data.keys)
        assertEquals(1, sheet.firstUnanswered)
        assertEquals(1, sheet.nextUnseen)
        assertEquals(1, sheet.viewed)
        controller.move(1, retryViewed = true)
        controller.answer("A")
        assertEquals(0, controller.session!!.summary(data.keys).firstUnanswered)
        controller.move(0, retryViewed = true)
        assertEquals(SaveAction.RetryAt, store.last)
        assertFalse(controller.session!!.revealed)
        assertEquals(0, store.saved!!.pos)
        assertFalse(0 in store.saved!!.attempts)
        assertEquals(2, controller.totals.answered)
        controller.answer("A")
        assertNull(controller.session!!.summary(data.keys).firstUnanswered)
    }

    @Test fun failedWritesRestoreChoicesPositionStarAndTotals() = runBlocking {
        val store = Store()
        val controller = store.controller()
        controller.paper(paper, false)
        val before = controller.session!!
        store.fail = true
        val failures = listOf<suspend () -> Unit>(
            { controller.answer("B") }, { controller.favorite() }, { controller.toggleAnswer() },
            { controller.move(2) }, { store.cached = true; controller.move(3) },
            { controller.today(1) }, { controller.restart() }
        )
        for (action in failures) {
            assertTrue(runCatching { action() }.exceptionOrNull() is IOException)
            assertEquals(before, controller.session)
            assertTrue(controller.records.isEmpty())
            assertEquals(0, controller.totals.answered)
            assertNull(controller.daily)
        }
    }

    @Test fun countsIncrementPerSlotWhileOverallProgressIgnoresDuplicatePapersAndReplays() = runBlocking {
        val store = Store()
        val c = store.controller()
        c.paper(paper, false)
        c.answer("E")
        c.answer("B")
        c.answer("A")
        c.favorite()
        assertEquals(1, c.records.getValue("q0").times)
        assertEquals(PracticeTotals(1, 1, 1, mapOf("p" to 1, "b" to 2)), c.totals)
        repeat(2) { c.toggleAnswer(); c.answer("A") }
        assertEquals(0, c.totals.mistakes)
        assertEquals(1, c.totals.favorites)
        assertEquals(3, c.records.getValue("q0").times)
        assertEquals(PracticeTotals.build(data, c.records), c.totals)
        assertEquals(c.totals, store.controller().totals)
    }

    @Test fun randomSamplingIsBoundedDistinctAndWorksForTinyLists() {
        for (n in 0..40) for (limit in -1..42) {
            val drawn = pool.take(n).sample(limit, Random(n + limit))
            assertEquals(limit.coerceIn(0, n), drawn.size)
            assertEquals(drawn.size, drawn.toSet().size)
            assertTrue(pool.take(n).containsAll(drawn))
        }
    }
}
