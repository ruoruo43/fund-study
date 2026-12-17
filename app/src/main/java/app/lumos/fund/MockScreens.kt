package app.lumos.fund

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.net.toUri
import java.net.URI
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay

@Composable internal fun SourceLink(title:String,url:String){
    val context=LocalContext.current
    var failed by remember(url){mutableStateOf(false)}
    TextButton(onClick={
        runCatching{
            val address=URI(url)
            require(address.scheme=="https"&&address.userInfo==null&&address.host!=null)
            context.startActivity(Intent(Intent.ACTION_VIEW,url.toUri()))
        }.onFailure{failed=true}
    },contentPadding=PaddingValues(horizontal=0.dp)){
        Text(title,fontSize=14.sp);Spacer(Modifier.width(6.dp));Icon(StudyIcons.arrowUpRight,null,Modifier.size(16.dp))
    }
    if(failed)SelectionContainer{Hint(url)}
}

@Composable private fun ChoiceBar(values:List<String>,active:Int,enabled:Boolean=true,onPick:(Int)->Unit){
    Row(Modifier.fillMaxWidth().background(Wash,controlShape).padding(4.dp)){
        values.forEachIndexed{i,label->
            val on=i==active
            Box(Modifier.weight(1f).heightIn(min=47.dp).clip(RoundedCornerShape(11.dp))
                .background(if(on)SurfaceBase else Wash).clickable(enabled=enabled){onPick(i)}.padding(horizontal=1.dp,vertical=7.dp),
                contentAlignment=Alignment.Center){
                Text(label,fontSize=15.sp,fontWeight=if(on)FontWeight.Bold else FontWeight.Normal,color=if(on)Pine else Muted)
            }
        }
    }
}

