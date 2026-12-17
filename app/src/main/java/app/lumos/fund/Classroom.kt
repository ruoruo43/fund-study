package app.lumos.fund

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.compose.runtime.*
import androidx.core.database.sqlite.transaction
import kotlinx.coroutines.*

internal data class CourseTrail(
    val cursor:Map<String,String> = emptyMap(),
    val finished:Set<String> = emptySet(),
    val saved:Set<String> = emptySet(),
    val revisit:Set<String> = emptySet(),
    val last:String?=null
)
internal data class GuideData(val text:String,val card:TeachingCard?,val practice:List<Spot>,val sources:List<Lesson>)

/** Generated lessons and completion markers stay separate from real exam statistics.
 * Neither free-form student replies nor API secrets are written to this database. */
private class GuideStore(ctx:Context):SQLiteOpenHelper(ctx,"guidance.db",null,1){
    override fun onCreate(db:SQLiteDatabase){
        db.execSQL("CREATE TABLE lesson(id TEXT PRIMARY KEY,course INTEGER,card TEXT,done INTEGER DEFAULT 0,again INTEGER DEFAULT 0)")
        db.execSQL("CREATE TABLE place(chapter TEXT PRIMARY KEY,course INTEGER,unit TEXT)")
    }
    override fun onUpgrade(db:SQLiteDatabase,old:Int,new:Int){error("No upgrade from this schema")}
    fun load(course:Int):CourseTrail{
        val saved=mutableSetOf<String>()
        val done=mutableSetOf<String>()
        val revisit=mutableSetOf<String>()
        val markers=linkedMapOf<String,String>()
        val params=arrayOf(course.toString())
        val db=readableDatabase
        db.rawQuery("SELECT id, card IS NOT NULL, done, again FROM lesson WHERE course=?",params).use{c->
            while(c.moveToNext()){
                val id=c.getString(0)
                if(c.getInt(1)!=0)saved+=id
                if(c.getInt(2)!=0)done+=id
                if(c.getInt(3)!=0)revisit+=id
            }
        }
        db.rawQuery("SELECT chapter,unit FROM place WHERE course=? ORDER BY rowid DESC",params).use{c->
            while(c.moveToNext())markers[c.getString(0)]=c.getString(1)
        }
        return CourseTrail(markers,done,saved,revisit,markers.keys.firstOrNull())
    }
    fun card(unit:LessonUnit):TeachingCard?{
        val raw=readableDatabase.rawQuery("SELECT card FROM lesson WHERE id=?",arrayOf(unit.id)).use{
            if(it.moveToFirst()&&!it.isNull(0))it.getString(0)else null
        }?:return null
        return runCatching{GuidedProtocol.parse(raw,unit.title)}.getOrNull()
    }
    fun visit(chapter:Chapter,unit:LessonUnit){
        writableDatabase.execSQL("INSERT OR REPLACE INTO place(chapter,course,unit) VALUES(?,?,?)",
            arrayOf<Any>(chapter.id,chapter.course,unit.id))
    }
    fun save(c:Chapter,u:LessonUnit,card:TeachingCard){
        val db=writableDatabase
        db.transaction{
            db.execSQL("INSERT OR IGNORE INTO lesson(id,course) VALUES(?,?)",arrayOf<Any>(u.id,c.course))
            db.execSQL("UPDATE lesson SET card=? WHERE id=?",arrayOf(if(card.example.isBlank())card.explanation else card.asJson(),u.id))
        }
    }
    fun mark(c:Chapter,u:LessonUnit,again:Boolean){
        val db=writableDatabase
        db.transaction{
            db.execSQL("INSERT OR IGNORE INTO lesson(id,course) VALUES(?,?)",arrayOf<Any>(u.id,c.course))
            db.execSQL("UPDATE lesson SET done=1,again=? WHERE id=?",arrayOf<Any>(if(again)1 else 0,u.id))
        }
    }
    fun forget(id:String){writableDatabase.execSQL("UPDATE lesson SET card=NULL WHERE id=?",arrayOf(id))}
}

