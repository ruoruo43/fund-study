package app.lumos.fund

import java.io.ByteArrayOutputStream
import java.io.InputStream
import org.junit.Assert.*
import org.junit.Test

class StorageAndSessionTest {
    @Test fun reusableCopyBufferRespectsEntryAndTotalLimitsBeforeWriting() {
        val buffer = ByteArray(7)
        val data = ByteArray(113) { it.toByte() }
        val ok = ByteArrayOutputStream()
        assertEquals(113L, copyLimited(data.inputStream(), ok, 113, buffer))
        assertArrayEquals(data, ok.toByteArray())
        val limited = ByteArrayOutputStream()
        assertThrows(IllegalArgumentException::class.java) {
            copyLimited(data.inputStream(), limited, 112, buffer)
        }
        assertTrue(limited.size() <= 112)
        assertEquals(0L, copyLimited(byteArrayOf().inputStream(), limited, 0, buffer))
    }

    @Test fun zeroReadAndEmptyBufferCannotCauseAnInfiniteLoop() {
        val broken = object : InputStream() {
            override fun read() = 0
            override fun read(bytes: ByteArray) = 0
        }
        assertThrows(IllegalArgumentException::class.java) {
            copyChecked(broken, ByteArrayOutputStream(), 100)
        }
        assertThrows(IllegalArgumentException::class.java) {
            copyLimited(byteArrayOf(1).inputStream(), ByteArrayOutputStream(), 1, ByteArray(0))
        }
    }

    @Test fun stateIsDerivedFromOneSourceRegardlessOfHowTheQuestionWasLoaded() {
        val slot = Spot("paper", 1, "id", "A")
        val question = Question("id", "paper", 1, "", "", OPTIONS.toList(), "B", "", "", emptyList(), emptyList())
        val unattempted = Resume("q", listOf(slot))
        assertFalse(unattempted.open(question).revealed)
        val viewed = unattempted.copy(attempts = mapOf(0 to "")).open(question)
        assertTrue(viewed.revealed)
        assertNull(viewed.choice)
        val answered = viewed.record("B")
        assertEquals("B", answered.choice)
        assertEquals(answered, answered.resumeData().open(question))
        assertEquals(unattempted, answered.resumeData().restart())
        assertThrows(IllegalArgumentException::class.java) { answered.record("E") }
        assertThrows(IllegalArgumentException::class.java) { unattempted.open(question.copy(qid = "other")) }
        assertThrows(IllegalArgumentException::class.java) { unattempted.copy(day = 1, paperId = "p") }
    }

    @Test fun writePlansKeepTemporaryDailyAndPaperScopesSeparate() {
        val slot = Spot("p", 1, "id", "A")
        val q = Question("id", "p", 1, "", "", OPTIONS.toList(), "A", "", "", emptyList(), emptyList())
        val paper = Session("p", listOf(slot), 0, q, paperId = "p")
        val daily = paper.copy(paperId = null, day = 10)
        for (action in SaveAction.entries) {
            assertEquals(if (action == SaveAction.Nested) WritePlan() else WritePlan(daily = true), action.plan(daily))
        }
        assertEquals(WritePlan(choice = true), SaveAction.Select.plan(paper))
        assertEquals(WritePlan(position = true, choice = true), SaveAction.RetryAt.plan(paper))
        assertEquals(WritePlan(position = true), SaveAction.Move.plan(paper))
        assertEquals(WritePlan(position = true, replace = true, resetPaper = true), SaveAction.Restart.plan(paper))
        assertFalse(SaveAction.Nested.plan(paper).persistent)
    }

    @Test fun answerSheetWrapsAndNeverCountsViewsAsAnswers() {
        val mixed = AnswerSheet(listOf(0, 1, 2, 3, 0), 4)
        assertEquals(0, mixed.nextUnseen)
        assertEquals(2, mixed.answered)
        assertEquals(listOf(2), mixed.missed)
        assertEquals(2, mixed.unseen)
        assertEquals(1, mixed.viewed)
        assertEquals(1, mixed.correct)
        assertNull(AnswerSheet(listOf(0), 0).nextUnseen)
        assertEquals(0, AnswerSheet(listOf(3), 0).firstUnanswered)
    }
}
