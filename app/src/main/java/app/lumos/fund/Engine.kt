package app.lumos.fund

import java.util.Locale
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

/** Read-only per-subject search index, built off the main thread. No user or server data. */
internal class StudyIndex(private val rows:List<Pair<String,String>>) {
    private val cache=object:LinkedHashMap<String,Set<String>>(12,.75f,true) {
        override fun removeEldestEntry(eldest:MutableMap.MutableEntry<String,Set<String>>?)=size>18
    }
    @Synchronized fun match(text:String):Set<String> {
        val words=text.trim().lowercase(Locale.ROOT).split(spaces).filter(String::isNotBlank).distinct()
        if(words.isEmpty())return emptySet()
        val key=words.joinToString(" ")
        cache[key]?.let{return it}
        val result=LinkedHashSet<String>()
        for((id,body) in rows)if(words.all(body::contains))result.add(id)
        cache[key]=result
        return result
    }
    companion object { private val spaces=Regex("\\s+") }
}
internal data class TodaySet(val spots:List<Spot>,val review:Int,val weak:Int,val fresh:Int)
internal fun todaySet(
    all:List<Spot>,records:Map<String,Record>,day:Long,goal:Int,completed:Int,
    random:Random=Random.Default
):TodaySet {
    val batch=(goal-completed).takeIf{it>0}?.coerceAtMost(10)?:10
    val start=LocalDate.ofEpochDay(day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val due=ArrayList<Spot>()
    val marked=ArrayList<Spot>()
    val fresh=ArrayList<Spot>()
    val known=ArrayList<Spot>()
    for(sp in all) {
        val r=records[sp.qid]
        when{
            r==null||r.times==0 -> fresh.add(sp)
            r.pending && r.time>=start -> marked.add(sp)
            nextReview(r)<=day -> due.add(sp)
            else -> known.add(sp)
        }
    }
    due.sortWith(compareBy<Spot>({records.getValue(it.qid).time},{-records.getValue(it.qid).wrong}))
    val plan=linkedMapOf<String,Spot>()
    fun add(values:List<Spot>,limit:Int=batch) {
        var remaining=limit
        for(item in values) {
            if(plan.size>=batch||remaining==0)break
            if(plan.putIfAbsent(item.qid,item)==null)remaining--
        }
    }
    add(due)
    val old=plan.size
    add(marked.sortedByDescending {records.getValue(it.qid).wrong},if(fresh.isNotEmpty())batch/3 else batch)
    val repeats=plan.size-old
    if(plan.size<batch)add(fresh.shuffled(random))
    val unseen=plan.size-old-repeats
    if(plan.size<batch)add(marked)
    val weakness=plan.size-old-unseen
    if(plan.size<batch)add(known.sortedBy {records.getValue(it.qid).time})
    return TodaySet(plan.values.toList(),old,weakness,unseen)
}
internal fun Stats.updated(prior:Record,next:Record,midnight:Long):Stats = copy(
    answered=answered+(if(prior.times==0&&next.times>0)1 else 0),
    tries=tries+next.times-prior.times,hits=hits+next.hits-prior.hits,
    today=today+(if(prior.time<midnight&&next.time>=midnight)1 else 0)
)
internal fun restoreAttempts(items:Map<Int,String>,length:Int)=items.filter { (i,k)->i in 0 until length && (k.isEmpty()||k.length==1&&k[0] in 'A'..'D') }
internal fun reviewDelay(level:Int)=when(level){0->0;1->1;2->3;3->7;4->14;else->30}
internal data class ResultSet(val queries:List<Spot>,val lessons:List<Topic>)

/** Show the current selection immediately. Persistent counters are only changed on success. */
internal inline fun <T> withFeedback(old:T,next:T,publish:(T)->Unit,write:()->Unit){
    publish(next)
    try{write()}catch(failure:Exception){
        publish(old)
        throw failure
    }
}
