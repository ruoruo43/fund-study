package app.lumos.fund

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import android.util.LruCache
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.Locale
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.DigestInputStream
import java.util.zip.ZipInputStream

internal fun ByteArray.hex():String {
    val digits="0123456789abcdef"
    return buildString(size*2) {
        for(byte in this@hex){
            val value=byte.toInt() and 255
            append(digits[value ushr 4])
            append(digits[value and 15])
        }
    }
}
internal fun digest(data: ByteArray) = MessageDigest.getInstance("SHA-256").digest(data).hex()

internal fun copyChecked(input: InputStream, output: OutputStream, max: Long,
                         progress: (Long) -> Unit = {}): Pair<Long,String> {
    var count = 0L
    val hash = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    while (true) {
        if (Thread.currentThread().isInterrupted) throw InterruptedException()
        val n = input.read(buffer)
        if (n < 0) break
        count += n
        require(count <= max) { "文件超过预期大小" }
        hash.update(buffer,0,n)
        output.write(buffer,0,n)
        progress(count)
    }
    return count to hash.digest().hex()
}

internal fun libraryPath(name: String): String? {
    val root = "基金从业学习库/"
    if (!name.startsWith(root)) return null
    val path = name.removePrefix(root)
    return path.takeIf { it == "fund.sqlite" || it.matches(Regex("body/[13][1-6]-[0-9]{3}\\.webp|figures/[0-9a-f]{24}\\.png")) }
}

internal fun safeData(root: File, path: String): File {
    require(path == libraryPath("基金从业学习库/$path"))
    return File(root, path).canonicalFile.also {
        require(it.path.startsWith(root.canonicalPath + File.separator))
    }
}

internal const val EXPECTED_LIBRARY_FILES=924
private const val MAX_FILE=32L*1024*1024
private const val MAX_LIBRARY=192L*1024*1024

// The input comes only from the signed APK. Do not open SQLite before verifying all bytes.
internal fun unpackLibrary(source: InputStream, expectedHash: String, stage: File, progress: (Int)->Unit) {
    require(expectedHash.matches(Regex("[0-9a-f]{64}")))
    val sha=MessageDigest.getInstance("SHA-256")
    val paths=hashSetOf<String>()
    var total=0L
    var last=-1
    val stream=DigestInputStream(source,sha)
    ZipInputStream(stream).use { zip ->
        while(true){
            val entry=zip.nextEntry?:break
            val name=entry.name
            val path=libraryPath("基金从业学习库/"+name)
            require(path!=null && path==name && !entry.isDirectory && paths.add(name))
            require(paths.size<=EXPECTED_LIBRARY_FILES)
            val f=safeData(stage,path)
            f.parentFile!!.mkdirs()
            val (size,_)=f.outputStream().use { copyChecked(zip,it,minOf(MAX_FILE,MAX_LIBRARY-total)) }
            check(size>0 && size==entry.size)
            total+=size
            val pct=2+paths.size*95/EXPECTED_LIBRARY_FILES
            if(pct!=last){progress(pct);last=pct}
        }
        // ZipInputStream stops at the central directory. Hash the rest, including the end record.
        val tail=ByteArray(8192)
        while(stream.read(tail)!=-1) Unit
    }
    require(paths.size==EXPECTED_LIBRARY_FILES && "fund.sqlite" in paths)
    check(sha.digest().hex()==expectedHash)
}

/** Call only after an existing library could not be opened. Empty and damaged installs need
 * different guidance. Neither the atlas nor its progress is a substitute for missing user files. */
internal fun needsLibraryInstall(hasFiles: Boolean, bundled: Boolean): Boolean {
    if (hasFiles && !bundled) {
        throw UserError("检测到本机学习库，但未能完整读取。请不要卸载或清除数据。请检查存储空间，或用自己的同签名资料版修复。")
    }
    return bundled
}

