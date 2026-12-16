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
        data.topics.filter { (vm.book.isEmpty()||it.doc==vm.book)&&(word.isBlank()||it.id in results) }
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
                DropdownMenu(showBooks,{showBooks=false},containerColor=Color.White){
                    DropdownMenuItem(text={Text("全部资料")},onClick={vm.book="";showBooks=false})
                    data.books.forEach { b->
                        DropdownMenuItem(text={Text(b.title+" · "+b.count)},onClick={vm.book=b.id;showBooks=false})
                    }
                }
            }
        }
        key(vm.book,word){
            LazyColumn(contentPadding=PaddingValues(16.dp,0.dp,16.dp,32.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                if(visible.isEmpty())item{Placeholder("没有匹配的考点","可缩短关键词，或切换到全部资料。")}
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
    val t=item.topic
    val list=vm.activeLessonList
    val idx=list.indexOf(t)
    val title=vm.subject!!.books.first{it.id==t.doc}.title
    var image by rememberSaveable{mutableStateOf(true)}
    var ownWords by remember(t.id,vm.recall){mutableStateOf("")}
    var shown by remember(t.id,vm.recall){mutableStateOf(!vm.recall)}
    val memory=vm.coach.memory[t.id]
    var done by remember { mutableStateOf(false) }
    fun step(n:Int){
        if(n in list.indices)vm.read(list[n],list,vm.recall) else done=true
    }
    Column{
        Top(if(vm.recall)"回忆自测" else title,vm::back,(idx+1).toString()+" / "+list.size+"  ·  "+t.pages){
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
                        Spacer(Modifier.height(32.dp))
                        Hint("合上讲义，试着用自己的话复述这个考点。")
                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(ownWords,{ownWords=it.take(600)},placeholder={Text("写下关键词或推导过程（可选）")},
                            minLines=3,maxLines=6,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(13.dp))
                        Hint("草稿仅用于本次对照，不会发送给 AI。",Modifier.padding(top=6.dp))
                        Spacer(Modifier.height(15.dp))
                        Primary("揭晓内容",{shown=true})
                    }else{
                        Spacer(Modifier.height(13.dp))
                        Row(verticalAlignment=Alignment.CenterVertically){
                            FilterChip(selected=image,onClick={image=true},label={Text("原版")})
                            Spacer(Modifier.width(9.dp))
                            FilterChip(selected=!image,onClick={image=false},label={Text("文字")})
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
                }else item {
                    WhiteCard {SelectionContainer{Text(item.text,fontSize=17.sp,lineHeight=29.sp)}}
                }
                if(!vm.recall)item{
                    val phrase=t.title.substringBefore('（').substringBefore('(').trim().removeSuffix("的区分")
                    TextButton(onClick={vm.relatedQuestions(phrase)}){Text("练习相关试题")}
                }
                if(t.id in vm.coach.notes)item {MyNote(vm,t.id)}
                item{
                    val due=memory?.let{java.time.LocalDate.ofEpochDay(it.second)}
                    Hint(if(due==null)"用自测标记掌握程度，安排下一次复习。" else "下次复习  "+due)
                }
            }
        }}
        Row(Modifier.fillMaxWidth().background(Color.White).padding(start=14.dp,end=if(vm.recall)14.dp else 99.dp,top=10.dp,bottom=10.dp),horizontalArrangement=Arrangement.spacedBy(9.dp)){
            if(vm.recall&&shown){
                OutlinedButton(onClick={vm.coach.rate(t.id,false);step(idx+1)},modifier=Modifier.weight(1f)){Text("还不熟")}
                Button(onClick={vm.coach.rate(t.id,true);step(idx+1)},modifier=Modifier.weight(1f)){Text("已掌握")}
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
@Composable private fun topicSearch(vm:StudyModel,word:String):Set<String>{
    val ids by produceState<Set<String>>(emptySet(),vm.course,word){
        if(word.isBlank())value=emptySet() else {delay(180);value=withContext(Dispatchers.IO){vm.library.findTopics(vm.course,word.trim())}}
    }
    return ids
}
@Composable fun FinderScreen(vm:StudyModel){
    var word by rememberSaveable {mutableStateOf("")}
    val data=vm.subject!!
    val ids by produceState<Set<String>>(emptySet(),word,data){
        if(word.isBlank())value=emptySet()
        else {delay(200);value=withContext(Dispatchers.IO){vm.library.search(data.course,word.trim())}}
    }
    val tids=topicSearch(vm,word)
    val topics=remember(tids){data.topics.filter {it.id in tids}}
    val questions=remember(ids){data.all.filter {it.qid in ids}}
    var selected by rememberSaveable{mutableIntStateOf(0)}
    Column{
        Top("搜索",vm::back,Course.names.getValue(vm.course))
        Column(Modifier.padding(horizontal=16.dp)){
            SearchBox(word,"输入题干、选项、解析或知识点"){word=it}
            Spacer(Modifier.height(10.dp))
            if(word.isNotBlank())ChipRail(listOf("试题 "+questions.size,"考点 "+topics.size),selected){selected=it}
            else {
                Subhead("从常用关键词开始")
                val words=if(vm.course==1)listOf("基金概述","申购","合规管理","信息披露") else listOf("估值","募集","投资退出","DPI","内部收益率")
                ChipRail(words,-1){word=words[it]}
            }
        }
        if(word.isNotBlank())key(word,selected){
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
    var summary by rememberSaveable {mutableStateOf(false)}
    val title=names[mode.ordinal]
    val groupCount=history.map{it.record}.distinct().size
    Column{
        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.weight(1f)){Heading("复习",24)}
            TextButton({vm.push(Screen.Notes)}){Text("笔记")}
            TextButton({vm.push(Screen.Plan)}){Text("复习计划")}
        }
        LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(11.dp)) {
            item{
                WhiteCard{
                    Text("站内错题分布",fontWeight=FontWeight.Bold,fontSize=16.sp)
                    Spacer(Modifier.height(9.dp))
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                        DataPoint(groupCount.toString(),"错题记录")
                        DataPoint(history.count{it.wrong>=2}.toString(),"重复错题")
                        DataPoint(history.count{it.high}.toString(),"高频重合")
                    }
                    Row(verticalAlignment=Alignment.CenterVertically){
                        TextButton({vm.earlier=!vm.earlier}){Text(if(vm.earlier)"交卷前 · 切到当前" else "当前 · 看交卷前")}
                        Spacer(Modifier.weight(1f))
                        TextButton({summary=!summary}){Text(if(summary)"收起" else "查看分布")}
                    }
                    if(summary) current.chapters.forEach{(name,n)->
                        Row(Modifier.fillMaxWidth().padding(vertical=4.dp)){
                            Hint(name,Modifier.weight(1f));Text("$n",color=Pine,fontSize=13.sp)
                        }
                    }
                }
            }
            item{
                Column(verticalArrangement=Arrangement.spacedBy(7.dp)){
                    for(row in 0..1)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)){
                        repeat(3){i->
                            val n=i+row*3
                            Box(Modifier.weight(1f).clip(RoundedCornerShape(13.dp)).background(if(mode.ordinal==n)Pine else Color.White)
                                .clickable{vm.reviewType=Review.entries[n]}.padding(vertical=12.dp),contentAlignment=Alignment.Center){
                                Text(names[n],fontSize=14.sp,color=if(mode.ordinal==n)Color.White else Ink)
                            }
                        }
                    }
                }
            }
            item{
                Hint(when(mode){
                    Review.Mistakes->"只记录本机答错的题，连续答对两次后自动移出。"
                    Review.Bookmarks->"收藏题目后可在这里集中练习。"
                    Review.Repeated->"按希赛个人错题记录筛选累计错过两次及以上的题。"
                    Review.High->"希赛目录 "+d.highCount+" 题，实际练习 "+d.review.high.size+" 题。与个人错题分别保存。"
                    Review.Intersection->"同时出现在站内个人错题与高频错题中的试题。"
                    Review.History->"站内 "+groupCount+" 条错题记录，按小问拆成 "+history.size+" 道练习。"
                })
            }
            if(list.isNotEmpty())item {Primary("开始练习 · "+list.size+" 题",{vm.practice(title,list)})}
            else item {Placeholder("暂时没有符合条件的题目",if(mode==Review.Mistakes)"可以先练习站内错题或高频考点。" else "")}
            itemsIndexed(list,key={i,sp->mode.name+"-"+i+"-"+sp.qid}){i,sp->
                val r=history.firstOrNull{it.spot.qid==sp.qid}
                val info=when(mode){
                    Review.Mistakes->"本机错 "+local[sp.qid]?.wrong+" 次"
                    Review.Bookmarks->sp.hint
                    Review.High->sp.hint+if(r!=null)" · 个人错题" else ""
                    else->if(r==null)sp.hint else r.day+" · 错 "+r.wrong+" 次"+if(r.high)" · 高频" else ""
                }
                Group{EntryRow(sp.short,info){vm.practice(title,list,i)}}
            }
        }
    }
}
