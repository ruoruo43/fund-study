package app.lumos.fund

import android.content.Context
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import kotlin.random.Random

private val emptyArchive=AiArchive(null,emptyList(),emptyList())
internal class MockDesk(
    ctx:Context,private val library:Library,private val vault:Vault,private val scope:CoroutineScope
){
    private val store=PaperStore(ctx)
    private var subject:SubjectData?=null
    private var operation:Job?=null
    private var generation:Job?=null
    private var connection:Network?=null
    private var epoch=0
    var archive by mutableStateOf(emptyArchive);private set
    var run by mutableStateOf<PaperRun?>(null);private set
    var plan by mutableStateOf<PaperPlan?>(null);private set
    var preview by mutableStateOf<List<Reference>>(emptyList());private set
    var busy by mutableStateOf(false);private set
    var generating by mutableStateOf(false);private set
    var note by mutableStateOf("");private set
    var status by mutableStateOf("");private set
    var repeat by mutableStateOf<List<RepeatItem>>(emptyList());private set
    var year by mutableIntStateOf(Outline.latest)
    var length by mutableIntStateOf(10)
    var tab by mutableIntStateOf(1)
    var target by mutableStateOf<FocusStat?>(null);private set
    fun attach(data:SubjectData,mode:Int=1,focus:FocusStat?=null){
        if(subject!==data){
            pause();operation?.cancel();epoch++;generating=false;connection=null
            subject=data;archive=emptyArchive;busy=false;run=null;year=Outline.latest;length=10
        }
        target=focus
        if(focus!=null){year=focus.year;length=5}
        tab=mode
        plan=null;preview=emptyList();repeat=emptyList()
        load()
    }
    fun load(){
        val data=subject?:return
        launch{
            val (saved,record)=withContext(Dispatchers.IO){
                var result=store.archive(data.course)
                val active=result.active
                val expired=if(active!=null&&active.state==RUNNING&&active.ends<=System.currentTimeMillis()){
                    val marked=store.finish(active)
                    result=store.archive(data.course)
                    marked
                }else null
                result to expired
            }
            archive=saved
            if(record!=null){run=record;note="上次模考已到时，已在本机计分。"}
        }
    }
    fun choose(y:Int,n:Int){
        if(busy||generating||y !in Outline.years||n !in listOf(5,10,20,50,100))return
        if(y!=year)target=null
        year=y;length=n;plan=null;preview=emptyList();note=""
    }
    fun resetFocus(){target=null;plan=null;preview=emptyList()}
    private fun launch(block:suspend ()->Unit){
        if(busy||generating)return
        val time=epoch
        busy=true;note=""
        operation=scope.launch{
            try{block()}catch(e:CancellationException){throw e}
            catch(e:Exception){if(epoch==time)note=if(e is UserError)e.explanation else "操作未完成，请检查剩余空间和本机资料后重试。"}
            finally{if(epoch==time)busy=false}
        }
    }
    fun prepare(){
        val data=subject?:return
        val focus=target?.let{setOf(it.code)}?:emptySet()
        launch{
            val (p,sources)=withContext(Dispatchers.IO){
                val p=archive.active?.plan?:designPaper(data.course,year,length,Random.nextLong(),
                    syllabus(data.course,data.papers,data.topics),focus)
                val pending=archive.active?.missing?.toSet()
                val refs=p.targets.indices.filter{pending==null||it+1 in pending}.map{i->
                    p.reference(i,data.topicById){library.lesson(it).text}
                }
                p to refs
            }
            plan=p;preview=sources
        }
    }
    fun closePreview(){if(!busy){plan=null;preview=emptyList()}}
    fun pause(){
        if(!generating)return
        generation?.cancel()
        val old=connection
        if(old!=null)scope.launch(Dispatchers.IO){old.cancel()}
        note="已暂停，复核通过的题目会保留在本机。"
    }
    fun generate(api:ApiConfig){
        if(generating||busy||!api.hasKey||api.url.isBlank())return
        val selected=plan?:return
        val sources=preview.associateBy{it.slot}
        if(sources.isEmpty())return
        val data=subject?:return
        val current=archive.active
        if(current!=null&&current.state!=PREPARING)return
        val time=epoch
        generating=true;note="";status="正在准备出题材料"
        plan=null;preview=emptyList()
        generation=scope.launch{
            try{
                val secret=withContext(Dispatchers.IO){vault.token(vault.apiName(api.url))}
                if(secret.isEmpty())throw UserError("请重新配置 AI 服务令牌")
                var draft=current?:withContext(Dispatchers.IO){store.begin(selected)}
                if(epoch!=time)return@launch
                archive=archive.copy(active=draft)
                val used=withContext(Dispatchers.Default){
                    draft.items.values.mapTo(hashSetOf()){PaperProtocol.compact(it.item.stem)}
                }
                val originalStems=withContext(Dispatchers.Default){data.all.mapTo(hashSetOf()){PaperProtocol.compact(it.short.removeSuffix("…")).take(46)}}
                val network=Network()
                connection=network
                val batches=draft.missing.chunked(PaperProtocol.groupSize)
                for((idx,slots) in batches.withIndex()){
                    for(round in 0..1){
                        ensureActive()
                        val refs=slots.filterNot{it in draft.items}.map{sources.getValue(it)}
                        if(refs.isEmpty())break
                        status="第 ${idx+1} / ${batches.size} 批 · "+if(round==0)"生成中" else "补充未通过题目"
                        val pool=withContext(Dispatchers.IO){
                            val input=PaperProtocol.payload(api,selected.year,refs,round=draft.revision+round+1)
                            val raw=network.examRequest(api,secret,input)
                            ensureActive()
                            PaperProtocol.accept(raw,refs,used).filterValues{
                                PaperProtocol.compact(it.stem).take(46) !in originalStems
                            }
                        }
                        if(pool.isEmpty())continue
                        ensureActive()
                        status="第 ${idx+1} / ${batches.size} 批 · 独立复核答案"
                        val passed=withContext(Dispatchers.IO){
                            val subset=refs.filter{it.slot in pool}
                            val validation=PaperProtocol.payload(api,selected.year,subset,pool)
                            val response=network.examRequest(api,secret,validation)
                            ensureActive()
                            PaperProtocol.verify(response,subset,pool)
                        }
                        if(passed.isNotEmpty()){
                            ensureActive()
                            draft=withContext(Dispatchers.IO){store.add(draft,passed)}
                            if(epoch!=time)return@launch
                            archive=archive.copy(active=draft)
                            passed.forEach{used+=PaperProtocol.compact(it.item.stem)}
                        }
                    }
                    if(!slots.all{it in draft.items})throw UserError("部分题目未通过结构、依据或独立作答复核。已保留通过的题目，可继续补齐。")
                }
                if(epoch==time)note="组卷完成。点开始考试后才计时。"
            }catch(e:CancellationException){throw e}
            catch(e:Exception){
                if(time==epoch)note=when(e){
                    is org.json.JSONException->"模型返回格式不完整。已保存通过复核的批次，请重试。"
                    is android.database.sqlite.SQLiteFullException->"空间不足，暂未写入本批试题。"
                    else->e.readable("组卷暂停，已保留通过的试题。请确认模型支持 JSON 输出。")
                }
            }finally{
                if(epoch==time){
                    withContext(NonCancellable){
                        val stable=runCatching{withContext(Dispatchers.IO){store.archive(data.course)}}.getOrNull()
                        if(epoch==time){
                            if(stable!=null)archive=stable
                            generating=false;connection=null;status=""
                        }
                    }
                }
            }
        }
    }
    fun abandon(){
        val active=archive.active?:return
        launch{
            withContext(Dispatchers.IO){store.discard(active)}
            archive=archive.copy(active=null)
            note="已清除这份未开考的试卷"
        }
    }
    fun take(exam:PaperRun,show:()->Unit){
        if(exam.state !in listOf(RUNNING,READY))return
        launch{
            val live=withContext(Dispatchers.IO){if(exam.state==READY)store.start(exam)else exam}
            run=live;archive=archive.copy(active=live);show()
        }
    }
    fun past(id:Long,show:()->Unit){
        launch{
            val old=withContext(Dispatchers.IO){store.load(id)}
            check(old.state==MARKED&&old.plan.course==subject?.course)
            run=old;show()
        }
    }
    fun pick(choice:String){
        val live=run?:return
        if(live.state!=RUNNING||System.currentTimeMillis()>=live.ends)return
        launch{
            val next=withContext(Dispatchers.IO){store.select(live,choice)}
            run=next;archive=archive.copy(active=next)
        }
    }
    fun move(index:Int){
        val live=run?:return
        if(index !in live.plan.targets.indices)return
        if(live.state==MARKED){run=live.copy(position=index);return}
        launch{
            val next=withContext(Dispatchers.IO){store.move(live,index)}
            run=next;archive=archive.copy(active=next)
        }
    }
    fun finish(){
        val live=run?:return
        if(live.state!=RUNNING)return
        launch{
            val marked=withContext(Dispatchers.IO){store.finish(live)}
            run=marked
            archive=withContext(Dispatchers.IO){store.archive(live.plan.course)}
        }
    }
    fun dispute(slot:Int){
        val old=run?:return
        launch{
            run=withContext(Dispatchers.IO){store.dispute(old,slot)}
            archive=withContext(Dispatchers.IO){store.archive(old.plan.course)}
        }
    }
    fun mistakes(stat:FocusStat,show:()->Unit){
        val data=subject?:return
        launch{
            repeat=withContext(Dispatchers.IO){store.wrong(data.course,stat)}
            if(repeat.isNotEmpty())show()else note="暂无可重练的题目"
        }
    }
    fun close(){pause();operation?.cancel();connection?.cancel();store.close()}
}
