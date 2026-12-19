package app.lumos.fund

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import kotlin.math.roundToInt
import org.json.JSONArray

fun decodePart(file: File, part: PagePart): Bitmap {
    val source=BitmapFactory.decodeFile(file.path)?:throw UserError("配图不可用")
    if(part.begin==0f&&part.end==1f)return source
    val top=(part.begin*source.height).roundToInt().coerceIn(0,source.height-1)
    val end=(part.end*source.height).roundToInt().coerceIn(top+1,source.height)
    val result=Bitmap.createBitmap(source,0,top,source.width,end-top)
    if(result!==source)source.recycle()
    return result
}

/** Facade over the read-only library. Heavy work runs on a background dispatcher. */
class Library(context: Context) {
    private val files = LibraryFiles(context)
    private val reader = SubjectReader(context, files)
    internal val search = LibrarySearch(files)
    val bundled get() = files.bundled
    fun start(progress: (Int) -> Unit) = files.start(progress)

    private val subjects=HashMap<Int,SubjectData>(2)
    private val cards=LruCache<String,Question>(48)
    private val lessons=LruCache<String,Lesson>(14)
    private val inkPages=LruCache<String,InkPage>(3)
    @Synchronized fun subject(course: Int): SubjectData = subjects.getOrPut(course) { reader.load(course) }

    fun paper(data:SubjectData,id:String):List<Spot> =
        data.membership.getValue(id).mapIndexed { i,qid ->
            data.byId.getValue(qid).copy(paper=id,number=i+1)
        }
    // Respect memory pressure. Eviction never recycles bitmaps still displayed by Compose.
    private val pictures=object:LruCache<PagePart,Bitmap>(12*1024*1024) {
        override fun sizeOf(key:PagePart,value:Bitmap)=value.allocationByteCount
    }
    fun picture(part:PagePart)=(pictures.get(part)?:decodePart(safeData(files.root, part.file), part).also{
        if(it.allocationByteCount<=8*1024*1024)pictures.put(part,it)
    }).asImageBitmap()
    fun trim(){
        pictures.evictAll()
        cards.evictAll()
        lessons.evictAll();inkPages.evictAll()
        search.trim()
    }
    fun peek(spot:Spot)=cards.get(spot.paper+":"+spot.number)?.takeIf{it.qid==spot.qid}
    fun question(spot:Spot):Question {
        val id=spot.paper+":"+spot.number
        cards.get(id)?.let {check(it.qid==spot.qid);return it}
        return loadQuestion(spot).also{cards.put(id,it)}
    }
    private fun loadQuestion(spot: Spot) = files.query("""SELECT id,title,stem,options,answer,explanation,topic,images FROM practice WHERE paper=? AND number=?""",
        spot.paper,spot.number.toString()) {
        check(spot.qid==it.getString(0))
        val images=JSONArray(it.getString(7))
        fun parts(type:String)=buildList {
            for (i in 0 until images.length()) {
                val pair=images.getJSONArray(i)
                if(pair.getString(0)==type) add(PagePart(pair.getString(1)))
            }
        }
        Question(spot.qid, spot.paper,spot.number,it.getString(1),it.getString(2),
            JSONArray(it.getString(3)).strings(), it.getString(4),it.getString(5),it.getString(6),parts("stem"),parts("note"))
    }.single()

    @Synchronized private fun pageInk(file:String,bounds:JSONArray):InkPage? {
        inkPages.get(file)?.let{return it}
        return try{
            val bitmap=BitmapFactory.decodeFile(safeData(files.root, file).absolutePath)?:return null
            try{
                InkPage.create(bitmap.width,bitmap.height,DoubleArray(4){bounds.getDouble(it)}){y,row->
                    bitmap.getPixels(row,0,bitmap.width,0,y,bitmap.width,1)
                }.also{inkPages.put(file,it)}
            }finally{bitmap.recycle()}
        }catch(_:Exception){null}
    }
    fun lesson(topic:Topic):Lesson = lessons.get(topic.id)?:loadLesson(topic).also{lessons.put(topic.id,it)}
    private fun loadLesson(topic: Topic): Lesson {
        val (content,refs)=files.query("SELECT content,refs FROM topics WHERE id=?",topic.id) {
            it.getString(0) to JSONArray(it.getString(1))
        }.single()
        val byPage=(0 until refs.length()).map { refs.getJSONArray(it) }.groupBy { it.getString(0) }
        val entries=mutableListOf<PrintedBlock>()
        byPage.forEach { (page, indices) ->
            files.query("SELECT file,box,blocks FROM pages WHERE id=?",page){ c ->
                val blocks = JSONArray(c.getString(2))
                val pageInk = pageInk(c.getString(0), JSONArray(c.getString(1)))
                indices.forEach { ref ->
                    entries.add(printBlock(blocks.getJSONObject(ref.getInt(1)), pageInk))
                }
            }.single()
        }
        return Lesson(topic,content,applyInk(content,entries).flatMap{it.reflow()})
    }
    fun close() = files.close()
}
