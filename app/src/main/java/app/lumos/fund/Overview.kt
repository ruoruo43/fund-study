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

@Composable fun Dashboard(vm:StudyModel){
    val data=vm.subject!!
    val stat=vm.stats
    val due=remember(vm.records,vm.coach.day){ vm.coach.due(data,vm.records) }
    val need=data.review.history.count{it.wrong>=2}
    val name=vm.lastTitle.ifBlank{"随手练 10 题"}
    val day=LocalDate.now()
    val exam=vm.coach.exam
    LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(14.dp)){
        item {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(23.dp)).background(Pine)){
                Image(painterResource(R.drawable.lighthouse),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop,alignment=Alignment.CenterEnd)
                Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color(0xe2053941),Color(0xa5074146),Color(0x1200363b)))))
                Column(Modifier.fillMaxWidth().padding(horizontal=21.dp,vertical=20.dp)){
                    Text(Course.names.getValue(vm.course),fontSize=14.sp,fontWeight=FontWeight.Medium,color=Color(0xffe2f3ed))
                    Spacer(Modifier.height(13.dp))
                    Row(verticalAlignment=Alignment.Bottom){
                        Text(stat.today.toString(),fontSize=36.sp,lineHeight=41.sp,fontWeight=FontWeight.Bold,color=Color.White)
                        Text(" / "+vm.coach.goal+" 题",color=Color.White,fontSize=16.sp,modifier=Modifier.padding(bottom=4.dp))
                    }
                    Text(if(stat.today>=vm.coach.goal)"今日目标已达成" else "今日练习进度",fontSize=13.sp,color=Color(0xffdaeee8))
                    Spacer(Modifier.height(19.dp))
                    Button(onClick=vm::resume,colors=ButtonDefaults.buttonColors(containerColor=Color(0xffffdc91),contentColor=Color(0xff223937)),
                        shape=CircleShape,contentPadding=PaddingValues(horizontal=18.dp,vertical=11.dp)){
                        Icon(Icons.Default.PlayArrow,null,Modifier.size(19.dp))
                        Spacer(Modifier.width(5.dp));Text(if(vm.lastTitle.isBlank())"开始练习" else "继续练习",fontWeight=FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(11.dp)){
                WhiteCard(Modifier.weight(1f),{vm.push(Screen.Plan)}){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Icon(Icons.Default.DateRange,null,tint=Pine,modifier=Modifier.size(19.dp));Spacer(Modifier.width(7.dp));Text("复习计划",fontSize=14.sp,fontWeight=FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(9.dp))
                    Text(if(due.isEmpty())"暂无到期题" else due.size.toString()+" 题待练",fontWeight=FontWeight.Bold,fontSize=19.sp,color=Pine)
                    Hint("目标 · 薄弱考点")
                }
                WhiteCard(Modifier.weight(1f),{vm.review(Review.Repeated)}){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Icon(Icons.Default.Refresh,null,tint=Amber,modifier=Modifier.size(19.dp));Spacer(Modifier.width(7.dp));Text("重复错题",fontSize=14.sp,fontWeight=FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(9.dp))
                    Text("$need 题",fontWeight=FontWeight.Bold,fontSize=19.sp,color=Amber)
                    Hint("站内错过至少两次")
                }
            }
        }
        item {
            Subhead("接着学",day.monthValue.toString()+" 月 "+day.dayOfMonth+" 日")
            Spacer(Modifier.height(4.dp))
            Group {
                EntryRow(name,if(vm.lastTitle.isBlank())"优先抽取未做过的题目" else "上次练到第 "+vm.lastNumber+" 题",badge={BadgeIcon(Icons.AutoMirrored.Filled.List)}){vm.resume()}
                DividerLine()
                val last=vm.lastLesson
                EntryRow(last?.title?:"翻阅考点",last?.let{it.pages+" · 继续阅读"}?:"共 "+stat.topics+" 条 · 讲义与速记",badge={BadgeIcon(Icons.Default.Create,Sky,Ocean)}){
                    if(last!=null)vm.read(last) else vm.home(Screen.Read)
                }
                DividerLine()
                EntryRow(if(exam==null||exam.finished)"限时模拟" else "继续模拟",
                    if(exam==null||exam.finished)"任选题量，结束后统一复盘" else "已选 "+exam.picks.size+" / "+exam.ids.size+" 题",
                    badge={BadgeIcon(Icons.Default.DateRange,cream,Amber)}){vm.push(Screen.Plan)}
            }
        }
        item {
            Subhead("本机记录","我的笔记"){vm.push(Screen.Notes)}
            WhiteCard {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    DataPoint(stat.answered.toString(),"已练题数")
                    DataPoint(if(stat.tries==0)"—" else (stat.hits*100/stat.tries).toString()+"%","答题正确率")
                    DataPoint(vm.records.values.count{it.pending}.toString(),"待攻克")
                }
                Spacer(Modifier.height(17.dp))
                LinearProgressIndicator(progress={stat.answered.toFloat()/stat.questions.coerceAtLeast(1)},
                    modifier=Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),trackColor=Mist)
                Hint("已练 "+stat.answered+" / "+stat.questions+" 道不同的题",Modifier.padding(top=7.dp))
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
    Column {
        Top("学习计划",vm::back,Course.label(vm.course))
        LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(14.dp)){
            item {
                WhiteCard {
                    Heading("每日目标",18)
                    Hint("按当天练过的不同题目计算，重复作答不重复计数。")
                    Spacer(Modifier.height(10.dp))
                    val sizes=listOf(10,20,30,50,100)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        sizes.forEach{ n->
                            val on=n==coach.goal
                            Box(Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(if(on)Pine else Paper)
                                .clickable { coach.goal(n) }.padding(vertical=12.dp),contentAlignment=Alignment.Center){
                                Text("$n",color=if(on)Color.White else Ink,fontSize=15.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(21.dp))
                    Hint("近七天 · 本科答题量")
                    Row(Modifier.fillMaxWidth().padding(top=10.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        val days=(6 downTo 0).map{coach.day-it}
                        val max=days.maxOf {coach.daily[it]?:0}.coerceAtLeast(coach.goal)
                        days.forEach { d->
                            val n=coach.daily[d]?:0
                            Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                                Hint(n.toString())
                                Box(Modifier.width(15.dp).height(46.dp),contentAlignment=Alignment.BottomCenter){
                                    Box(Modifier.fillMaxWidth().height((4+42*n/max).dp).background(
                                        if(n!=0)Pine else Line,RoundedCornerShape(6.dp)))
                                }
                                Hint(if(d==coach.day)"今" else LocalDate.ofEpochDay(d).dayOfMonth.toString())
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
                        val batch=recall.ifEmpty{data.topics.shuffled().take(10)}
                        vm.read(batch.first(),batch,true)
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
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                            times.forEach { n->FilterChip(selected=length==n,onClick={length=n},label={Text("$n 题",fontSize=13.sp)}) }
                        }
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
    val icons=listOf(Icons.Default.Star,Icons.Default.DateRange,Icons.AutoMirrored.Filled.List,Icons.Default.Build,
        Icons.Default.Create,Icons.Default.ThumbUp,Icons.Default.Refresh,Icons.Default.Done)
    val fg=listOf(Pine,Ocean,Plum,Amber)
    val bg=listOf(Mist,Sky,Color(0xffeeebf9),cream)
    LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(12.dp)){
        item{
            Heading("分类练习",24)
            Hint(Course.names.getValue(vm.course)+" · "+data.all.size+" 道去重试题")
        }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                Button(onClick=vm::quick,shape=RoundedCornerShape(14.dp),modifier=Modifier.weight(1f).heightIn(min=50.dp)){
                    Icon(Icons.Default.PlayArrow,null,Modifier.size(19.dp));Text("随手练 10 题")
                }
                OutlinedButton(onClick={vm.push(Screen.Plan)},shape=RoundedCornerShape(14.dp),modifier=Modifier.weight(1f).heightIn(min=50.dp)){
                    Text("限时模拟")
                }
            }
        }
        item{
            Group {
                Course.categories.forEachIndexed{i,cat->
                    val list=data.papers.filter {it.category==cat}
                    val count=list.sumOf {it.count}
                    val units=when(i){0,2,4->"章";1,3->"套";7->"期";else->"组"}
                    if(i>0)DividerLine()
                    EntryRow(cat,list.size.toString()+" "+units+" · "+count+" 题",
                        badge={BadgeIcon(icons[i],bg[i%4],fg[i%4])}){vm.papers(cat)}
                }
            }
        }
        item{Hint("各分类保留原卷题序，同题可能出现在多套试卷中。")}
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
                val completed=data.membership[p.id].orEmpty().count{(vm.records[it]?.times?:0)>0}
                WhiteCard(action={chosen=p}) {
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
        val pos=vm.progress.lastPos(vm.course,p.id)
        AlertDialog(onDismissRequest={chosen=null},title={Text(p.title,fontSize=19.sp)},
            text={Text("共 "+p.count+" 题。答题后显示解析，可随时返回或跳题。")},
            confirmButton={TextButton(onClick={chosen=null;vm.practicePaper(p)}){Text(if(pos>1)"从第 $pos 题继续" else "开始练习")}},
            dismissButton={TextButton(onClick={chosen=null;if(pos>1)vm.practicePaper(p,true)}){Text(if(pos>1)"从头开始" else "取消")}})
    }
}
