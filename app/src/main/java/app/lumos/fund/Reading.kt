package app.lumos.fund

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.foundation.text.selection.SelectionContainer
import kotlinx.coroutines.*
import androidx.compose.ui.text.input.ImeAction

@Composable fun ReaderList(vm:StudyModel){
    val data=vm.subject!!
    var word by rememberSaveable { mutableStateOf("") }
    val results=topicSearch(vm,word)
    val visible=remember(results,vm.book,word,data){
        data.topics.filter { (vm.book.isEmpty()||it.doc==vm.book)&&(word.isBlank()||results?.contains(it.id)==true) }
    }
    var showBooks by remember{mutableStateOf(false)}
    val filter=data.books.firstOrNull{it.id==vm.book}
    Column(Modifier.fillMaxSize()){
        Column(Modifier.padding(start=16.dp,end=16.dp,bottom=8.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.weight(1f)){Heading("知识点",24)}
                TextButton(onClick={vm.push(Screen.Notes)}){Text("笔记")}
                TextButton(enabled=visible.isNotEmpty(),onClick={val cards=visible.shuffled().take(10);vm.read(cards.first(),cards,true)}){Text("随机自测")}
            }
            SearchBox(word,"检索讲义、公式和口诀"){word=it}
            Spacer(Modifier.height(7.dp))
            Box{
                Row(Modifier.fillMaxWidth().clickable{showBooks=true}.padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
                    Text(filter?.title?:"全部资料",fontWeight=FontWeight.SemiBold,color=Pine,modifier=Modifier.weight(1f))
                    Hint(visible.size.toString()+" 条")
                    Icon(Icons.Default.ArrowDropDown,"筛选资料",tint=Pine)
                }
                DropdownMenu(showBooks,{showBooks=false},containerColor=SurfaceBase){
                    DropdownMenuItem(text={Text("全部资料")},onClick={vm.book="";showBooks=false})
                    data.books.forEach { b->
                        DropdownMenuItem(text={Text(b.title+" · "+b.count)},onClick={vm.book=b.id;showBooks=false})
                    }
                }
            }
        }
        key(vm.book,word){
            LazyColumn(contentPadding=PaddingValues(16.dp,0.dp,16.dp,32.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                if(results==null&&word.isNotBlank())item{LinearProgressIndicator(Modifier.fillMaxWidth())}
                else if(visible.isEmpty())item{Placeholder("没有匹配的考点","可缩短关键词，或切换到全部资料。")}
                items(visible,key={it.id}){t->TopicItem(vm,t,visible)}
            }
        }
    }
}
@Composable private fun TopicItem(vm:StudyModel,t:Topic,visible:List<Topic>){
    val title=vm.subject!!.books.first{it.id==t.doc}.title
    val memory=vm.coach.memory[t.id]
    Group {
        EntryRow(t.title,(t.section.ifBlank{title})+" · "+t.pages,
            trailing=when{memory!=null&&memory.second<=vm.coach.day->"待复习";t.id in vm.coach.notes->"有笔记";else->""}){
            vm.read(t,visible)
        }
    }
}
@Composable fun LessonScreen(vm:StudyModel){
    val item=vm.lesson?:return
    var preview by remember(item.topic.id){mutableStateOf(false)}
    if(preview)References(vm,source=item){preview=false}
    val t=item.topic
    val list=vm.activeLessonList
    val idx=list.indexOf(t)
    val title=vm.subject!!.books.first{it.id==t.doc}.title
    var image by rememberSaveable(vm.preferText){mutableStateOf(!vm.preferText)}
    var options by remember{mutableStateOf(false)}
    if(options)ReadingOptions(vm){options=false}
    var ownWords by remember(t.id,vm.recall){mutableStateOf("")}
    var shown by remember(t.id,vm.recall){mutableStateOf(!vm.recall)}
    val memory=vm.coach.memory[t.id]
    var done by remember { mutableStateOf(false) }
    fun step(n:Int){
        if(n in list.indices)vm.read(list[n],list,vm.recall) else done=true
    }
    Column{
        Top(if(vm.recall)"回忆自测" else title,vm::back,(idx+1).toString()+" / "+list.size+"  ·  "+t.pages){
            TypeControl{options=true}
            NoteAction(vm,t.id)
            TextButton(onClick={vm.recall=!vm.recall;vm.resetChat()}){Text(if(vm.recall)"阅读" else "自测")}
        }
        key(t.id){LazyColumn(modifier=Modifier.weight(1f),contentPadding=PaddingValues(15.dp,8.dp,15.dp,26.dp),
            verticalArrangement=Arrangement.spacedBy(13.dp)) {
            item{
                WhiteCard {
                    val path=listOf(t.chapter,t.section,t.hint).filter{it.isNotBlank()&&it!=t.title}.distinct().joinToString(" › ")
                    if(path.isNotEmpty())Hint(path,Modifier.padding(bottom=7.dp),Pine)
                    Heading(t.title,22)
                    if(vm.recall&&!shown){
                        Spacer(Modifier.height(18.dp))
                        Hint("先回忆答案，再与讲义对照。")
                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(ownWords,{ownWords=it.take(600)},placeholder={Text("写下关键词或推导过程（可选）")},
                            minLines=3,maxLines=6,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(13.dp))
                        Hint("草稿仅用于本次对照，不会发送给 AI。",Modifier.padding(top=6.dp))
                        Spacer(Modifier.height(15.dp))
                        Primary("揭晓内容",{shown=true})
                    }else{
                        Spacer(Modifier.height(13.dp))
                        Row(verticalAlignment=Alignment.CenterVertically){
                            FilterChip(selected=!image,onClick={image=false},label={Text("文字")})
                            Spacer(Modifier.width(9.dp))
                            FilterChip(selected=image,onClick={image=true},label={Text("原版")})
                            Spacer(Modifier.weight(1f))
                            if(image)Hint("点图放大")
                        }
                        if(!image)Hint("识别文字可能有误，数字和公式请核对原版。",color=Amber)
                    }
                }
            }
            if(shown) {
                if(vm.recall&&ownWords.isNotBlank())item {
                    WhiteCard{
                        Hint("我的回忆",color=Pine)
                        Text(ownWords,lineHeight=25.sp)
                        TextButton(onClick={
                            val previous=vm.coach.notes[t.id].orEmpty()
                            val next=listOf(previous,ownWords.trim()).filter{it.isNotBlank()}.distinct().joinToString("\n")
                            if(next.length>3000)vm.alert="笔记已满，请先整理原笔记" else {vm.coach.note(t.id,next);vm.alert="已存入笔记"}
                        }){Text("存入本机笔记")}
                    }
                }
                if(image)itemsIndexed(item.images){n,part->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White).padding(9.dp)){
                        StudyImage(vm,part,n)
                    }
                }else readingBlocks(item,vm.readingSize)
                if(!vm.recall)item{
                    OutlinedButton(onClick={preview=true},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(14.dp)){
                        Icon(StudyIcons.quiz,null,modifier=Modifier.size(19.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("练习相关试题")
                    }
                }
                if(t.id in vm.coach.notes)item {MyNote(vm,t.id)}
                item{
                    val due=memory?.let{java.time.LocalDate.ofEpochDay(it.second)}
                    if(due!=null)Hint("下次复习  "+due)
                    else if(vm.recall)Hint("还不熟的考点今天再练。掌握后会延长复习间隔。")
                }
            }
        }}
        Row(Modifier.fillMaxWidth().background(SurfaceBase).padding(start=14.dp,end=if(vm.recall)14.dp else 99.dp,top=10.dp,bottom=10.dp),horizontalArrangement=Arrangement.spacedBy(9.dp)){
            if(vm.recall&&shown){
                OutlinedButton(onClick={vm.coach.rate(t.id,false);step(idx+1)},modifier=Modifier.weight(1f)){Text("还不熟 · 今天")}
                Button(onClick={vm.coach.rate(t.id,true);step(idx+1)},modifier=Modifier.weight(1f)){Text("已掌握 · "+reviewDelay(((memory?.first?:0)+1).coerceAtMost(5))+" 天后")}
            }else{
                OutlinedButton(onClick={step(idx-1)},enabled=idx>0,modifier=Modifier.weight(1f)){Text("上一个")}
                Button(onClick={step(idx+1)},modifier=Modifier.weight(1f)){Text(if(idx==list.lastIndex)"完成" else "下一个")}
            }
        }
    }
    if(done)AlertDialog(onDismissRequest={done=false},title={Text("本组已看完")},
        text={Text(if(vm.recall)"你的自测结果已纳入本机复习计划。" else "已保留最后阅读的位置。")},
        confirmButton={TextButton({vm.back()}){Text("返回")}},dismissButton={TextButton({done=false;step(0)}){Text("再看一次")}})
}
@Composable private fun topicSearch(vm:StudyModel,word:String):Set<String>?{
    val subject=vm.course
    val ids by key(subject,word){produceState<Set<String>?>(null,subject,word){
        if(word.isBlank())value=emptySet() else {
            delay(75)
            value=withContext(Dispatchers.IO){vm.library.findTopics(subject,word)}
        }
    }}
    return ids
}