internal class Classroom(
    ctx:Context,
    private val library:Library,
    private val vault:Vault,
    private val scope:CoroutineScope,
    private val notice:(String)->Unit
){
    private val store=GuideStore(ctx)
    var path by mutableStateOf<List<Chapter>>(emptyList());private set
    var trail by mutableStateOf(CourseTrail());private set
    var chapter by mutableStateOf<Chapter?>(null);private set
    var step by mutableIntStateOf(0);private set
    val current get()=chapter?.units?.getOrNull(step)
    var page by mutableStateOf<GuideData?>(null);private set
    var reading by mutableStateOf(false);private set
    var sending by mutableStateOf(false);private set
    var writing by mutableStateOf(false);private set
    var pending by mutableStateOf("");private set
    var discussion by mutableStateOf<List<Turn>>(emptyList());private set
    var draft by mutableStateOf("")
    var issue by mutableStateOf("");private set
    var picked by mutableStateOf<String?>(null);private set
    var recap by mutableStateOf(false);private set
    var local by mutableStateOf(false);private set
    private var version=0L
    private var task:Job?=null
    private var net:Network?=null
    private var material:SubjectData?=null
    private var chatTarget:String?=null
    private var navJob:Job?=null

    fun attach(data:SubjectData){
        if(material===data&&path.isNotEmpty())return
        leave()
        material=data
        path=syllabus(data.course,data.papers,data.topics)
        trail=CourseTrail()
        navJob?.cancel()
        navJob=scope.launch{
            try{
                val state=withContext(Dispatchers.IO){store.load(data.course)}
                if(material===data&&chapter==null)trail=state
            }catch(e:CancellationException){throw e}
            catch(_:Exception){notice("带学进度未能读取，请检查本机空间。")}
        }
    }

    private fun scopeValid(u:LessonUnit,t:Long)=isCurrentLesson(u.id,current?.id,t,version,chapter?.units.orEmpty())
    private fun resetLesson(){
        stop()
        issue="";draft="";discussion=emptyList();picked=null;page=null
        reading=false;writing=false;local=false;recap=false;chatTarget=null
    }
    fun leave(){resetLesson();chapter=null}
    fun enter(c:Chapter,position:Int){
        val data=material?:return
        if(c.course!=data.course||position !in c.units.indices||writing)return
        resetLesson()
        chapter=c;step=position
        val unit=c.units[position]
        val ticket=version
        reading=true
        task=scope.launch{
            try{
                val (info,record)=withContext(Dispatchers.IO){
                    val lessons=unit.topics.map{library.lesson(it)}
                    val docs=lessons.map{it.text}
                    val supplement=lessonUpdates(c,unit)
                    val text=GuidedProtocol.material(c,unit,docs)+if(supplement.isEmpty())"" else
                        "\n\n2026 年考纲复习补充。如旧讲义与本段不同，说明时间差异，按本段新口径讲解。\n"+
                            supplement.joinToString("\n"){it.title+"。"+it.text}
                    if(text.length>12000)throw UserError("本讲材料过长，请从知识点页查看。")
                    val spots=library.paper(data,c.paper.id).filterNot{it.qid in data.flags}.distinctBy{it.qid}
                    val hits=Connections(spots.map{Fragment(it.qid,it.hint,it.short)})
                        .near(unit.topics.joinToString(" "){it.title},docs.joinToString(" "),limit=5)
                    val lookup=spots.associateBy{it.qid}
                    val ordered=(hits.mapNotNull(lookup::get)+spots).distinctBy{it.qid}.take(5)
                    val lesson=GuideData(text,store.card(unit),ordered,lessons)
                    ensureActive()
                    store.visit(c,unit)
                    lesson to store.load(c.course)
                }
                if(scopeValid(unit,ticket)){page=info;trail=record}
            }catch(e:CancellationException){throw e}
            catch(e:Exception){if(scopeValid(unit,ticket))issue=e.readable("本讲暂时未能读取，请重试。")}
            finally{if(scopeValid(unit,ticket))reading=false}
        }
    }
    fun preview(){local=true;issue=""}
    fun choose(key:String){
        if(sending||writing||page?.card?.feedback(key)==null)return
        picked=key
    }
    fun again(){if(!sending)picked=null}
    fun stop(){
        version++
        val old=net
        net=null;task?.cancel();task=null
        if(old!=null)scope.launch(Dispatchers.IO){old.cancel()}
        sending=false;pending=""
    }
    fun clearChat(){stop();chatTarget=null;discussion=emptyList();draft="";issue=""}
    fun opening(config:ApiConfig)=send(config,null)
    fun ask(config:ApiConfig)=send(config,draft.trim())
    fun previewText():String{
        val info=page?:return ""
        val summary=info.card?.visible(picked)?.take(4000)
        return if(summary==null)info.text else info.text+"\n\n【本讲课堂内容】\n"+summary
    }
    fun send(config:ApiConfig,question:String?){
        val c=chapter?:return
        val unit=current?:return
        val info=page?:return
        if(sending||writing||reading)return
        if(question==null&&info.card!=null)return
        if(question!=null&&(question.isBlank()||info.card==null))return
        if(!config.hasKey||config.url.isEmpty()){issue="请先连接 AI 服务";return}
        val endpoint=config.url+"\n"+config.model
        if(chatTarget!=null&&chatTarget!=endpoint){
            clearChat()
            issue="服务已经变更，请核对新地址后重新提问。"
            return
        }
        chatTarget=endpoint
        val history=discussion.takeLast(4).flatMap{listOf(Message(true,it.question),Message(false,it.answer))}
        val clip=ContextClip(unit.id,unit.title,info.text,emptyList(),picked!=null,
            guided=true,lessonContext=info.card?.visible(picked)?.take(4000))
        val ticket=++version
        val network=Network()
        net=network;sending=true;issue=""
        pending=question?:"准备讲解和课堂案例"
        task=scope.launch{
            try{
                val reply=withContext(Dispatchers.IO){
                    val token=vault.token(vault.apiName(config.url))
                    if(token.isEmpty())throw UserError("请重新配置 AI 服务令牌")
                    ensureActive()
                    network.ask(config,token,clip,history,question?:GuidedProtocol.opening,null)
                }
                if(!scopeValid(unit,ticket))return@launch
                if(question==null){
                    val prepared=GuidedProtocol.parse(reply,unit.title)
                    page=info.copy(card=prepared);local=false
                    try{
                        withContext(Dispatchers.IO){ensureActive();store.save(c,unit,prepared)}
                        if(scopeValid(unit,ticket))trail=trail.copy(saved=trail.saved+unit.id)
                    }catch(e:CancellationException){throw e}
                    catch(_:Exception){notice("本讲已生成，但本机未能缓存。")}
                }else{
                    discussion=(discussion+Turn(question,reply)).takeLast(16)
                    draft=""
                }
            }catch(e:CancellationException){throw e}
            catch(e:Exception){if(scopeValid(unit,ticket))issue=e.readable("服务未返回有效讲解，请重试或先离线预习。")}
            finally{if(scopeValid(unit,ticket)){net=null;sending=false;pending=""}}
        }
    }
    fun mark(again:Boolean){
        val c=chapter?:return
        val u=current?:return
        if(sending||writing||page==null)return
        writing=true;issue=""
        val ticket=version
        task=scope.launch{
            try{
                val updated=withContext(Dispatchers.IO){store.mark(c,u,again);store.load(c.course)}
                if(!scopeValid(u,ticket))return@launch
                trail=updated;writing=false
                val next=(step+1 until c.total).firstOrNull{c.units[it].id !in updated.finished}
                    ?:c.units.indices.firstOrNull{c.units[it].id !in updated.finished}
                if(next==null)recap=true else enter(c,next)
            }catch(e:CancellationException){throw e}
            catch(_:Exception){if(scopeValid(u,ticket))issue="进度未能保存，请检查本机空间后重试。"}
            finally{if(scopeValid(u,ticket))writing=false}
        }
    }
    fun forget(){
        val u=current?:return
        if(sending||writing||reading)return
        clearChat()
        val ticket=version
        writing=true
        task=scope.launch{
            try{
                withContext(Dispatchers.IO){store.forget(u.id)}
                if(scopeValid(u,ticket)){
                    page=page?.copy(card=null);picked=null;local=false
                    trail=trail.copy(saved=trail.saved-u.id)
                }
            }catch(e:CancellationException){throw e}
            catch(_:Exception){issue="讲解未能清除，请重试。"}
            finally{if(scopeValid(u,ticket))writing=false}
        }
    }
    fun close(){version++;navJob?.cancel();task?.cancel();net?.cancel();store.close()}
}
