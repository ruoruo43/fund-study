package app.lumos.fund

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*

enum class Screen { Bank, Read, PaperList, Collection, Question, Lesson, Finder, Settings, Update }

class StudyModel(app:Application):AndroidViewModel(app) {
    private val context: Application get() = getApplication()
    val library=Library(app)
    val progress=Progress(app)
    val notes = StudyNotes(app)
    internal val fonts=StudyFonts(app,viewModelScope){alert=it}
    var course by mutableIntStateOf(progress.course());private set
    var subject by mutableStateOf<SubjectData?>(null);private set
    var screen by mutableStateOf(Screen.Bank);private set
    private val stack=mutableListOf<Screen>()
    var loading by mutableStateOf(true);private set
    var installed by mutableStateOf(false);private set
    var percent by mutableIntStateOf(0);private set
    var alert by mutableStateOf<String?>(null)
    private val logMap=mutableStateMapOf<String,Record>()
    val records:Map<String,Record> get()=logMap.toMap()
    var lastPositions by mutableStateOf<Map<String,Int>>(emptyMap());private set
    var themeMode by mutableIntStateOf(progress.preference("theme").coerceIn(0,2));private set
    var readingSize by mutableIntStateOf(progress.preference("scale",18).coerceIn(15,26));private set
    var spacing by mutableIntStateOf(progress.preference("lineSpacing", 1).coerceIn(0, 2))
        private set
    fun changeSpacing(value: Int) {
        spacing = value.coerceIn(0, 2)
        progress.preferenceSet("lineSpacing", spacing)
    }
    private var preload: Job?=null
    private val trail=java.util.ArrayDeque<Session>()
    fun setTheme(mode:Int){themeMode=mode;progress.preferenceSet("theme",mode)}
    fun setReading(value:Int){readingSize=value.coerceIn(15,26);progress.preferenceSet("scale",readingSize)}
    fun lastPos(id:String)=lastPositions[id]?:1
    fun releaseImages(){preload?.cancel();viewModelScope.launch(Dispatchers.IO){library.trim()}}
    var category by mutableStateOf(Course.categories.first())
        private set
    var collection by mutableStateOf(QuestionGroup.Mistakes)
    var earlier by mutableStateOf(false)
    var session by mutableStateOf<Session?>(null);private set
    var lesson by mutableStateOf<Lesson?>(null);private set
    var activeLessonList by mutableStateOf<List<Topic>>(emptyList());private set
    var book by mutableStateOf("")
    var lastTitle by mutableStateOf("");private set
    var lastNumber by mutableIntStateOf(0);private set
    var lastLesson by mutableStateOf<Topic?>(null);private set
    var pinnedTopics by mutableStateOf<Set<String>>(emptySet());private set
    fun pinTopic(id:String){
        if(subject?.topicById?.containsKey(id)!=true)return
        val add=id !in pinnedTopics
        pinnedTopics=if(add)pinnedTopics+id else pinnedTopics-id
        progress.saveTopics(course,pinnedTopics)
        alert=if(add)"已加入我的重点" else "已取消重点标记"
    }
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
        val (data,state,savedNotes)=withContext(Dispatchers.IO){
            if(open){
                Updates.removeOld(context)
                if(!library.start { percent=it })return@withContext null
            }
            val contents=library.subject(s)
            val bundle=progress.load(contents)
            Triple(contents,bundle,notes.load(s))
        }?:return
        course=s;subject=data;logMap.clear();logMap.putAll(state.records)
        notes.select(s,savedNotes)
        progress.select(s)
        lastTitle=state.marker?.title.orEmpty()
        lastNumber=state.marker?.position?:0
        lastPositions=state.last
        lastLesson=progress.page(s)?.let(data.topicById::get)
        pinnedTopics=progress.savedTopics(s).intersect(data.topicById.keys)
        session = null
        lesson = null
        activeLessonList = emptyList()
        book = ""
        earlier = false
        trail.clear()
        installed=true
        preload?.cancel()
        preload=viewModelScope.launch(Dispatchers.IO){
            // Leave the first layout and font resolution ahead of the bulk text scan.
            delay(1800)
            runCatching{ library.warm(s) }
        }
    }
    fun choose(s: Int) {
        if (s == course || s !in Course.names || busy || loading) return
        perform { loadSubject(s) }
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
    fun selectTab(tab: Screen) {
        if (busy || loading || tab != Screen.Bank && tab != Screen.Read) return
        stack.clear()
        screen = tab
    }
    fun push(next:Screen) { if(!busy&&!loading)navigate(next) }
    private fun navigate(next:Screen){if(screen!=next){stack+=screen;screen=next}}
    fun back(){
        if(busy||loading)return
        val from=screen
        if(from==Screen.Question && trail.isNotEmpty()){
            val previous=trail.peekLast() ?: return
            perform {
                withContext(Dispatchers.IO){progress.save(course,previous,replace=true)}
                trail.removeLast(); checkpoint(previous)
            }
            return
        }
        screen=stack.removeLastOrNull()?:Screen.Bank
        if (from == Screen.Question) session = null
        if (from == Screen.Lesson) {
            lesson = null
            activeLessonList = emptyList()
        }
    }
    fun openCollection(group: QuestionGroup) {
        if (busy || loading) return
        earlier = false
        collection = group
        push(Screen.Collection)
    }
    fun papers(name:String){if(busy)return;category=name; push(Screen.PaperList)}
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
    fun quick() {
        val items = quickPractice(subject?.eligible ?: return, records)
        practice("随手练", items)
    }
    fun resume() {
        val data = subject ?: return
        perform {
            val saved = withContext(Dispatchers.IO) { progress.restore(data) }
                ?: throw UserError("练习已变更，请从题库重新选题")
            openQuestion(saved.title, saved.slots, saved.pos, saved.attempts, false, saved.paperId)
        }
    }
    private fun checkpoint(next:Session){
        session=next
        lastTitle=next.title
        lastNumber=next.pos+1
        next.paperId?.let{pid->if(lastPositions[pid]!=next.spot.number)lastPositions=lastPositions+(pid to next.spot.number)}
    }
    private suspend fun openQuestion(title:String,rows:List<Spot>,index:Int,
                                    picks:Map<Int,String> = emptyMap(),replace:Boolean=true,paperId:String?=null,restart:Boolean=false){
        val item=withContext(Dispatchers.IO){
            val q=library.question(rows[index])
            val picked=picks[index]
            val v=Session(title,rows,index,q,picked?.takeIf(String::isNotEmpty),picked!=null,picks,paperId)
            progress.save(course,v,replace=replace,restart=restart)
            v
        }
        if(replace&&screen==Screen.Question)session?.let{
            if(trail.size>=6)trail.removeFirst()
            trail.addLast(it)
        }
        checkpoint(item)
        navigate(Screen.Question)
        if(index+1<rows.size)viewModelScope.launch(Dispatchers.IO){runCatching{ library.question(rows[index+1]) }}
    }
    fun move(pos:Int){
        val current=session?:return
        if(pos !in current.slots.indices||pos==current.pos)return
        val cached=library.peek(current.slots[pos])
        if(cached==null){
            perform {openQuestion(current.title,current.slots,pos,current.attempts,false,current.paperId)}
            return
        }
        val choice=current.attempts[pos]
        val next=current.copy(pos=pos,question=cached,choice=choice?.takeIf{it.isNotEmpty()},revealed=choice!=null)
        perform {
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
        val next=original.record(key)
        perform {
            // Show feedback in the next frame. Navigation stays locked until the write commits.
            withFeedback(original,next,{session=it}){
                withContext(Dispatchers.IO){progress.save(course,next,selection=true,record=rec)}
            }
            logMap[q.qid]=rec
        }
    }
    fun toggleAnswer(){
        val current=session?:return
        if(busy||screen!=Screen.Question)return
        val next=current.record(if(current.revealed)null else "")
        perform {
            withContext(Dispatchers.IO){progress.save(course,next,selection=true)}
            checkpoint(next)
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
    fun read(topic:Topic,topics:List<Topic> = subject!!.topics){
        perform {
            val l=withContext(Dispatchers.IO){library.lesson(topic)}
            lesson=l;lastLesson=topic;activeLessonList=topics
            progress.page(course,topic.id)
            navigate(Screen.Lesson)
        }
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
        progress.close()
        library.close()
        super.onCleared()
    }
}