@Composable internal fun OutlineView(vm:StudyModel){
    var year by rememberSaveable{mutableIntStateOf(Outline.latest)}
    val info=remember(vm.course,year){Outline.all(vm.course,year)}
    val policies=remember(year,vm.course){Outline.notes(vm.course,year)}
    val units=remember(vm.subject){syllabus(vm.course,vm.subject!!.papers,vm.subject!!.topics)}
    var open by rememberSaveable(year){mutableIntStateOf(-1)}
    var details by rememberSaveable(year){mutableStateOf(false)}
    Column{
        Top("考纲与更新",vm::back,Course.names.getValue(vm.course))
        key(year){LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(13.dp)){
            item{ChoiceBar(Outline.years.map{"$it 年"},Outline.years.indexOf(year)){year=Outline.years[it]}}
            item{
                Column(Modifier.fillMaxWidth().background(Mist,cardShape).padding(17.dp)){
                    Heading("${info.size} 项考核要求",21)
                    Spacer(Modifier.height(9.dp))
                    Text(listOf(3,2,1).joinToString("    "){level->
                        listOf("","了解","理解","掌握")[level]+" "+info.count{it.level==level}+" 项"
                    },fontSize=15.sp,color=Pine)
                    Spacer(Modifier.height(10.dp))
                    Text(when{
                        year==2025->"历史大纲，适合与 2026 年版比较。下方是复习提要，请以对应年度协会原文为准。"
                        vm.course==1->"相较 2025 年，增加 5 项，扩展不正当竞争的责任要求。注意绩效考核与销售费用等口径变化。"
                        else->"考核编号与能力等级延续 2025 年，大纲补充了私募监管和信息披露方面的参考文件。"
                    },fontSize=15.sp,lineHeight=23.sp,color=Ink)
                    SourceLink("查看协会原文",Outline.notice(year))
                }
            }
            if(year==ATLAS_EDITION)item{
                Group{EntryRow("图解学习地图","按考核编号找图解、实验与自评卡",
                    {BadgeIcon(StudyIcons.layoutGrid)}){vm.openAtlas()}}
            }
            if(policies.isNotEmpty())item{
                Subhead("本期补充","共 ${policies.size} 条")
                policies.forEach{bulletin->
                    Column(Modifier.fillMaxWidth().padding(vertical=10.dp)){
                        Text(bulletin.title,color=Ink,fontWeight=FontWeight.Bold,fontSize=17.sp,lineHeight=25.sp)
                        Spacer(Modifier.height(6.dp))
                        SelectionContainer{Text(bulletin.text,color=Ink,fontSize=vm.readingSize.sp,lineHeight=(vm.readingSize+10).sp)}
                        SourceLink("核对依据",bulletin.url)
                    }
                    HorizontalDivider(color=Line)
                }
            }
            item{
                var extra by rememberSaveable{mutableStateOf(false)}
                Subhead("基础补充",if(extra)"收起" else "查看"){extra=!extra}
                if(extra)Outline.basics(vm.course).forEach{note->
                    Column(Modifier.fillMaxWidth().padding(vertical=8.dp)){
                        Text(note.title,color=Ink,fontWeight=FontWeight.Bold,fontSize=17.sp)
                        Spacer(Modifier.height(6.dp));Text(note.text,fontSize=vm.readingSize.sp,lineHeight=(vm.readingSize+10).sp)
                        SourceLink("核对来源",note.url)
                    }
                    HorizontalDivider(color=Line)
                }
            }
            item{
                Heading("分章提要",19)
                Hint("按编号和能力等级整理，点开可查看考点。",Modifier.padding(top=4.dp))
            }
            itemsIndexed(units,key={_,c->c.id}){i,c->
                val goals=info.filter{it.chapter==c.number}
                Group{
                    EntryRow("第 ${c.number} 章  "+c.name,"${goals.size} 项",trailing=if(open==i)"收起" else "展开"){
                        open=if(open==i)-1 else i
                    }
                    if(open==i)Column(Modifier.padding(start=16.dp,end=16.dp,bottom=18.dp)){
                        goals.forEach{goal->
                            Row(Modifier.fillMaxWidth().then(
                                if(year==ATLAS_EDITION)Modifier.clickable{vm.openAtlas(code=goal.code)}.heightIn(min=48.dp)
                                else Modifier
                            ).padding(vertical=7.dp),verticalAlignment=Alignment.CenterVertically){
                                Text(goal.code,color=Muted,modifier=Modifier.width(50.dp),fontSize=14.sp)
                                Text(goal.label,modifier=Modifier.weight(1f).padding(end=5.dp),fontSize=15.sp,lineHeight=22.sp,color=Ink)
                                Text(goal.ability,color=if(goal.level==3)Pine else Muted,fontSize=14.sp)
                                if(year==ATLAS_EDITION)Icon(StudyIcons.chevronRight,"看图解",Modifier.size(17.dp),tint=Pine)
                            }
                        }
                    }
                }
            }
            item{Subhead("原题核对","查看标记"){details=!details}}
            item{Hint("旧题保留原卷顺序。自动练习会跳过已标记的过时题、重复选项和部分旧规题，不能替代逐题人工审校。")}
            if(details){
                val d=vm.subject!!
                val flagged=d.all.filter{it.qid in d.flags}
                itemsIndexed(flagged){i,sp->Group{EntryRow(sp.short,d.flags.getValue(sp.qid)){vm.practice("核对原题",flagged,i)}}}
            }
        }}
    }
}

private fun dateLabel(time:Long)=Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate().toString()

