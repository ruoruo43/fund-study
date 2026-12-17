package app.lumos.fund

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.*
import org.junit.Test
import kotlin.coroutines.CoroutineContext

class AtlasDeskTest {
    private class Fake : AtlasArchive {
        var fail = false
        private var notes = AtlasSnapshot()
        override fun read(): AtlasSnapshot { check(!fail); return notes }
        override fun write(course: Int, code: String, mark: AtlasMark) {
            check(!fail)
            notes = notes.withMark(course, code, mark)
        }
        override fun prefer(key: String, value: String) {
            check(!fail)
            notes = notes.withPreference(key, value)
        }
        override fun addAll(entries: List<AtlasEntry>) {
            check(!fail)
            val start = notes
            entries.forEach { check(start.records[it.course]?.get(it.code) == null) }
            entries.forEach { write(it.course, it.code, it.mark) }
        }
        override fun close() {}
    }

    private val store = Fake()
    private val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
    private val alerts = mutableListOf<String>()
    private var today = 81L
    private val law = StudyAtlas.book(1)
    private val equity = StudyAtlas.book(3)
    private val a = law.cards.first()
    private fun open(io: CoroutineDispatcher = Dispatchers.Unconfined) =
        AtlasDesk(store, scope, { alerts += it }, io) { today }
    @org.junit.After fun tearDown() { scope.cancel() }

    @Test fun confirmedTransferIsAtomicAndNeverReplacesLocalAnswersOrNotes() {
        val desk = open()
        desk.writeNote(a, "本地笔记")
        val b = equity.byCode.getValue(a.code)
        val other = AtlasMark().rate(today, false).copy(note = "导入")
        val entries = listOf(AtlasEntry(a.goal.key, other), AtlasEntry(b.goal.key, other))
        assertEquals(1, desk.preview(entries).size)
        var count = -1
        store.fail = true
        desk.restore(entries) { count = it }
        assertEquals(-1, count)
        assertEquals(AtlasMark(), desk.mark(b))
        assertEquals("本地笔记", desk.mark(a).note)
        store.fail = false
        desk.restore(entries) { count = it }
        assertEquals(1, count)
        val reopened = open()
        assertEquals(2, reopened.backup().size)
        assertEquals(0, reopened.preview(entries).size)
        assertEquals(other, reopened.mark(b))
        assertEquals("本地笔记", reopened.mark(a).note)
        assertFalse(reopened.mark(a).rated)
        reopened.restore(entries) { count = it }
        assertEquals(0, count)
    }

    @Test fun onlyExplicitRecallChangesScheduleAndAllStateSurvivesReopen() {
        val desk = open()
        assertTrue(desk.ready)
        desk.visit(a)
        desk.pin(a)
        desk.writeNote(a, "  分清一二级市场  ")
        desk.toggleReading()
        assertEquals(0, law.route(desk.marks(1), today).reviewed)
        assertEquals("分清一二级市场", desk.mark(a).note)
        assertTrue(desk.mark(a).pinned)
        assertTrue(desk.reading)
        desk.rate(a, true)
        desk.choose(3)
        val b = equity.byCode.getValue(a.code)
        assertEquals(AtlasMark(), desk.mark(b))
        desk.rate(b, false)
        desk.visit(equity.cards.last())
        val reopened = open()
        assertEquals(a.code, reopened.resume(law)?.card?.code)
        assertEquals(equity.cards.last().code, reopened.resume(equity)?.card?.code)
        assertEquals(3, reopened.preferred)
        assertTrue(reopened.reading)
        assertTrue(reopened.mark(a).pinned)
        assertEquals(82L, reopened.mark(a).dueDay)
        assertEquals(1, reopened.mark(b).misses)
        assertTrue(reopened.mark(b).note.isEmpty())
        assertTrue(reopened.mark(b).due(today))
        assertFalse(reopened.mark(a).due(today))
        today++
        reopened.syncDay()
        assertTrue(reopened.mark(a).due(reopened.day))
        assertTrue(alerts.isEmpty())
    }

