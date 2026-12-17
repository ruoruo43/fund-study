package app.lumos.fund

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class StudyRouteTest {
    private val day = LocalDate.of(2026, 12, 17).toEpochDay()
    private val at = LocalDate.ofEpochDay(day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val pool = (1..12).map {
        Spot("p", it, "q$it", "例题$it", if (it < 5) "尽调" else "投后")
    }
    private val data = SubjectData(
        3, emptyList(), emptyList(), emptyList(), ReviewData(), ReviewData(),
        pool, emptyMap(), 0, emptyMap(), flags = mapOf("q1" to "过时")
    )
    private val attempts = mapOf(
        "q1" to Record(6, 0, 6, time = at - 5 * 86400000L),
        "q2" to Record(3, 1, 2, pending = true, time = at - 4 * 86400000L),
        "q3" to Record(3, 3, 0, streak = 3, time = at),
        "q5" to Record(1, 0, 1, pending = true, time = at),
        "q6" to Record(0, 0, 0, star = true),
        "ghost" to Record(3, 0, 3, pending = true, time = at)
    )

    @Test fun plannedBatchIsStableAndDoesNotSilentlyReplaceFlaggedQuestions() {
        val first = dailyBatch(data, attempts, day, 10, 2, 0)
        val second = dailyBatch(data, attempts.toMap(), day, 10, 2, 0)
        assertEquals(first, second)
        assertEquals(8, first.spots.size)
        assertEquals("q2", first.spots.first().qid)
        assertTrue(first.spots.none { it.qid == "q1" || it.qid == "ghost" })
        assertEquals(8, first.fresh + first.weak + first.review)
        assertNotEquals(first, dailyBatch(data, attempts, day, 10, 2, 1))
        assertTrue(dailyBatch(data.copy(all = emptyList()), attempts, day, 10, 2, 0).spots.isEmpty())
    }

    @Test fun allWeaknessViewsFilterFlaggedItemsBeforeComputingCounts() {
        val weak = practiceWeakness(data, attempts)
        assertEquals(2, weak.size)
        val first = weak.first { it.label == "尽调" }
        assertEquals(2, first.wrong)
        assertEquals(6, first.attempts)
        assertEquals(listOf("q2", "q3", "q4"), first.spots.map { it.qid })
        assertEquals(listOf("q2", "q5"), duePractice(data, attempts, day).map { it.qid })
        assertTrue(practiceWeakness(data, emptyMap()).isEmpty())
    }

    @Test fun sectionMappingSurvivesMissingChaptersAndExplicitSectionGaps() {
        val topics = listOf(
            Topic("role", "市场主体", "doc", "第二章 基金概述", "第二节 运作关系", "", ""),
            Topic("role2", "托管人", "doc", "第二章 基金概述", "第二节 运作关系", "", ""),
            Topic("first", "市场", "doc", "第一章 金融市场", "第一节 市场", "", "")
        )
        val papers = listOf(ExamPaper("p2", "第二章 基金概述", "章节练习", 3, null))
        val index = CourseMaterials(syllabus(1, papers, topics))
        val one = Outline.all(1, 2026).associateBy { it.code }
        assertTrue(index.forGoal(one.getValue("1.1.a")).isEmpty())
        assertTrue(index.forGoal(one.getValue("2.1.a")).isEmpty())
        assertEquals(listOf("role"), index.forGoal(one.getValue("2.2.a")).map { it.id })
        assertEquals(listOf("role2"), index.forGoal(one.getValue("2.2.b")).map { it.id })
        assertTrue(index.forGoal(Outline.all(3, 2026).first { it.code == "2.2.a" }).isEmpty())
        assertThrows(UserError::class.java) {
            designPaper(1, 2026, 5, 1L, syllabus(1, papers, topics), setOf("1.1.a"))
        }
    }

    @Test fun atlasLinksUseEligibleSameCourseItemsAndPreferExactLabels() {
        val card = StudyAtlas.book(3).cards.first()
        val exact = data.copy(all = pool.map { it.copy(hint = card.goal.label) })
        val links = resolveAtlasMaterial(exact, card) { error("must not run fuzzy matching") }
        assertTrue(links.exact)
        assertEquals(10, links.spots.size)
        assertTrue(links.spots.none { it.qid in data.flags })
        val related = resolveAtlasMaterial(data, card) { pool + pool + pool.first().copy(qid = "missing") }
        assertFalse(related.exact)
        assertEquals(10, related.spots.distinctBy { it.qid }.size)
        assertFalse(related.spots.any { it.qid == "missing" || it.qid in data.flags })
        assertTrue(resolveAtlasMaterial(data, StudyAtlas.book(1).cards.first()) {
            error("cross-course lookup")
        }.spots.isEmpty())
    }
}
