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
import androidx.compose.ui.text.style.TextAlign
import java.time.LocalDate
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.*


private val days=listOf("一","二","三","四","五","六","日")

@Composable private fun WeeklyStrip(vm:StudyModel){
    val day=vm.coach.day
    val date=LocalDate.ofEpochDay(day)
    val monday=date.minusDays(date.dayOfWeek.value.toLong()-1)
    val log=vm.coach.daily
    var show by remember(day){mutableStateOf<LocalDate?>(null)}
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
        days.forEachIndexed{i,word->
            val d=monday.plusDays(i.toLong())
            val now=d==date
            val total=log[d.toEpochDay()]?:0
            Column(Modifier.weight(1f).clip(controlShape).clickable{show=d}.padding(vertical=3.dp),
                horizontalAlignment=Alignment.CenterHorizontally){
                Text(word,color=if(now)Pine else Muted,fontSize=12.sp,lineHeight=18.sp,fontWeight=if(now)FontWeight.Bold else FontWeight.Normal)
                Spacer(Modifier.height(5.dp))
                Box(Modifier.size(33.dp).background(when{now->Pine;total>0->Mist;else->Color.Transparent},CircleShape),
                    contentAlignment=Alignment.Center){
                    Text(d.dayOfMonth.toString(),fontSize=16.sp,lineHeight=21.sp,fontWeight=FontWeight.SemiBold,
                        color=when{now->OnPine;total>0->Pine;else->Ink})
                }
                Box(Modifier.padding(top=4.dp).size(4.dp).background(if(total>0)Pine else Color.Transparent,CircleShape))
            }
        }
    }
    show?.let{d->
        val n=log[d.toEpochDay()]?:0
        AlertDialog(onDismissRequest={show=null},title={Heading("${d.monthValue} 月 ${d.dayOfMonth} 日 · 周"+days[d.dayOfWeek.value-1],20)},
            text={Text(when{
                d>date->"每天的练习目标为 ${vm.coach.goal} 题，可在学习计划里调整。"
                d==date->"今天已练 $n 道不同的题，目标是 ${vm.coach.goal} 题。"
                n>0->"这天练习了 $n 道不同的题。"
                else->"这天没有本机练题记录。"
            })},confirmButton={TextButton({show=null;vm.push(Screen.Plan)}){Text("学习计划")}},
            dismissButton={TextButton({show=null}){Text("关闭")}})
    }
}