class Library(private val context: Context) {
    private val root = File(context.noBackupFilesDir, "library-v1")
    private var db: SQLiteDatabase? = null
    val ready get() = db != null
    fun image(part: PagePart) = safeData(root, part.file)

    private fun openFile(folder: File) = SQLiteDatabase.openDatabase(
        File(folder, "fund.sqlite").absolutePath, null,
        SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
    )

    private fun checkDb(source: SQLiteDatabase) {
        val sql = "SELECT (SELECT count(*) FROM questions), (SELECT count(*) FROM topics), (SELECT count(*) FROM entries)"
        source.rawQuery(sql,null).use {
            check(it.moveToFirst() && it.getInt(0)==5251 && it.getInt(1)==784 && it.getInt(2)>0) {
                "资料版本不一致"
            }
        }
    }
    private fun intact(folder:File):Boolean =
        File(folder,"fund.sqlite").isFile &&
            File(folder,"body").list()?.size==420 &&
            File(folder,"figures").list()?.size==503

    private fun openExisting():Boolean {
        if(!intact(root))return false
        val c=openFile(root)
        try { checkDb(c) } catch (e:Exception){c.close();throw e}
        db=c
        return true
    }

    val bundled get() = BuildConfig.LIBRARY_SHA256.isNotEmpty()

    fun start(progress:(Int)->Unit):Boolean {
        if(ready)return true
        val base=context.noBackupFilesDir
        val old=File(base,"old-v1")
        val stage=File(base,"staging-v1")
        if(!root.exists() && old.exists())check(old.renameTo(root))
        if(stage.exists())check(stage.deleteRecursively())
        val valid = try { openExisting() } catch (_: Exception) { false }
        if (valid) {
            if(old.exists())old.deleteRecursively()
            return true
        }
        if (!needsLibraryInstall(root.exists(), bundled)) return false
        progress(1)
        val storage=context.getSystemService(android.os.storage.StorageManager::class.java)
        if(storage.getAllocatableBytes(storage.getUuidForPath(base))<192L*1024*1024)
            throw UserError("手机空间不足，请至少腾出 192 MiB 后重试。")
        check(stage.mkdirs())
        try {
            context.assets.open("study.bundle",android.content.res.AssetManager.ACCESS_STREAMING).use {
                unpackLibrary(it, BuildConfig.LIBRARY_SHA256, stage, progress)
            }
            openFile(stage).use { checkDb(it) }
            check(intact(stage))
            progress(98)
            if(old.exists())check(old.deleteRecursively())
            if(root.exists())check(root.renameTo(old))
            try {
                check(stage.renameTo(root))
                check(openExisting())
            } catch(e:Exception) {
                if(root.exists())root.renameTo(stage)
                if(old.exists())old.renameTo(root)
                throw e
            }
            if(old.exists())old.deleteRecursively()
            progress(100)
            return true
        } finally {
            if(stage.exists())stage.deleteRecursively()
        }
    }

    private fun <T> query(sql:String, vararg params: String, parse: (Cursor)->T): List<T> =
        checkNotNull(db).rawQuery(sql,params).use { c -> buildList { while (c.moveToNext()) add(parse(c)) } }

    private val subjects=HashMap<Int,SubjectData>(2)
    private val cards=LruCache<String,Question>(48)
    private val lessons=LruCache<String,Lesson>(14)
    private val inkPages=LruCache<String,InkPage>(3)
    private val indexes=HashMap<Int,StudyIndex>(2)
    private val chapters=HashMap<Int,StudyIndex>(2)
    @Synchronized fun subject(s:Int):SubjectData=subjects.getOrPut(s){loadSubject(s)}

