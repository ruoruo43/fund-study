package app.lumos.fund

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReadingSheet(title: String, close: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = close, containerColor = SurfaceBase,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.78f).padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Heading(title, 21) }
                Tool(StudyIcons.close, "关闭", click = close)
            }
            body()
        }
    }
}

@Composable
private fun BookFilter(vm: StudyModel, data: SubjectData, notes: Int) {
    var showBooks by remember { mutableStateOf(false) }
    val selected = data.books.firstOrNull { it.id == vm.book }
    val options = listOf(selected?.let(::titleOf) ?: "全部资料", "我的重点", "笔记")
    val current = when (vm.book) { "@pinned" -> 1; "@notes" -> 2; else -> 0 }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        options.forEachIndexed { i, label ->
            val active = i == current
            Box(Modifier.heightIn(min = 50.dp).selectable(active, role = Role.Tab, onClick = {
                when (i) {
                    0 -> if (current == 0) showBooks = true else vm.book = ""
                    1 -> vm.book = if (active) "" else "@pinned"
                    2 -> vm.book = if (active) "" else "@notes"
                }
            }), contentAlignment = Alignment.Center) {
                Row(Modifier.clip(CircleShape).background(if (active) Mist else Wash)
                    .padding(horizontal = 13.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val color = if (active) Pine else Ink
                    Text(label, fontSize = 15.sp, lineHeight = 21.sp, color = color,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                    if (i == 0 && current == 0) {
                        Spacer(Modifier.width(4.dp))
                        Icon(StudyIcons.chevronDown, "选择资料", Modifier.size(16.dp), tint = color)
                    } else if (i > 0) {
                        val count = if (i == 1) vm.pinnedTopics.size else notes
                        if (count > 0) Text(" $count", color = color, fontSize = 14.sp)
                    }
                }
            }
        }
    }
    if (showBooks) ReadingSheet("选择资料", { showBooks = false }) {
        LazyColumn {
            items(listOf(Book("", "全部资料", data.topics.size)) + data.books, key = { it.id }) { book ->
                val on = book.id == vm.book
                Row(Modifier.fillMaxWidth().selectable(on, role = Role.RadioButton, onClick = {
                    vm.book = book.id
                    showBooks = false
                }).padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(book.title, Modifier.weight(1f).padding(end = 12.dp), color = if (on) Pine else Ink,
                        fontSize = 17.sp, lineHeight = 26.sp)
                    Hint("${book.count} 条")
                    if (on) Icon(StudyIcons.check, "已选", Modifier.padding(start = 8.dp).size(18.dp), tint = Pine)
                }
                HorizontalDivider(color = Line)
            }
        }
    }
}

@Composable fun ReaderList(vm:StudyModel){
    val data=vm.subject!!
    var word by rememberSaveable{mutableStateOf("")}
    val results=topicSearch(vm,word)
    val marked = vm.book == "@pinned"
    val noted = vm.book == "@notes"
    val bookmarks = vm.pinnedTopics
    val notes = vm.notes.entries
    val noteCount = remember(data, notes) { data.topics.count { it.id in notes } }
    val visible = remember(results, vm.book, word, data, bookmarks, notes) {
        data.topics.filter { topic ->
            val included = when {
                marked -> topic.id in bookmarks
                noted -> topic.id in notes
                else -> vm.book.isEmpty() || topic.doc == vm.book
            }
            included && (word.isBlank() || results?.contains(topic.id) == true)
        }
    }
    val narrow=compactStudyWidth()
    Column(Modifier.fillMaxSize()){
        Column(Modifier.fillMaxWidth().padding(horizontal=19.dp)){
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Heading("知识点", if (narrow) 23 else 27) }
                if (word.isBlank() || results != null) Hint("共 ${visible.size} 条", color = Muted)
            }
            Spacer(Modifier.height(10.dp))
            SearchBox(word, "搜索考点、公式或口诀") { word = it }
            Spacer(Modifier.height(7.dp))
            BookFilter(vm, data, noteCount)
        }
        key(vm.book,word){
            LazyColumn(contentPadding=PaddingValues(top=7.dp,bottom=28.dp)){
                if (word.isBlank() && vm.book.isEmpty()) vm.lastLesson?.let { last ->
                    item {
                        Box(Modifier.padding(start = 19.dp, end = 19.dp, bottom = 14.dp)) {
                            ResumeRow("继续阅读", last.title, last.pages) { vm.read(last) }
                        }
                    }
                }
                if(results==null&&word.isNotBlank())item{LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal=19.dp))}
                else if(visible.isEmpty())item{
                    if(noted&&word.isBlank())Placeholder("还没有知识点笔记", "阅读时点标题栏的铅笔即可记录。")
                    else if(marked&&word.isBlank())Placeholder("还没有标记重点","阅读时点标题旁的书签，把不熟的考点收在这里。")
                    else Placeholder("没有匹配的考点","可以缩短关键词，或切换到全部资料。")
                }
                items(visible,key={it.id}){t->Box(Modifier.padding(horizontal=19.dp)){TopicItem(vm,t,visible)}}
            }
        }
    }
}
@Composable private fun TopicItem(vm:StudyModel,t:Topic,visible:List<Topic>){
    val book=vm.subject!!.books.first{it.id==t.doc}
    val label = when {
        t.id in vm.pinnedTopics -> "重点"
        t.id in vm.notes.entries -> "有笔记"
        else -> ""
    }
    Column{
        Row(Modifier.fillMaxWidth().clip(controlShape).clickable{vm.read(t,visible)}.padding(vertical=14.dp),
            verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f).padding(end=12.dp)){
                Text(t.title,color=Ink,fontSize=17.sp,lineHeight=27.sp,fontWeight=FontWeight.Medium,maxLines=3,overflow=TextOverflow.Ellipsis)
                Text(t.section.ifBlank{titleOf(book)}+" · "+t.pages,Modifier.padding(top=5.dp),
                    fontSize=13.sp,lineHeight=19.sp,maxLines=2,overflow=TextOverflow.Ellipsis,color=Muted)
            }
            if(label.isNotEmpty())Hint(label,Modifier.padding(end=8.dp),Pine)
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
    var directory by remember { mutableStateOf(false) }
    if (directory) TopicDirectory(list, idx, { directory = false }) { topic ->
        directory = false
        if (topic != t) vm.read(topic, list)
    }
    var options by remember{mutableStateOf(false)}
    if(options)ReadingOptions(vm){options=false}
    var done by remember { mutableStateOf(false) }
    fun step(n:Int){
        if(n in list.indices)vm.read(list[n],list) else done=true
    }
    Column(Modifier.fillMaxWidth()) {
        Top(title,vm::back,(idx+1).toString()+" / "+list.size+"  ·  "+t.pages){
            TypeControl{options=true}
            NoteAction(vm,t.id)
        }
        Track((idx+1f)/list.size.coerceAtLeast(1),height=4)
        key(t.id){
            val last=remember(t.id){vm.progress.readingPosition(t.id)}
            val state=rememberLazyListState((last ushr 32).toInt().coerceIn(0,item.sections.size+2),last.toInt().coerceIn(0,100000))
            DisposableEffect(t.id, state) {
                onDispose {
                    if (state.layoutInfo.totalItemsCount > 0)
                        vm.progress.keepReadingPosition(t.id, state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset)
                }
            }
            LaunchedEffect(t.id, state) {
                snapshotFlow { state.isScrollInProgress }.collect { moving ->
                    if (!moving && state.layoutInfo.totalItemsCount > 0)
                        vm.progress.keepReadingPosition(t.id, state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset)
                }
            }
            LazyColumn(state=state,modifier=Modifier.weight(1f),contentPadding=PaddingValues(19.dp,13.dp,19.dp,28.dp),
                verticalArrangement=Arrangement.spacedBy(16.dp)) {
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
                        HorizontalDivider(Modifier.padding(top=14.dp),color=Line)
                    }
                }
                readingBlocks(item,vm.readingSize)
                item{
                    OutlinedButton(onClick={preview=true},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(14.dp)){
                        Icon(StudyIcons.quiz,null,modifier=Modifier.size(19.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("练习相关试题")
                    }
                }
                if(t.id in vm.notes.entries)item {MyNote(vm,t.id)}
            }
        }
        HorizontalDivider(color=Line)
        Row(Modifier.fillMaxWidth().background(Paper).padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { step(idx - 1) }, enabled = idx > 0, modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(2.dp)) { Text("上一个", fontSize = 16.sp) }
            TextButton(onClick = { directory = true }, modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(2.dp)) {
                Icon(StudyIcons.files, null, Modifier.size(18.dp))
                Spacer(Modifier.width(5.dp))
                Text("目录", fontSize = 16.sp)
            }
            Button(onClick = { step(idx + 1) }, modifier = Modifier.weight(1.1f).heightIn(min = 48.dp),
                shape = controlShape, contentPadding = PaddingValues(4.dp)) {
                Text(if (idx == list.lastIndex) "完成" else "下一个", fontSize = 16.sp)
            }
        }
    }
    if(done)AlertDialog(onDismissRequest={done=false},title={Text("本组已看完")},
        text={Text("已保留最后阅读的位置。")},
        confirmButton={TextButton({vm.back()}){Text("返回")}},dismissButton={TextButton({done=false}){Text("留在本页")}})
}
@Composable
private fun TopicDirectory(topics: List<Topic>, current: Int, close: () -> Unit, select: (Topic) -> Unit) {
    ReadingSheet("目录", close) {
        var query by rememberSaveable { mutableStateOf("") }
        SearchBox(query, "查找本组标题") { query = it }
        val matched = remember(topics, query) {
            topics.withIndex().filter { (_, topic) -> topic.title.contains(query.trim(), ignoreCase = true) }
        }
        key(query) {
            val first = if (query.isBlank()) (current - 1).coerceAtLeast(0) else 0
            LazyColumn(state = rememberLazyListState(first), contentPadding = PaddingValues(vertical = 12.dp)) {
                if (matched.isEmpty()) item { Placeholder("没有匹配的标题") }
                items(matched, key = { it.value.id }) { (number, topic) ->
                    val active = number == current
                    Column(Modifier.fillMaxWidth().clip(controlShape).background(if (active) Mist else SurfaceBase)
                        .clickable { select(topic) }.padding(horizontal = 12.dp, vertical = 13.dp)) {
                        Text(topic.title, fontSize = 17.sp, lineHeight = 26.sp,
                            color = if (active) Pine else Ink, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                        Hint((if (active) "正在阅读 · " else "") + topic.pages, Modifier.padding(top = 3.dp))
                    }
                }
            }
        }
    }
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

@Composable fun TrainingRow(title:String,meta:String,action:()->Unit){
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