@Composable fun FinderScreen(vm:StudyModel){
    var word by rememberSaveable {mutableStateOf("")}
    val data=vm.subject!!
    var error by remember(word){ mutableStateOf(false) }
    val results by key(word,data.course){produceState<ResultSet?>(null,word,data.course) {
        if(word.isNotBlank())try {
            if(word.length<=1)delay(80) else delay(32)
            value=withContext(Dispatchers.IO){vm.library.results(data,word)}
        }catch(e:CancellationException){throw e}
        catch(_:Exception){error=true}
    }}
    val topics=results?.lessons.orEmpty()
    val questions=results?.queries.orEmpty()
    var selected by rememberSaveable{mutableIntStateOf(0)}
    Column{
        Top("搜索",vm::back,Course.names.getValue(vm.course))
        Column(Modifier.padding(horizontal=16.dp)){
            SearchBox(word,"搜题或考点，空格分隔关键词"){word=it}
            Spacer(Modifier.height(10.dp))
            if(word.isNotBlank() && results!=null)ChipRail(listOf("试题 "+questions.size,"考点 "+topics.size),selected){selected=it}
            else if(word.isNotBlank()){
                if(error)Hint("未能完成检索，请重新输入关键词。",color=Coral) else LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                Subhead("常用关键词")
                val words=if(vm.course==1)listOf("基金概述","申购","合规管理","信息披露") else listOf("估值","募集","投资退出","DPI","内部收益率")
                ChipRail(words,-1){word=words[it]}
            }
        }
        if(word.isNotBlank()&&results!=null)key(word,selected){
            LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(10.dp)){
                if(selected==0) {
                    if(questions.isNotEmpty())item{Primary("练习匹配的 "+questions.size+" 道题",{vm.practice("搜题练习",questions)})}
                    else item{Placeholder("没有匹配的试题")}
                    itemsIndexed(questions,key={_,q->q.qid}){i,r->Group{EntryRow(r.short,r.hint){vm.practice("搜题练习",questions,i)}}}
                }else{
                    if(topics.isEmpty())item{Placeholder("没有匹配的考点")}
                    items(topics,key={it.id}){topic->TopicItem(vm,topic,topics)}
                }
            }
        }
    }
}

