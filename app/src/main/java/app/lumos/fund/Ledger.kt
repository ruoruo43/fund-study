package app.lumos.fund

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.content.edit
import androidx.core.database.sqlite.transaction
import org.json.JSONArray
import org.json.JSONObject

internal data class Marker(val title: String, val position: Int)
internal data class Training(
    val records: Map<String, Record>,
    val marker: Marker?,
    val last: Map<String, Int>,
    val daily: Resume? = null
)

internal fun importRecord(value:String):Record?=runCatching {
    val o=JSONObject(value)
    val item=Record(o.getInt("n"),o.getInt("ok"),o.getInt("miss"),o.getInt("run"),
        o.getBoolean("pending"),o.optString("answer",""),o.getBoolean("star"),o.getLong("time"))
    require(item.times>=0&&item.hits>=0&&item.wrong>=0&&item.hits+item.wrong==item.times)
    item
}.getOrNull()

/** Version 1 stored just paper:number. Later versions also append the original choice. */
internal fun restoreSpots(data: SubjectData, items: List<String>): List<Spot>? {
    val history = (data.review.history + data.earlier.history).associate {
        (it.spot.paper to it.spot.number) to it.spot
    }
    return items.map { key ->
        val parts = key.split(':', limit = 3)
        val paper = parts.first()
        val number = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 } ?: return null
        val original = history[paper to number] ?: run {
            val id = data.membership[paper]?.getOrNull(number - 1) ?: return null
            data.byId[id]?.copy(paper = paper, number = number) ?: return null
        }
        parts.getOrNull(2)?.let { original.copy(previous = it) } ?: original
    }
}

