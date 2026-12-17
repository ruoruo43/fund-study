package app.lumos.fund

import org.junit.Assert.*
import org.junit.Test

class AtlasGuideTest {
    private val law = StudyAtlas.book(1)
    private val equity = StudyAtlas.book(3)

    @Test fun labelOrAbbreviationIsScopedAndNeverInferredFromASubstring() {
        val links = equity.guides
        assertEquals("9.3.e", links.find("财务核算 > 内部收益率 ＩＲＲ")?.card?.code)
        assertEquals("9.3.e", links.find("irr")?.card?.code)
        assertEquals("9.3.f", links.find("DPI")?.card?.code)
        assertEquals("9.3.g", links.find("TVPI")?.card?.code)
        assertEquals("9.3.g", links.find("RVPI")?.card?.code)
        assertNull(links.find("这个 IRR 能代表实际现金流吗？"))
        assertNull(links.find("金融市场构成"))
        assertNull(law.guides.find("IRR"))
        assertNull(links.find("9.3"))
        val general = law.guides.find("金融市场")
        assertEquals("1.1", general?.scene?.code)
        assertNull(general?.card)
        assertEquals("1.1.a", law.guides.find("金融市场构成")?.card?.code)
        assertEquals("4.3.b", law.guides.find("托管职责")?.card?.code)
        assertEquals("5.1", law.guides.find("基金申赎")?.scene?.code)
        assertNull(law.guides.find(""))
    }

    @Test fun weakSectionsUsePendingRealQuestionIdsAndNeverLeakAcrossCourses() {
        val tags = listOf("金融市场构成", "市场分类依据", "公募募集与成立", "基金申赎",
            "公募信披", "过期", "基金定义与分类", "合法但未匹配", "薪酬和绩效考核")
        val spots = tags.mapIndexed { i, hint -> Spot("p", i, "q$i", "用例", hint) }
        val data = SubjectData(1, emptyList(), emptyList(), emptyList(), ReviewData(), ReviewData(),
            spots + spots.first(), emptyMap(), 0, emptyMap(), flags = mapOf("q4" to "需核对"),
            inferred = setOf("q6"))
        val open = Record(1, 0, 1, pending = true, time = 120)
        val records = spots.associate { it.qid to open } + mapOf(
            "q2" to open.copy(times = 3, wrong = 3, time = 121),
            "q8" to open.copy(pending = false),
            "ghost" to open.copy(wrong = 90)
        )
        val found = pendingSections(data, law, records)
        assertEquals(listOf("5.1", "1.1"), found.map { it.scene.code })
        assertEquals(listOf(2, 2), found.map { it.questions })
        assertEquals(listOf(4, 2), found.map { it.misses })
        assertTrue(pendingSections(data, equity, records).isEmpty())
        assertTrue(pendingSections(data, law, emptyMap()).isEmpty())
        assertEquals(open, records["q0"])
    }

    @Test fun incompleteLibraryIsNotPresentedAsAnEmptyInstallation() {
        assertFalse(needsLibraryInstall(false, false))
        assertTrue(needsLibraryInstall(false, true))
        assertTrue(needsLibraryInstall(true, true))
        val error = runCatching { needsLibraryInstall(true, false) }.exceptionOrNull()
        assertTrue(error is UserError && "不要卸载" in error.explanation)
    }
}
