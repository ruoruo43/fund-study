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
private val shortcuts=listOf("AI 带学","考点自测","错题本","模拟考试")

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

@Composable private fun TodayCard(vm:StudyModel){
    val stats=vm.stats
    val goal=vm.coach.goal
    val logs=vm.records
    val day=vm.coach.day
    val course=vm.subject!!
    val done=stats.today
    val round=vm.ongoingRound
    var change by remember{mutableStateOf(false)}
    val complete=done>=goal
    val batch=if(complete)10 else minOf(goal-done,10)
    val nonce=vm.batchNonce
    val mix by produceState<TodaySet?>(null,logs,day,goal,course,done,nonce,round){
        value=null
        if(round==null)value=withContext(Dispatchers.Default){dailyBatch(course,logs,day,goal,done,nonce)}
    }
    val art by produceState<ImageBitmap?>(null){
        value=withContext(Dispatchers.IO){vm.library.art(R.drawable.planner)}
    }
    val bg=if(isNight)listOf(Color(0xff282c54),Color(0xff35285b)) else listOf(Color(0xffedf2ff),Color(0xffeeeaff))
    val narrow=compactStudyWidth()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(Brush.linearGradient(bg)).padding(start=19.dp,end=19.dp,bottom=17.dp,top=15.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(if(complete)"今日已达标" else "今日练习",color=Ink,fontSize=16.sp,lineHeight=22.sp,fontWeight=FontWeight.SemiBold)
                }
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(done.toString(),color=Pine,fontSize=if(done>=100&&narrow)26.sp else if(done>=100||narrow)34.sp else 41.sp,lineHeight=49.sp,fontWeight=FontWeight.Bold,
                        letterSpacing=(-1.25).sp)
                    Text("  /  $goal 题",Modifier.padding(top=10.dp),fontSize=16.sp,lineHeight=23.sp,color=Ink,fontWeight=FontWeight.Medium)
                }
                Spacer(Modifier.height(8.dp))
                Track(done.toFloat()/goal,Modifier.fillMaxWidth(.93f),base=Pine.copy(.15f),height=6)
            }
            val side=if(narrow)83.dp else 115.dp
            Box(Modifier.size(side),contentAlignment=Alignment.Center){
                art?.let{Image(it,null,Modifier.fillMaxSize(),contentScale=ContentScale.Fit)}
            }
        }
        val fresh=mix?.fresh?:0
        val old=(mix?.spots?.size?:batch)-fresh
        val summary=when{
            round!=null->"本组已答 ${round.answered} / ${round.items.size} 题"
            mix==null->"本组 $batch 题"
            mix?.spots?.isEmpty()==true->"暂无可推荐题目"
            old==0->"$fresh 道新题"
            fresh==0->"复习 $old 题"
            else->"复习 $old 题  ·  新学 $fresh 题"
        }
        if(narrow)Hint(summary,Modifier.padding(top=10.dp),Ink)
        Spacer(Modifier.height(if(narrow)12.dp else 8.dp))
        Button(onClick=vm::todayPractice,shape=RoundedCornerShape(15.dp),modifier=Modifier.fillMaxWidth().heightIn(min=52.dp),
            contentPadding=PaddingValues(horizontal=16.dp,vertical=11.dp),
            colors=ButtonDefaults.buttonColors(containerColor=Color(0xff4753e8),contentColor=Color.White)){
            Text(if(round!=null)"继续练习" else if(complete)"继续加练" else "开始学习",fontSize=17.sp,lineHeight=24.sp,fontWeight=FontWeight.Bold)
            Spacer(Modifier.width(10.dp))
            if(!narrow)Text(summary,Modifier.weight(1f),color=Color(0xffeff1ff),fontSize=13.sp,lineHeight=19.sp,textAlign=TextAlign.End)
            Spacer(Modifier.width(7.dp))
            Icon(StudyIcons.arrowRight,null,Modifier.size(21.dp))
        }
        if(round!=null){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Hint("从第 ${round.next+1} 题接着做",Modifier.weight(1f),Ink)
                TextButton({change=true},contentPadding=PaddingValues(horizontal=3.dp)){Text("换一组",fontSize=14.sp)}
            }
        }
    }
    if(change)AlertDialog(onDismissRequest={change=false},title={Heading("换一组练习？",20)},
        text={Text("当前这组未答完的题序将被替换。已答题目、错题和今天的统计会保留。")},
        confirmButton={TextButton({change=false;vm.newDaily()}){Text("换一组")}},
        dismissButton={TextButton({change=false}){Text("继续原组")}})
}

