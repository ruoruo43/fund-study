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

internal data class CoachSnapshot(val notes:Map<String,String>,val cards:Map<String,Pair<Int,Long>>,
    val days:Map<Long,Int>,val exam:Exam?)
internal fun Exam.validFor(allowed:Set<String>):Boolean{
    if(ids.size !in 1..100||ids.distinct().size!=ids.size||pos !in ids.indices||ids.any{it !in allowed})return false
    if(picks.any{it.key !in ids.indices||it.value !in listOf("A","B","C","D")})return false
    return if(finished)keys.size==ids.size&&keys.all{it in listOf("A","B","C","D")} else keys.isEmpty()
}

class Coach(ctx:Context) {
    private val prefs=ctx.getSharedPreferences("coach_v1",Context.MODE_PRIVATE)
    var goal by mutableIntStateOf(prefs.getInt("goal",20).coerceIn(1,200));private set
    var notes by mutableStateOf<Map<String,String>>(emptyMap());private set
    var memory by mutableStateOf<Map<String,Pair<Int,Long>>>(emptyMap());private set
    var exam by mutableStateOf<Exam?>(null);private set
    var day by mutableLongStateOf(LocalDate.now().toEpochDay());private set
    var daily by mutableStateOf<Map<Long,Int>>(emptyMap());private set
    private var s=1
    internal fun snapshot(course:Int,prior:Training,allowed:Set<String>):CoachSnapshot {
        val list=prefs.all
        val text=mutableMapOf<String,String>()
        val cards=mutableMapOf<String,Pair<Int,Long>>()
        val history=mutableMapOf<Long,Int>()
        for((k,v) in list) {
            when {
                k.startsWith("note$course:")&&v is String ->text[k.substringAfter(':')]=v
                k.startsWith("card$course:")&&v is String -> {
                    val level=v.substringBefore(':').toIntOrNull()?:continue
                    val date=v.substringAfter(':').toLongOrNull()?:continue
                    if(level in 0..5&&date in 0..LocalDate.MAX.toEpochDay())cards[k.substringAfter(':')]=level to date
                }
                k.startsWith("daily$course:")&&v is Int -> k.substringAfter(':').toLongOrNull()?.let{history[it]=v}
            }
        }
        val active=(list["exam$course"] as? String)?.let{runCatching{Exam.parse(it)}.getOrNull()}?.takeIf{it.validFor(allowed)}
        val saved=prior.exam?.takeIf{it.finished&&it.validFor(allowed)&&(active==null||it.until==active.until)}
        return CoachSnapshot(text,cards,history+prior.days,saved?:active)
    }
    internal fun applySnapshot(course:Int,state:CoachSnapshot){
        s=course
        today()
        notes=state.notes
        memory=state.cards
        daily=state.days
        exam=state.exam
    }
    fun today(){day=LocalDate.now().toEpochDay()}
    fun goal(value:Int){require(value in 1..200);goal=value;prefs.edit { putInt("goal",value) }}
    fun updateToday(n:Int){
        today()
        daily=daily+(day to n)

    }
    fun note(id:String,text:String){
        val clean=text.trim().take(3000)
        notes=if(clean.isEmpty())notes-id else notes+(id to clean)
        prefs.edit { if(clean.isEmpty())remove("note$s:$id") else putString("note$s:$id",clean) }
    }
    fun rate(id:String,known:Boolean){
        today()
        val level=if(known)((memory[id]?.first?:0)+1).coerceAtMost(5) else 0
        val due=day+reviewDelay(level)
        memory=memory+(id to (level to due))
        prefs.edit { putString("card$s:$id","$level:$due") }
    }
    fun saveExam(e:Exam){
        exam=e
        prefs.edit { putString("exam$s",e.json()) }
    }
    fun due(data:SubjectData,records:Map<String,Record>):List<Spot> {
        val today=day
        return records.mapNotNull{(qid,r)->
            if(r.times==0||qid in data.flags)return@mapNotNull null
            val whenDue=nextReview(r)
            if(whenDue>today)null else data.byId[qid]?.let{it to whenDue}
        }.sortedBy{it.second}.map{it.first}
    }
    fun dueCards(data:SubjectData)=data.topics.filter {t->memory[t.id]?.let{it.second<=day}==true }
    fun weak(data:SubjectData,records:Map<String,Record>):List<WeakPoint> =
        data.byFocus.mapNotNull{(key,items)->
            val misses=items.sumOf { records[it.qid]?.wrong?:0 }
            if(misses==0)null else WeakPoint(key,misses,items.sumOf{records[it.qid]?.times?:0},
                items.sortedByDescending{records[it.qid]?.wrong?:0})
        }.sortedByDescending { it.wrong.toDouble()/(it.attempts+3) }.take(12)
}
