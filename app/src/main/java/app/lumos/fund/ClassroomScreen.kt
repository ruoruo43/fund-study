package app.lumos.fund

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.net.URI
import kotlinx.coroutines.launch

@Composable internal fun ChapterPicker(vm:StudyModel){
    val tutor=vm.classroom
    val chapters=tutor.path
    val log=tutor.trail
    val last=chapters.firstOrNull{it.id==log.last}
    val connected=vm.api.hasKey&&vm.api.url.isNotBlank()
    Column{
        Top("AI 带学",vm::back,Course.names.getValue(vm.course)){
            Tool(StudyIcons.settings,"答疑服务设置"){vm.openConfig()}
        }
        LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(10.dp)){
            item{
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(Mist,lilac))).padding(19.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Icon(StudyIcons.graduationCap,null,Modifier.size(27.dp),tint=Pine)
                        Spacer(Modifier.width(10.dp))
                        Heading(if(last==null)"选一章，跟着老师学" else "继续上次的课",20)
                    }
                    Spacer(Modifier.height(11.dp))
                    if(last!=null){
                        val i=last.resume(log.cursor[last.id],log.finished)
                        Text(last.name,color=Ink,fontSize=16.sp,fontWeight=FontWeight.Medium)
                        Hint("第 ${i+1} 讲 · "+last.units[i].title,Modifier.padding(top=4.dp))
                        Spacer(Modifier.height(15.dp))
                        Primary(if(last.completed(log.finished)==last.total)"回看本章" else "继续学习",{vm.teach(last,i)})
                    }else{
                        Text("每讲先学概念，再看案例，最后用一道情境题检验理解。遇到不清楚的地方可以随时追问。",
                            color=Ink,fontSize=15.sp,lineHeight=24.sp)
                        if(!connected)TextButton(onClick=vm::openConfig,contentPadding=PaddingValues(horizontal=0.dp)){
                            Text("连接 AI 服务",fontWeight=FontWeight.SemiBold)
                            Spacer(Modifier.width(6.dp));Icon(StudyIcons.arrowRight,null,Modifier.size(17.dp))
                        }else Hint("已配置 · "+URI(vm.api.url).host,Modifier.padding(top=8.dp))
                    }
                }
            }
            item{Subhead("章节目录","${chapters.size} 章 · ${chapters.sumOf{it.total}} 讲")}
            if(chapters.isEmpty())item{Placeholder("未找到完整的章节资料","仍可从知识点页查看讲义。")}
            itemsIndexed(chapters,key={_,c->c.id}){index,c->
                val done=c.completed(log.finished)
                val active=done>0||c.id in log.cursor
                Row(Modifier.fillMaxWidth().clip(controlShape).clickable{vm.teach(c,c.resume(log.cursor[c.id],log.finished))}
                    .padding(vertical=11.dp),verticalAlignment=Alignment.Top){
                    Box(Modifier.size(39.dp).background(when{done==c.total->RightBg;active->Mist;else->Wash},RoundedCornerShape(12.dp)),
                        contentAlignment=Alignment.Center){
                        if(done==c.total)Icon(StudyIcons.check,"已学完",Modifier.size(22.dp),tint=Good)
                        else Text((index+1).toString().padStart(2,'0'),color=if(active)Pine else Muted,fontSize=16.sp,fontWeight=FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f).padding(horizontal=14.dp)){
                        Text(c.name,fontSize=17.sp,color=Ink,fontWeight=FontWeight.SemiBold,lineHeight=25.sp)
                        Hint(if(active)"已学 $done / ${c.total} 讲" else "${c.total} 讲 · ${c.units.sumOf{it.topics.size}} 个考点",Modifier.padding(top=5.dp))
                        if(done>0)Track(done.toFloat()/c.total,Modifier.padding(top=9.dp),height=4,tint=if(done==c.total)Good else Pine)
                    }
                    Icon(StudyIcons.chevronRight,null,Modifier.padding(top=8.dp).size(18.dp),tint=Muted)
                }
                HorizontalDivider(color=Line,thickness=.7.dp,modifier=Modifier.padding(start=53.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun ChapterOutline(tutor:Classroom,c:Chapter,close:()->Unit){
    val list=rememberLazyListState((tutor.step-1).coerceAtLeast(0))
    ModalBottomSheet(onDismissRequest=close,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),
        containerColor=SurfaceBase){
        Column(Modifier.fillMaxWidth().padding(horizontal=19.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.weight(1f)){Heading("本章目录",21)}
                Tool(StudyIcons.close,"关闭",Muted,close)
            }
            Hint("已学 ${c.completed(tutor.trail.finished)} / ${c.total} 讲 · ${c.name}")
            LazyColumn(state=list,contentPadding=PaddingValues(vertical=14.dp)){
                itemsIndexed(c.units,key={_,u->u.id}){i,u->
                    val on=i==tutor.step
                    val state=when(u.id){
                        in tutor.trail.revisit->"待复习"
                        in tutor.trail.finished->"已学完"
                        in tutor.trail.saved->"已备课"
                        else->""
                    }
                    Row(Modifier.fillMaxWidth().clip(controlShape).background(if(on)Mist else SurfaceBase)
                        .clickable(enabled=!tutor.writing){close();if(!on||tutor.recap)tutor.enter(c,i)}
                        .padding(14.dp),verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f)){
                            Text("第 ${i+1} 讲 · "+u.title,fontSize=16.sp,lineHeight=23.sp,fontWeight=FontWeight.SemiBold,color=if(on)Pine else Ink)
                            Text(u.topics.joinToString("、"){it.title},Modifier.padding(top=5.dp),color=Muted,fontSize=13.sp,lineHeight=20.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
                        }
                        if(state.isNotEmpty())Hint(state,Modifier.padding(start=9.dp),if(u.id in tutor.trail.revisit)Amber else Pine)
                    }
                }
            }
        }
    }
}

