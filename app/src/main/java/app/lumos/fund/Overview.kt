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
import androidx.compose.ui.semantics.Role


@Composable
fun ResumeRow(label: String, title: String, detail: String, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = click)
        .padding(horizontal = 15.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).background(Mist, CircleShape), contentAlignment = Alignment.Center) {
            Icon(StudyIcons.bookOpenCheck, null, Modifier.size(22.dp), tint = Pine)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text("$label · $detail", fontSize = 13.sp, lineHeight = 19.sp, color = Pine, fontWeight = FontWeight.SemiBold)
            Text(title, Modifier.padding(top = 3.dp), fontSize = 16.sp, lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(StudyIcons.chevronRight, null, Modifier.size(19.dp), tint = Pine)
    }
}

@Composable fun PapersScreen(vm:StudyModel){
    val data = vm.subject ?: return
    val cat=vm.category
    val all = data.byCategory[cat].orEmpty()
    val counts = vm.totals.papers
    var word by rememberSaveable{mutableStateOf("")}
    var filter by rememberSaveable{mutableIntStateOf(0)}
    val papers=remember(cat,word,filter,counts){
        val query = SearchQuery(word)
        all.filter{p->
        val done=counts.getOrDefault(p.id, 0)
        query.matches(p.title)&&when(filter){1->done==0;2->done in 1 until p.count;3->done==p.count;else->true}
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
            LazyColumn(contentPadding = feedPadding, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                if(papers.isEmpty())item{Placeholder("暂时没有匹配的分组","试试换个关键词或进度条件。")}
                itemsIndexed(papers,key={_,p->p.id}){_,p->
                    val completed=counts.getOrDefault(p.id, 0)
                    Row(Modifier.fillMaxWidth().clip(cardShape).background(SurfaceBase)
                        .border(.65.dp, Line, cardShape)
                        .clickable(role = Role.Button) { if (p.id in vm.lastPositions) chosen = p else vm.practicePaper(p) }
                        .padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end=18.dp)){
                            val title = if (cat == "经典母题") p.title.removePrefix("【新版母题】").trimStart() else p.title
                            Text(title,fontSize=17.sp,lineHeight=26.sp,fontWeight=FontWeight.SemiBold,color=Ink)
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