@Composable fun StudyLine(title:String,detail:String,icon:ImageVector,fg:Color=Pine,bg:Color=Mist,click:()->Unit){
    Row(Modifier.fillMaxWidth().clip(controlShape).clickable(onClick=click).padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
        BadgeIcon(icon,bg,fg,41)
        Column(Modifier.weight(1f).padding(horizontal=13.dp)){
            Text(title,fontSize=16.sp,lineHeight=23.sp,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis,color=Ink)
            Text(detail,Modifier.padding(top=3.dp),fontSize=13.sp,lineHeight=19.sp,color=Muted,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        Icon(StudyIcons.chevronRight,null,Modifier.size(18.dp),tint=Muted)
    }
}

@Composable private fun PracticeEntry(vm: StudyModel) {
    val round = vm.ongoingRound
    val count = vm.stats.today
    val goal = vm.coach.goal
    val exam = vm.coach.exam?.takeIf { !it.finished }
    Column {
        QuietRow(
            when {
                round != null -> "继续练习"
                count >= goal -> "继续加练"
                else -> "开始练习"
            },
            round?.let { "第 ${it.next + 1} / ${it.items.size} 题" }
                ?: "今天 $count / $goal 题",
            StudyIcons.quiz, vm::todayPractice
        )
        if (exam != null) QuietRow("继续限时模拟", "计时中 · 已选 ${exam.picks.size} / ${exam.ids.size} 题",
            StudyIcons.timer) { vm.examPage(exam.pos) }
    }
}

@Composable private fun StudyUtilities(vm: StudyModel) {
    val data = vm.subject!!
    val history = vm.records
    val due = remember(data, history, vm.coach.day) { vm.coach.due(data, history).size }
    val last = vm.lastLesson
    var change by rememberSaveable { mutableStateOf(false) }
    QuietFold("更多学习功能", symbol = StudyIcons.ellipsis) {
        QuietRow("学习计划", symbol = StudyIcons.calendarDays) { vm.push(Screen.Plan) }
        QuietRow("错题本", symbol = StudyIcons.notebookPen) { vm.review(Review.Mistakes) }
        if (due > 0) QuietRow("到期题", "$due 道需要巩固", StudyIcons.review) { vm.exerciseDue() }
        QuietRow("薄弱考点", symbol = StudyIcons.graph, onClick = vm::openWeak)
        QuietRow("考点自测", symbol = StudyIcons.cards) { vm.recallBatch() }
        QuietRow("模拟考试", symbol = StudyIcons.timer) { vm.showMocks() }
        QuietRow("AI 带学", symbol = StudyIcons.spark) { vm.chapters() }
        if (vm.lastTitle.isNotBlank() && vm.lastTitle != "今日练习")
            QuietRow(vm.lastTitle, "回到第 ${vm.lastNumber} 题", StudyIcons.clipboardCheck) { vm.resume() }
        QuietRow(last?.title ?: "翻阅考点", if (last != null) "接着读讲义" else "", StudyIcons.book) {
            if (last == null) vm.home(Screen.Read) else vm.read(last)
        }
        QuietRow("全部笔记", symbol = StudyIcons.files) { vm.push(Screen.Notes) }
        if (vm.ongoingRound != null) QuietRow("换一组练习") { change = true }
    }
    if (change) AlertDialog(onDismissRequest = { change = false }, title = { Heading("换一组练习？",20) },
        text = { Text("这组未答完的题序会换掉。已答题目、错题和今天的统计会保留。") },
        confirmButton = { TextButton({ change = false; vm.newDaily() }) { Text("换一组") } },
        dismissButton = { TextButton({ change = false }) { Text("继续原组") } })
}

@Composable fun Dashboard(vm: StudyModel) {
    val desk = vm.atlas
    val book = StudyAtlas.book(vm.course)
    val plan = atlasRoute(desk, book)
    val resume = desk.resume(book)
    val current = resume ?: plan.batch.firstOrNull() ?: book.cards.first()
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item {
            Column {
                Heading("学习", 27)
                Hint(Course.names.getValue(vm.course), Modifier.padding(top = 3.dp))
            }
        }
        item {
            if (desk.ready) StudyStartCard(
                if (resume != null) "上次学到" else "从这里开始",
                current.scene.title,
                "第 ${current.scene.chapter} 章 · ${current.scene.code}"
            ) { vm.openAtlas(section = current.scene.code) }
            else LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        item {
            Column {
                PracticeEntry(vm)
                HorizontalDivider(color = Line)
                QuietRow("章节图解", symbol = StudyIcons.book) { vm.openAtlas() }
                if (desk.ready && plan.batch.isNotEmpty() && !desk.readOnly)
                    QuietRow("回忆 ${plan.batch.size} 张",
                        if (plan.due.isNotEmpty()) "${plan.due.size} 张已到期" else "", StudyIcons.review) {
                        vm.openAtlas(round = true)
                    }
            }
        }
        item { StudyUtilities(vm) }
        item {
            QuietFold("学习进度", symbol = StudyIcons.graph) {
                val count = vm.stats
                WeeklyStrip(vm)
                val total = count.questions.coerceAtLeast(1)
                Track(count.answered.toFloat() / total)
                Hint("已练 ${count.answered} / ${count.questions} 道不同试题" +
                    if (count.tries > 0) " · 正确率 ${count.hits * 100 / count.tries}%" else "")
            }
        }
    }
}
@Composable private fun Week(vm:StudyModel){
    val c=vm.coach
    val history=(6 downTo 0).map{c.day-it}
    val max=history.maxOf{c.daily[it]?:0}.coerceAtLeast(c.goal)
    val stat=vm.stats
    Column{
        Subhead("练习趋势","近 7 天")
        WhiteCard {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                DataPoint(history.count{(c.daily[it]?:0)>0}.toString()+" 天","学习天数")
                DataPoint(history.sumOf{c.daily[it]?:0}.toString(),"累计题数")
                DataPoint(if(stat.tries==0)"—" else (stat.hits*100/stat.tries).toString()+"%","历史正确率")
            }
            Spacer(Modifier.height(15.dp))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                history.forEach { d->
                    val n=c.daily[d]?:0
                    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                        Hint(n.toString())
                        Box(Modifier.width(17.dp).height(48.dp),contentAlignment=Alignment.BottomCenter){
                            Box(Modifier.fillMaxWidth().height((5+43*n/max).dp).background(
                                if(n==0)Line else if(n>=c.goal)Pine else Pine.copy(.63f),RoundedCornerShape(6.dp)))
                        }
                        Spacer(Modifier.height(4.dp))
                        Hint(if(d==c.day)"今" else LocalDate.ofEpochDay(d).dayOfMonth.toString())
                    }
                }
            }
        }
    }
}
@Composable fun PlanScreen(vm:StudyModel){
    val coach=vm.coach
    val data=vm.subject!!
    val due=remember(vm.records,coach.day){coach.due(data,vm.records)}
    val recall=remember(coach.memory,coach.day){coach.dueCards(data)}
    val weak=remember(vm.records){coach.weak(data,vm.records)}
    val exam=coach.exam
    var length by rememberSaveable{mutableIntStateOf(20)}
    val state=rememberLazyListState()
    LaunchedEffect(Unit){
        if(vm.showExam)state.scrollToItem(2)
        if(vm.showWeak)state.scrollToItem(3)
        vm.showExam=false;vm.showWeak=false
    }
    Column {
        Top("学习计划",vm::back,Course.label(vm.course))
        LazyColumn(state=state,contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(17.dp)){
            item {
                WhiteCard {
                    Heading("每日目标",19)
                    Spacer(Modifier.height(4.dp))
                    Hint("按当天练过的不同题目计算，重复作答不重复计数。")
                    Spacer(Modifier.height(10.dp))
                    val sizes=listOf(10,20,30,50,100)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        sizes.forEach{ n->
                            val on=n==coach.goal
                            Box(Modifier.weight(1f).heightIn(min=48.dp).clip(RoundedCornerShape(11.dp)).background(if(on)Pine else Wash)
                                .clickable { coach.goal(n) }.padding(vertical=12.dp),contentAlignment=Alignment.Center){
                                Text("$n",color=if(on)OnPine else Ink,fontSize=15.sp)
                            }
                        }
                    }
                }
            }
            item{
                Group{
                    EntryRow("到期复习",if(due.isEmpty())"今天没有到期题，可先练 10 道新题" else "错题优先，分批复习",trailing=due.size.toString()+" 题"){vm.exerciseDue()}
                    DividerLine()
                    EntryRow("考点自测","先回忆，再揭晓原文并自评",trailing=if(recall.isEmpty())"随机 10 条" else "到期 "+recall.size+" 条"){
                        vm.recallBatch()
                    }
                }
                Hint("答错当天再练，答对后按连续答对次数间隔 1、3、7、14、30 天复习。",Modifier.padding(top=9.dp))
            }
            item {
                WhiteCard {
                    Heading("限时模拟",18)
                    Spacer(Modifier.height(6.dp))
                    if(exam!=null&&!exam.finished){
                        Hint("已选 "+exam.picks.size+" / "+exam.ids.size+" 题，退出页面后计时继续。")
                        Spacer(Modifier.height(12.dp))
                        Primary("继续模拟",{vm.examPage(exam.pos)})
                    }else {
                        val times=listOf(10,20,50,100)
                        Hint("随机抽题 · 每题 72 秒 · 到时本机计分")
                        ChipRail(times.map{"$it 题"},times.indexOf(length)){length=times[it]}
                        Spacer(Modifier.height(12.dp))
                        Primary("开始 "+(length*72/60)+" 分钟模拟",{vm.challenge(length)})
                        if(exam!=null)TextButton(onClick={vm.push(Screen.Result)}){
                            Text("上次模拟 "+exam.hits+" / "+exam.ids.size+" · 查看复盘")
                        }
                    }
                }
            }
            item{Subhead("薄弱考点","按本机练习记录")}
            if(weak.isEmpty())item{Placeholder("暂无薄弱考点","带标签的题答错后，可从这里做同考点专项。")}
            items(weak,key={it.label}){point->
                Group{EntryRow(point.label,"作答 "+point.attempts+" 次，错 "+point.wrong+" 次",trailing="练 "+point.spots.size+" 题"){
                    vm.practice(point.label,point.spots)
                }}
            }
            item{StudyLine("高频错误知识点","查看本机题库和 AI 模考的易错点",StudyIcons.graph,Coral,Peach){vm.errorTopics()}}
            item{Week(vm)}
        }
    }
}