    private fun catalog(s:Int,papers:List<ExamPaper>):Catalog{
        val source=File(root,"fund.sqlite")
        val stamp="2/${BuildConfig.VERSION_CODE}/$s/${source.length()}/${source.lastModified()}"
        val file=File(context.cacheDir,"course-$s.catalog")
        val cache=android.util.AtomicFile(file)
        if(file.length() in 20L..Catalog.maxBytes.toLong()){
            runCatching{Catalog.decode(cache.readFully(),stamp,papers)}.getOrNull()?.let{return it}
        }
        val id=s.toString()
        // One compact pass yields both ordered paper slots and the earliest source per question.
        val member=HashMap<String,MutableList<String>>(papers.size)
        val first=HashMap<String,Pair<String,Int>>(3200)
        val primary=HashMap<String,Long>(3200)
        val paperIds=papers.associateBy { it.id }
        checkNotNull(db).rawQuery("""SELECT paper,number,qid,rowid FROM entries
            WHERE paper IN (SELECT id FROM papers WHERE subject=?) ORDER BY paper,number""",arrayOf(id)).use { c->
            while(c.moveToNext()){
                val paper=paperIds.getValue(c.getString(0)).id
                val n=c.getInt(1)
                val qid=c.getString(2)
                val row=c.getLong(3)
                val slots=member.getOrPut(paper){ ArrayList(paperIds.getValue(paper).count) }
                check(slots.size+1==n)
                slots.add(qid)
                if(!paper.startsWith('w')&&row<(primary[qid]?:Long.MAX_VALUE)){
                    first[qid]=paper to n
                    primary[qid]=row
                }
            }
        }
        val keys=HashMap<String,String>(first.size)
        val flags=hashMapOf<String,String>()
        val inferred=hashSetOf<String>()
        val all=query("""SELECT id,substr(stem,1,125),topic,answer,kind,options FROM questions NOT INDEXED
            WHERE subject=?""",id){
            val qid=it.getString(0)
            keys[qid]=it.getString(3)
            val (p,n)=first.getValue(qid)
            val stem=it.getString(1)
            val problem=issueOf(it.getString(4),stem,repeatChoices(it.getString(5)))
            if(problem.isNotEmpty())flags[qid]=problem
            val hint=tagTitle(it.getString(2)).ifBlank{
                inferred.add(qid)
                inferredLabel(stem)
            }
            Spot(p,n,qid,stem.compact(),hint.compact(70))
        }
        val fresh=Catalog(all,member,keys,flags,inferred)
        runCatching{
            val bytes=fresh.encode(stamp)
            check(bytes.size<=Catalog.maxBytes)
            val dest=cache.startWrite()
            try{dest.write(bytes);cache.finishWrite(dest)}catch(e:Exception){cache.failWrite(dest);throw e}
        }
        return fresh
    }

