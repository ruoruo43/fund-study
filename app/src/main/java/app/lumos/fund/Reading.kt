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

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup

private fun titleOf(book:Book):String=when {
    "易混" in book.title->"易混考点"
    "口诀" in book.title->"口诀记忆"
    "速记" in book.title->"速记手册"
    "数字" in book.title->"数字汇总"
    "计算" in book.title->"计算专项"
    "总结" in book.title->"考点总结"
    "汇总" in book.title->"考点汇总"
    else->book.title
}

@Composable private fun BookCover(title:String,count:Int,index:Int,selected:Boolean,onClick:()->Unit){
    val colors=listOf(Pine,Plum,Ocean,Good,Amber,Coral)
    val bases=listOf(Mist,lilac,Sky,RightBg,cream,Peach)
    val icons=listOf(StudyIcons.libraryBig,StudyIcons.lightbulb,StudyIcons.cards,StudyIcons.notebookPen,StudyIcons.target,StudyIcons.bookOpenCheck)
    val tint=if(selected)Color.White else colors[index%colors.size]
    val background=if(selected)Brush.linearGradient(listOf(Color(0xff6572fd),Color(0xff4548da)))
        else Brush.linearGradient(listOf(bases[index%bases.size],bases[index%bases.size]))
    val cover=RoundedCornerShape(5.dp,13.dp,13.dp,5.dp)
    Box(Modifier.width(102.dp).heightIn(min=110.dp).clip(cover).background(background)
        .selectable(selected,role=Role.Tab,onClick=onClick)){
        Box(Modifier.matchParentSize().padding(start=6.dp)){
            Box(Modifier.width(1.dp).fillMaxHeight().background(tint.copy(alpha=.17f)))
        }
        Column(Modifier.padding(start=14.dp,top=13.dp,end=7.dp,bottom=13.dp)){
            Icon(icons[index%icons.size],null,Modifier.size(22.dp),tint=tint)
            Spacer(Modifier.height(16.dp))
            Text(title,color=tint,fontSize=15.sp,lineHeight=21.sp,fontWeight=FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text("$count 条",fontSize=12.sp,lineHeight=17.sp,color=tint)
        }
    }
}

@Composable fun ReaderList(vm:StudyModel){
    val data=vm.subject!!
    var word by rememberSaveable{mutableStateOf("")}
    val results=topicSearch(vm,word)
    val marked=vm.book=="@pinned"
    val bookmarks=vm.pinnedTopics
    val visible=remember(results,vm.book,word,data,bookmarks){
        data.topics.filter{(if(marked)it.id in bookmarks else vm.book.isEmpty()||it.doc==vm.book)&&(word.isBlank()||results?.contains(it.id)==true)}
    }
    val narrow=compactStudyWidth()
    val filter=data.books.firstOrNull{it.id==vm.book}
    val shelf=rememberLazyListState()
    val scope=rememberCoroutineScope()
    Column(Modifier.fillMaxSize()){
        Column(Modifier.fillMaxWidth().padding(horizontal=19.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.weight(1f)){Heading("知识点",if(narrow)23 else 27)}
                Tool(StudyIcons.notebookPen,"笔记"){vm.push(Screen.Notes)}
                TextButton(onClick=vm::chapters,contentPadding=PaddingValues(3.dp)){Text("AI 带学",fontSize=14.sp)}
                val selfTest:()->Unit={
                    val batch=visible.shuffled().take(10)
                    if(batch.isNotEmpty())vm.read(batch.first(),batch,true)
                }
                if(narrow)IconButton(onClick=selfTest,enabled=visible.isNotEmpty()){Icon(StudyIcons.cards,"随机自测",tint=Pine)}
                else TextButton(enabled=visible.isNotEmpty(),contentPadding=PaddingValues(horizontal=3.dp),onClick=selfTest){
                    Icon(StudyIcons.cards,null,Modifier.size(17.dp));Spacer(Modifier.width(5.dp));Text("随机自测",fontSize=14.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            SearchBox(word,if(narrow)"搜索讲义与口诀" else "在讲义里搜考点、公式和口诀"){word=it}
        }
        key(vm.book,word){
            LazyColumn(contentPadding=PaddingValues(top=16.dp,bottom=28.dp)){
                if(word.isEmpty())item{
                    Column(Modifier.padding(horizontal=19.dp)){
                        StudyLine("学习地图","按考纲看图、回忆和做实验",StudyIcons.layoutGrid){vm.openAtlas()}
                        Spacer(Modifier.height(10.dp))
                    }
                }
                if(word.isEmpty())item{
                    LazyRow(Modifier.fillMaxWidth().selectableGroup(),state=shelf,
                        contentPadding=PaddingValues(horizontal=19.dp),horizontalArrangement=Arrangement.spacedBy(11.dp)){
                        item{BookCover("全部资料",data.topics.size,0,filter==null&&!marked){vm.book=""}}
                        if(bookmarks.isNotEmpty()||marked)item{BookCover("我的重点",bookmarks.size,3,marked){vm.book=if(marked)"" else "@pinned"}}
                        itemsIndexed(data.books,key={_,book->book.id}){i,book->
                            BookCover(titleOf(book),book.count,i+1,filter==book){
                                vm.book=if(book==filter)"" else book.id
                                scope.launch{shelf.animateScrollToItem(i)}
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                if(word.isEmpty())item{
                    Box(Modifier.padding(horizontal=20.dp)){
                        StudyLine("考纲与更新","2026 年修订 · 查看变化及补充说明",StudyIcons.fileText){vm.push(Screen.Outline)}
                    }
                }
                item{
                    Row(Modifier.fillMaxWidth().padding(horizontal=20.dp).heightIn(min=46.dp),verticalAlignment=Alignment.CenterVertically){
                        Text(if(marked)"我的重点" else filter?.title?:if(word.isEmpty())"全部考点" else "搜索结果",Modifier.weight(1f),
                            color=Ink,fontSize=17.sp,lineHeight=25.sp,fontWeight=FontWeight.Bold)
                        if(filter!=null||marked)TextButton(onClick={vm.book="";scope.launch{shelf.scrollToItem(0)}},contentPadding=PaddingValues(2.dp)){Text("全部资料",fontSize=14.sp)}
                        else Hint("${visible.size} 条")
                    }
                }
                if(results==null&&word.isNotBlank())item{LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal=19.dp))}
                else if(visible.isEmpty())item{
                    if(marked&&word.isEmpty())Placeholder("还没有标记重点","阅读时点标题旁的书签，把不熟的考点收在这里。")
                    else Placeholder("没有匹配的考点","可以缩短关键词，或切换到全部资料。")
                }
                items(visible,key={it.id}){t->Box(Modifier.padding(horizontal=19.dp)){TopicItem(vm,t,visible)}}
            }
        }
    }
}
@Composable private fun TopicItem(vm:StudyModel,t:Topic,visible:List<Topic>){
    val book=vm.subject!!.books.first{it.id==t.doc}
    val due=vm.coach.memory[t.id]?.second?.let{it<=vm.coach.day}==true
    val label=when{due->"待复习";t.id in vm.pinnedTopics->"重点";t.id in vm.coach.notes->"有笔记";else->""}
    Column{
        Row(Modifier.fillMaxWidth().clip(controlShape).clickable{vm.read(t,visible)}.padding(vertical=14.dp),
            verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f).padding(end=12.dp)){
                Text(t.title,color=Ink,fontSize=16.sp,lineHeight=25.sp,fontWeight=FontWeight.Medium,maxLines=3,overflow=TextOverflow.Ellipsis)
                Text(t.section.ifBlank{titleOf(book)}+" · "+t.pages,Modifier.padding(top=5.dp),
                    fontSize=13.sp,lineHeight=19.sp,maxLines=2,overflow=TextOverflow.Ellipsis,color=Muted)
            }
            if(label.isNotEmpty())Hint(label,Modifier.padding(end=8.dp),if(due)Coral else Pine)
            Icon(StudyIcons.chevronRight,null,Modifier.size(17.dp),tint=Muted)
        }
        HorizontalDivider(color=Line,thickness=.7.dp)
    }
}

@Composable fun LessonScreen(vm:StudyModel){
    val item=vm.lesson?:return
    var preview by remember(item.topic.id){mutableStateOf(false)}
    if(preview)References(vm,source=item){preview=false}
    val t=item.topic
    val list=vm.activeLessonList
    val idx=list.indexOf(t)
    val title=Course.label(vm.course)+" · "+titleOf(vm.subject!!.books.first{it.id==t.doc})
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
        Track((idx+1f)/list.size.coerceAtLeast(1),height=4)
        key(t.id,vm.recall){
            val last=remember(t.id){if(vm.recall)0L else vm.progress.readingPosition(t.id)}
            val state=rememberLazyListState((last ushr 32).toInt().coerceIn(0,item.sections.size+2),last.toInt().coerceIn(0,100000))
            if(!vm.recall){
                DisposableEffect(t.id,state){onDispose{
                    if(state.layoutInfo.totalItemsCount>0)vm.progress.keepReadingPosition(t.id,state.firstVisibleItemIndex,state.firstVisibleItemScrollOffset)
                }}
                LaunchedEffect(t.id,state){
                    snapshotFlow{state.isScrollInProgress}.collect{moving->
                        if(!moving&&state.layoutInfo.totalItemsCount>0)
                            vm.progress.keepReadingPosition(t.id,state.firstVisibleItemIndex,state.firstVisibleItemScrollOffset)
                    }
                }
            }
            LazyColumn(state=state,modifier=Modifier.weight(1f),contentPadding=PaddingValues(19.dp,13.dp,19.dp,28.dp),
            verticalArrangement=Arrangement.spacedBy(13.dp)) {
            item{
                Column(Modifier.fillMaxWidth()) {
                    val path=listOf(t.chapter,t.section,t.hint).filter{it.isNotBlank()&&it!=t.title}.distinct().joinToString(" › ")
                    if(path.isNotEmpty())Hint(path,Modifier.padding(bottom=7.dp),Pine)
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f).padding(end=7.dp)){
                            val expanded=t.title.replace('（','(').replace('）',')')
                            val base=expanded.substringBefore('(').trim()
                            val extra=expanded.substringAfter('(',"").removeSuffix(")").trim()
                            if(expanded.count{it=='('}==1&&expanded.endsWith(")")&&base.length>=3&&extra.length>=6){
                                Heading(base,24);Hint(extra,Modifier.padding(top=4.dp))
                            }else Heading(t.title,23)
                        }
                        val saved=t.id in vm.pinnedTopics
                        IconButton(onClick={vm.pinTopic(t.id)},modifier=Modifier.size(48.dp)){
                            Box(Modifier.size(37.dp).background(if(saved)cream else Wash,CircleShape),contentAlignment=Alignment.Center){
                                Icon(StudyIcons.bookmark,if(saved)"取消重点" else "标为重点",Modifier.size(20.dp),tint=if(saved)Amber else Muted)
                            }
                        }
                    }
                    if(!vm.recall||shown)HorizontalDivider(Modifier.padding(top=10.dp),color=Line)
                    if(vm.recall&&!shown){
                        Spacer(Modifier.height(18.dp))
                        Hint("先回忆答案，再与讲义对照。")
                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(ownWords,{ownWords=it.take(600)},placeholder={Text("写下关键词或推导过程（可选）")},
                            minLines=3,maxLines=6,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(13.dp))
                        Hint("草稿仅用于本次对照，不会发送给 AI。",Modifier.padding(top=6.dp))
                        Spacer(Modifier.height(15.dp))
                        Primary("揭晓内容",{shown=true})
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
                readingBlocks(item,vm.readingSize)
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
        HorizontalDivider(color=Line)
        Row(Modifier.fillMaxWidth().background(Paper).padding(start=15.dp,end=if(vm.recall)15.dp else 80.dp,top=11.dp,bottom=11.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)){
            if(vm.recall&&shown){
                OutlinedButton(onClick={vm.coach.rate(t.id,false);step(idx+1)},modifier=Modifier.weight(1f).heightIn(min=50.dp),shape=controlShape,contentPadding=PaddingValues(5.dp)){Text("还不熟 · 今天")}
                Button(onClick={vm.coach.rate(t.id,true);step(idx+1)},modifier=Modifier.weight(1f).heightIn(min=50.dp),shape=controlShape,contentPadding=PaddingValues(5.dp)){Text("已掌握 · "+reviewDelay(((memory?.first?:0)+1).coerceAtMost(5))+" 天后")}
            }else{
                OutlinedButton(onClick={step(idx-1)},enabled=idx>0,modifier=Modifier.weight(1f).heightIn(min=50.dp),shape=controlShape,contentPadding=PaddingValues(5.dp)){Text("上一个")}
                Button(onClick={step(idx+1)},modifier=Modifier.weight(1f).heightIn(min=50.dp),shape=controlShape,contentPadding=PaddingValues(5.dp)){Text(if(idx==list.lastIndex)"完成" else "下一个")}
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
    val course=vm.course
    LaunchedEffect(course){withContext(Dispatchers.IO){runCatching{vm.library.warm(course)}}}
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
                    itemsIndexed(questions,key={_,q->q.qid}){i,r->TrainingRow(r.short,r.hint){vm.practice("搜题练习",questions,i)}}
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
            items(lessons){t->TrainingRow(t.title,notes.getValue(t.id)){vm.read(t,lessons)}}
            if(questions.isNotEmpty())item{Subhead("试题")}
            itemsIndexed(questions){i,q->TrainingRow(q.short,notes.getValue(q.qid)){vm.practice("笔记复习",questions,i)}}
        }
    }
}

@Composable private fun TrainingRow(title:String,meta:String,action:()->Unit){
    Column{
        Row(Modifier.fillMaxWidth().clip(controlShape).clickable(onClick=action).padding(vertical=13.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f).padding(end=13.dp)){
                Text(title,fontSize=16.sp,color=Ink,lineHeight=25.sp,fontWeight=FontWeight.Medium,maxLines=3,overflow=TextOverflow.Ellipsis)
                if(meta.isNotEmpty())Text(meta,Modifier.padding(top=5.dp),fontSize=13.sp,color=Muted,lineHeight=19.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
            }
            Icon(StudyIcons.chevronRight,null,Modifier.size(17.dp),tint=Muted)
        }
        HorizontalDivider(color=Line,thickness=.7.dp)
    }
}

@Composable private fun DueItem(n:Int,what:String,action:String,icon:ImageVector,ink:Color,base:Color,click:()->Unit){
    Column(Modifier.fillMaxWidth().clip(cardShape).background(base).clickable(onClick=click).padding(horizontal=15.dp,vertical=15.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Icon(icon,null,Modifier.size(19.dp),tint=ink);Spacer(Modifier.width(6.dp))
            Text(what,fontSize=14.sp,fontWeight=FontWeight.Medium,color=ink)
        }
        Text(n.toString(),Modifier.padding(vertical=6.dp),color=Ink,fontWeight=FontWeight.Bold,fontSize=30.sp,lineHeight=36.sp)
        Row(verticalAlignment=Alignment.CenterVertically){
            Text(action,color=ink,fontSize=14.sp,fontWeight=FontWeight.Medium,modifier=Modifier.weight(1f))
            Icon(StudyIcons.arrowRight,null,Modifier.size(16.dp),tint=ink)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val family=when(mode){Review.Mistakes->0;Review.Bookmarks->1;else->2}
    val station=listOf(Review.History,Review.High,Review.Intersection,Review.Repeated)
    LazyColumn(state=listState,contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(10.dp)){
        item{
            Row(verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.weight(1f)){Heading("复习",27)}
                Tool(StudyIcons.notebookPen,"笔记"){vm.push(Screen.Notes)}
                TextButton(onClick={vm.push(Screen.Plan)},contentPadding=PaddingValues(3.dp)){Text("学习计划",fontSize=14.sp)}
            }
        }
        item{
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Box(Modifier.weight(1f)){
                    DueItem(due.size,"到期试题",if(due.isEmpty())"今日练习" else "开始复习",StudyIcons.review,Pine,Mist){
                        if(due.isEmpty())vm.todayPractice()else vm.exerciseDue()
                    }
                }
                Box(Modifier.weight(1f)){
                    DueItem(cards.size,"待回忆考点",if(cards.isEmpty())"随机自测" else "回忆自测",StudyIcons.cards,Plum,lilac,vm::recallBatch)
                }
            }
        }
        item{
            if(vm.atlas.ready){
                val plan=atlasRoute(vm.atlas,StudyAtlas.book(vm.course))
                val count=plan.due.size
                StudyLine("图解回忆",if(count>0)"待回忆 "+count+" 张 · 自评单独记录" else "暂无到期卡片 · 查看学习地图",
                    StudyIcons.cards,Good,RightBg){vm.openAtlas(round=count>0)}
                HorizontalDivider(color=Line)
            }
            StudyLine("高频错误知识点","题库练习与 AI 模考 · 按知识点统计",StudyIcons.graph,Coral,Peach){vm.errorTopics()}
            HorizontalDivider(color=Line)
            Subhead("复习清单","错题分布"){summary=true}
        }
        item{
            Row(Modifier.fillMaxWidth().selectableGroup().clip(controlShape).background(Wash).padding(4.dp)){
                listOf("本地错题","收藏","站内错题").forEachIndexed{i,label->
                    val selected=family==i
                    Box(Modifier.weight(1f).heightIn(min=48.dp).clip(RoundedCornerShape(11.dp))
                        .background(if(selected)SurfaceBase else Color.Transparent).selectable(selected,role=Role.Tab,onClick={
                            vm.reviewType=when(i){0->Review.Mistakes;1->Review.Bookmarks;else->Review.History}
                            vm.earlier=false
                        }).padding(horizontal=3.dp,vertical=7.dp),contentAlignment=Alignment.Center){
                        Text(label,fontWeight=if(selected)FontWeight.SemiBold else FontWeight.Normal,fontSize=15.sp,
                            color=if(selected)Pine else Muted)
                    }
                }
            }
        }
        if(family==2)item{
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                for(row in 0..1)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)){
                    repeat(2){col->
                        val kind=station[row*2+col]
                        val selected=mode==kind
                        Row(Modifier.weight(1f).heightIn(min=51.dp).clip(controlShape).background(if(selected)Mist else SurfaceBase)
                            .border(1.dp,if(selected)Pine.copy(.4f) else Line,controlShape)
                            .clickable {vm.reviewType=kind;if(kind==Review.High)vm.earlier=false}.padding(horizontal=12.dp,vertical=10.dp),
                            verticalAlignment=Alignment.CenterVertically){
                            Text(names[kind.ordinal],fontSize=14.sp,color=if(selected)Pine else Ink,modifier=Modifier.weight(1f))
                            Text(namesAndCounts[kind.ordinal].toString(),fontSize=16.sp,color=if(selected)Pine else Ink,fontWeight=FontWeight.Bold)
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
                Review.Bookmarks->"练习时点书签图标收藏题目。"
                Review.Repeated->"站内累计错过两次及以上的题。"
                Review.High->"站内目录 "+d.highCount+" 题，实际练习 "+d.review.high.size+" 题。"
                Review.Intersection->"同时出现在站内个人错题与高频错题中的题。"
                Review.History->"站内 "+groupCount+" 条记录，按小问拆成 "+history.size+" 题。"
            })
        }
        if(list.isNotEmpty())item {Primary("开始练习 · "+list.size+" 题",{vm.practice(title,list)})}
        else item {
            Placeholder(if(mode==Review.Mistakes)"当前没有待巩固的错题" else "暂无符合条件的题目")
            if(mode==Review.Mistakes)OutlinedButton(onClick={vm.reviewType=Review.History},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=controlShape){Text("查看站内个人错题")}
        }
        itemsIndexed(list,key={i,sp->mode.name+"-"+i+"-"+sp.qid}){i,sp->
            val r=historyIndex[sp.qid]
            val info=when(mode){
                Review.Mistakes->"本机错 "+local[sp.qid]?.wrong+" 次 · 连续答对 "+local[sp.qid]?.streak+" 次"
                Review.Bookmarks->sp.hint
                Review.High->sp.hint+if(r!=null)" · 个人错题" else ""
                else->if(r==null)sp.hint else r.day+" · 错 "+r.wrong+" 次"+if(r.high)" · 高频" else ""
            }
            TrainingRow(sp.short,info){vm.practice(title,list,i)}
        }
    }
    if(summary)ModalBottomSheet(onDismissRequest={summary=false},containerColor=SurfaceBase,
        sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)){
        Column(Modifier.fillMaxWidth().padding(horizontal=21.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.weight(1f)){Heading("错题分布",22)}
                Tool(StudyIcons.close,"关闭"){summary=false}
            }
            Hint("站内"+(if(vm.earlier)"交卷前" else "当前")+"共 $groupCount 条记录，按小问拆成 "+history.size+" 题。")
            val max=current.chapters.maxOfOrNull{it.second}?.coerceAtLeast(1)?:1
            LazyColumn(contentPadding=PaddingValues(top=8.dp,bottom=30.dp)){
                items(current.chapters){(name,n)->
                    Row(Modifier.fillMaxWidth().padding(top=17.dp,bottom=7.dp)){
                        Text(name,Modifier.weight(1f).padding(end=14.dp),fontSize=15.sp,lineHeight=23.sp,color=Ink)
                        Text("$n",fontWeight=FontWeight.SemiBold,color=Pine)
                    }
                    Track(n.toFloat()/max,height=6,base=Mist)
                }
            }
        }
    }
}