    @Test fun legacyAndNewCardCursorsResumeTheExactNonFirstCardAfterRestart() {
        val second = law.byScene.getValue("1.1")[1]
        store.prefer(cursorKey(1), second.code) // public 1.4.0 format
        val desk = open()
        assertEquals(AtlasPage.Cue(second.code), desk.resume(law)?.destination)
        val later = law.byScene.getValue("1.1").last()
        desk.visit(later)
        val reopened = open()
        assertEquals(AtlasPage.Cue(later.code), reopened.resume(law)?.destination)
        assertEquals("考点卡 · " + later.code, reopened.resume(law)?.subtitle)
        assertTrue(reopened.marks(1).isEmpty())
    }

    @Test fun switchingBetweenSectionAndCardKeepsCourseAndDestinationDistinct() {
        val desk = open()
        val card = law.byScene.getValue("1.1")[1]
        desk.visit(card)
        desk.visit(equity.scenes[2])
        desk.visit(card.scene)
        val restarted = open()
        assertEquals(AtlasPage.Section(card.scene.code), restarted.resume(law)?.destination)
        assertNull(restarted.resume(law)?.card)
        assertEquals(AtlasPage.Section(equity.scenes[2].code), restarted.resume(equity)?.destination)
        restarted.visit(card)
        assertEquals(AtlasPage.Cue(card.code), open().resume(law)?.destination)
    }

    @Test fun stalePositionAndTemporaryRecallHintsNeverReplaceRealCursor() {
        store.prefer(cursorKey(3), "c:0.9.x")
        val desk = open()
        assertNull(desk.resume(equity))
        val card = law.byScene.getValue("1.1")[1]
        desk.visit(card)
        desk.begin(law.cards.take(3))
        desk.visit(law.scenes.last())
        desk.visit(law.cards.last())
        assertEquals(AtlasPage.Cue(card.code), open().resume(law)?.destination)
        assertTrue(desk.marks(1).isEmpty())
    }

    @Test fun fixedRoundDoesNotReshuffleOrCountReviewingTheDiagram() {
        val desk = open()
        val cards = law.cards.take(3)
        desk.begin(cards + cards + equity.cards.first())
        val first = (desk.page as AtlasPage.Round).run
        assertEquals(cards, first.cards)
        desk.go(AtlasPage.Section(a.scene.code))
        assertTrue(desk.back())
        assertSame(first, (desk.page as AtlasPage.Round).run)
        assertTrue(desk.marks(1).isEmpty())
        desk.rate(a, false)
        val second = (desk.page as AtlasPage.Round).run
        assertEquals(cards[1], second.current)
        desk.rate(a, true) // stale double-tap on previous card
        assertEquals(0, desk.mark(a).level)
        assertSame(second, (desk.page as AtlasPage.Round).run)
        desk.rate(cards[1], true)
        desk.rate(cards[2], false)
        val done = (desk.page as AtlasPage.Round).run
        assertNull(done.current)
        assertEquals(listOf(a, cards[2]), done.retry)
        assertEquals(1, done.correct)
        desk.begin(done.retry)
        assertEquals(a, (desk.page as AtlasPage.Round).run.current)
        assertTrue(desk.back())
        assertEquals(AtlasPage.Home, desk.page)
        assertFalse(desk.back())
    }

    @Test fun storageFailureDoesNotAdvanceRoundOrPretendToSave() {
        store.fail = true
        val desk = open()
        assertTrue(desk.ready && desk.readOnly)
        desk.pin(a)
        assertTrue(desk.marks(1).isEmpty())
        store.fail = false
        desk.reload()
        assertFalse(desk.readOnly)
        desk.begin(listOf(a))
        store.fail = true
        desk.rate(a, true)
        assertEquals(a, (desk.page as AtlasPage.Round).run.current)
        assertTrue(desk.marks(1).isEmpty())
        assertFalse(desk.saving)
        assertTrue(alerts.isNotEmpty())
        store.fail = false
        desk.rate(a, true)
        assertNull((desk.page as AtlasPage.Round).run.current)
    }

