package app.lumos.fund

import kotlinx.coroutines.CancellationException
import org.junit.Assert.*
import org.junit.Test

class SearchTest {
    @Test fun foldsCaseFullWidthAndWhitespaceWithoutBreakingDisplayOffsets() {
        val text = "导言 ＤＰＩ　试题 例题ＤpI"
        val query = SearchQuery(" dpi\u3000例题\tDPI ")
        assertTrue(query.matches(text))
        assertFalse(query.matches("只有ＤＰＩ"))
        assertEquals(listOf("ＤＰＩ", "例题", "ＤpI"), query.ranges(text).map { text.substring(it) })
        assertTrue(SearchQuery("　").empty)
        assertTrue(SearchQuery("论 讨论").ranges("讨论").single() == 0..1)
    }

    @Test fun narrowingAQueryOnlyScansEarlierMatchesAndDoesNotPoisonTheCache() {
        val index = StudyIndex(List(1000) { i -> "$i" to if (i == 55) "甲类 ＴＥＳＴ" else "乙类 $i" })
        var calls = 0
        assertEquals(setOf("55"), index.match("甲") { calls++ })
        val initial = calls
        calls = 0
        assertEquals(setOf("55"), index.match("test 甲类") { calls++ })
        assertTrue(calls < initial)
        assertTrue(index.match("甲类 丙").isEmpty())
        assertEquals(999, index.match("乙").size)
        assertEquals(1000, index.match("类").size)
        var scans = 0
        assertThrows(CancellationException::class.java) {
            index.match("乙 0") { if (++scans >= 4) throw CancellationException() }
        }
        assertEquals((0..999).count { '0' in it.toString() }, index.match("乙 0").size)
        assertSame(index.match("乙 0"), index.match("0 乙"))
    }

    @Test fun incrementalResultsMatchUncachedSearchForExpansionsErasuresAndReorderedTerms() {
        val data = (0..499).map { "$it" to "样例 ${it % 3} ABC $it 月" }
        val index = StudyIndex(data)
        val words = listOf("样", "样例", "样例 1", "1", "1 abc", "1 abC 2", "AB", "0", "无", "3 月", "月 3", "ＡＢＣ", "0 月 3")
        for (word in words) {
            val expected = data.filter { SearchQuery(word).matches(it.second) }.map { it.first }.toSet()
            assertEquals(word, expected, index.match(word))
        }
    }

    @Test fun noteSearchFiltersUnknownIdsAndSupportsLongPreviews() {
        val topic = Topic("topic", "术语", "doc", "", "", "", "")
        val question = Spot("p", 1, "q", "习题")
        val subject = SubjectData(1, emptyList(), listOf(topic), emptyList(), ReviewData(), ReviewData(),
            listOf(question), emptyMap(), 0, emptyMap())
        val notes = mapOf("topic" to "甲".repeat(500) + "GPS 导航", "q" to "gps 指南", "another" to "GPS")
        val query = SearchQuery("gps")
        val found = subject.findNotes(notes, query)
        assertEquals(listOf("q", "topic"), found.map { it.id })
        assertTrue("GPS" in query.excerpt(found.last().text))
        assertEquals("topic", subject.findNotes(notes, SearchQuery("术语 GPS")).single().id)
        assertEquals(2, SearchResults(emptyList(), emptyList(), found).firstTab)
    }

    @Test fun pageSearchFindsPrintedCellsAndSkipsBlankPassages() {
        val cell = GridCell(0, 0, 1, 1, "甲方案")
        val table = StudyGrid(listOf(1f), 1, listOf(cell))
        val lesson = Lesson(Topic("t", "标题", "d", "", "", "", ""), "",
            listOf(Passage(" "), Passage("甲选项"), Passage("乙"), Passage("甲方案", table)))
        assertEquals(listOf(0, 2), lesson.locate(SearchQuery("甲")))
        assertEquals(listOf(1, 2), lesson.locate(SearchQuery("乙 方案")))
        assertTrue(lesson.locate(SearchQuery("")).isEmpty())
        assertTrue(lesson.locate(SearchQuery("无匹配")).isEmpty())
    }

    @Test fun newerMetadataNeverReusesAnOldInstallButton() {
        val offer = Release("v1.7.0", 10700, 1, 4096, "a".repeat(64))
        val verified = UpdateState().verified("1.6.0")
        val checked = verified.checked(offer, 10600)
        assertNull(checked.staged)
        assertEquals(offer, checked.offer)
        assertNull(checked.verified("1.7.0").offer)
        assertNull(verified.checked(offer, 10700).offer)
        assertNull(checked.checked(offer, 10800).offer)
    }
}
