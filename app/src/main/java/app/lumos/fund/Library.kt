package app.lumos.fund

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.DigestInputStream
import java.util.zip.ZipInputStream

internal fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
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
        if(runCatching {openExisting()}.getOrDefault(false)) {
            if(old.exists())old.deleteRecursively()
            return true
        }
        if(!bundled)return false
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

    fun subject(s: Int): SubjectData {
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
        val member=query("SELECT e.paper,e.qid FROM entries e JOIN papers p ON p.id=e.paper WHERE p.subject=? ORDER BY e.paper,e.number",id) {
            it.getString(0) to it.getString(1)
        }.groupBy({it.first},{it.second})
        val all=query("""SELECT q.id,substr(q.stem,1,120),e.paper,e.number,q.topic FROM questions q
            JOIN entries e ON e.rowid=(SELECT min(f.rowid) FROM entries f WHERE f.qid=q.id AND f.paper NOT LIKE 'w%')
            WHERE q.subject=? ORDER BY q.id""",id) {
            Spot(it.getString(2),it.getInt(3),it.getString(0),it.getString(1).compact(),it.getString(4).substringAfterLast(">").compact(40))
        }
        val high=query("""SELECT paper,number,id,stem,title FROM practice
             WHERE subject=? AND category='高频错题' ORDER BY paper,number""",id) {
            Spot(it.getString(0),it.getInt(1),it.getString(2),it.getString(3).compact(),it.getString(4))
        }
        fun review(before:Boolean):ReviewData {
            val category=if(before)"交卷前错题" else "我的错题"
            val list=query("""SELECT r.paper,r.number,r.qid,q.stem,r.previous,a.id,a.wrong,a.last,q.topic
               FROM review r JOIN personal a ON a.id=r.record JOIN questions q ON q.id=r.qid
               WHERE a.subject=? AND a.snapshot=? ORDER BY a.wrong DESC,a.last DESC,r.number""",id,if(before)"before" else "current") { c ->
                val qid=c.getString(2)
                WrongItem(Spot(c.getString(0),c.getInt(1),qid,c.getString(3).compact(),
                    c.getString(8).substringAfterLast(">").compact(35),c.getString(4)),c.getString(5),
                    c.getInt(6),c.getString(7).take(10),high.any{it.qid==qid})
            }
            val chapters=query("SELECT name,sum(count) n FROM nodes WHERE subject=? AND source=? AND level=1 GROUP BY name ORDER BY n DESC", id,category) {
                it.getString(0) to it.getInt(1)
            }
            return ReviewData(list,high,chapters)
        }
        return SubjectData(s,papers,topics,books,review(false),review(true),all,member,papers.filter {it.category=="高频错题"}.sumOf {it.listed ?: 0})
    }
    fun paper(id: String) = query("""SELECT number,id,substr(stem,1,125),topic FROM practice WHERE paper=? ORDER BY number""",id) {
        Spot(id,it.getInt(0),it.getString(1),it.getString(2).compact(),it.getString(3).substringAfterLast(">").compact(42))
    }
    fun findTopics(s:Int,word:String):Set<String> = query(
        "SELECT id FROM topics WHERE subject=? AND (instr(lower(title||chapter||section||content),lower(?))>0)",s.toString(),word
    ){it.getString(0)}.toSet()
    fun search(s:Int,word:String):Set<String> = query(
        "SELECT id FROM questions WHERE subject=? AND instr(lower(stem||options||topic||explanation),lower(?))>0",s.toString(),word
    ){it.getString(0)}.toSet()
    fun question(spot: Spot) = query("""SELECT id,title,stem,options,answer,explanation,topic,images FROM practice WHERE paper=? AND number=?""",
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

    fun lesson(topic: Topic): Lesson {
        val (content,refs)=query("SELECT content,refs FROM topics WHERE id=?",topic.id) {
            it.getString(0) to JSONArray(it.getString(1))
        }.single()
        val byPage=(0 until refs.length()).map { refs.getJSONArray(it) }.groupBy { it.getString(0) }
        return Lesson(topic,content,byPage.map { (page,indices) ->
            query("SELECT file,box,blocks FROM pages WHERE id=?",page){ c ->
                val bounds=JSONArray(c.getString(1))
                val top=bounds.getDouble(1)
                val height=bounds.getDouble(3)-top
                val blocks=JSONArray(c.getString(2))
                val boxes=indices.map { blocks.getJSONObject(it.getInt(1)).getJSONArray("box") }
                val y1=(boxes.minOf { it.getDouble(1) }-top-3)/height
                val y2=(boxes.maxOf { it.getDouble(3) }-top+3)/height
                PagePart(c.getString(0),y1.toFloat().coerceIn(0f,1f),y2.toFloat().coerceIn(0f,1f))
            }.single()
        })
    }
    fun close() = db?.close()
}
