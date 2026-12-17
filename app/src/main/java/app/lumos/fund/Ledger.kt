package app.lumos.fund

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.content.edit
import androidx.core.database.sqlite.transaction
import org.json.JSONArray
import org.json.JSONObject

internal data class Marker(val title:String,val position:Int)
internal data class Training(val records:Map<String,Record>,val marker:Marker?,val last:Map<String,Int>,val exam:Exam?,val days:Map<Long,Int>)
internal data class Resume(val title:String,val slots:List<Spot>,val pos:Int,val attempts:Map<Int,String>,val paperId:String?)

internal fun importRecord(value:String):Record?=runCatching {
    val o=JSONObject(value)
    val item=Record(o.getInt("n"),o.getInt("ok"),o.getInt("miss"),o.getInt("run"),
        o.getBoolean("pending"),o.optString("answer",""),o.getBoolean("star"),o.getLong("time"))
    require(item.times>=0&&item.hits>=0&&item.wrong>=0&&item.hits+item.wrong==item.times)
    item
}.getOrNull()

/** Writable progress is independent of the signed, read-only study database. */
class Progress(context:Context):SQLiteOpenHelper(context,"training.db",null,2) {
    private val legacy=context.getSharedPreferences("progress_v1",Context.MODE_PRIVATE)
    init { setWriteAheadLoggingEnabled(true) }
    private val config=context.getSharedPreferences("preferences",Context.MODE_PRIVATE)
    fun course()=(if(config.contains("subject"))config else legacy).getInt("subject",1).takeIf { it in Course.names }?:1
    fun select(s:Int){config.edit{putInt("subject",s)}}
    fun page(s:Int)=config.getString("lastLesson$s",null)?:legacy.getString("lastLesson$s",null)
    fun page(s:Int,id:String){config.edit{putString("lastLesson$s",id)}}
    fun preference(key:String,default:Int=0)=config.getInt(key,default)
    fun preferenceSet(key:String,value:Int){config.edit{putInt(key,value)}}

    override fun onCreate(db:SQLiteDatabase){
        db.execSQL("CREATE TABLE answers (course INTEGER, id TEXT, n INTEGER, hits INTEGER, misses INTEGER, streak INTEGER, pending INTEGER, choice TEXT, star INTEGER, at INTEGER, PRIMARY KEY(course,id))")
        db.execSQL("CREATE TABLE sessions (course INTEGER PRIMARY KEY,title TEXT,position INTEGER)")
        db.execSQL("CREATE TABLE sets (course INTEGER PRIMARY KEY,slots TEXT)")
        db.execSQL("CREATE TABLE selections (course INTEGER, position INTEGER, choice TEXT, PRIMARY KEY(course,position))")
        db.execSQL("CREATE TABLE positions (course INTEGER, paper TEXT, n INTEGER, PRIMARY KEY(course,paper))")
        db.execSQL("CREATE TABLE daily (course INTEGER, day INTEGER, n INTEGER, PRIMARY KEY(course,day))")
        db.execSQL("CREATE TABLE last_exam (course INTEGER PRIMARY KEY, payload TEXT)")
        db.execSQL("CREATE TABLE imported (course INTEGER PRIMARY KEY)")
        addPaperHistory(db)
    }
    private fun addPaperHistory(db:SQLiteDatabase) {
        db.execSQL("CREATE TABLE paper_history (course INTEGER,paper TEXT,position INTEGER,choice TEXT,PRIMARY KEY(course,paper,position))")
    }
    override fun onUpgrade(db:SQLiteDatabase,old:Int,new:Int){
        check(old==1&&new==2)
        addPaperHistory(db)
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
        val days=buildMap {
            db.rawQuery("SELECT day,n FROM daily WHERE course=?",args).use{while(it.moveToNext())put(it.getLong(0),it.getInt(1))}
        }
        val exam=db.rawQuery("SELECT payload FROM last_exam WHERE course=?",args).use{
            if(it.moveToFirst())runCatching{Exam.parse(it.getString(0))}.getOrNull() else null
        }
        return Training(log,marker,last,exam,days)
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
        val history=(data.review.history+data.earlier.history).associate { it.spot.let{sp->sp.paper+":"+sp.number to sp} }
        val rows=items.map { key->
            history[key]?:run {
                val parts=key.split(':',limit=3)
                val pid=parts[0];val n=parts.getOrNull(1)?.toIntOrNull()?:return null
                val id=data.membership[pid]?.getOrNull(n-1)?:return null
                data.byId[id]?.copy(paper=pid,number=n,previous=parts.getOrNull(2).orEmpty())?:return null
            }
        }
        val picks=buildMap {
            db.rawQuery("SELECT position,choice FROM selections WHERE course=?",args).use{
                while(it.moveToNext())put(it.getInt(0),it.getString(1))
            }
        }
        val paperId=data.papers.firstOrNull{it.id==rows[0].paper&&it.title==title&&it.count==rows.size
            &&rows.withIndex().all{(i,q)->q.paper==it.id&&q.number==i+1}}?.id
        return Resume(title,rows,pos,restoreAttempts(picks,rows.size),paperId)
    }
    fun save(s:Int,item:Session,replace:Boolean=false,selection:Boolean=false,record:Record?=null,today:Int?=null,restart:Boolean=false){
        val spot=item.spot
        writableDatabase.transaction(exclusive=false) {
            if(restart&&item.paperId!=null)execSQL("DELETE FROM paper_history WHERE course=? AND paper=?",arrayOf<Any>(s,item.paperId))
            if(replace){
                val list=JSONArray()
                item.slots.forEach{list.put(it.paper+":"+it.number+if(it.previous.isNotBlank())":"+it.previous else "")}
                execSQL("INSERT OR REPLACE INTO sets VALUES (?,?)",arrayOf<Any>(s,list.toString()))
                execSQL("DELETE FROM selections WHERE course=?",arrayOf(s))
                item.attempts.forEach { (index,value)->selected(this,s,index,value) }
            }
            if(replace||!selection){
                execSQL("INSERT OR REPLACE INTO sessions VALUES (?,?,?)",arrayOf<Any>(s,item.title,item.pos))
                item.paperId?.let{position(this,s,it,spot.number)}
            }
            if(selection){
                selected(this,s,item.pos,item.attempts[item.pos])
                item.paperId?.let{savePaperChoice(this,s,it,item.pos,item.attempts[item.pos])}
            }
            if(record!=null)put(this,s,spot.qid,record)
            if(today!=null)storeDay(this,s,today)
        }
    }
    private fun storeDay(db:SQLiteDatabase,s:Int,count:Int) {
        db.execSQL("INSERT OR REPLACE INTO daily VALUES (?,?,?)",arrayOf<Any>(s,java.time.LocalDate.now().toEpochDay(),count))
    }
    fun favorite(s:Int,id:String,r:Record)=put(writableDatabase,s,id,r)
    fun finish(s:Int,exam:Exam,changed:Map<String,Record>,today:Int){
        writableDatabase.transaction(exclusive=false){
            changed.forEach{(id,r)->put(this,s,id,r)}
            storeDay(this,s,today)
            execSQL("INSERT OR REPLACE INTO last_exam VALUES (?,?)",arrayOf<Any>(s,exam.json()))
        }
    }
}
