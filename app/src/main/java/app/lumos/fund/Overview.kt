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


private val highlights=listOf("错题本","随手练","考点自测","限时模拟")
@Composable private fun Hero(vm:StudyModel,due:Int){
    val done=vm.stats.today
    val goal=vm.coach.goal
    val remains=(goal-done).coerceAtLeast(0)
    val n=if(remains==0)10 else minOf(remains,10)
    val color=if(vm.course==1) Deep else Color(0xff112e50)
    val visual=if(vm.course==1)R.drawable.lighthouse else R.drawable.sail
    val art by key(visual){produceState<ImageBitmap?>(null,visual){
        value=withContext(Dispatchers.IO){vm.library.art(visual)}
    }}
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp)).background(color)){
        art?.let { Image(it,null,Modifier.matchParentSize(),contentScale=ContentScale.Crop,alignment=Alignment.CenterEnd) }
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to color.copy(.88f),.46f to color.copy(.72f),.80f to Color.Transparent)))
        Column(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=17.dp)){
            Text(Course.names.getValue(vm.course),color=Color.White,fontSize=15.sp,fontWeight=FontWeight.Medium)
            Spacer(Modifier.height(11.dp))
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("$done",fontSize=37.sp,lineHeight=43.sp,fontWeight=FontWeight.Bold,color=Color.White)
                Text("  /  $goal 题",color=Color.White,fontSize=15.sp,fontWeight=FontWeight.Medium,modifier=Modifier.padding(top=9.dp))
            }
            Spacer(Modifier.height(7.dp))
            Box(Modifier.widthIn(max=224.dp).fillMaxWidth(.52f).height(6.dp).clip(CircleShape).background(Color.White.copy(.24f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth((done.toFloat()/goal).coerceIn(0f,1f)).background(Sun))
            }
            Spacer(Modifier.height(8.dp))
            Text(when{remains==0->"今日目标已完成";due>0->"还差 "+remains+" 题 · 先复习再学新题";else->"还差 "+remains+" 题完成目标"},
                color=Color(0xffe7f6f2),fontSize=13.sp,lineHeight=18.sp)
            Spacer(Modifier.height(15.dp))
            Button(onClick=vm::todayPractice,colors=ButtonDefaults.buttonColors(containerColor=Sun,contentColor=Color(0xff173332)),
                shape=CircleShape,contentPadding=PaddingValues(horizontal=17.dp,vertical=11.dp),modifier=Modifier.heightIn(min=48.dp)){
                Icon(Icons.Default.PlayArrow,null,Modifier.size(20.dp));Spacer(Modifier.width(5.dp))
                Text(if(remains==0)"加练 10 题" else "今日练习 · $n 题",fontSize=15.sp,fontWeight=FontWeight.Bold)
            }
        }
    }
}