    private fun loadSubject(s: Int): SubjectData {
        require(s in Course.names)
        val id=s.toString()
        val papers=query("SELECT id,title,category,received,listed FROM papers WHERE subject=? ORDER BY position",id) {
            ExamPaper(it.getString(0),it.getString(1),it.getString(2),it.getInt(3),if(it.isNull(4))null else it.getInt(4))
        }
        val books=query("SELECT id,title,topics FROM documents WHERE subject=? ORDER BY id",id) {
            Book(it.getString(0),it.getString(1),it.getInt(2))
        }
        val topics=query("SELECT id,title,doc,chapter,section,subsection,start,end FROM topics WHERE subject=? ORDER BY id",id) {
            val p=it.getInt(6);val end=it.getInt(7)
            Topic(it.getString(0),it.getString(1),it.getString(2),it.getString(3),it.getString(4),it.getString(5),if(p==end)"第 "+p+" 页" else "第 "+p+"–"+end+" 页")
        }
        val (all,member,keys,flags,inferred)=catalog(s,papers)
        val high=query("""SELECT paper,number,id,stem,title FROM practice
             WHERE subject=? AND category='高频错题' ORDER BY paper,number""",id) {
            Spot(it.getString(0),it.getInt(1),it.getString(2),it.getString(3).compact(),it.getString(4))
        }
        val highIds=high.mapTo(hashSetOf()){it.qid}
        fun review(before:Boolean):ReviewData {
            val category=if(before)"交卷前错题" else "我的错题"
            val list=query("""SELECT r.paper,r.number,r.qid,q.stem,r.previous,a.id,a.wrong,a.last,q.topic
               FROM review r JOIN personal a ON a.id=r.record JOIN questions q ON q.id=r.qid
               WHERE a.subject=? AND a.snapshot=? ORDER BY a.wrong DESC,a.last DESC,r.number""",id,if(before)"before" else "current") { c ->
                val qid=c.getString(2)
                WrongItem(Spot(c.getString(0),c.getInt(1),qid,c.getString(3).compact(),
                    c.getString(8).substringAfterLast(">").compact(35),c.getString(4)),c.getString(5),
                    c.getInt(6),c.getString(7).take(10),qid in highIds)
            }
            val chapters=query("SELECT name,sum(count) n FROM nodes WHERE subject=? AND source=? AND level=1 GROUP BY name ORDER BY n DESC", id,category) {
                it.getString(0) to it.getInt(1)
            }
            return ReviewData(list,high,chapters)
        }
        return SubjectData(s,papers,topics,books,review(false),review(true),all,member,papers.filter {it.category=="高频错题"}.sumOf {it.listed ?: 0},keys,flags,inferred)
    }
    fun paper(data:SubjectData,id:String):List<Spot> =
        data.membership.getValue(id).mapIndexed { i,qid ->
            data.byId.getValue(qid).copy(paper=id,number=i+1)
        }
    private fun index(s:Int,topic:Boolean):StudyIndex {
        val cache=if(topic)chapters else indexes
        return synchronized(cache){cache.getOrPut(s) {
            val sql=if(topic) "SELECT id,title,chapter,section,subsection,content FROM topics WHERE subject=?"
                else "SELECT id,stem,options,topic,explanation FROM questions NOT INDEXED WHERE subject=?"
            StudyIndex(query(sql,s.toString()){c->
                val body=buildString {
                    for(i in 1 until c.columnCount){ if(!c.isNull(i))append(c.getString(i)).append(' ') }
                }.lowercase(Locale.ROOT)
                c.getString(0) to body
            })
        }}
    }
    fun findTopics(s:Int,word:String):Set<String> = index(s,true).match(word)
    fun search(s:Int,word:String):Set<String> = index(s,false).match(word)
    internal suspend fun results(data:SubjectData,word:String):ResultSet {
        val qids=search(data.course,word)
        currentCoroutineContext().ensureActive()
        val tids=findTopics(data.course,word)
        return ResultSet(data.all.filter{it.qid in qids},data.topics.filter{it.id in tids})
    }
    fun warm(s:Int){ index(s,false); index(s,true) }
    private val nearby=LruCache<String,Connections>(2)
    private fun relatedPractice(data:SubjectData,title:String,details:String):List<Spot>{
        val key="q"+data.course
        val graph=nearby.get(key)?:Connections(data.eligible.map{Fragment(it.qid,it.hint,it.short)}).also{nearby.put(key,it)}
        return graph.near(title,details).mapNotNull(data.byId::get)
    }
    internal fun matchPractice(data:SubjectData,t:Lesson):List<Spot> =
        relatedPractice(data,t.topic.title,t.topic.section+" "+t.text)

