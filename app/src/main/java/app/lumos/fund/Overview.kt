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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.*


@Composable
private fun RowScope.BankAction(label: String, icon: ImageVector, tint: Color, background: Color, click: () -> Unit) {
    Column(Modifier.weight(1f).clip(controlShape).background(background).clickable(onClick = click)
        .padding(vertical = 11.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(21.dp), tint = tint)
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = Ink)
    }
}

@Composable
fun ResumeRow(label: String, title: String, detail: String, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(controlShape).background(Mist).clickable(onClick = click)
        .padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text("$label · $detail", fontSize = 13.sp, lineHeight = 20.sp, color = Pine)
            Text(title, Modifier.padding(top = 3.dp), fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(StudyIcons.arrowRight, null, Modifier.size(20.dp), tint = Pine)
    }
}

@Composable fun Bank(vm:StudyModel){
    val data=vm.subject!!
    val log=vm.records
    val answered = remember(data, log) { data.all.count { (log[it.qid]?.times ?: 0) > 0 } }
    val counts=remember(data,log){
        Course.categories.map {category->
            val groups=data.byCategory.getValue(category)
            Triple(groups.size,groups.sumOf{p->data.membership.getValue(p.id).count{(log[it]?.times?:0)>0}},groups.sumOf{it.count})
        }
    }
    val icons=listOf(StudyIcons.star,StudyIcons.files,StudyIcons.libraryBig,StudyIcons.timer,
        StudyIcons.bookOpenCheck,StudyIcons.target,StudyIcons.notebookPen,StudyIcons.calendarDays)
    val fg=listOf(Amber,Pine,Ocean,Plum,Pine,Good,Coral,Ocean)
    val bg=listOf(cream,Mist,Sky,lilac,Mist,RightBg,Peach,Sky)
    val wide=with(LocalDensity.current){LocalWindowInfo.current.containerSize.width.toDp()>=765.dp}
    var filter by rememberSaveable{mutableIntStateOf(0)}
    val sections=when(filter){
        1->listOf(0,2,4,5)
        2->listOf(1,3)
        3->listOf(6,7)
        else->Course.categories.indices.toList()
    }
    val state=rememberLazyListState()
    val scope=rememberCoroutineScope()
    LazyColumn(state=state,contentPadding=PaddingValues(start=20.dp,end=20.dp,top=6.dp,bottom=26.dp)){
        item {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Heading("题库", 27) }
                Hint("已练 $answered / ${data.all.size} 题", color = Pine)
            }
            Track(answered.toFloat() / data.all.size.coerceAtLeast(1), Modifier.padding(top = 8.dp), height = 5)
            if (vm.lastTitle.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                ResumeRow("继续练习", vm.lastTitle, "第 ${vm.lastNumber} 题", vm::resume)
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BankAction("随手练", StudyIcons.zap, Pine, Mist, vm::quick)
                BankAction("错题本", StudyIcons.wrong, Coral, Peach) { vm.openCollection(QuestionGroup.Mistakes) }
                BankAction("收藏", StudyIcons.bookmark, Amber, cream) { vm.openCollection(QuestionGroup.Favorites) }
                BankAction("笔记", StudyIcons.notebookPen, Ocean, Sky) { vm.openCollection(QuestionGroup.Notes) }
            }
            ChipRail(listOf("全部","按考点","整卷","专项"),filter){filter=it;scope.launch{state.scrollToItem(0)}}
            Spacer(Modifier.height(5.dp))
        }
        items(sections.chunked(if(wide)2 else 1),key={it.joinToString("-")}){row->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(25.dp)){
                row.forEach {i->
                    val (groups,done,total)=counts[i]
                    val unit=when(i){0,2,4->"章";1,3->"套";7->"期";else->"组"}
                    val cat=Course.categories[i]
                    Column(Modifier.weight(1f)){
                        Row(Modifier.fillMaxWidth().clip(controlShape).clickable{vm.papers(cat)}.padding(vertical=13.dp),
                            verticalAlignment=Alignment.CenterVertically){
                            BadgeIcon(icons[i],bg[i],fg[i],42)
                            Column(Modifier.weight(1f).padding(horizontal=13.dp)){
                                Text(cat,fontWeight=FontWeight.SemiBold,fontSize=16.sp,lineHeight=23.sp,color=Ink)
                                Spacer(Modifier.height(3.dp))
                                Hint("$groups $unit · $total 题")
                            }
                            if(done>0)Hint("已练 $done",Modifier.padding(end=9.dp),Pine)
                            Icon(StudyIcons.chevronRight,null,Modifier.size(17.dp),tint=Muted)
                        }
                        HorizontalDivider(Modifier.padding(start=56.dp),color=Line,thickness=.7.dp)
                    }
                }
                if(wide&&row.size==1)Spacer(Modifier.weight(1f))
            }
        }
        item{Hint("同一道题在不同卷中共享记录，总进度只计一次。",Modifier.padding(top=16.dp))}
    }
}

