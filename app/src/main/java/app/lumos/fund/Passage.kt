package app.lumos.fund

import org.json.JSONArray
import org.json.JSONObject

data class Passage(val text:String,val grid:StudyGrid?=null,val ink:InkStyle=InkStyle())
data class GridCell(val left:Int,val top:Int,val right:Int,val bottom:Int,val value:String,val ink:InkStyle=InkStyle())
data class StudyGrid(val columns:List<Float>,val rows:Int,val cells:List<GridCell>)

private data class Region(val l:Double,val t:Double,val r:Double,val b:Double,val value:String)
private class Boundaries(coordinates:List<Double>,tolerance:Double) {
    val anchors=mutableListOf<Double>()
    private val index=hashMapOf<Double,Int>()
    init {
        for(v in coordinates.distinct().sorted()){
            require(v.isFinite())
            if(anchors.isEmpty()||v-anchors.last()>tolerance)anchors.add(v)
            index[v]=anchors.lastIndex
        }
    }
    operator fun get(d:Double)=index.getValue(d)
}

/** Render only tables whose cell text and geometry agree with the extracted passage.
 * Empty coordinates stay blank to avoid guessing a missing cell or its meaning. */
internal fun readGrid(text:String,raw:JSONArray):StudyGrid?=runCatching {
    require(raw.length() in 2..96)
    val rects=List(raw.length()){
        val c=raw.getJSONArray(it)
        Region(c.getDouble(0),c.getDouble(1),c.getDouble(2),c.getDouble(3),c.getString(4))
    }
    fun flatten(s:String)=s.filterNot{it.isWhitespace()||it=='｜'}
    require(flatten(text)==flatten(rects.joinToString(""){it.value}))
    val x=Boundaries(rects.flatMap{listOf(it.l,it.r)},12.0)
    val y=Boundaries(rects.flatMap{listOf(it.t,it.b)},6.0)
    val n=x.anchors.lastIndex
    val m=y.anchors.lastIndex
    require(n in 1..14 && m in 1..96)
    val used=BooleanArray(n*m)
    val cells=rects.map{r->
        val entry=GridCell(x[r.l],y[r.t],x[r.r],y[r.b],r.value)
        require(entry.left<entry.right&&entry.top<entry.bottom&&entry.value.isNotBlank())
        for(row in entry.top until entry.bottom)for(col in entry.left until entry.right){
            require(!used[n*row+col])
            used[n*row+col]=true
        }
        entry
    }
    val width=x.anchors.last()-x.anchors.first()
    val weights=x.anchors.zipWithNext{a,b->((b-a)/width).toFloat()}
    StudyGrid(weights,m,cells)
}.getOrNull()

/** Keep the verbatim text for search, AI context, copy and recovery. */
internal fun sectionText(text:String,tables:List<JSONObject>):List<Passage>{
    val output=mutableListOf<Passage>()
    var cursor=0
    for(table in tables){
        val body=table.optString("text")
        if(body.isBlank())continue
        val index=text.indexOf(body,cursor)
        if(index<0)continue
        val grid=table.optJSONArray("cells")?.let{readGrid(body,it)}?:continue
        if(index>cursor)output.add(Passage(text.substring(cursor,index)))
        output.add(Passage(body,grid))
        cursor=index+body.length
    }
    if(cursor<text.length||output.isEmpty())output.add(Passage(text.substring(cursor)))
    return output
}

/** A two-row comparison with one short heading per column reads better in portrait
 * when each heading is kept next to its own value. Never infer missing headers. */
internal fun StudyGrid.portrait():StudyGrid {
    if(rows!=2||columns.size<3)return this
    val caption=cells.singleOrNull{it.left==0&&it.right==1&&it.top==0&&it.bottom==2}
    val skip=if(caption==null)0 else 1
    val next=mutableListOf<GridCell>()
    if(caption!=null)next.add(caption.copy(left=0,top=0,right=2,bottom=1))
    for(c in skip until columns.size){
        val heading=cells.singleOrNull{it.left==c&&it.right==c+1&&it.top==0&&it.bottom==1}?:return this
        if(heading.value.length>18)return this
        val body=cells.singleOrNull{it.left==c&&it.right==c+1&&it.top==1&&it.bottom==2}?:return this
        val y=c
        next.add(heading.copy(left=0,top=y,right=1,bottom=y+1))
        next.add(body.copy(left=1,top=y,right=2,bottom=y+1))
    }
    if(next.size!=cells.size)return this
    return StudyGrid(listOf(.30f,.70f),columns.size,next)
}