@Composable private fun SizeChooser(n:Int,ai:Boolean,onChoose:(Int)->Unit){
    val numbers=if(ai)listOf(5,10,20,50,100) else listOf(10,20,50,100)
    Column{
        Subhead("选择题量")
        ChoiceBar(numbers.map{it.toString()},numbers.indexOf(n)){onChoose(numbers[it])}
        Spacer(Modifier.height(9.dp))
        Text(if(n==100)"100 道单选 · 120 分钟 · 60 分合格" else "$n 道单选 · ${n*72/60} 分钟 · 按百分制折算",
            color=Muted,fontSize=14.sp,lineHeight=21.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun ConfirmMock(vm:StudyModel,plan:PaperPlan){
    val desk=vm.mocks
    val refs=desk.preview
    val batches=(refs.size+PaperProtocol.groupSize-1)/PaperProtocol.groupSize
    var show by remember{mutableIntStateOf(-1)}
    ModalBottomSheet(onDismissRequest=desk::closePreview,containerColor=SurfaceBase,
        sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)){
        Column(Modifier.fillMaxWidth().padding(horizontal=20.dp).fillMaxHeight(.9f)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.weight(1f)){Heading("确认出题范围",21)}
                Tool(StudyIcons.close,"关闭",Muted,desk::closePreview)
            }
            Hint("${plan.year} 年 · 待生成 ${refs.size} 题 · ${batches} 批",color=Pine)
            Spacer(Modifier.height(10.dp))
            val connected=vm.api.hasKey&&vm.api.url.isNotBlank()
            Text(if(connected)"将把下方文字片段、考点和生成的题目发送给 ${URI(vm.api.url).host} 的 ${vm.api.model}。"
                else "请先配置兼容服务。未连接时可在这里查看材料范围。",
                fontSize=15.sp,lineHeight=23.sp,color=Ink)
            Hint("同一模型分两次生成和独立作答。每批最多补一次，最多 ${4*batches} 次接口请求，可能计费。不会发送你的答题记录、个人笔记或原题库试题。",
                Modifier.padding(vertical=8.dp))
            LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)){
                items(refs,key={it.slot}){ref->
                    Column(Modifier.fillMaxWidth().clip(controlShape).background(Wash)
                        .clickable{show=if(show==ref.slot)-1 else ref.slot}.padding(13.dp)){
                        Text("${ref.slot}. "+ref.objective.label+" · "+ref.style.label,fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                        Hint(ref.objective.code+" · "+ref.objective.ability+" · "+ref.label,Modifier.padding(top=5.dp))
                        if(show==ref.slot)SelectionContainer{Text(ref.source,Modifier.padding(top=7.dp),fontSize=15.sp,lineHeight=24.sp)}
                    }
                }
            }
            if(connected)Primary("确认发送并组卷",{desk.generate(vm.api)},Modifier.padding(vertical=12.dp))
            else Primary("配置 AI 服务",{desk.closePreview();vm.openConfig()},Modifier.padding(vertical=12.dp))
        }
    }
}

@Composable private fun TraditionalMock(vm:StudyModel){
    val e=vm.coach.exam
    var n by rememberSaveable{mutableIntStateOf(20)}
    Column(Modifier.fillMaxWidth()){
        Heading("题库模考",20)
        Hint("从本机已有题库随机抽取，全程离线。",Modifier.padding(top=6.dp))
        Spacer(Modifier.height(12.dp))
        if(e!=null&&!e.finished){
            Primary("继续模拟 · 已选 ${e.picks.size} / ${e.ids.size} 题",{vm.examPage(e.pos)})
        }else{
            SizeChooser(n,false){n=it}
            Spacer(Modifier.height(18.dp))
            Primary("开始 ${n*72/60} 分钟模拟",{vm.challenge(n)})
            if(e!=null)StudyLine("上次成绩 ${e.hits} / ${e.ids.size}","查看复盘",StudyIcons.graph){vm.push(Screen.Result)}
        }
    }
}