@Composable private fun MaterialPreview(vm:StudyModel,dismiss:()->Unit){
    val t=vm.classroom
    AlertDialog(onDismissRequest=dismiss,title={Heading("本次发送范围",20)},text={
        Column(Modifier.verticalScroll(rememberScrollState()).heightIn(min=160.dp)){
            if(vm.api.hasKey)Hint("接收方 "+URI(vm.api.url).host+" · "+vm.api.model,color=Pine)
            else Hint("尚未配置 AI 服务。现在只在本机预览。",color=Pine)
            Spacer(Modifier.height(8.dp))
            Text("当前讲义文字、课堂内容和你主动发送的提问。不会附带图片、个人笔记、其他章节或错题记录。",fontSize=14.sp,lineHeight=22.sp)
            HorizontalDivider(Modifier.padding(vertical=14.dp),color=Line)
            SelectionContainer{Text(t.previewText(),fontSize=15.sp,lineHeight=25.sp)}
            if(t.discussion.isNotEmpty()){
                Spacer(Modifier.height(18.dp));Heading("还会带上最近对话",16)
                t.discussion.takeLast(4).forEach{turn->
                    Hint("我",Modifier.padding(top=10.dp),Pine);Text(turn.question.take(4000),fontSize=14.sp)
                    Hint("老师",Modifier.padding(top=10.dp),Pine);Text(turn.answer.take(4000),fontSize=14.sp)
                }
            }
        }
    },confirmButton={TextButton(dismiss){Text("关闭")}})
}

@Composable private fun LectureHeader(vm:StudyModel,u:LessonUnit,preview:()->Unit){
    val t=vm.classroom
    Column(Modifier.fillMaxWidth()){
        Hint("第 ${t.step+1} / ${t.chapter!!.total} 讲",color=Pine)
        Spacer(Modifier.height(5.dp))
        Heading(u.title,25)
        Spacer(Modifier.height(5.dp))
        Row(verticalAlignment=Alignment.CenterVertically){
            Hint("本讲 ${u.topics.size} 个考点",Modifier.weight(1f))
            TextButton(preview,contentPadding=PaddingValues(2.dp)){
                Icon(StudyIcons.fileText,null,Modifier.size(16.dp));Spacer(Modifier.width(5.dp));Text("预览材料",fontSize=14.sp)
            }
        }
    }
}