@Composable private fun Shortcuts(vm:StudyModel){
    val icons=listOf(StudyIcons.review,StudyIcons.quiz,StudyIcons.cards,StudyIcons.timer)
    val bg=listOf(Mist,Sky,lilac,cream)
    val ink=listOf(Pine,Ocean,Plum,Amber)
    Row(Modifier.fillMaxWidth().clip(cardShape).background(SurfaceBase).padding(horizontal=3.dp)){
        icons.forEachIndexed{i,icon->
            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable{
                when(i){
                    0->vm.review(Review.Mistakes)
                    1->vm.quick()
                    2->vm.recallBatch()
                    else->vm.openExam()
                }
            }.padding(vertical=13.dp,horizontal=2.dp),horizontalAlignment=Alignment.CenterHorizontally){
                BadgeIcon(icon,bg[i],ink[i],41)
                Spacer(Modifier.height(6.dp))
                Text(highlights[i],color=Ink,fontSize=14.sp,
                    textAlign=TextAlign.Center,fontWeight=FontWeight.Medium)
            }
        }
    }
}
@Composable private fun LastStudy(vm:StudyModel){
    val data=vm.subject!!
    val recent=vm.lastLesson
    val unfinished=vm.coach.exam?.takeIf{!it.finished}
    Column{
        Subhead("接着学","全部笔记"){vm.push(Screen.Notes)}
        Group{
            if(unfinished!=null){
                EntryRow("继续模拟","已选 "+unfinished.picks.size+" / "+unfinished.ids.size+" 题 · 计时中",
                    badge={BadgeIcon(StudyIcons.timer,cream,Amber)}){vm.examPage(unfinished.pos)}
                DividerLine()
            }
            if(vm.lastTitle.isNotEmpty()) EntryRow(vm.lastTitle,"继续练习 · 第 "+vm.lastNumber+" 题",badge={BadgeIcon(StudyIcons.quiz)}){vm.resume()}
            else EntryRow("重复错题","站内错过两次及以上 · "+data.review.history.count{it.wrong>=2}+" 题",badge={BadgeIcon(StudyIcons.review,cream,Amber)}){vm.review(Review.Repeated)}
            DividerLine()
            EntryRow(recent?.title?:"翻阅考点",recent?.let{it.pages+" · 继续阅读"}?:"共 "+vm.stats.topics+" 条 · 讲义与速记",badge={BadgeIcon(StudyIcons.book,Sky,Ocean)}){
                if(recent==null)vm.home(Screen.Read) else vm.read(recent)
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
@Composable fun Dashboard(vm:StudyModel){
    val data=vm.subject!!
    val due=remember(vm.records,vm.coach.day){vm.coach.due(data,vm.records).size}
    val cards=remember(vm.coach.memory,vm.coach.day){vm.coach.dueCards(data).size}
    val wide=with(LocalDensity.current){LocalWindowInfo.current.containerSize.width.toDp()>=830.dp}
    LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(13.dp)){
        item{
            Column{
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Heading("今日学习",23)
                    Spacer(Modifier.weight(1f))
                    TextButton({vm.push(Screen.Plan)}){Icon(StudyIcons.graph,null,Modifier.size(18.dp));Spacer(Modifier.width(5.dp));Text("学习计划")}
                }
                Spacer(Modifier.height(6.dp))
                if(wide)Row(horizontalArrangement=Arrangement.spacedBy(14.dp)){
                    Box(Modifier.weight(1.1f)){Hero(vm,due)}
                    Column(Modifier.weight(1f)){Shortcuts(vm);LastStudy(vm)}
                }else Hero(vm,due)
            }
        }
        if(!wide)item{Shortcuts(vm)}
        if(due+cards>0)item{
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Mist)
                .clickable {if(due>0)vm.exerciseDue() else vm.recallBatch()}
                .heightIn(min=51.dp).padding(horizontal=14.dp,vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
                Icon(StudyIcons.review,null,tint=Pine,modifier=Modifier.size(20.dp))
                Spacer(Modifier.width(9.dp))
                val count=listOfNotNull(if(due>0)"$due 道题" else null,if(cards>0)"$cards 个考点" else null)
                Text("今日到期  "+count.joinToString(" · "),fontSize=14.sp,fontWeight=FontWeight.Medium,
                    color=Pine,modifier=Modifier.weight(1f))
                Text(if(due>0)"去复习" else "去自测",color=Pine,fontSize=14.sp,fontWeight=FontWeight.Bold)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,null,tint=Pine,modifier=Modifier.size(19.dp))
            }
        }
        if(!wide)item{LastStudy(vm)}
        item{Week(vm)}
        item{
            val stat=vm.stats
            Group{EntryRow("学习进度","已练 "+stat.answered+" / "+stat.questions+" 道不同试题",badge={BadgeIcon(StudyIcons.graph)},trailing="看薄弱项"){vm.openWeak()}}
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
        LazyColumn(state=state,contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(14.dp)){
            item {
                WhiteCard {
                    Heading("每日目标",18)
                    Hint("按当天练过的不同题目计算，重复作答不重复计数。")
                    Spacer(Modifier.height(10.dp))
                    val sizes=listOf(10,20,30,50,100)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        sizes.forEach{ n->
                            val on=n==coach.goal
                            Box(Modifier.weight(1f).heightIn(min=48.dp).clip(RoundedCornerShape(11.dp)).background(if(on)Pine else Paper)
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
            if(weak.isEmpty())item{Placeholder("尚未发现薄弱考点","带标签的题答错后，可从这里做同考点专项。")}
            items(weak,key={it.label}){point->
                Group{EntryRow(point.label,"作答 "+point.attempts+" 次，错 "+point.wrong+" 次",trailing="练 "+point.spots.size+" 题"){
                    vm.practice(point.label,point.spots)
                }}
            }
        }
    }
}

@Composable fun Bank(vm:StudyModel){
    val data=vm.subject!!
    val icons=listOf(Icons.Default.Star,Icons.Default.DateRange,StudyIcons.quiz,StudyIcons.timer,
        StudyIcons.book,StudyIcons.graph,StudyIcons.review,StudyIcons.cards)
    val fg=listOf(Pine,Ocean,Plum,Amber)
    val bg=listOf(Mist,Sky,lilac,cream)
    val stat=vm.stats
    val counts=remember(data,vm.records){
        Course.categories.map { cat->
            val papers=data.byCategory.getValue(cat)
            val total=papers.sumOf { it.count }
            val done=papers.sumOf { p->data.membership.getValue(p.id).count{(vm.records[it]?.times?:0)>0} }
            Triple(papers.size,done,total)
        }
    }
    LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(10.dp)){
        item {
            Group{
                Column(Modifier.background(Mist).padding(15.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Text("已练 "+stat.answered+" / "+data.all.size+" 题",fontSize=19.sp,fontWeight=FontWeight.Bold,color=Pine)
                        Spacer(Modifier.weight(1f))
                        Hint("不重复计数",color=Pine)
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(progress={stat.answered.toFloat()/data.all.size.coerceAtLeast(1)},
                        modifier=Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),trackColor=Ink.copy(.11f))
                    Spacer(Modifier.height(15.dp))
                    Row(horizontalArrangement=Arrangement.spacedBy(11.dp)){
                        Button(onClick=vm::quick,shape=RoundedCornerShape(14.dp),modifier=Modifier.weight(1f).heightIn(min=48.dp),contentPadding=PaddingValues(6.dp)){
                            Icon(Icons.Default.PlayArrow,null,Modifier.size(18.dp));Text("随手练 10 题")
                        }
                        OutlinedButton(onClick=vm::openExam,shape=RoundedCornerShape(14.dp),modifier=Modifier.weight(1f).heightIn(min=48.dp),
                            contentPadding=PaddingValues(6.dp),border=BorderStroke(1.dp,Pine.copy(.6f))){
                            Icon(StudyIcons.timer,null,Modifier.size(18.dp));Text(" 限时模拟")
                        }
                    }
                }
            }
        }
        item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Heading("分类练习",20)
            Spacer(Modifier.weight(1f))
            TextButton(vm::openWeak){Icon(StudyIcons.graph,null,Modifier.size(18.dp));Spacer(Modifier.width(5.dp));Text("薄弱考点")}
        }}
        items(4){row->
            Row(horizontalArrangement=Arrangement.spacedBy(11.dp),modifier=Modifier.fillMaxWidth().height(IntrinsicSize.Max)){
                repeat(2){col->
                    val i=row*2+col
                    val cat=Course.categories[i]
                    val (groups,done,total)=counts[i]
                    val unit=when(i){0,2,4->"章";1,3->"套";7->"期";else->"组"}
                    Column(Modifier.weight(1f).fillMaxHeight().clip(cardShape).background(SurfaceBase).clickable{vm.papers(cat)}.padding(horizontal=12.dp,vertical=10.dp)){
                        Row(verticalAlignment=Alignment.CenterVertically){
                            BadgeIcon(icons[i],bg[i%4],fg[i%4],32)
                            Spacer(Modifier.width(9.dp))
                            Text(cat,fontWeight=FontWeight.SemiBold,fontSize=16.sp,lineHeight=22.sp)
                        }
                        Spacer(Modifier.height(5.dp))
                        val progress=if(done>0)"$done / $total" else "$total"
                        Hint("$groups $unit · $progress 题")
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Line)) {
                            Box(Modifier.fillMaxWidth(done.toFloat()/total.coerceAtLeast(1)).fillMaxHeight().background(fg[i%4]))
                        }
                    }
                }
            }
        }
        item{Hint("进度条按该组出现的题目统计，同题跨卷共享练习记录。")}
    }
}