@Composable internal fun MockHub(vm:StudyModel){
    val desk=vm.mocks
    val active=desk.archive.active
    val focus=desk.target
    var discard by remember{mutableStateOf(false)}
    val linked=vm.api.hasKey&&vm.api.url.isNotBlank()
    val current=desk.generating||desk.busy
    desk.plan?.let{ConfirmMock(vm,it)}
    if(discard&&active!=null)AlertDialog(onDismissRequest={discard=false},title={Heading("放弃这份试卷？",20)},
        text={Text("将删除这份尚未开考的 AI 试卷，已经消耗的接口用量无法退回。历史考试保留。")},
        confirmButton={TextButton({discard=false;desk.abandon()}){Text("确认放弃",color=Coral)}},
        dismissButton={TextButton({discard=false}){Text("取消")}})
    Column{
        Top("模拟考试",vm::back,Course.label(vm.course)){
            TextButton(onClick={vm.push(Screen.Outline)},enabled=!current){Text("考试大纲")}
        }
        LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(17.dp)){
            item{ChoiceBar(listOf("题库模考","AI 出题"),desk.tab,!current){desk.tab=it}}
            if(desk.tab==0)item{TraditionalMock(vm)}
            else {
                if(active==null){
                    item{
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Icon(StudyIcons.spark,null,tint=Pine,modifier=Modifier.size(22.dp))
                            Spacer(Modifier.width(9.dp));Heading(if(focus==null)"按考纲组卷" else "错点专项",20)
                        }
                        Spacer(Modifier.height(9.dp))
                        if(focus!=null){
                            Text(focus.title+" · "+focus.code,color=Pine)
                            TextButton(desk::resetFocus){Text("切换为综合卷")}
                        }else Hint("同科目跨章取题，题量参考考点分布，非官方分值比例。AI 试题不代表真题，交卷后可对照依据。")
                    }
                    item{
                        Subhead("大纲版本")
                        ChoiceBar(Outline.years.map{"$it 年"},Outline.years.indexOf(desk.year),!current){
                            desk.choose(Outline.years[it],desk.length)
                        }
                    }
                    item{SizeChooser(desk.length,true){desk.choose(desk.year,it)}}
                    item{
                        Primary("预览出题范围",desk::prepare,enabled=!current)
                        if(!linked)TextButton(vm::openConfig,contentPadding=PaddingValues(3.dp)){
                            Text("配置 AI 服务")
                        }
                    }
                }else item{
                    WhiteCard{
                        Heading("${active.plan.year} 年 · AI 模拟卷",20)
                        Hint("共 ${active.plan.size} 道题 · ${active.plan.size*72/60} 分钟",Modifier.padding(top=5.dp))
                        Spacer(Modifier.height(15.dp))
                        when(active.state){
                            PREPARING->{
                                Text("已复核 ${active.items.size} / ${active.plan.size} 题",fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                                Track(active.items.size.toFloat()/active.plan.size,Modifier.padding(vertical=11.dp))
                                if(desk.generating){
                                    Hint(desk.status)
                                    Hint("请保持此页面在前台，离开后会暂停。",Modifier.padding(top=7.dp))
                                    OutlinedButton(onClick=desk::pause,modifier=Modifier.fillMaxWidth(),shape=controlShape){Text("暂停组卷")}
                                }else Primary("继续补齐试题",desk::prepare,enabled=!current)
                            }
                            READY->Primary("开始考试",{desk.take(active){vm.push(Screen.AiPaper)}},enabled=!current)
                            RUNNING->Primary("继续考试 · 已选 ${active.answered} 题",{desk.take(active){vm.push(Screen.AiPaper)}},enabled=!current)
                        }
                        if(!current&&active.state!=RUNNING)TextButton({discard=true}){Text("放弃当前组卷",color=Muted)}
                    }
                }
                if(desk.busy)item{LinearProgressIndicator(Modifier.fillMaxWidth())}
                if(desk.note.isNotBlank())item{Hint(desk.note,color=if(active?.state==READY)Good else Coral)}
                if(!current)item{
                    StudyLine("高频错误知识点","按错点复习或出专项卷",StudyIcons.target,Plum,lilac){vm.errorTopics()}
                }
                if(desk.archive.past.isNotEmpty())item{Subhead("历史试卷","最近 50 份")}
                items(desk.archive.past,key={it.id}){p->
                    StudyLine("${p.year} 年 · ${p.size} 题    "+(p.score?.let{"$it 分"}?:"待核对"),dateLabel(p.created)+" · 错 ${p.mistakes} 题",StudyIcons.files){
                        if(!current)desk.past(p.id){vm.push(Screen.AiPaper)}
                    }
                }
                if(!current)item{SourceLink("考试形式依据",Outline.examNotice)}
            }
        }
    }
}