@Composable private fun DailyTools(vm:StudyModel){
    val icons=listOf(StudyIcons.spark,StudyIcons.cards,StudyIcons.notebookPen,StudyIcons.timer)
    val bg=listOf(Mist,lilac,Peach,RightBg)
    val ink=listOf(Pine,Plum,Coral,Good)
    val narrow=compactStudyWidth()
    Row(Modifier.fillMaxWidth()){
        icons.forEachIndexed{i,icon->
            Column(Modifier.weight(1f).clip(controlShape).clickable {
                when(i){
                    0->vm.chapters()
                    1->vm.recallBatch()
                    2->vm.review(Review.Mistakes)
                    else->vm.showMocks()
                }
            }.padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally){
                BadgeIcon(icon,bg[i],ink[i],46)
                Spacer(Modifier.height(7.dp))
                Text(shortcuts[i],fontWeight=FontWeight.Medium,color=Ink,textAlign=TextAlign.Center,fontSize=if(narrow)13.sp else 14.sp,lineHeight=21.sp)
            }
        }
    }
}

@Composable private fun ContinueStudy(vm:StudyModel){
    val data=vm.subject!!
    val exam=vm.coach.exam?.takeIf{!it.finished}
    val recent=vm.lastLesson
    val history=vm.records
    val due=remember(history,vm.coach.day){vm.coach.due(data,history).size}
    val cards=remember(vm.coach.memory,vm.coach.day){vm.coach.dueCards(data).size}
    Column{
        Subhead("接着学","全部笔记"){vm.push(Screen.Notes)}
        if(exam!=null)StudyLine("继续限时模拟","已选 ${exam.picks.size} / ${exam.ids.size} 题，计时中",StudyIcons.timer,Amber,cream){vm.examPage(exam.pos)}
        if(vm.lastTitle.isNotBlank()&&!(vm.lastTitle=="今日练习"&&vm.ongoingRound!=null))StudyLine(vm.lastTitle,"继续练习 · 第 "+vm.lastNumber+" 题",StudyIcons.clipboardCheck,Pine,Mist){vm.resume()}
        if(due>0)StudyLine("到期复习","有 $due 道题需要巩固",StudyIcons.review,Coral,Peach){vm.exerciseDue()}
        if(cards>0)StudyLine("回忆自测","有 $cards 个考点等待回忆",StudyIcons.cards,Plum,lilac){vm.recallBatch()}
        if(exam==null&&due==0&&vm.lastTitle.isBlank()){
            val repeated=data.review.history.count{it.wrong>=2}
            if(repeated>0)StudyLine("重复错题","站内错过至少两次 · $repeated 题",StudyIcons.review,Coral,Peach){vm.review(Review.Repeated)}
        }
        StudyLine(recent?.title?:"翻阅考点",recent?.let{it.pages+" · 继续阅读"}?:"共 ${vm.stats.topics} 条 · 讲义与速记",
            StudyIcons.book,Ocean,Sky){if(recent==null)vm.home(Screen.Read)else vm.read(recent)}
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

@Composable private fun DailyWorkspace(vm: StudyModel) {
    val desk = vm.atlas
    var action by rememberSaveable(vm.course) {
        mutableIntStateOf(if (vm.ongoingRound != null || vm.stats.today > 0) 1 else 0)
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AtlasPicker(listOf("图解学习", "今日练习"), action) { action = it }
        when {
            action == 1 -> TodayCard(vm)
            !desk.ready -> LinearProgressIndicator(Modifier.fillMaxWidth())
            else -> {
                val book = StudyAtlas.book(vm.course)
                val plan = atlasRoute(desk, book)
                val resume = desk.resume(book)
                val card = plan.due.firstOrNull() ?: resume ?: plan.batch.firstOrNull() ?: book.cards.first()
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(23.dp)).background(Wash).padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Hint(when {
                                desk.readOnly -> "记录只读 · 可进入地图重试"
                                plan.due.isNotEmpty() -> "待回忆 ${plan.due.size} 张 · 从这里开始"
                                resume != null -> "上次看到这里"
                                else -> "本次推荐 · ${card.code}"
                            }, color = Pine)
                            Spacer(Modifier.height(5.dp))
                            Heading(card.goal.label, 21)
                            Hint(card.scene.focus, Modifier.padding(top = 4.dp))
                        }
                        if (!compactStudyWidth()) {
                            Spacer(Modifier.width(10.dp))
                            ChapterRing(desk, book, plan.reviewed)
                        }
                    }
                    Spacer(Modifier.height(13.dp))
                    Primary(if (plan.due.isNotEmpty()) "回忆 ${plan.batch.size} 张" else "打开这张卡", {
                        if (plan.due.isNotEmpty()) vm.openAtlas(round = true) else vm.openAtlas(code = card.code)
                    })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        TextButton(onClick = { vm.openAtlas() }) { Text("学习地图") }
                        TextButton(onClick = { vm.openAtlas(labs = true) }) { Text("图解实验") }
                    }
                }
            }
        }
    }
}