    @Test fun queuedWritesDoNotDoubleRateOrNavigateAwayFromAnotherScreen() {
        val io = object : CoroutineDispatcher() {
            val waiting = ArrayDeque<Runnable>()
            override fun dispatch(context: CoroutineContext, block: Runnable) { waiting.addLast(block) }
            fun run() { while (waiting.isNotEmpty()) waiting.removeFirst().run() }
        }
        val desk = open(io)
        assertFalse(desk.ready)
        io.run()
        desk.begin(listOf(a))
        desk.rate(a, false)
        desk.rate(a, false)
        assertTrue(desk.saving)
        assertEquals(0, desk.mark(a).misses)
        desk.back()
        io.run()
        assertEquals(AtlasPage.Home, desk.page)
        assertEquals(1, desk.mark(a).misses)
        assertFalse(desk.saving)
    }

    @Test fun noCrossCourseSearchOrConfusionBetweenOfficialLevelAndRecall() {
        val marks = mapOf(a.code to AtlasMark(pinned = true, note = "二级市场线索"))
        assertEquals(listOf(a), law.find(AtlasFilter.Notes, "1.1 线索", marks, today))
        assertEquals(listOf(a), law.find(AtlasFilter.Pinned, "", marks, today))
        assertTrue(law.find(AtlasFilter.Due, "", marks, today).isEmpty())
        assertTrue(law.find(AtlasFilter.Required, "", marks, today).all { it.goal.ability == "掌握" })
        assertEquals(6, law.find(AtlasFilter.Changed, "", marks, today).size)
        assertTrue(equity.find(AtlasFilter.Changed, "", emptyMap(), today).isEmpty())
        assertTrue(equity.find(AtlasFilter.All, "二级市场线索", emptyMap(), today).isEmpty())
    }

    @Test fun boundedNavigationDoesNotGrowWithCyclesAndBackTracksContext() {
        val desk = open()
        desk.go(AtlasPage.Chapter(1))
        repeat(55) {
            desk.go(AtlasPage.Section("1.1"))
            desk.go(AtlasPage.Section("1.2"))
        }
        assertTrue(desk.back())
        assertEquals(AtlasPage.Section("1.1"), desk.page)
        assertTrue(desk.back())
        assertEquals(AtlasPage.Chapter(1), desk.page)
        desk.choose(3)
        assertEquals(AtlasPage.Home, desk.page)
        assertFalse(desk.back())
        desk.choose(2)
        assertEquals(3, desk.preferred)
    }

    @Test fun scopedReviewIncludesEarlyCardsOnlyAfterDueAndFreshCards() {
        val group = law.cards.take(5)
        val marks = mapOf(
            group[0].code to AtlasMark().rate(79, true).rate(80, true),
            group[1].code to AtlasMark().rate(75, false),
            group[3].code to AtlasMark(pinned = true),
            group[4].code to AtlasMark().rate(79, true)
        )
        assertEquals(listOf(1, 4, 3, 2, 0).map(group::get), focusedRecall(group + group, marks, 81))
        assertTrue(focusedRecall(emptyList(), marks, 81).isEmpty())
    }

    @Test fun openingTheParentDiagramWithinAChapterRoundDoesNotDiscardTheRound() {
        val desk = open()
        val section = AtlasPage.Section(a.scene.code)
        desk.go(AtlasPage.Chapter(1))
        desk.go(section)
        desk.begin(listOf(a))
        val original = desk.page
        desk.go(section)
        assertEquals(section, desk.page)
        assertTrue(desk.back())
        assertSame(original, desk.page)
        desk.rate(a, true)
        assertTrue(desk.back())
        assertEquals(section, desk.page)
    }
}