@Composable fun PapersScreen(vm:StudyModel){
    val data=vm.subject!!
    val cat=vm.category
    var word by rememberSaveable{mutableStateOf("")}
    val papers=remember(cat,word){data.papers.filter { it.category==cat&&it.title.contains(word.trim(),true) }}
    var chosen by remember{mutableStateOf<ExamPaper?>(null)}
    Column{
        Top(cat,vm::back,Course.label(vm.course)+" · "+papers.size+" 个分组")
        LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(10.dp)){
            item{SearchBox(word,"搜索卷名、章节或日期"){word=it}}
            if(papers.isEmpty())item{Placeholder("未找到分组")}
            items(papers,key={it.id}){p->
                val completed=remember(p.id,vm.records){data.membership[p.id].orEmpty().count{(vm.records[it]?.times?:0)>0}}
                WhiteCard(action={if(p.id in vm.lastPositions)chosen=p else vm.practicePaper(p)}) {
                    Text(p.title,fontSize=16.sp,fontWeight=FontWeight.SemiBold,lineHeight=24.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Hint("已练 $completed / "+p.count+" 题",Modifier.weight(1f))
                        if(p.listed!=null&&p.listed!=p.count)Hint("目录标注 "+p.listed+" 题",color=Amber)
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,null,tint=Pine)
                    }
                    if(completed>0)LinearProgressIndicator(progress={completed.toFloat()/p.count},modifier=Modifier.fillMaxWidth().padding(top=7.dp),trackColor=Mist)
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
