package app.lumos.fund

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

internal val LocalPageQuery = compositionLocalOf<SearchQuery?> { null }

internal fun LazyListScope.readingBlocks(lesson: Lesson, font: Int, query: SearchQuery? = null) {
    items(lesson.visibleSections, contentType = { if (it.grid == null) "paragraph" else "grid" }) { section ->
        CompositionLocalProvider(LocalPageQuery provides query) {
            val table = section.grid
            if (table == null) ReadingParagraph(section, font)
            else StudyTable(table, font)
        }
    }
}

@Composable private fun StudyTable(source:StudyGrid,font:Int) {
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val unit = with(LocalDensity.current) { font.sp.toDp() }
        val compact = maxWidth < unit * 30
        val table = remember(source, compact) { if (compact) source.portrait() else source }
        val n = table.columns.size
        val minWidth = when (n) {
            1 -> maxWidth
            2 -> unit * 12 + 36.dp
            else -> unit * (n * 7) + 18.dp * n
        }
        val full = maxOf(maxWidth, minWidth)
        val narrow = full > maxWidth
        val rows = remember(table, narrow) { if (narrow) table.labeledRows() else null }
        var compare by rememberSaveable(table) { mutableStateOf(false) }
        val fraction = when (n) { 1 -> 1f; 2 -> .275f; 3 -> .235f; else -> .8f / n }
        Column(Modifier.fillMaxWidth()) {
            if (rows != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Hint(if (compare) "横滑查看各列" else "逐行阅读", Modifier.weight(1f))
                    TextButton(onClick = { compare = !compare }) {
                        Text(if (compare) "按行阅读" else "查看表格")
                    }
                }
            } else if (narrow) Hint("左右滑动查看完整表格", Modifier.padding(bottom = 6.dp))
            if (rows != null && !compare) {
                ReadingRows(rows, font)
            } else {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Paper)
                    .horizontalScroll(rememberScrollState())) {
                    SelectionContainer { GridLayout(table, font, fraction, Modifier.width(full)) }
                }
            }
        }
    }
}

@Composable
private fun ReadingRows(rows: List<List<LabeledCell>>, font: Int) {
    SelectionContainer {
        Column(Modifier.fillMaxWidth()) {
            rows.forEach { row ->
                HorizontalDivider(color = Line)
                row.forEachIndexed { index, field ->
                    val body = field.body
                    val group = body.bottom - body.top > 1
                    val key = group || index == 0 || (index == 1 && row.first().body.bottom - row.first().body.top > 1)
                    val tint = when (body.ink.shade) {
                        HEADER_GREEN -> RightBg
                        HEADER_BLUE -> Sky
                        HEADER_ROSE -> Peach
                        else -> if (group) Mist else Paper
                    }
                    Column(Modifier.fillMaxWidth().background(tint)
                        .padding(horizontal = if (group) 12.dp else 2.dp, vertical = 8.dp)) {
                        field.label?.let { label ->
                            ReadingText(label.value, label.ink, (font - 3).coerceAtLeast(14),
                                base = Muted, strong = false, inGrid = true)
                        }
                        ReadingText(body.value, body.ink, font,
                            base = if (group) Pine else Ink, strong = key, inGrid = !key)
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            HorizontalDivider(color = Line)
        }
    }
}

@Composable private fun GridLayout(table:StudyGrid,font:Int,floor:Float,modifier:Modifier){
    val specs=table.cells
    val header=remember(table){
        table.rows>1&&table.columns.size>=3&&specs.filter{it.top==0}.all{it.value.length<=14}
    }
    Layout(modifier=modifier,content={
        specs.forEach{cell->
            val highlight=cell.left==0||header&&cell.top==0
            val background=when(cell.ink.shade){
                HEADER_GREEN->RightBg
                HEADER_BLUE->Sky
                HEADER_ROSE->Peach
                else->if(highlight)Mist else SurfaceBase
            }
            ReadingText(cell.value,cell.ink,font,
                modifier=Modifier.background(background).border(.5.dp,Line)
                    .padding(horizontal=9.dp,vertical=10.dp).wrapContentHeight(),
                base=if(highlight&&cell.ink.shade==0)Pine else Ink,strong=highlight,inGrid=true)
        }
    }){children,constraints->
        val width=constraints.maxWidth
        val cols=table.columns.size
        val factors=table.columns.toFloatArray()
        // Reserve legible widths, then divide the remainder in the source proportions.
        val pinned=BooleanArray(cols)
        var room=1f
        for (pass in 0 until cols) {
            var sum = 0f
            for (i in factors.indices) if (!pinned[i]) sum += factors[i]
            if (sum <= 0f) break
            val ratio = room / sum
            var adjusted = false
            for (i in factors.indices) if (!pinned[i]) {
                factors[i] *= ratio
                if (factors[i] < floor) {
                    factors[i] = floor
                    pinned[i] = true
                    room -= floor
                    adjusted = true
                }
            }
            if (!adjusted) break
        }
        val x=IntArray(cols+1)
        for(i in factors.indices)x[i+1]=x[i]+(width*factors[i]).roundToInt()
        x[cols]=width
        val heights=IntArray(table.rows){44.dp.roundToPx()}
        val needs=IntArray(specs.size){i->
            val c=specs[i]
            children[i].maxIntrinsicHeight(x[c.right]-x[c.left])+2.dp.roundToPx()
        }
        // Fit simple cells first. A merged cell can only increase its rows' heights.
        for(i in specs.indices.sortedBy{specs[it].bottom-specs[it].top}){
            val c=specs[i]
            val span=c.bottom-c.top
            val remain=needs[i]-(c.top until c.bottom).sumOf{heights[it]}
            if(remain>0)for(r in c.top until c.bottom)heights[r]+=(remain+span-1)/span
        }
        val y=IntArray(table.rows+1)
        for(i in heights.indices)y[i+1]=y[i]+heights[i]
        val boxes=children.mapIndexed{i,child->
            val c=specs[i]
            child.measure(Constraints.fixed(x[c.right]-x[c.left],y[c.bottom]-y[c.top]))
        }
        layout(width,y.last()){
            boxes.forEachIndexed{i,box->box.place(x[specs[i].left],y[specs[i].top])}
        }
    }
}