@Composable private fun AiReviewBody(vm:StudyModel,question:AiItem,pick:String?,canFlag:Boolean){
    val item=question.item
    val ref=question.ref
    val good=pick==item.key
    Column(Modifier.fillMaxWidth()){
        QuestionCard(vm,question.question(),pick,true,{})
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().background(if(good)RightBg else Peach,controlShape).padding(15.dp),
            verticalAlignment=Alignment.CenterVertically){
            Text("参考答案 ${item.key}",Modifier.weight(1f),fontWeight=FontWeight.Bold,color=Ink,fontSize=17.sp)
            Text(if(pick==null)"未作答" else "你选了 $pick",color=if(good)Good else Coral)
        }
        Spacer(Modifier.height(17.dp))
        Heading("AI 解析",19)
        Hint("${ref.objective.code} · ${ref.objective.label} · ${ref.objective.ability}",Modifier.padding(vertical=8.dp),Pine)
        SelectionContainer{Text(item.why,fontSize=vm.readingSize.sp,lineHeight=(vm.readingSize+11).sp)}
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().clip(controlShape).background(Wash).padding(16.dp)){
            Text(ref.label,color=Ink,fontSize=15.sp,lineHeight=23.sp,fontWeight=FontWeight.SemiBold)
            Spacer(Modifier.height(7.dp))
            SelectionContainer{Text(item.evidence,fontSize=16.sp,color=Ink,lineHeight=25.sp)}
            val topic=vm.subject?.topicById?.get(ref.id)
            if(topic!=null)TextButton({vm.read(topic)}){Text("查看对应讲义")}
            else Outline.referenceNote(ref.objective,vm.mocks.run?.plan?.year?:2026)?.let{SourceLink("核对官方文件",it.url)}
        }
        TextButton(onClick={vm.discuss(question,pick)}){Icon(StudyIcons.spark,null,Modifier.size(17.dp));Spacer(Modifier.width(6.dp));Text("问 AI · 核对本题")}
        if(canFlag){
            var confirm by remember(item.slot){mutableStateOf(false)}
            TextButton(onClick={confirm=true},enabled=!vm.mocks.busy){Text(if(question.disputed)"重新计入统计" else "标记存疑，不计分和错频")}
            if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Heading(if(question.disputed)"恢复此题？" else "将此题标为存疑？",19)},
                text={Text(if(question.disputed)"将按原选择恢复分数和错频统计。" else "此题会保留在试卷中，分数按其余有效题目重新折算。以后可以恢复。")},
                confirmButton={TextButton({confirm=false;vm.mocks.dispute(item.slot)}){Text("确认")}},
                dismissButton={TextButton({confirm=false}){Text("取消")}})
        }
    }
}

