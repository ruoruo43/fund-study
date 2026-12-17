package app.lumos.fund

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import java.time.LocalDate
import java.time.ZoneId

enum class Screen { Home, Bank, Read, Review, PaperList, Question, Lesson, Settings, Api, Update, Finder, Exam, Result, Plan, Notes, Chapters, Classroom, MockHub, AiPaper, MistakeTopics, RetryAi, Outline, Atlas }
enum class Review { Mistakes, Bookmarks, Repeated, High, Intersection, History }
data class Turn(val question:String, val answer:String)
data class Summary(val size:Int, val correct:Int, val total:Int)
class StudyModel(app:Application):AndroidViewModel(app) {
    private val context: Application get() = getApplication()
    val library=Library(app)
    val progress=Progress(app)
    val coach=Coach(app)
    var recall by mutableStateOf(false)
    var examQuestion by mutableStateOf<Question?>(null);private set
    val vault=Vault(app)
    internal val fonts=StudyFonts(app,viewModelScope){alert=it}
    internal val mocks=MockDesk(app,library,vault,viewModelScope)
    internal val classroom=Classroom(app,library,vault,viewModelScope){alert=it}
    var course by mutableIntStateOf(progress.course());private set
    var subject by mutableStateOf<SubjectData?>(null);private set
    var screen by mutableStateOf(Screen.Home);private set
    private val stack=mutableListOf<Screen>()
    var loading by mutableStateOf(true);private set
    var installed by mutableStateOf(false);private set
    var percent by mutableIntStateOf(0);private set
    var alert by mutableStateOf<String?>(null)
    internal val atlas=AtlasDesk(AtlasStore(app), viewModelScope, { alert=it })
    internal fun openAtlas(code:String?=null, round:Boolean=false, labs:Boolean=false, section:String?=null){
        if(busy||loading)return
        val selected=if(installed)course else atlas.preferred
        val book=StudyAtlas.book(selected)
        atlas.reset()
        atlas.syncDay()
        when{
            code!=null && code in book.byCode -> atlas.go(AtlasPage.Cue(code))
            section!=null && section in book.sceneIndex -> atlas.go(AtlasPage.Section(section))
            labs -> atlas.go(AtlasPage.Labs)
            round && atlas.ready && !atlas.readOnly -> atlas.begin(book.route(atlas.marks(selected),atlas.day).batch)
        }
        push(Screen.Atlas)
    }
    private val logMap=mutableStateMapOf<String,Record>()
    val records:Map<String,Record> get()=logMap.toMap()
    var lastPositions by mutableStateOf<Map<String,Int>>(emptyMap());private set
    var themeMode by mutableIntStateOf(progress.preference("theme").coerceIn(0,2));private set
    var readingSize by mutableIntStateOf(progress.preference("scale",17).coerceIn(15,23));private set
    var showExam by mutableStateOf(false)
    var showWeak by mutableStateOf(false)
    fun openWeak(){if(busy)return;showWeak=true;push(Screen.Plan)}
    private var preload: Job?=null
    private val trail=java.util.ArrayDeque<Session>()
    fun setTheme(mode:Int){themeMode=mode;progress.preferenceSet("theme",mode)}
    fun setReading(value:Int){readingSize=value.coerceIn(15,23);progress.preferenceSet("scale",readingSize)}
    fun lastPos(id:String)=lastPositions[id]?:1
    fun releaseImages(){preload?.cancel();viewModelScope.launch(Dispatchers.IO){library.trim()}}
    var stats by mutableStateOf(Stats());private set
    var category by mutableStateOf(Course.categories[0]);private set
    var reviewType by mutableStateOf(Review.Mistakes)
    var earlier by mutableStateOf(false)
    var reviewKey by mutableIntStateOf(0)
    var session by mutableStateOf<Session?>(null);private set
    var lesson by mutableStateOf<Lesson?>(null);private set
    var activeLessonList by mutableStateOf<List<Topic>>(emptyList());private set
    var book by mutableStateOf("")
    var lastTitle by mutableStateOf("");private set
    var lastNumber by mutableIntStateOf(0);private set
    var lastLesson by mutableStateOf<Topic?>(null);private set
    private var todayRound by mutableStateOf<DayRound?>(null)
    internal val ongoingRound get()=todayRound?.takeIf{it.day==coach.day&&it.open}
    var pinnedTopics by mutableStateOf<Set<String>>(emptySet());private set
    fun pinTopic(id:String){
        if(subject?.topicById?.containsKey(id)!=true)return
        val add=id !in pinnedTopics
        pinnedTopics=if(add)pinnedTopics+id else pinnedTopics-id
        progress.saveTopics(course,pinnedTopics)
        alert=if(add)"已加入我的重点" else "已取消重点标记"
    }
    var api by mutableStateOf(vault.config());private set
    var chatOpen by mutableStateOf(false)
    var chat by mutableStateOf(listOf<Turn>());private set
    var draft by mutableStateOf("")
    var sending by mutableStateOf(false);private set
    var sent by mutableStateOf("");private set
    var chatError by mutableStateOf("");private set
    var imageIndex by mutableIntStateOf(-1)
    var askingFromConfig=false
    private var currentNetwork:Network?=null
    private var sendJob:Job?=null
    private var generation=0
    var loadError by mutableStateOf("");private set
    var release by mutableStateOf<Release?>(null);private set
    var checking by mutableStateOf(false);private set
    var staged by mutableStateOf("");private set
    var updateStatus by mutableStateOf("");private set
    var updateProgress by mutableIntStateOf(0);private set
    var busy by mutableStateOf(false);private set

