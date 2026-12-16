package app.lumos.fund

import android.content.Context
import androidx.core.content.edit
import androidx.compose.runtime.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class WeakPoint(val label:String,val wrong:Int,val attempts:Int,val spots:List<Spot>)
data class Exam(val ids:List<String>,val until:Long,val picks:Map<Int,String> = emptyMap(),val pos:Int=0,val finished:Boolean=false,val keys:List<String> = emptyList()){
    val hits get()=keys.indices.count{picks[it]==keys[it]}
    fun json()=JSONObject().put("ids",JSONArray(ids)).put("until",until).put("pos",pos)
        .put("picks",JSONArray(ids.indices.map { picks[it]?:"" })).put("finished",finished).put("keys",JSONArray(keys)).toString()
    companion object{
        fun parse(text:String):Exam {
            val o=JSONObject(text)
            return Exam(o.getJSONArray("ids").strings(),o.getLong("until"),
                o.getJSONArray("picks").strings().mapIndexedNotNull{i,v->if(v.isEmpty())null else i to v}.toMap(),
                o.getInt("pos"),o.getBoolean("finished"),o.getJSONArray("keys").strings())
        }
    }
}

fun dayOf(time:Long):Long=Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
fun nextReview(r:Record):Long {
    val delay=when{
        r.pending && r.streak==0->0
        r.streak<=1->1
        r.streak==2->3
        r.streak==3->7
        r.streak==4->14
        else->30
    }
    return dayOf(r.time)+delay
}

class Coach(ctx:Context) {
    private val prefs=ctx.getSharedPreferences("coach_v1",Context.MODE_PRIVATE)
    var goal by mutableIntStateOf(prefs.getInt("goal",20));private set
    var notes by mutableStateOf<Map<String,String>>(emptyMap());private set
    var memory by mutableStateOf<Map<String,Pair<Int,Long>>>(emptyMap());private set
    var exam by mutableStateOf<Exam?>(null);private set
    var day by mutableLongStateOf(LocalDate.now().toEpochDay());private set
    var daily by mutableStateOf<Map<Long,Int>>(emptyMap());private set
    private var s=1
    fun load(course:Int) {
        s=course
        today()
        val list=prefs.all
        notes=list.filterKeys{it.startsWith("note$s:")}.mapKeys{it.key.substringAfter(':')}.mapValues { it.value.toString() }
        memory=list.filterKeys{it.startsWith("card$s:")}.mapKeys{it.key.substringAfter(':')}.mapValues {
            val v=it.value.toString()
            v.substringBefore(':').toInt() to v.substringAfter(':').toLong()
        }
        exam=prefs.getString("exam$s",null)?.let { runCatching{Exam.parse(it)}.getOrNull() }
        daily=list.filterKeys{it.startsWith("daily$s:")}.mapKeys{it.key.substringAfter(':').toLong()}.mapValues{it.value as Int}
    }
    fun today(){day=LocalDate.now().toEpochDay()}
    fun goal(value:Int){require(value in 1..200);goal=value;prefs.edit { putInt("goal",value) }}
    fun updateToday(n:Int){
        today()
        daily=daily+(day to n)
        prefs.edit { putInt("daily$s:$day",n) }
    }
    fun note(id:String,text:String){
        val clean=text.trim().take(3000)
        notes=if(clean.isEmpty())notes-id else notes+(id to clean)
        prefs.edit { if(clean.isEmpty())remove("note$s:$id") else putString("note$s:$id",clean) }
    }
    fun rate(id:String,known:Boolean){
        today()
        val level=if(known)((memory[id]?.first?:0)+1).coerceAtMost(5) else 0
        val due=day+listOf(0,1,3,7,14,30)[level]
        memory=memory+(id to (level to due))
        prefs.edit { putString("card$s:$id","$level:$due") }
    }
    fun saveExam(e:Exam){
        exam=e
        prefs.edit { putString("exam$s",e.json()) }
    }
    fun due(data:SubjectData,records:Map<String,Record>)=data.all.filter { sp->
        records[sp.qid]?.let { it.times>0&&nextReview(it)<=day }==true
    }.sortedBy { nextReview(records.getValue(it.qid)) }
    fun dueCards(data:SubjectData)=data.topics.filter {t->memory[t.id]?.let{it.second<=day}==true }
    fun weak(data:SubjectData,records:Map<String,Record>):List<WeakPoint> =
        data.all.filter {it.hint.isNotBlank()}.groupBy{it.hint}.mapNotNull{(key,items)->
            val misses=items.sumOf { records[it.qid]?.wrong?:0 }
            if(misses==0)null else WeakPoint(key,misses,items.sumOf{records[it.qid]?.times?:0},
                items.sortedByDescending{records[it.qid]?.wrong?:0})
        }.sortedByDescending { it.wrong.toDouble()/(it.attempts+3) }.take(12)
}
