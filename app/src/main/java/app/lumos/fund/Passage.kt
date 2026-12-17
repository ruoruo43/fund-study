package app.lumos.fund

import org.json.JSONArray
import org.json.JSONObject

data class Passage(val text:String,val grid:StudyGrid?=null)
data class GridCell(val left:Int,val top:Int,val right:Int,val bottom:Int,val value:String)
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
    if(caption!=null)next.add(GridCell(0,0,2,1,caption.value))
    for(c in skip until columns.size){
        val heading=cells.singleOrNull{it.left==c&&it.right==c+1&&it.top==0&&it.bottom==1}?:return this
        if(heading.value.length>18)return this
        val body=cells.singleOrNull{it.left==c&&it.right==c+1&&it.top==1&&it.bottom==2}?:return this
        val y=c
        next.add(GridCell(0,y,1,y+1,heading.value))
        next.add(GridCell(1,y,2,y+1,body.value))
    }
    if(next.size!=cells.size)return this
    return StudyGrid(listOf(.30f,.70f),columns.size,next)
}