/** Writable progress is independent of the signed, read-only study database. */
class Progress(context: Context) : SQLiteOpenHelper(
    context, "training.db", null, 3,
    { throw UserError("本机练习记录无法读取。已保留原数据，请不要卸载或清除数据。") }
) {
    private val legacy=context.getSharedPreferences("progress_v1",Context.MODE_PRIVATE)
    init { setWriteAheadLoggingEnabled(true) }
    private val config=context.getSharedPreferences("preferences",Context.MODE_PRIVATE)
    fun course()=(if(config.contains("subject"))config else legacy).getInt("subject",1).takeIf { it in Course.names }?:1
    fun select(s:Int){config.edit{putInt("subject",s)}}
    fun page(s:Int)=config.getString("lastLesson$s",null)?:legacy.getString("lastLesson$s",null)
    fun page(s:Int,id:String){config.edit{putString("lastLesson$s",id)}}
    fun preference(key:String,default:Int=0)=config.getInt(key,default)
    fun preferenceSet(key:String,value:Int){config.edit{putInt(key,value)}}

    fun savedTopics(s:Int)=config.getStringSet("pinned$s",emptySet()).orEmpty().toSet()
    fun saveTopics(s:Int,ids:Set<String>){config.edit{putStringSet("pinned$s",ids)}}
    fun readingPosition(key:String)=config.getLong("reading-$key",0L)
    fun keepReadingPosition(key:String,index:Int,offset:Int){
        val pos=(index.toLong() shl 32) or (offset.toLong() and 0xffffffffL)
        if(readingPosition(key)!=pos)config.edit{putLong("reading-$key",pos)}
    }

    // A separate table leaves v3 answer, legacy rounds and resume rows readable by older builds.
    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        if (!db.isReadOnly) db.execSQL(
            "CREATE TABLE IF NOT EXISTS daily_practice (course INTEGER PRIMARY KEY, day INTEGER NOT NULL, payload TEXT NOT NULL)"
        )
    }
    override fun onCreate(db:SQLiteDatabase){
        db.execSQL("CREATE TABLE answers (course INTEGER, id TEXT, n INTEGER, hits INTEGER, misses INTEGER, streak INTEGER, pending INTEGER, choice TEXT, star INTEGER, at INTEGER, PRIMARY KEY(course,id))")
        db.execSQL("CREATE TABLE sessions (course INTEGER PRIMARY KEY,title TEXT,position INTEGER)")
        db.execSQL("CREATE TABLE sets (course INTEGER PRIMARY KEY,slots TEXT)")
        db.execSQL("CREATE TABLE selections (course INTEGER, position INTEGER, choice TEXT, PRIMARY KEY(course,position))")
        db.execSQL("CREATE TABLE positions (course INTEGER, paper TEXT, n INTEGER, PRIMARY KEY(course,paper))")
        // Keep the original v3 schema. Legacy planning and exam rows are left untouched.
        db.execSQL("CREATE TABLE daily (course INTEGER, day INTEGER, n INTEGER, PRIMARY KEY(course,day))")
        db.execSQL("CREATE TABLE last_exam (course INTEGER PRIMARY KEY, payload TEXT)")
        db.execSQL("CREATE TABLE imported (course INTEGER PRIMARY KEY)")
        addPaperHistory(db)
        addRounds(db)
    }
    private fun addRounds(db:SQLiteDatabase){
        db.execSQL("CREATE TABLE rounds(course INTEGER PRIMARY KEY,day INTEGER,ids TEXT,pos INTEGER,picks TEXT)")
    }
    private fun addPaperHistory(db:SQLiteDatabase) {
        db.execSQL("CREATE TABLE paper_history (course INTEGER,paper TEXT,position INTEGER,choice TEXT,PRIMARY KEY(course,paper,position))")
    }
    override fun onUpgrade(db:SQLiteDatabase,old:Int,new:Int){
        check(old in 1..2&&new==3)
        if(old==1)addPaperHistory(db)
        if(old<3)addRounds(db)
    }
    private fun put(db:SQLiteDatabase,s:Int,id:String,r:Record){
        db.execSQL("INSERT OR REPLACE INTO answers VALUES (?,?,?,?,?,?,?,?,?,?)",
            arrayOf<Any>(s,id,r.times,r.hits,r.wrong,r.streak,if(r.pending)1 else 0,r.recent,if(r.star)1 else 0,r.time))
    }
    private fun selected(db:SQLiteDatabase,s:Int,pos:Int,value:String?){
        if(value==null)db.execSQL("DELETE FROM selections WHERE course=? AND position=?",arrayOf<Any>(s,pos))
        else db.execSQL("INSERT OR REPLACE INTO selections VALUES (?,?,?)",arrayOf<Any>(s,pos,value))
    }
    private fun savePaperChoice(db:SQLiteDatabase,s:Int,paper:String,pos:Int,value:String?){
        if(value==null)db.execSQL("DELETE FROM paper_history WHERE course=? AND paper=? AND position=?",arrayOf<Any>(s,paper,pos))
        else db.execSQL("INSERT OR REPLACE INTO paper_history VALUES (?,?,?,?)",arrayOf<Any>(s,paper,pos,value))
    }
    fun paperChoices(s:Int,p:ExamPaper):Map<Int,String> {
        val picks=buildMap {
            readableDatabase.rawQuery("SELECT position,choice FROM paper_history WHERE course=? AND paper=?",
                arrayOf(s.toString(),p.id)).use{while(it.moveToNext())put(it.getInt(0),it.getString(1))}
        }
        return restoreAttempts(picks,p.count)
    }
    private fun position(db:SQLiteDatabase,s:Int,paper:String,n:Int){
        db.execSQL("INSERT OR REPLACE INTO positions VALUES (?,?,?)",arrayOf<Any>(s,paper,n))
    }
    private fun migrate(db:SQLiteDatabase,data:SubjectData){
        val s=data.course
        db.transaction {
            if(rawQuery("SELECT 1 FROM imported WHERE course=?",arrayOf(s.toString())).use{it.moveToFirst()})return@transaction
            val old=legacy.all
            old.forEach { (key,value)->
                if(key.startsWith("q$s:")&&value is String) {
                    val qid=key.substringAfter(':')
                    if(qid in data.byId)importRecord(value)?.let{put(db,s,qid,it)}
                } else if(key.startsWith("pos$s:")&&value is Int){
                    val paper=key.substringAfter(':')
                    if(value in 1..(data.membership[paper]?.size?:0))position(db,s,paper,value)
                }
            }
            val saved=(old["resume$s"] as? String)?.let{runCatching{JSONObject(it)}.getOrNull()}
            if(saved!=null){
                val list=saved.optJSONArray("slots")
                val idx=saved.optInt("position",0)-1
                val pid=saved.optString("paper")
                val no=saved.optInt("no")
                if(list!=null&&idx in 0 until list.length()&&list.optString(idx)=="$pid:$no"&&
                    data.membership[pid]?.getOrNull(no-1)==saved.optString("id")){
                    execSQL("INSERT INTO sessions VALUES (?,?,?)",arrayOf<Any>(s,saved.optString("name","继续练习"),idx))
                    execSQL("INSERT INTO sets VALUES (?,?)",arrayOf<Any>(s,list.toString()))
                    if(saved.optBoolean("shown")){
                        val choice=saved.optString("choice","")
                        selected(db,s,idx,choice)
                        if(data.papers.any{it.id==pid&&it.title==saved.optString("name")&&it.count==list.length()}){
                            savePaperChoice(db,s,pid,idx,choice)
                        }
                    }
                }
            }
            // The marker and all rows are committed together. Preserve original settings as a fallback.
            execSQL("INSERT INTO imported VALUES (?)",arrayOf(s))
        }
    }
    internal fun load(data:SubjectData):Training {
        val s=data.course
        val db=writableDatabase
        migrate(db,data)
        val args=arrayOf(s.toString())
        val log=buildMap {
            db.rawQuery("SELECT id,n,hits,misses,streak,pending,choice,star,at FROM answers WHERE course=?",args).use{c->
                while(c.moveToNext())put(c.getString(0),Record(c.getInt(1),c.getInt(2),c.getInt(3),c.getInt(4),
                    c.getInt(5)!=0,c.getString(6),c.getInt(7)!=0,c.getLong(8)))
            }
        }
        val marker=db.rawQuery("SELECT title,position FROM sessions WHERE course=?",args).use{
            if(it.moveToFirst())Marker(it.getString(0),it.getInt(1)+1) else null
        }
        val last=buildMap {
            db.rawQuery("SELECT paper,n FROM positions WHERE course=?",args).use{while(it.moveToNext())put(it.getString(0),it.getInt(1))}
        }
        val daily = db.rawQuery("SELECT day,payload FROM daily_practice WHERE course=?", args).use {
            if (it.moveToFirst()) DailyPractice.decode(it.getLong(0), it.getString(1), data) else null
        }
        return Training(log, marker, last, daily)
    }
    internal fun restore(data:SubjectData):Resume? {
        val args=arrayOf(data.course.toString())
        val db=readableDatabase
        val (title,pos,json)=db.rawQuery("SELECT title,position,slots FROM sessions JOIN sets USING(course) WHERE course=?",args).use{
            if(!it.moveToFirst())return null
            Triple(it.getString(0),it.getInt(1),it.getString(2))
        }
        val items=runCatching{JSONArray(json).strings()}.getOrNull()?:return null
        if(items.size !in 1..10000||pos !in items.indices)return null
        val rows = restoreSpots(data, items) ?: return null
        val picks=buildMap {
            db.rawQuery("SELECT position,choice FROM selections WHERE course=?",args).use{
                while(it.moveToNext())put(it.getInt(0),it.getString(1))
            }
        }
        val paperId=data.papers.firstOrNull{it.id==rows[0].paper&&it.title==title&&it.count==rows.size
            &&rows.withIndex().all{(i,q)->q.paper==it.id&&q.number==i+1}}?.id
        return Resume(title,rows,pos,restoreAttempts(picks,rows.size),paperId)
    }
    /** A single transaction owns both the visible answer and its lifetime counters. */
    internal fun save(course: Int, item: Session, action: SaveAction, record: Record?) {
        val plan = action.plan(item)
        val slots = if (plan.replace) JSONArray().apply {
            item.slots.forEach { put(it.paper + ":" + it.number + if (it.previous.isNotBlank()) ":" + it.previous else "") }
        }.toString() else null
        val dailyPayload = if (plan.daily) DailyPractice.encode(item.resumeData()) else null
        if (!plan.persistent && record == null) return
        writableDatabase.transaction(exclusive = false) {
            if (dailyPayload != null) {
                execSQL("INSERT OR REPLACE INTO daily_practice(course, day, payload) VALUES (?,?,?)",
                    arrayOf<Any>(course, checkNotNull(item.day), dailyPayload))
            }
            if (plan.resetPaper) {
                execSQL("DELETE FROM paper_history WHERE course=? AND paper=?",
                    arrayOf<Any>(course, checkNotNull(item.paperId)))
            }
            if (slots != null) {
                execSQL("INSERT OR REPLACE INTO sets VALUES (?,?)", arrayOf<Any>(course, slots))
                execSQL("DELETE FROM selections WHERE course=?", arrayOf(course))
                item.attempts.forEach { (index, value) -> selected(this, course, index, value) }
            }
            if (plan.position) {
                execSQL("INSERT OR REPLACE INTO sessions VALUES (?,?,?)", arrayOf<Any>(course, item.title, item.pos))
                item.paperId?.let { position(this, course, it, item.spot.number) }
            }
            if (plan.choice) {
                val value = item.attempts[item.pos]
                selected(this, course, item.pos, value)
                item.paperId?.let { savePaperChoice(this, course, it, item.pos, value) }
            }
            if (record != null) put(this, course, item.spot.qid, record)
        }
    }
    fun favorite(s:Int,id:String,r:Record)=put(writableDatabase,s,id,r)
}