@Composable fun NotesScreen(vm:StudyModel){
    val data=vm.subject!!
    val notes=vm.coach.notes
    val questions=remember(notes){data.all.filter{it.qid in notes}}
    val lessons=remember(notes){data.topics.filter{it.id in notes}}
    Column{
        Top("我的笔记",vm::back,Course.label(vm.course)+" · "+notes.size+" 条")
        LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(12.dp)){
            if(notes.isEmpty())item{Placeholder("暂时没有笔记","从题目或考点右上角的铅笔开始记录。")}
            if(lessons.isNotEmpty())item{Subhead("知识点")}
            items(lessons){t->Group{EntryRow(t.title,notes.getValue(t.id)){vm.read(t,lessons)}}}
            if(questions.isNotEmpty())item{Subhead("试题")}
            itemsIndexed(questions){i,q->Group{EntryRow(q.short,notes.getValue(q.qid)){vm.practice("笔记复习",questions,i)}}}
        }
    }
}

@Composable fun ReviewScreen(vm:StudyModel){
    val d=vm.subject!!
    val mode=vm.reviewType
    val names=listOf("本地错题","收藏","重复错题","高频错题","高频重合","我的错题")
    val current=if(vm.earlier)d.earlier else d.review
    val local=vm.records
    val list=remember(d,mode,local,current){when(mode){
        Review.Mistakes->d.all.filter{local[it.qid]?.pending==true}.sortedByDescending{local[it.qid]?.wrong}
        Review.Bookmarks->d.all.filter{local[it.qid]?.star==true}
        Review.Repeated->current.history.filter{it.wrong>=2}.map{it.spot}
        Review.High->d.review.high
        Review.Intersection->current.history.filter{it.high}.map{it.spot}
        Review.History->current.history.map{it.spot}
    }}
    val history=current.history
    val historyIndex=remember(current){history.associateBy{it.spot.qid}}
    val due=remember(local,vm.coach.day){vm.coach.due(d,local)}
    val cards=remember(vm.coach.memory,vm.coach.day){vm.coach.dueCards(d)}
    val namesAndCounts=remember(current,local,d){
        listOf(local.values.count{it.pending},local.values.count{it.star},history.count{it.wrong>=2},
            d.review.high.size,history.count{it.high},history.size)
    }
    var summary by rememberSaveable{mutableStateOf(false)}
    val title=names[mode.ordinal]
    val groupCount=remember(current){history.map{it.record}.distinct().size}
    val listState=rememberLazyListState()
    LaunchedEffect(vm.reviewKey){if(vm.reviewKey>0)listState.scrollToItem(0)}
    LazyColumn(state=listState,contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(10.dp)){
        item{
            Row(verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.weight(1f)){Heading("复习",24)}
                TextButton({vm.push(Screen.Notes)}){Text("笔记")}
                TextButton({vm.push(Screen.Plan)}){Text("学习计划")}
            }
        }
        item{
            Column(Modifier.fillMaxWidth().clip(cardShape).background(Mist).padding(16.dp)){
                Text("今日到期",color=Pine,fontWeight=FontWeight.Bold,fontSize=16.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    Column(Modifier.weight(1f)){
                        Text(due.size.toString()+" 道题",fontWeight=FontWeight.Bold,fontSize=21.sp,color=Ink)
                        TextButton({if(due.isEmpty())vm.todayPractice() else vm.exerciseDue()},contentPadding=PaddingValues(horizontal=0.dp)){
                            Text(if(due.isEmpty())"去做今日练习" else "开始到期复习")
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,null,Modifier.size(18.dp))
                        }
                    }
                    Column(Modifier.weight(1f)){
                        Text(cards.size.toString()+" 条考点",fontWeight=FontWeight.Bold,fontSize=21.sp,color=Ink)
                        TextButton(vm::recallBatch,contentPadding=PaddingValues(horizontal=0.dp)){
                            Text(if(cards.isEmpty())"随机自测" else "开始考点复习")
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,null,Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        item {
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("复习清单",fontWeight=FontWeight.Bold,fontSize=18.sp,modifier=Modifier.weight(1f))
                TextButton({summary=!summary}){Text(if(summary)"收起分布" else "错题分布")}
            }
            if(summary)WhiteCard{
                val max=current.chapters.maxOfOrNull{it.second}?.coerceAtLeast(1)?:1
                Hint("站内"+(if(vm.earlier)"交卷前" else "当前")+"共 $groupCount 条记录，按小问拆成 "+history.size+" 题。")
                current.chapters.forEach{(name,n)->
                    Row(Modifier.fillMaxWidth().padding(top=12.dp,bottom=5.dp)){
                        Text(name,Modifier.weight(1f),fontSize=14.sp)
                        Text("$n",fontWeight=FontWeight.SemiBold,color=Pine)
                    }
                    LinearProgressIndicator(progress={n.toFloat()/max},modifier=Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),trackColor=Mist)
                }
            }
        }
        item{
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                for(row in 0..1)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    repeat(3){i->
                        val n=i+row*3
                        val active=mode.ordinal==n
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(15.dp))
                            .background(if(active)Pine else SurfaceBase).clickable{vm.reviewType=Review.entries[n]}
                            .padding(vertical=11.dp,horizontal=5.dp),horizontalAlignment=Alignment.CenterHorizontally){
                            Text(namesAndCounts[n].toString(),color=if(active)OnPine else Ink,fontSize=21.sp,fontWeight=FontWeight.SemiBold)
                            Text(names[n],fontSize=13.sp,color=if(active)OnPine else Muted)
                        }
                    }
                }
            }
        }
        item{
            if(mode in listOf(Review.History,Review.Intersection,Review.Repeated)){
                ChipRail(listOf("当前错题","交卷前记录"),if(vm.earlier)1 else 0){vm.earlier=it==1}
                Spacer(Modifier.height(10.dp))
            }
            Hint(when(mode){
                Review.Mistakes->"本机做错的题，连续答对两次后自动移出。"
                Review.Bookmarks->"练习时点心形图标收藏题目。"
                Review.Repeated->"站内累计错过两次及以上的题。"
                Review.High->"站内目录 "+d.highCount+" 题，实际练习 "+d.review.high.size+" 题。"
                Review.Intersection->"同时出现在站内个人错题与高频错题中的题。"
                Review.History->"站内 "+groupCount+" 条记录，按小问拆成 "+history.size+" 题。"
            })
        }
        if(list.isNotEmpty())item {Primary("开始练习 · "+list.size+" 题",{vm.practice(title,list)})}
        else item {
            Placeholder(if(mode==Review.Mistakes)"暂时没有待巩固的本地错题" else "暂无符合条件的题目")
            if(mode==Review.Mistakes)OutlinedButton(onClick={vm.reviewType=Review.History},modifier=Modifier.fillMaxWidth()){Text("查看站内个人错题")}
        }
        itemsIndexed(list,key={i,sp->mode.name+"-"+i+"-"+sp.qid}){i,sp->
            val r=historyIndex[sp.qid]
            val info=when(mode){
                Review.Mistakes->"本机错 "+local[sp.qid]?.wrong+" 次 · 连续答对 "+local[sp.qid]?.streak+" 次"
                Review.Bookmarks->sp.hint
                Review.High->sp.hint+if(r!=null)" · 个人错题" else ""
                else->if(r==null)sp.hint else r.day+" · 错 "+r.wrong+" 次"+if(r.high)" · 高频" else ""
            }
            Group{EntryRow(sp.short,info){vm.practice(title,list,i)}}
        }
    }
}