@Composable private fun SourceTopics(vm:StudyModel,u:LessonUnit){
    Column(Modifier.fillMaxWidth().background(Wash,cardShape).padding(horizontal=16.dp,vertical=6.dp)){
        u.topics.forEachIndexed{i,topic->
            if(i>0)HorizontalDivider(color=Line)
            Row(Modifier.fillMaxWidth().clickable{vm.read(topic,u.topics)}.heightIn(min=58.dp).padding(vertical=11.dp),
                verticalAlignment=Alignment.CenterVertically){
                Icon(StudyIcons.book,null,Modifier.size(19.dp),tint=Pine)
                Spacer(Modifier.width(11.dp))
                Text(topic.title,Modifier.weight(1f),fontWeight=FontWeight.Medium,fontSize=15.sp,lineHeight=23.sp,color=Ink)
                Hint(topic.pages,Modifier.padding(horizontal=5.dp))
                Icon(StudyIcons.chevronRight,null,Modifier.size(16.dp),tint=Muted)
            }
        }
    }
}

@Composable private fun OpeningActions(vm:StudyModel){
    val t=vm.classroom
    val enabled=vm.api.hasKey&&vm.api.url.isNotEmpty()
    Column(Modifier.fillMaxWidth().clip(cardShape).background(Mist).padding(17.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Icon(StudyIcons.spark,null,Modifier.size(20.dp),tint=Pine)
            Spacer(Modifier.width(8.dp));Heading("本讲怎么学",18)
        }
        Spacer(Modifier.height(9.dp))
        Text("老师会先讲清这几个概念，用案例演示如何判断，再出题让你试一次。",fontSize=15.sp,lineHeight=24.sp,color=Ink)
        Spacer(Modifier.height(16.dp))
        if(enabled){
            Text("点击开讲将把本讲文字发送到 "+URI(vm.api.url).host+"，可能产生 API 费用。讲解卡保存在本机。",
                fontSize=13.sp,lineHeight=21.sp,color=Ink)
            Spacer(Modifier.height(13.dp))
            Primary("开始 AI 带学",{t.opening(vm.api)},enabled=!t.sending&&!t.writing)
        }else{
            Primary("配置 AI 服务",vm::openConfig)
            Hint("连接后可以听讲、做案例题和追问。未配置时也能离线读讲义、做同章练习。",Modifier.padding(top=10.dp))
        }
    }
}

@Composable private fun CaseQuestion(t:Classroom,card:TeachingCard){
    val selected=t.picked
    val result=card.feedback(selected)
    Column(Modifier.fillMaxWidth()){
        Heading("轮到你了",19)
        Spacer(Modifier.height(9.dp))
        Text(card.question,color=Ink,fontSize=17.sp,lineHeight=27.sp,fontWeight=FontWeight.Medium)
        if(!card.interactive)Hint("可以在下方写出想法，由老师针对你的回答继续讲。",Modifier.padding(top=9.dp))
        else card.options.forEachIndexed{i,option->
            val letter=('A'+i).toString()
            val isPick=letter==selected
            val passed=isPick&&result?.passed==true
            val stroke=if(passed)Good else if(isPick)Coral else Ink
            val color=if(passed)RightBg else if(isPick)Peach else Wash
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().heightIn(min=57.dp).clip(controlShape).background(color)
                .clickable(enabled=!t.sending&&selected==null){t.choose(letter)}.padding(13.dp),
                verticalAlignment=Alignment.CenterVertically){
                Text(letter,Modifier.width(28.dp),color=stroke,fontSize=16.sp,fontWeight=FontWeight.Bold)
                Text(option,Modifier.weight(1f),fontSize=16.sp,lineHeight=25.sp,color=stroke)
                if(isPick)Icon(if(passed)StudyIcons.check else StudyIcons.close,if(passed)"符合参考答案" else "再想一想",
                    Modifier.padding(start=8.dp).size(19.dp),tint=stroke)
            }
        }
        if(result!=null){
            val good=result.passed
            Spacer(Modifier.height(13.dp))
            Column(Modifier.fillMaxWidth().background(if(good)RightBg else Peach,controlShape).padding(15.dp)){
                Text(if(good)"判断正确" else "再想一想",fontWeight=FontWeight.SemiBold,color=if(good)Good else Coral,fontSize=17.sp)
                Spacer(Modifier.height(6.dp))
                SelectionContainer{Text(result.text,color=Ink,fontSize=16.sp,lineHeight=25.sp)}
                Row(horizontalArrangement=Arrangement.spacedBy(15.dp)){
                    TextButton(onClick=t::again,enabled=!t.sending,contentPadding=PaddingValues(1.dp)){Text("再答一次")}
                    TextButton(onClick={t.draft="我选了 $selected，请结合案例讲讲这个选择的判断依据，再考我一个变式。"},enabled=!t.sending,
                        contentPadding=PaddingValues(1.dp)){Text("请老师点评")}
                }
            }
        }
        Hint("AI 生成的课堂题，仅供理解，不计入题库成绩。",Modifier.padding(top=10.dp))
    }
}