@Composable fun PapersScreen(vm:StudyModel){
    val data=vm.subject!!
    val cat=vm.category
    val records=vm.records
    val all=data.byCategory.getValue(cat)
    val counts=remember(records,cat){all.associate{p->p.id to data.membership.getValue(p.id).count{(records[it]?.times?:0)>0}}}
    var word by rememberSaveable{mutableStateOf("")}
    var filter by rememberSaveable{mutableIntStateOf(0)}
    val papers=remember(cat,word,filter,counts){all.filter{p->
        val done=counts.getValue(p.id)
        p.title.contains(word.trim(),true)&&when(filter){1->done==0;2->done in 1 until p.count;3->done==p.count;else->true}
    }}
    var chosen by remember{mutableStateOf<ExamPaper?>(null)}
    Column{
        Top(cat,vm::back,Course.label(vm.course)+" · "+papers.size+" 个分组")
        Column(Modifier.fillMaxWidth().padding(horizontal=19.dp,vertical=5.dp)){
            SearchBox(word,"搜索卷名、章节或日期"){word=it}
            Spacer(Modifier.height(6.dp))
            ChipRail(listOf("全部","未练","进行中","已练完"),filter){filter=it}
        }
        key(word,filter){
            LazyColumn(contentPadding=feedPadding){
                if(papers.isEmpty())item{Placeholder("暂时没有匹配的分组","试试换个关键词或进度条件。")}
                itemsIndexed(papers,key={_,p->p.id}){_,p->
                    val completed=counts.getValue(p.id)
                    Row(Modifier.fillMaxWidth().clip(controlShape)
                        .clickable{if(p.id in vm.lastPositions)chosen=p else vm.practicePaper(p)}
                        .padding(vertical=16.dp),verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f).padding(end=18.dp)){
                            Text(p.title,fontSize=17.sp,lineHeight=26.sp,fontWeight=FontWeight.SemiBold,color=Ink)
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Hint(if(completed>0)"已练 $completed / "+p.count+" 题" else "共 "+p.count+" 题",Modifier.weight(1f))
                                if(p.listed!=null&&p.listed!=p.count)Hint("目录标注 "+p.listed+" 题",color=Amber)
                            }
                            if(completed>0)Track(completed.toFloat()/p.count.coerceAtLeast(1),Modifier.padding(top=10.dp),height=4)
                        }
                        if(completed==p.count)Icon(StudyIcons.circleCheck,"已练完",tint=Good,modifier=Modifier.size(22.dp))
                        else Icon(StudyIcons.chevronRight,null,Modifier.size(18.dp),tint=Muted)
                    }
                    HorizontalDivider(color=Line)
                }
            }
        }
    }
    chosen?.let{p->
        val pos=vm.lastPos(p.id)
        AlertDialog(onDismissRequest={chosen=null},title={Text(p.title,fontSize=19.sp)},
            text={Text("共 "+p.count+" 题。继续可接着上次的答题卡，从头开始会开启新一轮，保留历史统计和错题。")},
            confirmButton={TextButton(onClick={chosen=null;vm.practicePaper(p)}){Text("从第 $pos 题继续")}},
            dismissButton={TextButton(onClick={chosen=null;vm.practicePaper(p,true)}){Text("从头开始")}})
    }
}

@Composable
fun QuestionCollection(vm: StudyModel) {
    val data = vm.subject ?: return
    val group = vm.collection
    val records = vm.records
    val notes = vm.notes.entries
    val snapshot = if (vm.earlier) data.earlier else data.review
    val history = remember(snapshot) { snapshot.history.associateBy { it.spot.qid } }
    val items = remember(data, group, records, notes, vm.earlier) {
        data.questionsFor(group, records, notes.keys, vm.earlier)
    }
    val imports = listOf(QuestionGroup.History, QuestionGroup.Repeated, QuestionGroup.High, QuestionGroup.Intersection)
    val mistakes = group == QuestionGroup.Mistakes || group in imports
    val name = if (mistakes) "错题本" else "我的" + group.label
    Column {
        Top(name, vm::back, Course.label(vm.course) + " · ${items.size} 题")
        key(group, vm.earlier) {
            LazyColumn(contentPadding = feedPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (mistakes) item {
                    val modes = listOf(QuestionGroup.Mistakes) + imports
                    ChipRail(listOf("本机错题") + imports.map { it.label }, modes.indexOf(group)) {
                        vm.collection = modes[it]
                        vm.earlier = false
                    }
                    if (group in imports && group != QuestionGroup.High) {
                        ChipRail(listOf("当前错题", "交卷前记录"), if (vm.earlier) 1 else 0) { vm.earlier = it == 1 }
                    }
                    Hint(when (group) {
                        QuestionGroup.Mistakes -> "本机做错的题，连续答对两次后自动移出。"
                        QuestionGroup.Repeated -> "原站累计答错两次及以上的题。"
                        QuestionGroup.High -> "原站目录标注 ${data.highCount} 题，实际可练 ${items.size} 题。"
                        QuestionGroup.Intersection -> "同时出现在原站个人错题和高频错题中的题。"
                        else -> "原站个人错题按小问列出，练习只更新本机记录。"
                    }, Modifier.padding(vertical = 6.dp))
                }
                if (items.isEmpty()) item {
                    when (group) {
                        QuestionGroup.Favorites -> Placeholder("还没有收藏", "在题目右上角点书签即可收藏。")
                        QuestionGroup.Notes -> Placeholder("还没有试题笔记", "在题干上方点「记笔记」即可添加。")
                        else -> Placeholder("暂无符合条件的错题")
                    }
                } else item {
                    Primary("开始练习 · ${items.size} 题", { vm.practice(group.label, items) })
                }
                itemsIndexed(items, key = { i, sp -> "$i-${sp.qid}" }) { i, sp ->
                    val record = records[sp.qid]
                    val meta = when (group) {
                        QuestionGroup.Mistakes -> "答错 ${record?.wrong} 次 · 连续答对 ${record?.streak} 次"
                        QuestionGroup.Notes -> notes[sp.qid].orEmpty()
                        QuestionGroup.Favorites, QuestionGroup.High -> sp.hint
                        else -> history[sp.qid]?.let { "${it.day} · 答错 ${it.wrong} 次" } ?: sp.hint
                    }
                    TrainingRow(sp.short, meta) { vm.practice(group.label, items, i) }
                }
            }
        }
    }
}