@Composable fun Bank(vm:StudyModel){
    val data=vm.subject!!
    val stats=vm.stats
    val log=vm.records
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
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.weight(1f)){Heading("题库",27)}
                TextButton(onClick={vm.push(Screen.Outline)},contentPadding=PaddingValues(horizontal=8.dp)){Text("考试大纲",fontSize=14.sp)}
                TextButton(onClick=vm::openWeak,contentPadding=PaddingValues(3.dp)){
                    Icon(StudyIcons.graph,null,Modifier.size(17.dp));Spacer(Modifier.width(6.dp));Text("薄弱考点",fontSize=14.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("已练 ",color=Muted,fontSize=14.sp)
                Text(stats.answered.toString(),fontSize=19.sp,color=Pine,fontWeight=FontWeight.Bold)
                Text(" / ${data.all.size} 题",fontSize=14.sp,color=Muted)
                Spacer(Modifier.weight(1f))
                Hint("覆盖率 "+(stats.answered*1000/data.all.size.coerceAtLeast(1)/10f).toString()+"%",color=Pine)
            }
            Spacer(Modifier.height(9.dp))
            Track(stats.answered.toFloat()/data.all.size.coerceAtLeast(1),height=7)
            Spacer(Modifier.height(21.dp))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(11.dp)){
                listOf("随手练 10 题","AI 模考").forEachIndexed{i,title->
                    Row(Modifier.weight(1f).heightIn(min=56.dp).clip(controlShape).background(if(i==0)Mist else lilac)
                        .clickable{if(i==0)vm.quick() else vm.showMocks()}.padding(7.dp),
                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){
                        val c=if(i==0)Pine else Plum
                        Icon(if(i==0)StudyIcons.zap else StudyIcons.timer,null,Modifier.size(20.dp),tint=c)
                        Spacer(Modifier.width(7.dp))
                        Text(title,color=c,fontSize=15.sp,fontWeight=FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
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
        item{Hint("同题跨卷共享练习记录，覆盖率按不同试题计算。",Modifier.padding(top=16.dp))}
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
