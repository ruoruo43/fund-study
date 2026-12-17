package app.lumos.fund

import org.junit.Assert.*
import org.junit.Test
import java.net.URI

class AtlasExperimentTest {
    @Test fun allExtremeAndPresetCombinationsAreFiniteAndHaveAnAccessibleReading() {
        AtlasLab.entries.forEach { lab ->
            val spec = lab.experiment()
            assertTrue(spec.controls.size in 2..3)
            val corners = spec.controls.fold(listOf(emptyList<Int>())) { acc, control ->
                acc.flatMap { prefix -> listOf(control.min, control.start, control.max).map { prefix + it } }
            }
            for (values in corners + spec.presets.map { it.values }) {
                assertEquals(spec.controls.size, values.size)
                spec.controls.zip(values).forEach { (control, value) ->
                    assertTrue(value in control.min..control.max)
                    assertTrue(control.format(value).isNotBlank())
                }
                val result = lab.evaluate(values)
                assertFalse(result.formula.contains("Infinity"))
                assertFalse(result.value.contains("NaN"))
                assertTrue(result.formula.isNotBlank() && result.meaning.isNotBlank())
                assertTrue(result.plot.points.all { it.isFinite() })
                assertTrue(result.plot.summary.isNotBlank())
                assertTrue(result.plot.points.size >= 2)
                if (result.plot is AtlasPlot.Parts) assertTrue(result.plot.points.all { it >= 0.0 })
                if (result.plot is AtlasPlot.Curve) assertTrue(result.plot.focus in result.plot.points.indices)
            }
            assertThrows(IllegalArgumentException::class.java) { lab.evaluate(emptyList()) }
            assertThrows(IllegalArgumentException::class.java) { lab.evaluate(List(spec.controls.size) { -99 }) }
        }
    }

    @Test fun selectingEveryChartDotUpdatesJustTheHorizontalVariableAndNoOtherInput() {
        for ((lab, axis) in mapOf(AtlasLab.PriceEarnings to 0, AtlasLab.Discount to 2, AtlasLab.Timing to 1)) {
            val start = lab.experiment().start
            val plot = lab.evaluate(start).plot as AtlasPlot.Curve
            for (i in plot.points.indices) {
                val edited = lab.selectPoint(start, i)
                val current = lab.evaluate(edited).plot as AtlasPlot.Curve
                assertEquals(i, current.focus)
                assertEquals(plot.points, current.points)
                assertEquals(i + plot.first, edited[axis])
                assertTrue(start.indices.filter { it != axis }.all { start[it] == edited[it] })
            }
            assertThrows(IllegalArgumentException::class.java) { lab.selectPoint(start, -1) }
            assertThrows(IllegalArgumentException::class.java) { lab.selectPoint(start, plot.points.size) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            AtlasLab.UnitValue.selectPoint(AtlasLab.UnitValue.experiment().start, 0)
        }
    }

    @Test fun examplesAreReproducibleAndSpecificToTheQuestion() {
        val expected = mapOf(
            AtlasLab.UnitValue to "1.25 元", AtlasLab.Exposure to "10%", AtlasLab.PriceEarnings to "60 万元",
            AtlasLab.Weight to "40%", AtlasLab.Units to "8,000 份", AtlasLab.Redemption to "9,950 元",
            AtlasLab.Equity to "80 万元", AtlasLab.Discount to "100 万元", AtlasLab.Ownership to "20%",
            AtlasLab.Timing to "10%", AtlasLab.Returns to "1.40 倍", AtlasLab.Waterfall to "10 万元"
        )
        assertEquals(AtlasLab.entries.toSet(), expected.keys)
        for ((lab, display) in expected) assertEquals(display, lab.evaluate(lab.experiment().start).value)
        val deal = AtlasLab.Returns
        assertEquals(deal.evaluate(deal.experiment().start).value, deal.evaluate(deal.experiment().presets.first().values).value)
        assertEquals("0 万元", AtlasLab.Waterfall.evaluate(listOf(100, 80, 20)).value)
        assertEquals("-10%", AtlasLab.Timing.evaluate(listOf(81, 2)).value)
    }

    @Test fun sourcesIncludeAppropriateOriginalPublicationAndNoUserData() {
        for (course in listOf(1, 3)) {
            for (card in StudyAtlas.book(course).cards) {
                val sources = card.sources()
                assertTrue(card.goal.key, sources.isNotEmpty())
                assertEquals(sources.size, sources.distinctBy { it.url }.size)
                assertTrue(sources.any { URI(it.url).host == "www.amac.org.cn" })
                for (ref in sources) {
                    val uri = URI(ref.url)
                    assertEquals("https", uri.scheme)
                    assertNotNull(uri.host)
                    assertNull(uri.userInfo)
                    assertTrue(ref.title.isNotBlank())
                }
            }
        }
        fun law(code: String) = StudyAtlas.book(1).byCode.getValue(code).sources()
        fun equity(code: String) = StudyAtlas.book(3).byCode.getValue(code).sources()
        assertTrue(law("4.5.c").any { it.url.contains("t20260616_27835") })
        assertTrue(equity("4.2.d").any { it.url.contains("c1653981") })
        assertTrue(equity("9.7.a").any { it.url.contains("c7616837") })
    }

    @Test fun navUsesOutstandingUnitsAndStressShowsSharedAndSpecificLosses() {
        assertEquals(1.25, StudyMath.unitValue(120.0, 20.0, 80.0), 1e-9)
        assertThrows(IllegalArgumentException::class.java) { StudyMath.unitValue(120.0, 20.0, 0.0) }
        assertThrows(IllegalArgumentException::class.java) { StudyMath.unitValue(20.0, 120.0, 10.0) }
        for (weight in 0..100) {
            assertEquals(.2, StudyMath.loss(weight / 100.0, .2, .2), 1e-9)
            assertEquals(.2 * weight / 100.0, StudyMath.loss(weight / 100.0, .2, .0), 1e-9)
        }
        assertThrows(IllegalArgumentException::class.java) { StudyMath.loss(.5, -.1, .2) }
        assertEquals(60.0, StudyMath.pe(12.0, 5.0), 1e-9)
        assertThrows(IllegalArgumentException::class.java) { StudyMath.pe(12.0, 0.0) }
        assertEquals(AtlasLab.PriceEarnings, StudyAtlas.book(3).byCode.getValue("5.3.b").lab)
    }
}
