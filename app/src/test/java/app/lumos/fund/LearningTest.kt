package app.lumos.fund

import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class LearningTest {
    private val date=LocalDate.of(2025,6,2)
    private val epoch=date.toEpochDay()
    private val today=date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val prior=date.minusDays(8).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val pool=(1..80).map{Spot("sample",it,"q"+it,"Item "+it)}

    @Test fun mixtureLimitsAndPriorities(){
        val log=(1..5).associate{"q"+it to Record().answer("A","B",prior)} +
            (6..15).associate{"q"+it to Record().answer("A","B",today)}
        val p=todaySet(pool,log,epoch,20,10,Random(1))
        assertEquals(10,p.spots.size)
        assertEquals(10,p.spots.map{it.qid}.distinct().size)
        assertEquals(5,p.review)
        assertEquals(3,p.weak)
        assertEquals(2,p.fresh)
        assertTrue(p.spots.take(5).all{it.number<=5})
    }
    @Test fun checkpointsNeverInflateCount(){
        val old=Record()
        val first=old.answer("A","B",today)
        val second=first.answer("B","B",today)
        val s=Stats().updated(old,first,today).updated(first,second,today)
        assertEquals(1,s.today);assertEquals(1,s.answered)
        assertEquals(2,s.tries);assertEquals(1,s.hits)
        assertEquals(1,Stats().updated(Record(time=prior,times=2),second,today).today)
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
    @Test fun respectsRemainderAndExhaustedPools(){
        assertEquals(2,todaySet(pool,emptyMap(),epoch,20,18).spots.size)
        assertEquals(10,todaySet(pool,emptyMap(),epoch,20,20).spots.size)
        val studied=pool.associate {it.qid to Record().answer("A","A",today)}
        assertEquals(10,todaySet(pool,studied,epoch,20,20).spots.size)
        assertEquals(3,todaySet(pool.take(3),emptyMap(),epoch,20,0).spots.size)
        assertTrue(todaySet(emptyList(),emptyMap(),epoch,20,0).spots.isEmpty())
    }
    @Test fun nextDateMatchesButton(){
        assertEquals(listOf(0,1,3,7,14,30,30),(0..6).map(::reviewDelay))
        val log=Record().answer("B","A",today)
        assertEquals(epoch,nextReview(log))
        assertEquals(epoch+1,nextReview(log.answer("A","A",today)))
    }

    @Test fun validExamRequiresCompleteKeyAndDistinctIds() {
        val ok=Exam(listOf("a","b"),6000,mapOf(0 to "C"))
        val ids=setOf("a","b")
        assertTrue(ok.validFor(ids))
        assertTrue(ok.copy(finished=true,keys=listOf("D","D")).validFor(ids))
        assertFalse(ok.copy(ids=listOf("a","a")).validFor(ids))
        assertFalse(ok.copy(finished=true).validFor(ids))
        assertFalse(ok.copy(picks=mapOf(4 to "D")).validFor(ids))
        assertFalse(ok.copy(pos=5).validFor(ids))
        assertFalse(ok.validFor(setOf("a")))
    }

    @Test fun knownFallbackDoesNotCountAsWeak() {
        val studied=pool.associate {it.qid to Record().answer("A","A",today)}
        val material=todaySet(pool,studied,epoch,20,20,Random(1))
        assertEquals(0,material.review+material.weak+material.fresh)
        assertEquals(10,material.spots.size)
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