    internal fun atlasMaterial(data:SubjectData,card:AtlasCard):AtlasMaterial =
        resolveAtlasMaterial(data,card){
            relatedPractice(data,card.goal.label,card.question+" "+card.explanation)
        }
    internal fun matchNotes(data:SubjectData,q:Question):List<Topic>{
        val key="t"+data.course
        val graph=nearby.get(key)?:Connections(query("SELECT id,title,section,substr(content,1,130) FROM topics WHERE subject=?",
            data.course.toString()){c->Fragment(c.getString(0),c.getString(1),c.getString(2)+" "+c.getString(3))}
        ).also{nearby.put(key,it)}
        val ids=graph.near(q.topic.substringAfterLast('>'),q.stem+" "+q.note,limit=5)
        return ids.mapNotNull(data.topicById::get)
    }
    // Respect memory pressure. Eviction never recycles bitmaps still displayed by Compose.
    private val pictures=object:LruCache<PagePart,Bitmap>(12*1024*1024) {
        override fun sizeOf(key:PagePart,value:Bitmap)=value.allocationByteCount
    }
    private val banners=LruCache<Int,Bitmap>(2)
    fun picture(part:PagePart)=(pictures.get(part)?:decodePart(image(part),part).also{
        if(it.allocationByteCount<=8*1024*1024)pictures.put(part,it)
    }).asImageBitmap()
    fun art(res:Int)=(banners.get(res)?:BitmapFactory.decodeResource(context.resources,res,
        BitmapFactory.Options().apply { inSampleSize=2;inScaled=false }).also{banners.put(res,it)}).asImageBitmap()
    fun trim(){
        banners.evictAll();pictures.evictAll();nearby.evictAll()
        cards.evictAll()
        lessons.evictAll();inkPages.evictAll()
        synchronized(indexes){indexes.clear()}
        synchronized(chapters){chapters.clear()}
    }
    fun peek(spot:Spot)=cards.get(spot.paper+":"+spot.number)?.takeIf{it.qid==spot.qid}
    fun question(spot:Spot):Question {
        val id=spot.paper+":"+spot.number
        cards.get(id)?.let {check(it.qid==spot.qid);return it}
        return loadQuestion(spot).also{cards.put(id,it)}
    }
    private fun loadQuestion(spot: Spot) = query("""SELECT id,title,stem,options,answer,explanation,topic,images FROM practice WHERE paper=? AND number=?""",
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

    fun sourceText(topic:Topic):String=lessons.get(topic.id)?.text?:
        query("SELECT content FROM topics WHERE id=?",topic.id){it.getString(0)}.single()

    @Synchronized private fun pageInk(file:String,bounds:JSONArray):InkPage? {
        inkPages.get(file)?.let{return it}
        return try{
            val bitmap=BitmapFactory.decodeFile(safeData(root,file).absolutePath)?:return null
            try{
                InkPage.create(bitmap.width,bitmap.height,DoubleArray(4){bounds.getDouble(it)}){y,row->
                    bitmap.getPixels(row,0,bitmap.width,0,y,bitmap.width,1)
                }.also{inkPages.put(file,it)}
            }finally{bitmap.recycle()}
        }catch(_:Exception){null}
    }
    fun lesson(topic:Topic):Lesson = lessons.get(topic.id)?:loadLesson(topic).also{lessons.put(topic.id,it)}
    private fun loadLesson(topic: Topic): Lesson {
        val (content,refs)=query("SELECT content,refs FROM topics WHERE id=?",topic.id) {
            it.getString(0) to JSONArray(it.getString(1))
        }.single()
        val byPage=(0 until refs.length()).map { refs.getJSONArray(it) }.groupBy { it.getString(0) }
        val entries=mutableListOf<PrintedBlock>()
        val images=byPage.map { (page,indices) ->
            query("SELECT file,box,blocks FROM pages WHERE id=?",page){ c ->
                val bounds=JSONArray(c.getString(1))
                val top=bounds.getDouble(1)
                val height=bounds.getDouble(3)-top
                val blocks=JSONArray(c.getString(2))
                val pageInk=pageInk(c.getString(0),bounds)
                val boxes=indices.map { ref->
                    val block=blocks.getJSONObject(ref.getInt(1))
                    entries.add(printBlock(block,pageInk))
                    block.getJSONArray("box")
                }
                val y1=(boxes.minOf { it.getDouble(1) }-top-3)/height
                val y2=(boxes.maxOf { it.getDouble(3) }-top+3)/height
                PagePart(c.getString(0),y1.toFloat().coerceIn(0f,1f),y2.toFloat().coerceIn(0f,1f))
            }.single()
        }
        return Lesson(topic,content,images,applyInk(content,entries).flatMap{it.reflow()})
    }
    fun close() { db?.close() }
}