@Composable private fun GuideComposer(vm:StudyModel){
    val t=vm.classroom
    val linked=vm.api.hasKey&&vm.api.url.isNotBlank()
    val focus=LocalFocusManager.current
    Column(Modifier.fillMaxWidth().background(Paper).padding(horizontal=16.dp)){
        HorizontalDivider(color=Line)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(9.dp)){
            val prompts=listOf(
                "给我提示" to "我还没想明白，请只给我一个线索，先别公布答案。",
                "换个案例" to "请换个更容易理解的案例讲这一点，然后让我做一次判断。",
                "讲简单些" to "把这里最难的概念用日常语言再讲一次。",
                "再考一题" to "再给一道同考点的简短案例题，等我回答后再讲解。"
            )
            prompts.forEach{(label,text)->
                AssistChip(onClick={t.draft=text},enabled=!t.sending&&!t.writing,label={Text(label,fontSize=13.sp)},shape=CircleShape)
            }
        }
        if(linked){
            Row(verticalAlignment=Alignment.CenterVertically){
                OutlinedTextField(t.draft,{t.draft=it.take(1800)},enabled=!t.sending&&!t.writing,
                    modifier=Modifier.weight(1f),minLines=1,maxLines=4,shape=controlShape,
                    textStyle=LocalTextStyle.current.copy(fontSize=15.sp,lineHeight=23.sp),
                    placeholder={Text("写下答案，或继续追问…",fontSize=14.sp)})
                Spacer(Modifier.width(9.dp))
                FilledIconButton(onClick={focus.clearFocus();if(t.sending)t.stop() else t.ask(vm.api)},
                    enabled=!t.writing&&(t.sending||t.draft.isNotBlank()),modifier=Modifier.size(48.dp)){
                    Icon(if(t.sending)StudyIcons.close else StudyIcons.send,if(t.sending)"停止" else "发送给老师",Modifier.size(20.dp))
                }
            }
            Text("发送至 "+URI(vm.api.url).host+" · 本讲及最近 4 轮对话",color=Muted,modifier=Modifier.padding(vertical=7.dp),
                maxLines=2,overflow=TextOverflow.Ellipsis,fontSize=12.sp,lineHeight=17.sp)
        }else Primary("连接 AI 继续提问",vm::openConfig,Modifier.padding(bottom=12.dp))
    }
}

@Composable private fun FinishUnit(vm:StudyModel,c:Chapter,t:Classroom){
    val ready=!t.writing&&!t.sending
    val practice=t.page?.practice.orEmpty()
    Column(Modifier.fillMaxWidth()){
        if(practice.isNotEmpty())OutlinedButton(onClick={vm.practice("同章巩固 · "+c.name,practice)},enabled=ready,
            modifier=Modifier.fillMaxWidth().heightIn(min=50.dp),shape=controlShape,border=BorderStroke(1.dp,Line)){
            Icon(StudyIcons.quiz,null,Modifier.size(18.dp));Spacer(Modifier.width(8.dp));Text("同章原题 · ${practice.size} 题")
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
            FilledTonalButton(onClick={t.mark(true)},enabled=ready,modifier=Modifier.weight(1f).heightIn(min=51.dp),
                shape=controlShape,contentPadding=PaddingValues(7.dp)){Text("稍后复习")}
            Button(onClick={t.mark(false)},enabled=ready,modifier=Modifier.weight(1.35f).heightIn(min=51.dp),
                shape=controlShape,contentPadding=PaddingValues(7.dp)){
                Text(if(c.units.all{it==t.current||it.id in t.trail.finished})"完成本章" else "学完，下一讲")
            }
        }
        Hint("进度只记在本机。进入下一讲时不会自动请求 AI。",Modifier.padding(top=9.dp))
    }
}