@Composable fun Dashboard(vm:StudyModel){
    val wide=with(LocalDensity.current){LocalWindowInfo.current.containerSize.width.toDp()>=800.dp}
    val d=LocalDate.ofEpochDay(vm.coach.day)
    val count=vm.stats
    LazyColumn(contentPadding=PaddingValues(start=20.dp,end=20.dp,top=5.dp,bottom=32.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        item {
            Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth()){
                Column(Modifier.weight(1f)){
                    Text(Course.names.getValue(vm.course),color=Ink,fontWeight=FontWeight.Bold,fontSize=21.sp,
                        lineHeight=29.sp,style=LocalTextStyle.current.copy(lineBreak=androidx.compose.ui.text.style.LineBreak.Heading))
                    Hint("${d.monthValue} 月 ${d.dayOfMonth} 日  星期"+days[d.dayOfWeek.value-1],Modifier.padding(top=3.dp))
                }
                TextButton(onClick={vm.push(Screen.Plan)},contentPadding=PaddingValues(horizontal=3.dp)){
                    Icon(StudyIcons.calendarDays,null,Modifier.size(17.dp));Spacer(Modifier.width(6.dp));Text("学习计划",fontSize=14.sp)
                }
            }
        }
        if(wide)item {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(30.dp)){
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(14.dp)){DailyWorkspace(vm);DailyTools(vm);Subhead("本周记录");WeeklyStrip(vm)}
                Column(Modifier.weight(1f)){ContinueStudy(vm)}
            }
        }else{
            item{DailyWorkspace(vm)}
            item{DailyTools(vm)}
            item{HorizontalDivider(Modifier.padding(top=2.dp),color=Line)}
            item{ContinueStudy(vm)}
            item{Column{Subhead("本周记录");WeeklyStrip(vm)}}
        }
        item{
            HorizontalDivider(color=Line)
            Spacer(Modifier.height(10.dp))
            Subhead("学习进度","薄弱考点"){vm.openWeak()}
            WhiteCard{
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    DataPoint(count.answered.toString(),"已练试题")
                    DataPoint(if(count.tries==0)"—" else "${count.hits*100/count.tries}%","历史正确率")
                    DataPoint(vm.coach.daily.count{it.value>0}.toString()+" 天","学习天数")
                }
                Spacer(Modifier.height(16.dp))
                Track(count.answered.toFloat()/count.questions.coerceAtLeast(1))
                Hint("已练 ${count.answered} / ${count.questions} 道不同试题",Modifier.padding(top=8.dp))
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