@Composable internal fun AiPaperView(vm:StudyModel){
    val desk=vm.mocks
    val run=desk.run?:return
    val size=run.plan.size
    val item=run.current?:return
    val marked=run.state==MARKED
    var grid by remember{mutableStateOf(false)}
    var finish by remember{mutableStateOf(false)}
    var filter by rememberSaveable(run.id){mutableIntStateOf(0)}
    var detail by rememberSaveable(run.id){mutableStateOf(false)}
    var seconds by remember(run.id){mutableLongStateOf(((run.ends-System.currentTimeMillis()+999)/1000).coerceAtLeast(0))}
    BackHandler(enabled=marked&&detail&&!vm.chatOpen){detail=false;vm.resetChat()}
    LaunchedEffect(run.id,marked){
        if(!marked)while(true){
            seconds=((run.ends-System.currentTimeMillis()+999)/1000).coerceAtLeast(0)
            if(seconds==0L&&!desk.busy){grid=false;finish=false;desk.finish();break}
            delay(500)
        }
    }
    Column{
        Top(if(!marked)"AI 模考" else if(detail)"逐题复盘" else "模考成绩",{
            if(marked&&detail){detail=false;vm.resetChat()}else vm.back()
        },if(!marked||detail)"第 ${run.position+1} / $size 题" else "${run.plan.year} 年 · $size 道单选"){
            if(!marked)Text("%02d:%02d".format(seconds/60,seconds%60),color=if(seconds<120)Coral else Pine,
                fontWeight=FontWeight.Bold,fontSize=17.sp)
            if(!marked||detail)Tool(StudyIcons.layoutGrid,"答题卡"){grid=true}
            if(!marked)TextButton({finish=true},enabled=!desk.busy){Text("交卷")}
        }
        if(desk.note.isNotBlank())Hint(desk.note,Modifier.padding(horizontal=19.dp),Coral)
        if(!marked||detail){
            Track((run.position+1f)/size,height=4)
            key(run.id,run.position,marked){
                LazyColumn(Modifier.weight(1f),contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(8.dp)){
                    if(!marked){
                        item{Hint("已答 ${run.answered} / $size   ·   ${run.plan.year} 年考纲   ·   AI 生成")}
                        item{QuestionCard(vm,item.question(),item.pick,false,desk::pick)}
                    }else item{AiReviewBody(vm,item,item.pick,true)}
                }
            }
            HorizontalDivider(color=Line)
            Row(Modifier.padding(horizontal=16.dp,vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                OutlinedButton(onClick={desk.move(run.position-1)},enabled=run.position>0&&!desk.busy,
                    shape=controlShape,modifier=Modifier.weight(1f).heightIn(min=50.dp)){Text("上一题")}
                Button(onClick={
                    if(run.position<size-1)desk.move(run.position+1) else if(marked)detail=false else finish=true
                },enabled=!desk.busy,shape=controlShape,modifier=Modifier.weight(1f).heightIn(min=50.dp)){
                    Text(if(run.position<size-1)"下一题" else if(marked)"返回成绩" else "交卷")
                }
            }
        }else{
            val chosen=run.items.values.sortedBy{it.ref.slot}.filter{when(filter){
                1->it.pick!=null&&!it.correct&&!it.disputed
                2->it.pick==null&&!it.disputed
                3->it.disputed
                else->true
            }}
            LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(12.dp)){
                item{
                    Column(Modifier.fillMaxWidth().background(Mist,cardShape).padding(19.dp)){
                        val score=run.score
                        Text(score?.let{"$it 分"}?:"无有效成绩",fontSize=36.sp,fontWeight=FontWeight.Bold,color=Pine)
                        Hint("答对 ${run.hits}   ·   答错 ${run.answered-run.hits}   ·   未答 ${run.valid-run.answered}   ·   存疑 ${run.disputed}",Modifier.padding(top=7.dp),Ink)
                        Hint(if(score==null)"全部题目已标记存疑" else if(run.valid==100)if(score>=60)"达到模拟合格线" else "未达到模拟合格线"
                            else "按 ${run.valid} 道有效题折算。未答题不计错频。",Modifier.padding(top=5.dp))
                    }
                }
                item{StudyLine("高频错误知识点","查看本次与历次薄弱项",StudyIcons.target){vm.errorTopics()}}
                item{ChoiceBar(listOf("全部","答错","未答","存疑"),filter){filter=it}}
                if(chosen.isEmpty())item{Placeholder("本组没有题目")}
                items(chosen,key={it.ref.slot}){q->
                    Column{
                        Row(Modifier.fillMaxWidth().clickable{desk.move(q.ref.slot-1);detail=true}.padding(vertical=9.dp),
                            verticalAlignment=Alignment.CenterVertically){
                            Column(Modifier.weight(1f).padding(end=9.dp)){
                                Text("${q.ref.slot}. ${q.item.stem}",fontSize=16.sp,lineHeight=25.sp,maxLines=3,overflow=TextOverflow.Ellipsis)
                                Hint(q.ref.objective.label,Modifier.padding(top=4.dp))
                            }
                            Text(when{q.disputed->"存疑";q.pick==null->"未答";q.correct->"正确";else->"答错"},
                                color=when{q.disputed||q.pick==null->Muted;q.correct->Good;else->Coral},fontSize=14.sp)
                            Icon(StudyIcons.chevronRight,null,Modifier.size(17.dp),tint=Muted)
                        }
                        HorizontalDivider(color=Line)
                    }
                }
            }
        }
    }
    if(grid)NumberDialog(run.position,(1..size).map{n->
        val q=run.items.getValue(n)
        when{q.disputed->3;q.pick==null->0;!marked||q.correct->1;else->2}
    },!marked,{i->grid=false;desk.move(i);if(marked)detail=true},{grid=false})
    if(finish&&!marked)AlertDialog(onDismissRequest={finish=false},title={Heading("确认交卷？",20)},
        text={Text("已答 ${run.answered} / $size 题。未答题不得分，也不会列入错频。")},
        confirmButton={TextButton({finish=false;desk.finish()}){Text("交卷计分")}},
        dismissButton={TextButton({finish=false}){Text("继续答题")}})
}