@Composable private fun CourseRecap(vm:StudyModel,c:Chapter){
    val t=vm.classroom
    val review=c.units.indices.filter{c.units[it].id in t.trail.revisit}
    LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(12.dp)){
        item{
            Column(Modifier.fillMaxWidth().clip(cardShape).background(Mist).padding(20.dp)){
                Icon(StudyIcons.graduationCap,null,tint=Pine,modifier=Modifier.size(36.dp))
                Spacer(Modifier.height(13.dp))
                Heading("本章已学完",24)
                Text(c.name,Modifier.padding(top=6.dp),fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                Hint("完成 ${c.total} 讲，${review.size} 讲需要再复习。",Modifier.padding(top=9.dp))
                Spacer(Modifier.height(17.dp))
                Primary("练习本章原题",{vm.practicePaper(c.paper)})
            }
        }
        if(review.isNotEmpty())item{Heading("待复习",18)}
        items(review){i->
            StudyLine(c.units[i].title,"第 ${i+1} 讲",StudyIcons.review){t.enter(c,i)}
        }
        item{OutlinedButton(onClick=vm::back,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=controlShape){Text("选择其他章节")}}
    }
}

@Composable internal fun LiveLesson(vm:StudyModel){
    val t=vm.classroom
    val c=t.chapter?:return
    val u=t.current?:return
    val page=t.page
    val card=page?.card
    var outline by remember{mutableStateOf(false)}
    var preview by remember(u.id){mutableStateOf(false)}
    var forget by remember(u.id){mutableStateOf(false)}
    val list=key(u.id){rememberLazyListState()}
    val scope=rememberCoroutineScope()
    val history=t.discussion
    if(outline)ChapterOutline(t,c){outline=false}
    if(preview)MaterialPreview(vm){preview=false}
    if(forget)AlertDialog(onDismissRequest={forget=false},title={Heading("清除本讲内容？",19)},
        text={Text("将移除此讲的 AI 讲解卡和当前对话，保留学习进度和原始讲义。")},
        confirmButton={TextButton({forget=false;t.forget()}){Text("清除",color=Coral)}},
        dismissButton={TextButton({forget=false}){Text("取消")}})
    LaunchedEffect(t.local,card){
        if(t.local&&card==null)list.animateScrollToItem(if(lessonUpdates(c,u).isEmpty())3 else 4)
        else if(card!=null&&history.isEmpty())list.scrollToItem(0)
    }
    LaunchedEffect(history.size,t.sending,t.issue){
        if(history.isNotEmpty()||t.sending||t.issue.isNotBlank()){
            withFrameNanos{}
            val count=list.layoutInfo.totalItemsCount
            if(count>0)list.animateScrollToItem((count-1).coerceAtLeast(0))
        }
    }
    Column{
        Top("AI 带学",vm::back,c.name){
            Tool(StudyIcons.settings,"带学设置"){if(!t.sending&&!t.reading&&!t.writing)vm.openConfig()}
            TextButton({outline=true},contentPadding=PaddingValues(horizontal=7.dp)){Text("本章目录",fontSize=14.sp)}
        }
        Track((t.step+1f)/c.total,base=Line,height=4)
        if(t.recap){CourseRecap(vm,c);return@Column}
        if(page==null){
            if(t.reading)Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){CircularProgressIndicator()}
            else Column(Modifier.padding(20.dp)){Placeholder(t.issue.ifBlank{"本讲资料暂时不可用"});Primary("重试",{t.enter(c,t.step)})}
            return@Column
        }
        LazyColumn(state=list,modifier=Modifier.weight(1f),contentPadding=PaddingValues(start=20.dp,end=20.dp,top=18.dp,bottom=25.dp),
            verticalArrangement=Arrangement.spacedBy(15.dp)){
            item{LectureHeader(vm,u){preview=true}}
            if(card==null){
                item{SourceTopics(vm,u)}
                val updates=lessonUpdates(c,u)
                if(updates.isNotEmpty())item{
                    var expanded by rememberSaveable(u.id){mutableStateOf(false)}
                    Column{
                        Subhead("考纲补充",if(expanded)"收起" else "查看 ${updates.size} 条"){expanded=!expanded}
                        if(expanded)updates.forEach{a->
                            Text(a.title,color=Pine,fontSize=16.sp,fontWeight=FontWeight.Bold)
                            Text(a.text,fontSize=15.sp,lineHeight=24.sp)
                            SourceLink("查看依据",a.url)
                        }
                    }
                }
                if(!t.sending)item{OpeningActions(vm)}
                if(!t.local&&!t.sending)item{
                    OutlinedButton(onClick=t::preview,shape=controlShape,border=BorderStroke(1.dp,Line),
                        modifier=Modifier.fillMaxWidth().heightIn(min=50.dp)){
                        Icon(StudyIcons.book,null,Modifier.size(17.dp));Spacer(Modifier.width(8.dp));Text("先离线预习")
                    }
                }
                if(t.local){
                    item{Heading("离线预习",19);Hint("当前显示讲义原文，没有调用 AI。")}
                    page.sources.forEach{lesson->
                        item{Heading(lesson.topic.title,18)}
                        readingBlocks(lesson,vm.readingSize)
                    }
                    item{FinishUnit(vm,c,t)}
                }
            }else{
                item{
                    Column{
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Icon(StudyIcons.spark,null,Modifier.size(20.dp),tint=Pine)
                            Spacer(Modifier.width(8.dp));Heading("老师讲解",19)
                            Spacer(Modifier.weight(1f))
                            TextButton({forget=true},enabled=!t.sending&&!t.writing,contentPadding=PaddingValues(2.dp)){
                                Text("清除本讲",fontSize=13.sp,color=Muted)
                            }
                        }
                        SelectionContainer{Text(card.explanation,fontSize=vm.readingSize.sp,lineHeight=(vm.readingSize+11).sp,color=Ink)}
                    }
                }
                if(card.example.isNotBlank())item{
                    Column(Modifier.fillMaxWidth().clip(cardShape).background(Mist).padding(17.dp)){
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Icon(StudyIcons.lightbulb,null,tint=Pine,modifier=Modifier.size(19.dp))
                            Spacer(Modifier.width(6.dp));Text("案例拆解",color=Pine,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
                        }
                        Spacer(Modifier.height(9.dp))
                        SelectionContainer{Text(card.example,fontSize=vm.readingSize.sp,lineHeight=(vm.readingSize+10).sp,color=Ink)}
                    }
                }
                item{CaseQuestion(t,card)}
                item{SourceTopics(vm,u)}
                item{FinishUnit(vm,c,t)}
                if(history.isNotEmpty())item{Subhead("课堂讨论","回看讲解"){scope.launch{list.animateScrollToItem(0)}}}
                items(history){turn->
                    Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
                        Bubble(turn.question,true);Bubble(turn.answer,false)
                    }
                }
            }
            if(t.sending)item{
                Column(Modifier.fillMaxWidth()){
                    if(card!=null)Bubble(t.pending,true)
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical=12.dp))
                    Hint(if(card==null)"老师正在准备讲解、案例和问题…" else "老师正在回复…")
                    if(card==null)TextButton(onClick=t::stop){Text("停止请求")}
                }
            }
            if(t.issue.isNotEmpty())item{
                Text(t.issue,color=Coral,fontSize=15.sp,lineHeight=23.sp)
                if(card!=null)Hint("输入内容已保留，可检查设置后重试。")
            }
        }
        if(card!=null)GuideComposer(vm)
    }
}
