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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
        horizontalArrangement = Arrangement.spacedBy(if (compactStudyWidth()) 9.dp else 17.dp)) {
        options.forEachIndexed { i, label ->
            val active = i == current
            val count = when (i) { 1 -> vm.pinnedTopics.size; 2 -> notes; else -> 0 }
            StudyTab(if (count == 0) label else "$label $count", active, onClick = {
                when (i) {
                    0 -> if (current == 0) showBooks = true else vm.book = ""
                    1 -> vm.book = if (active) "" else "@pinned"
                    2 -> vm.book = if (active) "" else "@notes"
                }
            }, showMenu = i == 0 && active)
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
    val data = vm.subject ?: return
    var word by rememberSaveable{mutableStateOf("")}
    var retry by remember { mutableIntStateOf(0) }
    val request = lookup(data.course, word, retry) { vm.library.search.topics(data.course, word) }
    val results = request?.getOrNull()
    val marked = vm.book == "@pinned"
    val noted = vm.book == "@notes"
    val bookmarks = vm.pinnedTopics
    val notes = vm.notes.entries
    val noteCount = remember(data, notes) { data.topics.count { it.id in notes } }
    val visible = remember(results, vm.book, word, data, bookmarks, notes) {
        val query = SearchQuery(word)
        data.topics.filter { topic ->
            val included = when {
                marked -> topic.id in bookmarks
                noted -> topic.id in notes
                else -> vm.book.isEmpty() || topic.doc == vm.book
            }
            included && (word.isBlank() || results?.contains(topic.id) == true ||
                noted && query.matches(notes[topic.id].orEmpty()))
        }
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
            SearchBox(word, "搜索考点、公式或口诀") { word = it }
            Spacer(Modifier.height(5.dp))
            BookFilter(vm, data, noteCount)
        }
        key(vm.book, word) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 7.dp, bottom = 28.dp)) {
                if (word.isBlank() && vm.book.isEmpty()) {
                    item(key = "reading-summary") {
                        ReadingResume(vm, data, vm.lastLesson)
                    }
                }
                if (request?.isFailure == true) item { SearchRetry { retry++ } }
                else if (results == null && word.isNotBlank()) item {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 19.dp))
                } else if (visible.isEmpty()) item {
                    when {
                        noted && word.isBlank() -> Placeholder("还没有知识点笔记", "阅读时点标题栏的铅笔即可记录。")
                        marked && word.isBlank() -> Placeholder("还没有标记重点", "点知识点标题旁的书签，方便下次回看。")
                        else -> Placeholder("没有匹配的考点", "可以缩短关键词，或切换到全部资料。")
                    }
                } else {
                    item(key = "reading-title") {
                        Row(Modifier.fillMaxWidth().padding(start = 19.dp, end = 19.dp, top = 7.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) {
                                Heading(when {
                                    word.isNotBlank() -> "搜索结果"
                                    marked -> "我的重点"
                                    noted -> "知识点笔记"
                                    else -> "知识点目录"
                                }, 19)
                            }
                            Hint("共 ${visible.size} 条")
                        }
                    }
                    itemsIndexed(visible, key = { _, item -> item.id }) { index, topic ->
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            TopicItem(vm, topic, visible, word, index)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingResume(vm: StudyModel, data: SubjectData, last: Topic?) {
    val target = last ?: data.topics.firstOrNull() ?: return
    val book = data.bookById[target.doc]?.let(::titleOf).orEmpty()
    val tone = if (isNight) Color(0xff1b3553) else Color(0xffe2eefc)
    val subtitle = if (last == null) "$book · ${target.pages}" else "继续阅读 · ${target.pages}"
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
        .clip(cardShape).background(Brush.horizontalGradient(listOf(tone, if (isNight) Color(0xff183542) else Color(0xffd7f3f2))))
        .clickable(role = Role.Button) { vm.read(target) }.padding(start = 17.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(StudyIcons.book, null, Modifier.size(16.dp), tint = Pine)
                Spacer(Modifier.width(6.dp))
                Text(subtitle, color = Pine, fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(topicTitle(target.title).first, Modifier.padding(top = 6.dp).semantics { heading() },
                fontSize = 21.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold,
                color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(Modifier.padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (last == null) "开始阅读" else book, color = Seaglass, fontSize = 14.sp, lineHeight = 20.sp)
                Spacer(Modifier.width(6.dp))
                Icon(StudyIcons.arrowRight, null, Modifier.size(16.dp), tint = Seaglass)
            }
        }
        Image(painterResource(R.drawable.island_book), null, Modifier.width(if (compactStudyWidth()) 85.dp else 116.dp).aspectRatio(1.5f), contentScale = ContentScale.Fit)
    }
}

internal fun topicTitle(title: String): Pair<String, String> {
    val open = title.indexOfAny(charArrayOf('（', '('))
    if (open !in 3 until title.lastIndex || title.lastOrNull() !in listOf('）', ')')) return title to ""
    val close = if (title[open] == '（') '）' else ')'
    if (title.last() != close || title.substring(open + 1, title.lastIndex).any { it in "（()）" }) return title to ""
    val extra = title.substring(open + 1, title.lastIndex).trim()
    return if (extra.length >= 6) title.substring(0, open).trim() to extra else title to ""
}

@Composable
internal fun TopicItem(vm: StudyModel, t: Topic, visible: List<Topic>, word: String = "", index: Int = -1) {
    val book = vm.subject?.bookById?.get(t.doc) ?: return
    val (title, extra) = remember(t.title) { topicTitle(t.title) }
    val note = vm.notes.entries[t.id]
    val marked = t.id in vm.pinnedTopics
    val shape = when {
        index < 0 || visible.size == 1 -> cardShape
        index == 0 -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
        index == visible.lastIndex -> RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)
        else -> RectangleShape
    }
    Column(Modifier.fillMaxWidth().clip(shape).background(SurfaceBase)) {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { vm.read(t, visible, word) }
            .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(title, color = Ink, fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (extra.isNotEmpty()) Text(extra, Modifier.padding(top = 3.dp), color = Muted,
                    fontSize = 14.sp, lineHeight = 21.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (vm.book == "@notes" && note != null) {
                    Text(remember(note, word) { SearchQuery(word).excerpt(note) }, Modifier.padding(top = 5.dp),
                        color = Seaglass, fontSize = 14.sp, lineHeight = 21.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t.section.ifBlank { titleOf(book) } + " · " + t.pages,
                        modifier = Modifier.weight(1f, fill = false), fontSize = 12.sp, lineHeight = 18.sp,
                        color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (marked) Icon(StudyIcons.bookmark, "重点", Modifier.padding(start = 10.dp).size(14.dp), tint = Amber)
                    if (note != null) Icon(StudyIcons.notebookPen, "有笔记", Modifier.padding(start = 8.dp).size(14.dp), tint = Seaglass)
                }
            }
            Icon(StudyIcons.chevronRight, null, Modifier.size(17.dp), tint = Muted)
        }
        if (index in 0 until visible.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp),
            color = Line, thickness = .65.dp)
    }
}

@Composable fun LessonScreen(vm:StudyModel){
    val item=vm.lesson?:return
    var preview by remember(item.topic.id){mutableStateOf(false)}
    if(preview)References(vm,source=item){preview=false}
    val t=item.topic
    val list=vm.activeLessonList
    val idx=list.indexOf(t)
    val book = vm.subject?.bookById?.get(t.doc) ?: return
    val compact = compactStudyWidth()
    val title = if (compact) titleOf(book) else Course.label(vm.course) + " · " + titleOf(book)
    val position = "${idx + 1} / ${list.size}"
    val detail = if (compact) position else "$position  ·  ${t.pages}"
    var word by rememberSaveable(t.id) { mutableStateOf(vm.readerQuery) }
    val query = remember(word) { SearchQuery(word) }
    val hits = remember(item, query) { item.locate(query) }
    var searching by rememberSaveable(t.id) { mutableStateOf(word.isNotBlank() && hits.isNotEmpty()) }
    var match by rememberSaveable(t.id, word) { mutableIntStateOf(0) }
    androidx.activity.compose.BackHandler(enabled = searching) { searching = false; word = "" }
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
        Top(title, vm::back, detail) {
            Tool(StudyIcons.search, "页内查找", if (searching) Pine else Ink) {
                searching = !searching
                word = ""
            }
            TypeControl{options=true}
            NoteAction(vm,t.id)
        }
        if (searching) {
            PageFinder(word, { word = it }, match, hits.size,
                select = { match = it }, close = { searching = false; word = "" })
        }
        Track((idx + 1f) / list.size.coerceAtLeast(1), Modifier.padding(horizontal = 18.dp, vertical = 4.dp), height = 4)
        key(t.id){
            val last=remember(t.id){vm.progress.readingPosition(t.id)}
            val state=rememberLazyListState((last ushr 32).toInt().coerceIn(0,item.visibleSections.size + 1),last.toInt().coerceIn(0,100000))
            LaunchedEffect(searching, hits, match) {
                if (searching && match in hits.indices) state.scrollToItem(1 + hits[match])
            }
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
            LazyColumn(state=state,modifier=Modifier.weight(1f),contentPadding=PaddingValues(20.dp,17.dp,20.dp,28.dp),
                verticalArrangement=Arrangement.spacedBy(16.dp)) {
                item{
                    Column(Modifier.fillMaxWidth()) {
                        val path=listOf(t.chapter,t.section,t.hint).filter{it.isNotBlank()&&it!=t.title}.distinct().joinToString(" › ")
                        val context = if (compact) listOf(path, t.pages).filter { it.isNotBlank() }.joinToString(" · ") else path
                        if (context.isNotEmpty()) Hint(context, Modifier.padding(bottom = 7.dp), Pine)
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Column(Modifier.weight(1f).padding(end=7.dp)){
                                val (base, extra) = remember(t.title) { topicTitle(t.title) }
                                Heading(base, 24)
                                if (extra.isNotEmpty()) Hint(extra, Modifier.padding(top = 5.dp))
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
                readingBlocks(item, vm.readingSize, if (searching) query else null)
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
        LearningFooter(previous = "上一个", center = "目录", next = if (idx == list.lastIndex) "完成" else "下一个",
            canGoBack = idx > 0, onPrevious = { step(idx - 1) }, onCenter = { directory = true },
            onNext = { step(idx + 1) }, middleIcon = StudyIcons.files)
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
            val search = SearchQuery(query)
            topics.withIndex().filter { (_, topic) -> search.matches(topic.title) }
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

@Composable
private fun PageFinder(
    text: String, change: (String) -> Unit, current: Int, count: Int, select: (Int) -> Unit, close: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SearchBox(text, "在本页正文和表格中查找", change) }
            TextButton(onClick = close, contentPadding = PaddingValues(4.dp)) { Text("关闭") }
        }
        if (text.isNotBlank()) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Hint(if (count == 0) "本页未找到" else "匹配段落 ${current + 1} / $count", Modifier.weight(1f), Pine)
            if (count > 1) {
                TextButton(onClick = { select((current + count - 1) % count) }) { Text("上一处") }
                TextButton(onClick = { select((current + 1) % count) }) { Text("下一处") }
            } else Spacer(Modifier.height(34.dp))
        }
    }
}