/** Positions refer only to a single page in the local signed library. */
internal data class PrintedBlock(val raw:JSONObject,val style:InkStyle,val cells:List<InkStyle>)
internal fun printBlock(raw:JSONObject,page:InkPage?):PrintedBlock{
    val cells=raw.optJSONArray("cells")
    val parts=if(cells!=null&&cells.length()>1)List(cells.length()){i->
        val item=cells.getJSONArray(i)
        page?.style(item.getString(4),item,true)?:InkStyle()
    }else emptyList()
    val tone=if(parts.isEmpty())page?.style(raw.getString("text"),raw.getJSONArray("box")) else null
    return PrintedBlock(raw,tone?:InkStyle(),parts)
}

internal fun applyInk(original:String,source:List<PrintedBlock>):List<Passage>{
    var cursor=0
    var start=0
    val ranges=mutableListOf<InkSpan>()
    val sections=mutableListOf<Passage>()
    fun flush(end:Int){
        if(end>start)sections+=Passage(original.substring(start,end),ink=InkStyle(ranges.toList()))
        ranges.clear()
    }
    for(block in source){
        val text=block.raw.optString("text")
        if(text.isBlank())continue
        val index=original.indexOf(text,cursor)
        if(index<0)continue
        val grid=block.raw.optJSONArray("cells")?.let{readGrid(text,it)}
        if(grid!=null){
            flush(index)
            val decorated=grid.copy(cells=grid.cells.mapIndexed{i,c->c.copy(ink=block.cells.getOrNull(i)?:InkStyle())})
            sections+=Passage(text,decorated)
            start=index+text.length
        }else{
            val shift=index-start
            block.style.ranges.forEach{r->ranges+=r.copy(from=r.from+shift,until=r.until+shift)}
        }
        cursor=index+text.length
    }
    flush(original.length)
    return sections.ifEmpty{listOf(Passage(original))}
}

private val lead=Regex("^(?:【|〔|[一二三四五六七八九十]+[、.]|第.{1,6}[章节]|[（(][一二三四五六七八九十0-9]+[)）]|[0-9]{1,2}[、．.]([^0-9]|$)|[A-D][.、\\s0-9]|答[：:]|例[：:]|案例|解析|记忆|提示|备注|公式|注意|总结|[①-⑳])")
internal fun Passage.reflow():List<Passage>{
    if(grid!=null||text.isBlank())return listOf(this)
    val initial=mutableListOf<Passage>()
    var offset=0
    var previous=""
    var buffer=StringBuilder()
    var marks=mutableListOf<InkSpan>()
    fun end(){
        if(buffer.isNotEmpty())initial+=Passage(buffer.toString(),ink=InkStyle(marks))
        buffer=StringBuilder();marks=mutableListOf()
    }
    for(raw in text.split('\n')){
        val clean=raw.trim()
        if(clean.isNotBlank()){
            val lo=offset+raw.indexOf(clean)
            val hi=lo+clean.length
            val header=clean.indexOfAny(charArrayOf('：',':')) in 1..11
            val before=previous.lastOrNull()
            val breakHere=previous.isNotEmpty()&&(
                lead.containsMatchIn(clean)||previous.startsWith("【")&&previous.length<26||
                (header&&previous.length<25)||before in listOf('。','！','？','：','；','”')||
                (previous.length<14&&before !in listOf('，','、','（','('))||
                (buffer.length>=195&&before in listOf('，','、')))
            if(breakHere)end()
            if(!breakHere&&buffer.isNotEmpty()&&previous.lastOrNull()?.let{it.code<128&&it.isLetter()}==true&&
                clean.first().code<128&&clean.first().isLetter())buffer.append(' ')
            val shift=buffer.length-lo
            for(mark in ink.ranges)if(mark.from<hi&&mark.until>lo){
                marks+=mark.copy(from=maxOf(lo,mark.from)+shift,until=minOf(hi,mark.until)+shift)
            }
            buffer.append(clean)
            previous=clean
        }
        offset+=raw.length+1
    }
    end()
    return initial
}
