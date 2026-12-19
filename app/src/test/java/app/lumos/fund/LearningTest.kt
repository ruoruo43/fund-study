package app.lumos.fund

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class LearningTest {
    private val pool=(1..80).map{Spot("sample",it,"q"+it,"Item "+it)}

    @Test fun quickPracticePicksNewQuestionsBeforeRepeats() {
        val seen = pool.drop(4).associate { it.qid to Record(times = 1) }
        val round = quickPractice(pool, seen, Random(1))
        assertEquals(10, round.size)
        assertEquals(10, round.distinct().size)
        assertEquals(pool.take(4).toSet(), round.take(4).toSet())
        assertEquals(4, quickPractice(pool.take(4), seen).size)
        assertTrue(quickPractice(emptyList(), seen).isEmpty())
    }

    @Test fun collectionsAreOnlyFromThisSubjectAndSnapshot() {
        val current = WrongItem(pool[0], "a", 2, "now", true)
        val earlier = WrongItem(pool[1], "b", 1, "before", false)
        val data = SubjectData(1, emptyList(), emptyList(), emptyList(),
            ReviewData(listOf(current), listOf(pool[0])), ReviewData(listOf(earlier)),
            pool, emptyMap(), 1, emptyMap())
        val records = mapOf("q1" to Record(star = true), "q2" to Record(pending = true),
            "q3" to Record(pending = true, wrong = 3), "other" to Record(pending = true, star = true))
        fun ids(group: QuestionGroup, before: Boolean = false) =
            data.questionsFor(group, records, setOf("q2", "topic"), before).map { it.qid }
        assertEquals(listOf("q3", "q2"), ids(QuestionGroup.Mistakes))
        assertEquals(listOf("q1"), ids(QuestionGroup.Favorites))
        assertEquals(listOf("q2"), ids(QuestionGroup.Notes))
        assertEquals(listOf("q2"), ids(QuestionGroup.History, true))
        assertEquals(listOf("q1"), ids(QuestionGroup.Repeated))
        assertTrue(ids(QuestionGroup.Intersection, true).isEmpty())
        assertEquals(listOf("q1"), ids(QuestionGroup.High))
    }

    @Test fun restorePaperAndImportedMistakesWithoutLosingOriginalChoice() {
        val old = pool[1].copy(paper = "w", number = 1, previous = "C")
        val data = SubjectData(1, emptyList(), emptyList(), emptyList(),
            ReviewData(listOf(WrongItem(old, "a", 2, "now", true))), ReviewData(),
            pool, mapOf("p" to listOf("q1", "q2")), 0, emptyMap())
        val restored = restoreSpots(data, listOf("p:2", "w:1", "w:1:D"))!!
        assertEquals(pool[1].copy(paper = "p"), restored[0])
        assertEquals(old, restored[1])
        assertEquals(old.copy(previous = "D"), restored[2])
        assertNull(restoreSpots(data, listOf("missing:1")))
        assertNull(restoreSpots(data, listOf("p:0")))
    }

    @Test fun sessionKeepsSelectionsBySlot(){
        val q=Question("q1","sample",1,"title","question",listOf("one","two","three","four"),"A","","",emptyList(),emptyList())
        val base=Session("test",listOf(pool[0],pool[0]),0,q)
        val saved=base.record("B").copy(pos=1).record("A")
        val keys=mapOf("q1" to "A")
        assertEquals(2,saved.answered)
        assertEquals(2,saved.resultAt(0,keys))
        assertEquals(1,saved.resultAt(1,keys))
        val viewed=saved.record("")
        assertEquals(1,viewed.answered)
        assertEquals(3,viewed.resultAt(1,keys))
        assertEquals(0,viewed.record(null).resultAt(1,keys))
    }
    @Test fun importedV1AndCorruptRows(){
        val json="""{"n":8,"ok":6,"miss":2,"run":1,"pending":true,"answer":"B","star":true,"time":400}"""
        val r=importRecord(json)!!
        assertTrue(r.pending&&r.star)
        assertEquals(8,r.times)
        assertEquals(6,r.hits)
        assertNull(importRecord("{}"));assertNull(importRecord("incomplete"))
        assertNull(importRecord(json.replace(":8",":9")))
        assertEquals(mapOf(0 to "A",1 to ""),restoreAttempts(mapOf(0 to "A",1 to "",2 to "GG",7 to "C"),3))
    }
    @Test fun cacheEvictionAndCase(){
        val idx=StudyIndex(listOf("1" to "dpi test 例题","2" to "dpi formula","3" to "formula abc"))
        assertTrue(idx.match(" ").isEmpty())
        assertEquals(setOf("2"),idx.match("  FORMULA  DPI "))
        assertEquals(setOf("1","2"),idx.match("DpI"))
        assertEquals(setOf("1"),idx.match("例题 dpi"))
        repeat(35){assertTrue(idx.match("unseen-"+it).isEmpty())}
        assertEquals(setOf("2","3"),idx.match("formula"))
    }
    @Test fun digestHandlesNegativeBytes(){
        assertEquals("00ff80ab7f",byteArrayOf(0,-1,-128,-85,127).hex())
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",digest("abc".toByteArray()))
    }

    @Test fun connectionsPreferHeadingsAndKeepEnglishAbbreviations() {
        val lookup=Connections(listOf(
            Fragment("one","红色小船","船只制造技术"),
            Fragment("two","船票价格","红色小船的折扣"),
            Fragment("three","运输合同",""),
            Fragment("four","GPS 航线","轨迹导出")
        ))
        assertEquals("one",lookup.near("红色小船的区分","船票价格折扣").first())
        assertEquals(listOf("four"),lookup.near("gps",""))
        assertTrue(lookup.near("","").isEmpty())
        assertTrue(lookup.near("高山流水","").isEmpty())
        assertTrue(lookup.near("红色小船","",skip="one").none{it=="one"})
    }
    @Test fun connectionsKeepOneIdAndRespectLimit(){
        val lookup=Connections((1..50).map{Fragment((it%20).toString(),"木船制造","数据样本")})
        val result=lookup.near("木船制造","",limit=4)
        assertEquals(4,result.size)
        assertEquals(result.distinct(),result)
        assertTrue(lookup.near("木船制造","",limit=0).isEmpty())
    }

    @Test fun portraitKeepsCaptionsAndValuePairs(){
        val text="种类 ｜ 甲 ｜ 乙 ｜ 丙\n一 ｜ 二 ｜ 三"
        val raw=org.json.JSONArray("""[[0,0,40,90,"种类"],[40,0,80,30,"甲"],[80,0,120,30,"乙"],[120,0,160,30,"丙"],
            [40,30,80,90,"一"],[80,30,120,90,"二"],[120,30,160,90,"三"]]""")
        val wide=readGrid(text,raw)!!
        val narrow=wide.portrait()
        assertEquals(4,wide.columns.size)
        assertEquals(2,narrow.columns.size)
        assertEquals(4,narrow.rows)
        assertEquals(listOf("种类","甲","一","乙","二","丙","三"),narrow.cells.map{it.value})
        assertEquals(2,narrow.cells[0].right)
        assertNull(readGrid(text+"字",raw))
    }

    @Test fun missingOrOverlappingCellsNeverHideOriginalText(){
        val text="前段\n一 ｜ 二\n后段"
        val bad=org.json.JSONArray("""[[0,0,40,40,"一"],[0,0,40,40,"二"]]""")
        val table=org.json.JSONObject().put("text","一 ｜ 二").put("cells",bad)
        assertEquals(listOf(Passage(text)),sectionText(text,listOf(table)))
        table.put("cells",org.json.JSONArray("""[[0,0,40,40,"一"],[40,0,80,40,"二"]]"""))
        val parts=sectionText(text,listOf(table))
        assertEquals(text,parts.joinToString(""){it.text})
        assertNotNull(parts[1].grid)
    }

    @Test fun aFailedWriteRestoresThePriorSelection(){
        val visible=mutableListOf<String>()
        var committed=false
        val result=runCatching{
            withFeedback("before","selected",{visible.add(it)}){
                if(visible.isNotEmpty())throw java.io.IOException("storage unavailable")
            }
            committed=true
        }
        assertTrue(result.exceptionOrNull() is java.io.IOException)
        assertEquals(listOf("selected","before"),visible)
        assertFalse(committed)
        withFeedback("before","selected",{visible.add(it)}){committed=true}
        assertTrue(committed)
        assertEquals("selected",visible.last())
    }

    @Test fun summariesKeepSpacesAndLength(){
        assertEquals("alpha beta", "  alpha\tbeta  ".compact())
        assertEquals("示例…","示例文字".compact(2))
        assertEquals("短句","短句".compact())
    }
}