    init { openLibrary() }
    fun openLibrary(){
        if(installed || busy)return
        loading=true; percent=0; loadError=""
        viewModelScope.launch {
            try {
                loadSubject(course,open=true)
            }catch(e:CancellationException){throw e}
            catch(e:Exception){loadError=if(e is UserError)e.explanation else "学习库未能打开。请检查手机剩余空间，再重试。"}
            finally{loading=false}
        }
    }

    private suspend fun loadSubject(s:Int,open:Boolean=false) {
        // Issue the open, read-only index and progress load in a single background turn.
        // Initial composition can proceed while the data is prepared.
        val (data,state,extras)=withContext(Dispatchers.IO){
            if(open){
                Updates.removeOld(context)
                if(!library.start { percent=it })return@withContext null
            }
            val contents=library.subject(s)
            val bundle=progress.load(contents)
            Triple(contents,bundle,coach.snapshot(s,bundle,contents.byId.keys))
        }?:return
        resetChat()
        course=s;subject=data;logMap.clear();logMap.putAll(state.records)
        coach.applySnapshot(s,extras)
        progress.select(s)
        lastTitle=state.marker?.title.orEmpty()
        lastNumber=state.marker?.position?:0
        lastPositions=state.last
        lastLesson=progress.page(s)?.let(data.topicById::get)
        pinnedTopics=progress.savedTopics(s).intersect(data.topicById.keys)
        todayRound=state.round
        session=null;lesson=null;book="";earlier=false;trail.clear();batchNonce=0
        examQuestion=null;activeLessonList=emptyList();showExam=false;showWeak=false
        reviewType=Review.Mistakes
        refresh()
        installed=true
        preload?.cancel()
        preload=viewModelScope.launch(Dispatchers.IO){
            // Leave the first layout and font resolution ahead of the bulk text scan.
            delay(1800)
            runCatching{ library.warm(s) }
        }
    }
    private fun refresh(){
        val midnight=LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val values=logMap.values
        stats=Stats(subject?.all?.size?:0,subject?.topics?.size?:0,values.count{it.times>0},
            values.sumOf{it.times},values.sumOf{it.hits},values.count{it.time>=midnight})
    }
    private var lastDay=LocalDate.now().toEpochDay()
    fun syncDate(){
        atlas.syncDay()
        val day=LocalDate.now().toEpochDay()
        if(installed&&lastDay!=day){coach.today();refresh();lastDay=day}
    }
    fun choose(s:Int) {
        if(s==course||busy||loading)return
        val filter=reviewType
        perform { loadSubject(s);reviewType=filter }
    }
    private fun perform(block:suspend ()->Unit){
        if(busy)return
        busy=true
        viewModelScope.launch{
            try{block()}catch(e:CancellationException){throw e}
            catch(_:android.database.sqlite.SQLiteFullException){alert="存储空间不足，未能保存，请清理空间后重试"}
            catch(e:Exception){alert=e.readable("操作未完成，请重试。")}
            finally{busy=false}
        }
    }
    fun home(tab:Screen){
        if(busy||loading)return
        stack.clear();screen=tab;resetChat();trail.clear()
    }
    fun push(next:Screen) { if(!busy&&!loading)navigate(next) }
    private fun navigate(next:Screen){if(screen!=next){stack+=screen;screen=next}}
    fun back(){
        if(busy||loading)return
        if(chatOpen){chatOpen=false;return}
        val from=screen
        if(from in listOf(Screen.AiPaper,Screen.MockHub,Screen.MistakeTopics)&&mocks.busy)return
        if(from==Screen.MockHub){mocks.pause();mocks.closePreview()}
        if(from==Screen.Classroom)classroom.leave()
        if(from==Screen.Question && trail.isNotEmpty()){
            val previous=trail.peekLast() ?: return
            perform {
                withContext(Dispatchers.IO){progress.save(course,previous,replace=true)}
                trail.removeLast(); checkpoint(previous); resetChat()
            }
            return
        }
        screen=stack.removeLastOrNull()?:Screen.Home
        if(from==Screen.Api&&askingFromConfig){askingFromConfig=false;chatOpen=true}
        if(from in listOf(Screen.Question,Screen.Lesson,Screen.AiPaper,Screen.RetryAi))resetChat()
    }
    private fun reuseDestination(next:Screen){
        val index=stack.indexOfLast{it==next}
        if(index<0)push(next) else{
            stack.subList(index,stack.size).clear()
            screen=next
            resetChat()
        }
    }
    internal fun showMocks(mode:Int=1,focus:FocusStat?=null){
        if(busy||loading||mocks.generating)return
        mocks.attach(subject?:return,mode,focus);reuseDestination(Screen.MockHub)
    }
    internal fun errorTopics(){
        if(busy||loading||mocks.generating)return
        mocks.attach(subject?:return);reuseDestination(Screen.MistakeTopics)
    }
    fun chapters(){
        if(busy||loading)return
        classroom.attach(subject?:return)
        push(Screen.Chapters)
    }
    internal fun teach(c:Chapter,n:Int){
        if(busy||loading||c.course!=course||n !in c.units.indices)return
        classroom.enter(c,n)
        push(Screen.Classroom)
    }
    fun papers(name:String){if(busy)return;category=name; push(Screen.PaperList)}
    fun review(mode:Review){if(busy)return;reviewType=mode;earlier=false;reviewKey++;home(Screen.Review)}
    fun practice(title:String,items:List<Spot>,pos:Int=0) {
        if(items.isEmpty()){alert="当前分组暂无可练习题目";return}
        perform {openQuestion(title,items,pos)}
    }
    fun practicePaper(p:ExamPaper,fromStart:Boolean=false) {
        perform {
            val (rows,choices)=withContext(Dispatchers.IO){
                library.paper(subject!!,p.id) to if(fromStart)emptyMap() else progress.paperChoices(course,p)
            }
            val start=if(fromStart)0 else (lastPos(p.id)-1).coerceIn(0,rows.lastIndex)
            openQuestion(p.title,rows,start,choices,paperId=p.id,restart=fromStart)
        }
    }
    fun quick(){
        val data=subject?:return
        val prior=records
        val next=data.eligible.filter { (prior[it.qid]?.times?:0)==0 }.shuffled().take(10)
        val add=if(next.size<10)(data.eligible-next.toSet()).shuffled().take(10-next.size) else emptyList()
        practice("随手练 10 题",next+add)
    }
    internal var batchNonce by mutableIntStateOf(0); private set
    fun todayPractice(){
        if(busy)return
        syncDate()
        if(subject==null)return
        val round=ongoingRound
        if(round!=null){
            perform{openQuestion("今日练习",round.items,round.next,round.picks,dailyDate=round.day)}
        }else newDaily(replace=false)
    }
    fun newDaily(replace:Boolean=true){
        if(busy)return
        syncDate()
        val data=subject?:return
        if(replace)batchNonce++
        val date=coach.day
        val nonce=batchNonce
        val goal=coach.goal
        val done=stats.today
        val current=records
        perform {
            val batch=withContext(Dispatchers.Default){dailyBatch(data,current,date,goal,done,nonce)}
            if(batch.spots.isEmpty())throw UserError("这一科暂无可推荐的题目，可以先看学习地图。")
            openQuestion("今日练习",batch.spots,0,dailyDate=date)
        }
    }
    fun resume(){
        val data=subject?:return
        if(lastTitle.isEmpty())return todayPractice()
        perform {
            val b=withContext(Dispatchers.IO){progress.restore(data)}
                ?:throw UserError("练习已变更，请从题库重新选题")
            val date=todayRound?.takeIf{r->b.title=="今日练习"&&r.day==coach.day&&r.items.map{it.qid}==b.slots.map{it.qid}}?.day
            openQuestion(b.title,b.slots,b.pos,b.attempts,false,b.paperId,dailyDate=date)
        }
    }
    private fun checkpoint(next:Session){
        session=next
        next.dailyRound()?.let{todayRound=it}
        lastTitle=next.title
        lastNumber=next.pos+1
        next.paperId?.let{pid->if(lastPositions[pid]!=next.spot.number)lastPositions=lastPositions+(pid to next.spot.number)}
    }
    private suspend fun openQuestion(title:String,rows:List<Spot>,index:Int,
                                    picks:Map<Int,String> = emptyMap(),replace:Boolean=true,paperId:String?=null,restart:Boolean=false,dailyDate:Long?=null){
        val item=withContext(Dispatchers.IO){
            val q=library.question(rows[index])
            val picked=picks[index]
            val v=Session(title,rows,index,q,picked?.takeIf(String::isNotEmpty),picked!=null,picks,paperId,dailyDate)
            progress.save(course,v,replace=replace,restart=restart)
            v
        }
        if(replace&&screen==Screen.Question)session?.let{
            if(trail.size>=6)trail.removeFirst()
            trail.addLast(it)
        }
        resetChat()
        checkpoint(item)
        navigate(Screen.Question)
        if(index+1<rows.size)viewModelScope.launch(Dispatchers.IO){runCatching{ library.question(rows[index+1]) }}
    }
    fun move(pos:Int){
        val current=session?:return
        if(pos !in current.slots.indices||pos==current.pos)return
        val cached=library.peek(current.slots[pos])
        if(cached==null){
            perform {openQuestion(current.title,current.slots,pos,current.attempts,false,current.paperId,dailyDate=current.dailyDate)}
            return
        }
        val choice=current.attempts[pos]
        val next=current.copy(pos=pos,question=cached,choice=choice?.takeIf{it.isNotEmpty()},revealed=choice!=null)
        perform {
            resetChat()
            withFeedback(current,next,{session=it}){
                withContext(Dispatchers.IO){progress.save(course,next)}
            }
            checkpoint(next)
            next.slots.getOrNull(pos+1)?.let{lookahead->viewModelScope.launch(Dispatchers.IO){runCatching{library.question(lookahead)}}}
        }
    }
    fun answer(key:String){
        val original=session?:return
        if(original.revealed||busy||screen!=Screen.Question)return
        val q=original.question
        val prior=logMap[q.qid]?:Record()
        val now=System.currentTimeMillis()
        val rec=prior.answer(key,q.answer,now)
        syncDate()
        val nextStats=stats.updated(prior,rec,LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
        val next=original.record(key)
        perform {
            // Show feedback in the next frame. Navigation stays locked until the write commits.
            resetChat()
            withFeedback(original,next,{session=it}){
                withContext(Dispatchers.IO){progress.save(course,next,selection=true,record=rec,today=nextStats.today)}
            }
            next.dailyRound()?.let{todayRound=it}
            logMap[q.qid]=rec;stats=nextStats
            coach.updateToday(stats.today)
        }
    }
    fun toggleAnswer(){
        val current=session?:return
        if(busy||screen!=Screen.Question)return
        val next=current.record(if(current.revealed)null else "")
        perform {
            withContext(Dispatchers.IO){progress.save(course,next,selection=true)}
            checkpoint(next)
            resetChat()
        }
    }
    fun star(){
        val id=session?.question?.qid?:return
        val r=logMap[id]?:Record()
        val next=r.copy(star=!r.star)
        perform {
            withContext(Dispatchers.IO){progress.favorite(course,id,next)}
            logMap[id]=next
        }
    }
    fun read(topic:Topic,topics:List<Topic> = subject!!.topics, selfTest:Boolean=false){
        perform {
            val l=withContext(Dispatchers.IO){library.lesson(topic)}
            lesson=l;lastLesson=topic;activeLessonList=topics;recall=selfTest
            progress.page(course,topic.id)
            resetChat()
            navigate(Screen.Lesson)
        }
    }
    fun exerciseDue(){
        syncDate()
        val items=coach.due(subject!!,records)
        if(items.isEmpty())return quick()
        practice("到期复习",items.take(goalLimit()))
    }
    private fun goalLimit()=coach.goal.coerceAtLeast(10)
    fun openExam(){
        if(busy)return
        val e=coach.exam
        if(e!=null&&!e.finished){examPage(e.pos);return}
        showExam=true
        push(Screen.Plan)
    }
    fun recallBatch(){
        val data=subject?:return
        val cards=coach.dueCards(data).ifEmpty{data.topics.shuffled().take(10)}
        if(cards.isNotEmpty())read(cards.first(),cards,true)
    }
    fun challenge(n:Int){
        if(busy||n !in listOf(10,20,50,100)||coach.exam?.finished==false)return
        val ids=subject!!.eligible.shuffled().take(n).map{it.qid}
        coach.saveExam(Exam(ids,System.currentTimeMillis()+n*72_000L))
        examPage(0)
    }
    fun examPage(pos:Int){
        val e=coach.exam?:return
        if(e.finished){push(Screen.Result);return}
        if(pos !in e.ids.indices)return
        perform {
            val spot=subject!!.byId.getValue(e.ids[pos])
            val next=withContext(Dispatchers.IO){library.question(spot)}
            val now=coach.exam?:return@perform
            if(now.finished)return@perform
            coach.saveExam(now.copy(pos=pos))
            examQuestion=next
            navigate(Screen.Exam)
        }
    }
    fun examSelect(choice:String){
        val e=coach.exam?:return
        if(e.finished||busy||System.currentTimeMillis()>=e.until)return
        coach.saveExam(e.copy(picks=e.picks+(e.pos to choice)))
    }
    fun finishExam(){
        val e=coach.exam?:return
        if(e.finished||busy)return
        perform {
            val old=records
            val (next,updates)=withContext(Dispatchers.IO){
                val keys=e.ids.map(subject!!.keys::getValue)
                val result=e.copy(finished=true,keys=keys)
                val now=System.currentTimeMillis()
                val changes=e.picks.entries.associate{(n,key)->
                    val id=e.ids[n]
                    id to (old[id]?:Record()).answer(key,keys[n],now)
                }
                val start=LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val today=old.count{it.value.time>=start}+changes.keys.count{(old[it]?.time?:0)<start}
                progress.finish(course,result,changes,today)
                result to changes
            }
            logMap.putAll(updates);refresh();coach.updateToday(stats.today)
            coach.saveExam(next)
            if(screen==Screen.Exam)screen=Screen.Result
        }
    }
    fun reviewExam(missedOnly:Boolean,start:Int=0){
        val e=coach.exam?:return
        val data=subject!!.byId
        val items=e.ids.indices.filter{!missedOnly||e.picks[it]!=e.keys[it]}.map {
            data.getValue(e.ids[it]).copy(previous=e.picks[it]?:"未答")
        }
        practice("模拟复盘",items,start)
    }
    fun relatedQuestions(phrase:String){
        if(phrase.isBlank())return
        perform {
            val data=subject!!
            val excluded=session?.question?.qid
            val peers=data.byFocus[phrase].orEmpty().filter{it.qid!=excluded&&it.qid !in data.flags}
            val related=if(peers.isNotEmpty())peers.shuffled().take(10) else withContext(Dispatchers.IO){
                val ids=library.search(course,phrase)
                data.eligible.filter{it.qid in ids&&it.qid!=excluded}.shuffled().take(10)
            }
            if(related.isEmpty())throw UserError("暂时没有其他匹配题，可以换个关键词搜索")
            openQuestion("同考点 · "+phrase,related,0)
        }
    }
    fun openConfig(){
        if(busy)return
        if(chatOpen){chatOpen=false;askingFromConfig=true}
        push(Screen.Api)
    }
    fun saveConfig(url:String,model:String,key:String,remember:Boolean) {
        perform {
            withContext(Dispatchers.IO){vault.saveApi(url,model,key,remember)}
            if(classroom.chapter!=null)classroom.clearChat()
            api=vault.config()
            val prompt=if(askingFromConfig)draft else ""
            val before=reviewClip
            resetChat();draft=prompt;reviewClip=before
            busy=false
            back()
            alert="答疑服务已保存，尚未向服务发送内容"
        }
    }
    fun clearApi(){if(classroom.chapter!=null)classroom.clearChat();vault.forgetApi();api=vault.config();resetChat();alert="已清除服务和令牌"}
    private var reviewClip:ContextClip?=null
    internal fun discuss(q:AiItem,pick:String?){
        val id="mock:"+q.ref.objective.key+":"+q.ref.slot+":"+q.item.stem.hashCode()
        if(reviewClip?.id!=id)resetChat()
        val text=buildString{
            appendLine("模拟题为 AI 生成，请独立分析，发现矛盾时明确指出。")
            appendLine(q.item.stem)
            q.item.options.forEachIndexed{i,value->appendLine(('A'+i).toString()+". "+value)}
            appendLine("我的选择 "+(pick?:"未答"))
            appendLine("参考答案 "+q.item.key)
            appendLine("AI 解析 "+q.item.why)
            appendLine("出题依据 "+q.item.evidence)
        }
        reviewClip=ContextClip(id,q.ref.objective.label,text,emptyList(),true)
        chatOpen=true
    }
    fun currentClip()=when(screen){
        Screen.Lesson->lesson?.clip()
        Screen.Question->session?.clip()
        Screen.AiPaper,Screen.RetryAi->reviewClip
        else->null
    }
    fun stopSend(){
        ++generation
        val old=currentNetwork
        currentNetwork=null
        sendJob?.cancel()
        if(old!=null)viewModelScope.launch(Dispatchers.IO){old.cancel()}
        sending=false;sent=""
    }
    fun clearDiscussion(){val item=reviewClip;resetChat();reviewClip=item;chatOpen=true}
    fun resetChat(){
        stopSend()
        chatOpen=false;draft="";chat=emptyList();imageIndex=-1;chatError="";reviewClip=null
    }
    fun send() {
        val c=currentClip()?:return
        val req=draft.trim()
        if(sending||req.isEmpty())return
        val config=api
        if(config.url.isEmpty()||!config.hasKey){chatError="请先配置服务地址、模型和令牌";return}
        val history=chat.takeLast(4).flatMap { listOf(Message(true,it.question),Message(false,it.answer)) }
        val image=c.images.getOrNull(imageIndex)
        val net=Network()
        val gen=++generation
        currentNetwork=net;sending=true;sent=req;chatError=""
        sendJob=viewModelScope.launch {
            try {
                val reply=withContext(Dispatchers.IO) {
                    val token=vault.token(vault.apiName(config.url))
                    if(token.isEmpty())throw UserError("请先配置答疑令牌")
                    val imageData=image?.let { imageForMessage(library.image(it),it) }
                    ensureActive()
                    net.ask(config,token,c,history,req,imageData)
                }
                if(generation==gen){chat=(chat+Turn(req,reply)).takeLast(20);draft="";imageIndex=-1}
            } catch(e:CancellationException){throw e}
            catch(e:Exception){if(generation==gen)chatError=e.readable("未收到有效回复，请核对模型和接口协议")}
            finally{if(generation==gen){sending=false;sent="";currentNetwork=null}}
        }
    }

    private fun updateJob(block:suspend ()->String){
        if(checking)return
        updateStatus="";checking=true;updateProgress=0
        viewModelScope.launch {
            try { updateStatus=withContext(Dispatchers.IO){block()} }
            catch(e:Exception){updateStatus=e.readable("操作未完成，无法验证发布信息或安装包。")}
            finally{checking=false}
        }
    }
    fun checkRelease() {
        release=null
        updateJob {
            val next=Network().latest()
            if(next.code>BuildConfig.VERSION_CODE){
                release=next;"发现新版 "+next.version+" · "+(next.size/1024/1024)+" MB"
            } else if(next.code==BuildConfig.VERSION_CODE) "已是最新版本 "+next.version else "本机版本高于公开版本"
        }
    }
    fun getRelease(){
        val r=release?:return
        staged=""
        updateJob {
            Network().download(r){ src->
                staged=Updates.stage(context,src,r){updateProgress=it}
            }
            "安装包校验通过，可交给系统安装"
        }
    }
    fun importUpdate(uri:Uri){
        if(uri.scheme!="content")return
        staged=""
        updateJob {
            staged=context.contentResolver.openInputStream(uri)?.use { input ->
                Updates.stage(context,input,null){updateProgress=it}
            }?:throw UserError("未能读取安装包")
            "版本、包名和签名已核验"
        }
    }
    override fun onCleared(){
        currentNetwork?.cancel()
        mocks.close()
        classroom.close()
        vault.clearTemp()
        progress.close()
        library.close()
        super.onCleared()
    }
}