@Composable internal fun WeakTopics(vm:StudyModel){
    val desk=vm.mocks
    val data=vm.subject!!
    val local=vm.records
    val stats=remember(local,data){
        practiceWeakness(data,local).sortedByDescending{it.wrong}
    }
    var tab by rememberSaveable{mutableIntStateOf(0)}
    var high by rememberSaveable{mutableStateOf(true)}
    val ai=desk.archive.areas.filter{!high||it.wrong>=2}
    val bank=stats.filter{!high||it.wrong>=2}
    Column{
        Top("高频错误知识点",vm::back,Course.label(vm.course))
        Column(Modifier.padding(horizontal=19.dp)){
            ChoiceBar(listOf("AI 模考","题库练习"),tab){tab=it}
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.weight(1f)){Hint("高频指同一考点累计错 2 次及以上。")}
                TextButton({high=!high}){Text(if(high)"查看全部" else "只看高频",fontSize=14.sp)}
            }
            Hint(if(tab==0)"按年度及考纲编号归集。未答、存疑和重练不累计。" else "按题目主标签归集，未标注题目可能使用建议分类。",Modifier.padding(bottom=6.dp))
            if(desk.note.isNotEmpty()&&desk.busy.not())Hint(desk.note,color=Coral)
        }
        key(tab,high){LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(12.dp)){
            if(desk.busy)item{LinearProgressIndicator(Modifier.fillMaxWidth())}
            else if((if(tab==0)ai.isEmpty() else bank.isEmpty()))item{
                Placeholder(if(high)"还没有重复错的知识点" else "这里暂时没有错题",
                    if(high)"可以切换到全部，查看只错过一次的知识点。" else "完成练习或模拟卷后，错误记录会在这里汇总。")
            }
            if(tab==0)items(ai,key={"${it.year}/${it.code}"}){stat->
                WhiteCard{
                    Hint("${stat.year} 年 · ${stat.code}",color=Pine)
                    Heading(stat.title,18)
                    Hint("共答 ${stat.attempts} 次，错 ${stat.wrong} 次 · 最近 ${dateLabel(stat.recent)}",Modifier.padding(top=4.dp))
                    Track(stat.wrong.toFloat()/stat.attempts.coerceAtLeast(1),Modifier.padding(vertical=12.dp),tint=Coral,base=Peach)
                    Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
                        FilledTonalButton(onClick={desk.mistakes(stat){vm.push(Screen.RetryAi)}},
                            modifier=Modifier.weight(1f).heightIn(min=48.dp),shape=controlShape){Text("重练错题")}
                        OutlinedButton(onClick={vm.showMocks(1,stat)},modifier=Modifier.weight(1f).heightIn(min=48.dp),
                            shape=controlShape,enabled=desk.archive.active==null){Text("再出一组")}
                    }
                    if(stat.year==ATLAS_EDITION && stat.code in StudyAtlas.book(vm.course).byCode){
                        TextButton(onClick={vm.openAtlas(code=stat.code)}){Text("看对应图解与思路")}
                    }
                    if(desk.archive.active!=null)Hint("当前有未完成试卷，完成后可再出一组。")
                }
            }
            else items(bank,key={it.label}){point->
                Group{EntryRow(point.label,"答过 ${point.attempts} 次 · 错 ${point.wrong} 次",trailing="专项练习"){
                    vm.practice(point.label,point.spots)
                }}
            }
        }}
    }
}

@Composable internal fun RetryAi(vm:StudyModel){
    val group=vm.mocks.repeat
    if(group.isEmpty()){LaunchedEffect(Unit){vm.back()};return}
    var i by remember{mutableIntStateOf(0)}
    val q=group[i].item
    var answer by remember(i){mutableStateOf<String?>(null)}
    Column{
        Top("重练错题",vm::back,"第 ${i+1} / ${group.size} 题")
        key(i){LazyColumn(Modifier.weight(1f),contentPadding=feedPadding){
            item{if(answer==null)QuestionCard(vm,q.question(),null,false,{answer=it})else AiReviewBody(vm,q,answer,false)}
        }}
        Primary(if(i==group.lastIndex)"结束复习" else "下一题",{if(i==group.lastIndex)vm.back()else i++},
            Modifier.padding(horizontal=17.dp,vertical=12.dp),enabled=answer!=null)
    }
}
