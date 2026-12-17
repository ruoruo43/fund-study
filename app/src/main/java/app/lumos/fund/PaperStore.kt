package app.lumos.fund

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction
import org.json.JSONObject

internal const val PREPARING=0
internal const val READY=1
internal const val RUNNING=2
internal const val MARKED=3
internal data class PaperRun(
    val id:Long,val plan:PaperPlan,val state:Int,val position:Int,val ends:Long,val created:Long,
    val items:Map<Int,AiItem> = emptyMap(),val revision:Int=0
){
    val current get()=items[position+1]
    val hits get()=items.values.count{it.correct&&!it.disputed}
    val disputed get()=items.values.count{it.disputed}
    val valid get()=plan.size-disputed
    val answered get()=items.values.count{it.pick!=null&&!it.disputed}
    val score get()=if(valid==0)null else hits*100/valid
    val missing get()=(1..plan.size).filter{it !in items}
}
internal data class PastRun(val id:Long,val year:Int,val size:Int,val created:Long,val score:Int?,val mistakes:Int)
internal data class FocusStat(val code:String,val year:Int,val title:String,val wrong:Int,val attempts:Int,val recent:Long)
internal data class AiArchive(val active:PaperRun?,val past:List<PastRun>,val areas:List<FocusStat>)
internal data class RepeatItem(val runId:Long,val year:Int,val item:AiItem)

