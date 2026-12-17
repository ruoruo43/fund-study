package app.lumos.fund

import org.junit.Assert.*
import org.junit.Test

class AtlasTest {
    @Test fun everyCurrentObjectiveHasItsOwnCueAndASectionDiagram() {
        for ((course, counts) in mapOf(1 to listOf(8, 32, 108), 3 to listOf(9, 43, 152))) {
            val book = StudyAtlas.book(course)
            assertEquals(counts, listOf(book.chapters.size, book.scenes.size, book.cards.size))
            assertEquals(Outline.all(course, Outline.latest), book.cards.map { it.goal })
            assertEquals(book.cards.size, book.cards.distinctBy { it.question }.size)
            assertEquals(book.cards.size, book.cards.distinctBy { it.explanation }.size)
            for (card in book.cards) {
                assertTrue(card.goal.key, card.question.length >= 7 && card.explanation.length >= 18)
                assertTrue(card.goal.key, card.question.endsWith("？"))
                assertEquals(card.goal.code.substringBeforeLast('.'), card.scene.code)
                assertEquals(card, book.byCode[card.goal.code])
                assertTrue(book.search(card.goal.code).contains(card))
            }
            for (scene in book.scenes) {
                assertTrue(scene.code, scene.stops.size in 2..5)
                assertTrue(scene.stops.all { it.label.isNotBlank() && it.text.isNotBlank() })
                assertTrue(scene.code, scene.related != scene.code && book.scenes.any { it.code == scene.related })
                assertTrue(book.cards.any { it.scene == scene })
            }
            assertEquals(book.cards.size, book.search("  ").size)
            assertTrue(book.search("不可能存在的考点").isEmpty())
        }
        assertThrows(IllegalArgumentException::class.java) { StudyAtlas.book(2) }
    }

    @Test fun searchIsCourseScopedAndCombinesTerms() {
        val equity = StudyAtlas.book(3)
        assertTrue(equity.search("9.3 irr").any { it.goal.code == "9.3.e" })
        assertTrue(equity.search("tvpi").any { it.goal.code == "9.3.g" })
        assertTrue(StudyAtlas.book(1).search("tvpi").isEmpty())
        assertTrue(StudyAtlas.book(1).search("4.6.f").single().goal.code == "4.6.f")
        assertNotEquals(StudyAtlas.book(1).byCode["1.1.a"]!!.question, equity.byCode["1.1.a"]!!.question)
        assertEquals(5, StudyAtlas.book(1).cards.count { Outline.isNew(it.goal) })
    }

    @Test fun noAdvancingThroughIntervalsByRepeatingAnAnswerToday() {
        var state = AtlasMark(pinned = true)
        assertFalse(state.due(120L))
        state = state.rate(120L, false)
        assertTrue(state.due(120L))
        assertEquals(1, state.misses)
        state = state.rate(120L, true)
        assertEquals(121L, state.dueDay)
        assertEquals(1, state.level)
        assertFalse(state.due(120L))
        assertEquals(1, state.rate(120L, true).level)
        for ((i, interval) in listOf(3L, 7L, 14L, 30L, 30L).withIndex()) {
            val day = state.dueDay
            assertTrue(state.due(day))
            state = state.rate(day, true)
            assertEquals(day + interval, state.dueDay)
            assertEquals(minOf(5, i + 2), state.level)
            assertTrue(state.pinned)
        }
        assertTrue(state.rate(state.dueDay, false).due(state.dueDay))
    }

    @Test fun earlyRehearsalNeverPostponesAnAlreadyScheduledReview() {
        val old = AtlasMark().rate(1, true).rate(2, true).rate(5, true)
        assertEquals(12L, old.dueDay)
        val early = old.rate(9, true)
        assertEquals(12L, early.dueDay)
        assertEquals(3, early.level)
        assertEquals(9L, early.lastDay)
        assertEquals(0, early.rate(9, false).level)
    }

    @Test fun queueRanksOverdueThenTodayThenNewAndNeverIncludesUnknownCodes() {
        val book = StudyAtlas.book(1)
        val marks = mapOf(
            "1.1.a" to AtlasMark().rate(80, true),
            "1.1.b" to AtlasMark(pinned = true),
            "1.1.c" to AtlasMark().rate(75, false),
            "1.2.a" to AtlasMark().rate(78, true),
            "1.2.b" to AtlasMark().rate(80, false),
            "ghost" to AtlasMark().rate(70, false)
        )
        val plan = book.route(marks, 80)
        assertEquals(2, plan.today)
        assertEquals(4, plan.reviewed)
        assertEquals(3, plan.due.size)
        assertEquals(listOf("1.1.c", "1.2.a", "1.2.b"), plan.due.map { it.goal.code })
        assertEquals(5, plan.batch.size)
        assertEquals(5, plan.batch.toSet().size)
        assertEquals("1.1.b", plan.batch[3].goal.code)
        assertTrue(plan.batch.none { it.goal.code == "1.1.a" })
        val later = book.cards.associate { it.goal.code to AtlasMark().rate(80L, true) }
        assertTrue(book.route(later, 80).batch.isEmpty())
        assertEquals(5, book.route(later, 81).batch.size)
    }

