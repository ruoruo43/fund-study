package app.lumos.fund

import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class PersonalReadingTest{
    private val sampleText="甲乙丙丁"
    private val page=InkPage.create(80,24,doubleArrayOf(0.0,0.0,80.0,24.0)){y,line->
        line.indices.forEach{x->
            val glyph=y in 4..19&&x%20 in 3..16
            line[x]=when{
                glyph&&x in 20..59->0xdd1020
                glyph->0x191919
                x in 40..59->0xfff331
                else->0xffffff
            }
        }
    }

    @Test fun layersAreIndependent(){
        assertEquals(RED_INK,InkPage.classify(0xe90000).toInt())
        assertEquals(MARKER,InkPage.classify(0xffff00).toInt())
        assertEquals(HEADER_GREEN,InkPage.classify(0xa9d18e).toInt())
        assertEquals(0,InkPage.classify(0xffffff).toInt())
        val marks=page.style(sampleText,JSONArray("[0,0,80,24]"))
        assertEquals(2,marks.ranges.size)
        assertEquals(InkSpan(1,2,RED_INK),marks.ranges[0])
        assertEquals(InkSpan(2,3,RED_INK,true),marks.ranges[1])
    }
    @Test fun blankAndInvalidGeometryDoesNotMarkAnything(){
        assertTrue(page.style("  ",JSONArray("[0,0,80,24]")).ranges.isEmpty())
        assertTrue(page.style(sampleText,JSONArray("[80,20,0,2]")).ranges.isEmpty())
        assertTrue(page.style("例",JSONArray("[999,999,1000,1000]")).ranges.isEmpty())
    }
    @Test fun reflowPreservesContentAndOffsets(){
        val input="甲乙丙丁戊己庚辛壬癸甲乙丙丁甲乙\n丙丁。\n【口诀】甲乙。"
        val i=input.indexOf("丙丁。")
        val out=Passage(input,ink=InkStyle(listOf(InkSpan(i,i+2,RED_INK)))).reflow()
        assertEquals(input.replace("\n",""),out.joinToString(""){it.text})
        assertEquals(2,out.size)
        val mark=out.first().ink.ranges.single()
        assertEquals("丙丁",out.first().text.substring(mark.from,mark.until))
        assertEquals(4,ReadingEmphasis.prefix(out.last().text))
    }
    @Test fun scopedNumbersRemainBounded(){
        val text="示例：材料应当在15个工作日内整理。金额不低于100万元，占比25%。"
        val ranges=ReadingEmphasis.helpers(text)
        assertTrue(ranges.size in 1..4)
        assertTrue(ranges.all{it.first>=0&&it.last<text.length})
        assertTrue(ReadingEmphasis.helpers("短句").isEmpty())
    }
    @Test fun highlightsTravelWithTransposedCells(){
        val ink=InkStyle(listOf(InkSpan(0,1,RED_INK,true)))
        val cells=(0..2).map{GridCell(it,0,it+1,1,"列$it",ink)}+
            (0..2).map{GridCell(it,1,it+1,2,"值$it")}
        val grid=StudyGrid(listOf(.34f,.33f,.33f),2,cells).portrait()
        assertTrue(grid.cells.all{it.value.startsWith("值")||it.ink==ink})
    }
    @Test fun portraitRowsKeepEveryValueInkAndMergedLabelOnce() {
        val style = InkStyle(listOf(InkSpan(0, 1, RED_INK, true)))
        val header = (0..2).map { GridCell(it, 0, it+1, 1, "列$it") }
        val body = listOf(GridCell(0, 1, 1, 3, "分组"), GridCell(1, 1, 2, 2, "甲", style),
            GridCell(2, 1, 3, 2, "文字一"), GridCell(1, 2, 2, 3, "乙"), GridCell(2, 2, 3, 3, "文字二"))
        val grid = StudyGrid(listOf(.2f, .3f, .5f), 3, header + body)
        val rows = grid.labeledRows()!!
        assertEquals(body, rows.flatten().map { it.body })
        assertEquals(style, rows[0][1].body.ink)
        assertEquals("列1", rows[1].first().label?.value)
        assertNull(grid.copy(cells = grid.cells.dropLast(1)).labeledRows())
        assertNull(grid.copy(cells = grid.cells.drop(2)).labeledRows())
        assertNull(grid.copy(cells = header + body.map { if (it.value == "乙") it.copy(right = 3) else it }).labeledRows())
    }

    @Test fun emptyTopLeftCellNeverBecomesAnInventedHeading() {
        val grid = StudyGrid(listOf(.2f, .3f, .5f), 2, listOf(
            GridCell(1,0,2,1,"甲"), GridCell(2,0,3,1,"乙"), GridCell(0,1,1,2,"类型"),
            GridCell(1,1,2,2,"A"), GridCell(2,1,3,2,"B")))
        val row = grid.labeledRows()!!.single()
        assertNull(row.first().label)
        assertEquals("乙", row.last().label?.value)
    }
}