internal class PaperStore(context:Context):SQLiteOpenHelper(context,"mock-papers.db",null,1){
    init{setWriteAheadLoggingEnabled(true)}
    override fun onCreate(db:SQLiteDatabase){
        db.execSQL("CREATE TABLE papers(id INTEGER PRIMARY KEY,course INTEGER,year INTEGER,plan TEXT,state INTEGER,position INTEGER,ends INTEGER,created INTEGER,revision INTEGER)")
        db.execSQL("CREATE TABLE items(paper INTEGER,slot INTEGER,code TEXT,title TEXT,source TEXT,question TEXT,key TEXT,pick TEXT,dispute INTEGER DEFAULT 0,PRIMARY KEY(paper,slot))")
        db.execSQL("CREATE UNIQUE INDEX one_active ON papers(course) WHERE state<3")
        db.execSQL("CREATE INDEX by_subject ON papers(course,state,id)")
    }
    override fun onUpgrade(db:SQLiteDatabase,old:Int,new:Int){error("Missing exam migration")}
    @Synchronized fun begin(plan:PaperPlan):PaperRun{
        val now=System.currentTimeMillis()
        val db=writableDatabase
        val id=db.compileStatement("INSERT INTO papers(course,year,plan,state,position,ends,created,revision) VALUES(?,?,?,0,0,0,?,0)").use{
            it.bindLong(1,plan.course.toLong());it.bindLong(2,plan.year.toLong());it.bindString(3,plan.json());it.bindLong(4,now)
            it.executeInsert()
        }
        require(id>0)
        return PaperRun(id,plan,PREPARING,0,0,now)
    }
    @Synchronized fun add(run:PaperRun,items:List<AiItem>):PaperRun{
        require(run.state==PREPARING)
        val n=run.items+items.associateBy{it.ref.slot}
        val next=if(n.size==run.plan.size)READY else PREPARING
        writableDatabase.transaction(exclusive=false){
            val id=run.id
            check(rawQuery("SELECT state FROM papers WHERE id=?",arrayOf(id.toString())).use{it.moveToFirst()&&it.getInt(0)==PREPARING})
            items.forEach{q->
                val slot=q.ref.slot
                require(slot==q.item.slot&&slot in 1..run.plan.size&&slot !in run.items&&run.plan.objective(slot-1).code==q.ref.objective.code)
                execSQL("INSERT INTO items(paper,slot,code,title,source,question,key) VALUES(?,?,?,?,?,?,?)",
                    arrayOf<Any>(id,slot,q.ref.objective.code,q.ref.label,q.ref.source,q.item.json().toString(),q.item.key))
            }
            execSQL("UPDATE papers SET state=?,revision=revision+1 WHERE id=?",arrayOf<Any>(next,id))
        }
        return run.copy(items=n,state=next,revision=run.revision+1)
    }
    private fun readItem(plan:PaperPlan,slot:Int,label:String,source:String,question:String,picked:String?,disputed:Boolean):AiItem{
        val target=plan.targets[slot-1]
        val ref=Reference(slot,plan.objective(slot-1),target.kind,target.sourceId,label,source)
        val data=JSONObject(question)
        val item=DraftItem(slot,data.getString("stem"),data.getJSONArray("options").strings(),
            data.getString("key"),data.getString("why"),data.getString("evidence"))
        check(item.options.size==4&&item.key in listOf("A","B","C","D"))
        return AiItem(ref,item,picked,disputed)
    }
    @Synchronized fun load(id:Long):PaperRun{
        val args=arrayOf(id.toString())
        val run=readableDatabase.rawQuery("SELECT plan,state,position,ends,created,revision FROM papers WHERE id=?",args).use{
            check(it.moveToFirst())
            PaperRun(id,PaperPlan.parse(it.getString(0)),it.getInt(1),it.getInt(2),it.getLong(3),it.getLong(4),revision=it.getInt(5))
        }
        val items=linkedMapOf<Int,AiItem>()
        readableDatabase.rawQuery("SELECT slot,title,source,question,pick,dispute FROM items WHERE paper=? ORDER BY slot",args).use{
            while(it.moveToNext()){
                val slot=it.getInt(0)
                items[slot]=readItem(run.plan,slot,it.getString(1),it.getString(2),it.getString(3),
                    if(it.isNull(4))null else it.getString(4),it.getInt(5)!=0)
            }
        }
        check(run.state==PREPARING||items.size==run.plan.size)
        return run.copy(items=items)
    }
    @Synchronized fun archive(course:Int):AiArchive{
        val db=readableDatabase
        val params=arrayOf(course.toString())
        val active=db.rawQuery("SELECT id FROM papers WHERE course=? AND state<3",params).use{if(it.moveToFirst())it.getLong(0)else null}
        val past=mutableListOf<PastRun>()
        db.rawQuery("""SELECT p.id,p.year,count(*),p.created,
            sum(CASE WHEN i.dispute=0 AND i.pick=i.key THEN 100 ELSE 0 END)/nullif(sum(1-i.dispute),0),
            sum(CASE WHEN i.dispute=0 AND i.pick<>i.key THEN 1 ELSE 0 END)
            FROM papers p JOIN items i ON p.id=i.paper WHERE p.course=? AND p.state=3
            GROUP BY p.id ORDER BY p.id DESC LIMIT 50""",params).use{c->
            while(c.moveToNext())past.add(PastRun(c.getLong(0),c.getInt(1),c.getInt(2),c.getLong(3),
                if(c.isNull(4))null else c.getInt(4),c.getInt(5)))
        }
        val areas=mutableListOf<FocusStat>()
        db.rawQuery("""SELECT i.code,p.year,sum(CASE WHEN i.pick<>i.key THEN 1 ELSE 0 END) AS misses,count(*),max(p.created)
            FROM papers p JOIN items i ON p.id=i.paper WHERE p.course=? AND p.state=3 AND i.dispute=0 AND i.pick IS NOT NULL
            GROUP BY i.code,p.year HAVING misses>0 ORDER BY misses DESC,max(p.created) DESC""",params).use{c->
            while(c.moveToNext()){
                val code=c.getString(0);val y=c.getInt(1)
                val label=Outline.all(course,y).firstOrNull{it.code==code}?.label?:code
                areas.add(FocusStat(code,y,label,c.getInt(2),c.getInt(3),c.getLong(4)))
            }
        }
        return AiArchive(active?.let{load(it)},past,areas)
    }
    @Synchronized fun wrong(course:Int,stat:FocusStat):List<RepeatItem>{
        val result=mutableListOf<RepeatItem>()
        val plans=hashMapOf<Long,PaperPlan>()
        readableDatabase.rawQuery("""SELECT p.id,p.plan,i.slot,i.title,i.source,i.question,i.pick
            FROM papers p JOIN items i ON p.id=i.paper WHERE p.course=? AND p.year=? AND i.code=?
            AND p.state=3 AND i.dispute=0 AND i.pick<>i.key ORDER BY p.id DESC,i.slot LIMIT 100""",
            arrayOf(course.toString(),stat.year.toString(),stat.code)).use{c->
            while(c.moveToNext()){
                val id=c.getLong(0)
                val plan=plans.getOrPut(id){PaperPlan.parse(c.getString(1))}
                val one=readItem(plan,c.getInt(2),c.getString(3),c.getString(4),c.getString(5),c.getString(6),false)
                result+=RepeatItem(id,stat.year,one)
            }
        }
        return result
    }
    @Synchronized fun start(run:PaperRun):PaperRun{
        check(run.state==READY&&run.items.size==run.plan.size)
        val ends=System.currentTimeMillis()+run.plan.size*72_000L
        writableDatabase.execSQL("UPDATE papers SET state=2,ends=? WHERE id=? AND state=1",arrayOf<Any>(ends,run.id))
        return run.copy(state=RUNNING,ends=ends)
    }
    @Synchronized fun move(run:PaperRun,pos:Int):PaperRun{
        check(run.state==RUNNING&&pos in run.plan.targets.indices)
        writableDatabase.execSQL("UPDATE papers SET position=? WHERE id=? AND state=2",arrayOf<Any>(pos,run.id))
        return run.copy(position=pos)
    }
    @Synchronized fun select(run:PaperRun,letter:String):PaperRun{
        require(letter in listOf("A","B","C","D")&&run.state==RUNNING)
        val slot=run.position+1
        writableDatabase.execSQL("UPDATE items SET pick=? WHERE paper=? AND slot=? AND EXISTS(SELECT 1 FROM papers WHERE id=? AND state=2)",
            arrayOf<Any>(letter,run.id,slot,run.id))
        return run.copy(items=run.items+(slot to run.items.getValue(slot).copy(pick=letter)))
    }
    @Synchronized fun finish(run:PaperRun):PaperRun{
        check(run.state==RUNNING)
        writableDatabase.execSQL("UPDATE papers SET state=3 WHERE id=? AND state=2",arrayOf(run.id))
        return run.copy(state=MARKED)
    }
    @Synchronized fun dispute(run:PaperRun,slot:Int):PaperRun{
        check(run.state==MARKED)
        val item=run.items.getValue(slot)
        val updated=item.copy(disputed=!item.disputed)
        writableDatabase.execSQL("UPDATE items SET dispute=? WHERE paper=? AND slot=?",
            arrayOf<Any>(if(updated.disputed)1 else 0,run.id,slot))
        return run.copy(items=run.items+(slot to updated))
    }
    @Synchronized fun discard(run:PaperRun){
        check(run.state==READY||run.state==PREPARING)
        writableDatabase.transaction(exclusive=false){
            val args=arrayOf(run.id.toString())
            if(delete("papers","id=? AND state IN(0,1)",args)==1)delete("items","paper=?",args)
        }
    }
}