    @Test fun labsAreAddressableAndHaveAReviewedSource() {
        val cards = listOf(1, 3).flatMap { StudyAtlas.book(it).cards }
        assertTrue(AtlasLab.entries.size >= 7)
        assertTrue(AtlasLab.entries.all { lab -> lab.url.startsWith("https://") && cards.any { it.lab == lab } })
        assertEquals(AtlasLab.Returns, cards.first { it.goal.key == "3/9.3.g" }.lab)
        assertEquals(AtlasLab.Timing, cards.first { it.goal.key == "3/9.3.e" }.lab)
        assertEquals(AtlasLab.Units, cards.first { it.goal.key == "1/5.1.c" }.lab)
        assertNull(cards.first { it.goal.key == "3/5.1.a" }.lab)
    }

    @Test fun paidInNeverMeansCommittedAndUnrealisedValueIsNotCash() {
        val v = StudyMath.multiples(100.0, 80.0, 60.0)
        assertEquals(0.8, v.dpi, 1e-9)
        assertEquals(0.6, v.rvpi, 1e-9)
        assertEquals(1.4, v.tvpi, 1e-9)
        assertEquals(v.tvpi, StudyMath.multiples(100.0, 110.0, 30.0).tvpi, 1e-9)
        assertThrows(IllegalArgumentException::class.java) { StudyMath.multiples(0.0, 10.0, 5.0) }
        assertThrows(IllegalArgumentException::class.java) { StudyMath.multiples(5.0, Double.NaN, 3.0) }
    }

    @Test fun feesAndWeightsUseTheSpecifiedDenominator() {
        assertEquals(.4, StudyMath.combinedWeight(.5, .8), 1e-9)
        assertEquals(9950.0, StudyMath.redeem(8000.0, 1.25, .005).net, 1e-9)
        assertThrows(IllegalArgumentException::class.java) { StudyMath.combinedWeight(1.5, .8) }
        assertThrows(IllegalArgumentException::class.java) { StudyMath.redeem(0.0, 1.0, -0.5) }
    }

    @Test fun twoCashFlowRateKeepsSignAndDiscountingIsItsInverse() {
        assertEquals(.10, StudyMath.twoFlowRate(100.0, 121.0, 2), 1e-9)
        assertEquals(-.10, StudyMath.twoFlowRate(100.0, 81.0, 2), 1e-9)
        assertEquals(100.0, StudyMath.presentValue(121.0, .1, 2), 1e-9)
        assertEquals(42.0, StudyMath.presentValue(42.0, 0.0, 7), 1e-9)
        assertThrows(IllegalArgumentException::class.java) { StudyMath.twoFlowRate(100.0, 0.0, 0) }
        assertThrows(IllegalArgumentException::class.java) { StudyMath.presentValue(50.0, -1.0, 2) }
    }

    @Test fun unitPurchaseUsesExternalFeeAndDealsUsePostMoney() {
        val purchase = StudyMath.purchase(10100.0, .01, 1.25)
        assertEquals(10000.0, purchase.net, 1e-9)
        assertEquals(100.0, purchase.fee, 1e-9)
        assertEquals(8000.0, purchase.units, 1e-9)
        assertEquals(0.2, StudyMath.ownership(80.0, 20.0), 1e-9)
        assertEquals(80.0, StudyMath.equity(100.0, 30.0, 10.0), 1e-9)
        assertThrows(IllegalArgumentException::class.java) { StudyMath.purchase(100.0, 0.0, 0.0) }
        assertThrows(IllegalArgumentException::class.java) { StudyMath.ownership(0.0, 0.0) }
    }

    @Test fun waterfallDistributesNoMoreThanCashAndNeverSharesLossAsCarry() {
        val upside = StudyMath.split(100.0, 150.0, .2)
        assertEquals(100.0, upside.principal, 1e-9)
        assertEquals(40.0, upside.investorProfit, 1e-9)
        assertEquals(10.0, upside.carry, 1e-9)
        for (cash in 0..300) {
            val split = StudyMath.split(100.0, cash.toDouble(), .2)
            assertEquals(cash.toDouble(), split.principal + split.investorProfit + split.carry, 1e-9)
            if (cash <= 100) assertEquals(0.0, split.carry, 1e-9)
        }
    }
}
