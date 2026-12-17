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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import kotlinx.coroutines.*

@Composable fun StudyImage(vm:StudyModel,part:PagePart,index:Int=0){
    var refresh by remember(part){mutableIntStateOf(0)}
    var failed by remember(part,refresh){mutableStateOf(false)}
    val bmp by key(part,refresh){ produceState<ImageBitmap?>(null,part,refresh){
        try{value=withContext(Dispatchers.IO){vm.library.picture(part)}}catch(e:CancellationException){throw e}
        catch(_:Exception){failed=true}
    }}
    val b=bmp
    var open by remember(part){mutableStateOf(false)}
    if(b==null)Box(Modifier.fillMaxWidth().height(65.dp),contentAlignment=Alignment.Center){
        if(failed)TextButton(onClick={refresh++}){Text("重新加载配图")} else Hint("正在读取配图…")
    }
    else {
        Image(bitmap=b,contentDescription="查看配图 "+(index+1),modifier=Modifier.fillMaxWidth()
            .aspectRatio(b.width.toFloat()/b.height).clip(RoundedCornerShape(5.dp)).clickable{open=true},contentScale=ContentScale.FillWidth)
        if(open)Dialog(onDismissRequest={open=false},properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) {
            val view=LocalView.current
            SideEffect{
                (view.parent as? DialogWindowProvider)?.window?.let{window->
                    val system=WindowCompat.getInsetsController(window,view)
                    system.isAppearanceLightStatusBars=false
                    system.isAppearanceLightNavigationBars=false
                }
            }
            var zoom by remember{mutableFloatStateOf(1f)}
            var shift by remember{mutableStateOf(Offset.Zero)}
            Box(Modifier.fillMaxSize().background(Color(0xff112024)).safeDrawingPadding()){
                Image(bitmap=b,contentDescription="放大预览",contentScale=ContentScale.Fit,
                    modifier=Modifier.fillMaxSize().clip(RectangleShape).pointerInput(b){
                        detectTransformGestures { _,pan,delta,_->
                            zoom=(zoom*delta).coerceIn(1f,6f)
                            val maxX=size.width*(zoom-1)/2
                            val maxY=size.height*(zoom-1)/2
                            shift=Offset((shift.x+pan.x).coerceIn(-maxX,maxX),(shift.y+pan.y).coerceIn(-maxY,maxY))
                        }
                    }.pointerInput(b){detectTapGestures(onDoubleTap={
                        zoom=if(zoom>1)1f else 2.7f;shift=Offset.Zero
                    })}.graphicsLayer {scaleX=zoom;scaleY=zoom;translationX=shift.x;translationY=shift.y})
                IconButton(onClick={open=false},modifier=Modifier.align(Alignment.TopEnd).padding(10.dp).background(Deep,CircleShape)){
                    Icon(Icons.Default.Close,"关闭大图",tint=Color.White)
                }
                Row(Modifier.align(Alignment.BottomCenter).padding(12.dp).clip(CircleShape).background(Deep)){
                    TextButton(onClick={zoom=1f;shift=Offset.Zero}){Text("还原",color=Color.White)}
                    TextButton(onClick={zoom=(zoom+.75f).coerceAtMost(6f)}){Text("放大",color=Color.White)}
                }
            }
        }
    }
}

@Composable fun NoteEditor(vm:StudyModel,id:String,close:()->Unit){
    var text by remember(id){mutableStateOf(vm.coach.notes[id].orEmpty())}
    AlertDialog(onDismissRequest=close,title={Text("我的笔记")},
        text={
            Column(Modifier.imePadding()){
                OutlinedTextField(text,{text=it.take(3000)},minLines=4,maxLines=10,placeholder={Text("写下理解、口诀或容易混淆的地方")})
                Hint("只保存在本机，不会发送给 AI。")
            }
        },confirmButton={TextButton(onClick={vm.coach.note(id,text);close()}){Text("保存")}},
        dismissButton={TextButton(onClick=close){Text("取消")}})
}
@Composable fun NoteAction(vm:StudyModel,id:String){
    var show by remember(id){mutableStateOf(false)}
    IconButton({show=true}){Icon(StudyIcons.pencilLine,"笔记",tint=if(id in vm.coach.notes)Pine else Ink,modifier=Modifier.size(21.dp))}
    if(show)NoteEditor(vm,id){show=false}
}
@Composable fun MyNote(vm:StudyModel,id:String){
    vm.coach.notes[id]?.let { note->
        WhiteCard { Text("我的笔记",fontWeight=FontWeight.SemiBold,color=Amber)
            Spacer(Modifier.height(7.dp));SelectionContainer{Text(note,fontSize=16.sp,lineHeight=25.sp)} }
    }
}
@Composable fun QuestionCard(vm:StudyModel,q:Question,answer:String?,shown:Boolean,pick:(String)->Unit){
    var showNote by remember(q.qid){mutableStateOf(false)}
    if(showNote)NoteEditor(vm,q.qid){showNote=false}
    val exam=vm.screen in listOf(Screen.Exam,Screen.AiPaper,Screen.RetryAi)
    Column(Modifier.fillMaxWidth()){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text("单选题",modifier=Modifier.background(Mist,RoundedCornerShape(7.dp)).padding(horizontal=10.dp,vertical=5.dp),
                fontSize=13.sp,lineHeight=19.sp,fontWeight=FontWeight.SemiBold,color=Pine)
            Spacer(Modifier.weight(1f))
            if(!exam)TextButton(onClick={showNote=true},contentPadding=PaddingValues(horizontal=1.dp)){
                Icon(StudyIcons.pencilLine,null,Modifier.size(16.dp),tint=Muted)
                Spacer(Modifier.width(6.dp));Text(if(q.qid in vm.coach.notes)"编辑笔记" else "记笔记",color=Muted,fontSize=14.sp)
            }
        }
        Spacer(Modifier.height(7.dp))
        vm.subject?.flags?.get(q.qid)?.let{Hint(it,Modifier.padding(bottom=10.dp),Amber)}
        SelectionContainer{
            Text(q.stem,lineHeight=(vm.readingSize+14).sp,fontSize=(vm.readingSize+2).sp,
                color=Ink,fontWeight=FontWeight.SemiBold)
        }
        q.stemImages.forEachIndexed{i,img->Spacer(Modifier.height(13.dp));StudyImage(vm,img,i)}
        Spacer(Modifier.height(11.dp))
        q.options.forEachIndexed{i,value->
            val key=('A'+i).toString()
            val active=key==answer
            val correct=shown&&key==q.answer
            val selected=active||correct
            val tint=when{correct->Good;shown&&active->Coral;active->Pine;else->Muted}
            val surface=when{correct->RightBg;shown&&active->Peach;active->Mist;else->Wash}
            Spacer(Modifier.height(11.dp))
            Row(Modifier.fillMaxWidth().heightIn(min=64.dp).clip(RoundedCornerShape(17.dp)).background(surface)
                .then(if(selected)Modifier.border(1.4.dp,tint,RoundedCornerShape(17.dp)) else Modifier)
                .clickable(enabled=!shown){pick(key)}.padding(start=14.dp,end=16.dp,top=13.dp,bottom=13.dp),
                verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.size(32.dp).background(if(selected)tint else SurfaceBase,CircleShape)
                    .border(1.dp,if(selected)Color.Transparent else Line,CircleShape),contentAlignment=Alignment.Center){
                    Text(key,fontSize=16.sp,lineHeight=22.sp,color=if(selected)OnPine else Ink,fontWeight=FontWeight.SemiBold)
                }
                Spacer(Modifier.width(13.dp))
                Text(value,Modifier.weight(1f),fontSize=vm.readingSize.sp,lineHeight=(vm.readingSize+9).sp,color=if(selected)tint else Ink)
                if(correct)Icon(StudyIcons.check,"正确选项",tint=Good,modifier=Modifier.padding(start=7.dp).size(20.dp))
                else if(active&&shown)Icon(StudyIcons.close,"错选",tint=Coral,modifier=Modifier.padding(start=7.dp).size(20.dp))
            }
        }
    }
}

@Composable private fun AnswerStatus(s:Session,explaining:Boolean,toggle:()->Unit){
    val q=s.question
    val correct=s.choice==q.answer
    val missed=s.choice!=null&&!correct
    val tone=if(missed)Coral else if(correct)Good else Pine
    Row(Modifier.fillMaxWidth().padding(start=17.dp,end=17.dp,top=12.dp,bottom=2.dp)
        .clip(controlShape).background(if(missed)Peach else if(correct)RightBg else Mist)
        .clickable(onClick=toggle).heightIn(min=60.dp).padding(start=13.dp,end=12.dp,top=10.dp,bottom=10.dp),
        verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f).padding(end=9.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Icon(if(missed)StudyIcons.wrong else StudyIcons.circleCheck,null,Modifier.size(18.dp),tint=tone)
                Spacer(Modifier.width(7.dp))
                Text(if(correct)"回答正确 · ${q.answer}" else "正确答案 ${q.answer}",color=Ink,
                    fontSize=16.sp,lineHeight=23.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f,fill=false))
            }
            if(missed)Text("你选了 "+s.choice,Modifier.padding(start=25.dp,top=2.dp),fontSize=14.sp,color=Coral,lineHeight=19.sp)
            if(s.spot.previous.isNotBlank())Hint((if(s.title=="模拟复盘")"模拟作答 " else "站内作答 ")+s.spot.previous,Modifier.padding(start=25.dp,top=3.dp))
        }
        Row(verticalAlignment=Alignment.CenterVertically){
            Text(if(explaining)"回看题干" else "查看解析",fontSize=14.sp,color=tone,fontWeight=FontWeight.SemiBold)
            Icon(StudyIcons.chevronRight,null,Modifier.size(16.dp),tint=tone)
        }
    }
}

@Composable fun Explanation(vm:StudyModel,s:Session){
    val q=s.question
    val correct=s.choice==q.answer
    val missed=s.choice!=null&&!correct
    var lookup by remember(q.qid){mutableStateOf(false)}
    if(lookup)References(vm,question=q){lookup=false}
    Column(Modifier.fillMaxWidth()){
        Row(verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.weight(1f)){Heading(if(supplement(q)!=null)"补充解析" else "题库解析",20)}
            TextButton(onClick={lookup=true},contentPadding=PaddingValues(3.dp)){
                Icon(StudyIcons.book,null,modifier=Modifier.size(17.dp));Spacer(Modifier.width(6.dp));Text("对照讲义",fontSize=14.sp)
            }
        }
        if(q.topic.isNotBlank())Hint(q.topic.replace(">"," › "),Modifier.padding(bottom=12.dp))
        else vm.subject?.byId?.get(q.qid)?.hint?.takeIf{it.isNotBlank()}?.let{Hint("建议核对 · "+it,Modifier.padding(bottom=10.dp))}
        if(q.note.isNotBlank())SelectionContainer{
            Text(q.note,lineHeight=(vm.readingSize+12).sp,fontSize=vm.readingSize.sp,color=Ink)
        }
        if(q.note.isBlank()&&q.noteImages.isEmpty()){
            val note=supplement(q)
            if(note==null)Hint("原题未提供解析，可向 AI 追问。")
            else{
                Text(note.title,color=Pine,fontWeight=FontWeight.Bold,fontSize=16.sp)
                Text(note.body,Modifier.padding(top=8.dp),fontSize=vm.readingSize.sp,lineHeight=(vm.readingSize+11).sp)
                SourceLink("核对依据",note.link)
            }
        }
        q.noteImages.forEachIndexed{i,p->Spacer(Modifier.height(10.dp));StudyImage(vm,p,i)}
        vm.records[q.qid]?.takeIf{!vm.busy&&it.times>0}?.let{r->
            Hint(if(r.pending&&r.streak==0)"已加入本地错题 · 今天再练" else "下次复习  "+java.time.LocalDate.ofEpochDay(nextReview(r)),Modifier.padding(top=14.dp))
        }
        ExplanationDiagram(vm,q)
        val phrase=q.topic.lineSequence().first().substringAfterLast(">").trim()
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
            if(phrase.isNotEmpty())OutlinedButton(onClick={vm.relatedQuestions(phrase)},modifier=Modifier.weight(1f).heightIn(min=48.dp),
                shape=controlShape,contentPadding=PaddingValues(7.dp),border=BorderStroke(1.dp,Line)){
                Icon(StudyIcons.cards,null,Modifier.size(17.dp));Spacer(Modifier.width(6.dp));Text("再练同考点",fontSize=14.sp)
            }
            FilledTonalButton(onClick={
                vm.draft=if(missed)"我错在哪里？请帮我区分易混选项。" else "请用容易理解的方式解析本题。"
                vm.chatOpen=true
            },modifier=Modifier.weight(1f).heightIn(min=48.dp),shape=controlShape,contentPadding=PaddingValues(7.dp)){
                Icon(StudyIcons.spark,null,Modifier.size(17.dp));Spacer(Modifier.width(6.dp))
                Text(if(missed)"AI 分析错因" else "AI 讲解",fontSize=14.sp)
            }
        }
    }
}

@Composable fun QuestionScreen(vm:StudyModel){
    val s=vm.session?:return
    val q=s.question
    val rec=vm.records[q.qid]
    var fontPanel by remember{mutableStateOf(false)}
    if(fontPanel)ReadingOptions(vm){fontPanel=false}
    var grid by remember{mutableStateOf(false)}
    var end by remember{mutableStateOf(false)}
    var explaining by rememberSaveable(q.source,s.pos,q.number,s.revealed){mutableStateOf(s.revealed)}
    val bodyState=key(q.source,q.number,s.pos){rememberLazyListState()}
    val explanationState=key(q.source,q.number,s.pos,s.revealed){rememberLazyListState()}
    LaunchedEffect(s.revealed,q.qid){if(!s.revealed)bodyState.scrollToItem(0)}
    Column {
        Top(s.title,vm::back,"第 "+(s.pos+1)+" / "+s.slots.size+" 题"){
            TypeControl {fontPanel=true}
            if(rec?.star==true)IconButton(onClick=vm::star){Icon(StudyIcons.bookmark,"取消收藏",tint=Pine,modifier=Modifier.background(Mist,CircleShape).padding(7.dp).size(22.dp))}
            else Tool(StudyIcons.bookmark,"收藏",Ink,vm::star)
            Tool(StudyIcons.layoutGrid,"答题卡"){grid=true}
        }
        Track((s.pos+1f)/s.slots.size,height=4,base=Line)
        if(s.revealed)AnswerStatus(s,explaining){explaining=!explaining}
        val answerView=s.revealed&&explaining
        val state=if(answerView)explanationState else bodyState
        LazyColumn(state=state,modifier=Modifier.weight(1f).pointerInput(s.pos,q.source,s.revealed,explaining){
            val margin=30.dp.toPx()
            val limit=maxOf(64.dp.toPx(),size.width*.18f)
            var dx=0f
            var valid=false
            detectHorizontalDragGestures(
                onDragStart={start->valid=start.x>margin&&start.x<size.width-margin;dx=0f},
                onHorizontalDrag={_,amount->if(valid)dx+=amount},
                onDragCancel={dx=0f;valid=false},
                onDragEnd={if(valid&&!vm.busy&&kotlin.math.abs(dx)>=limit)vm.move(s.pos+if(dx<0)1 else -1)}
            )
        },contentPadding=PaddingValues(20.dp,9.dp,20.dp,27.dp),
            verticalArrangement=Arrangement.spacedBy(16.dp)){
            if(answerView)item(key="answer"){Explanation(vm,s)}
            else item(key="problem"){QuestionCard(vm,q,s.choice,s.revealed,vm::answer)}
            if(q.qid in vm.coach.notes)item(key="note"){MyNote(vm,q.qid)}
        }
        HorizontalDivider(color=Line)
        Row(Modifier.background(Paper).fillMaxWidth().padding(start=9.dp,end=80.dp,top=11.dp,bottom=11.dp),
            horizontalArrangement=Arrangement.spacedBy(3.dp),verticalAlignment=Alignment.CenterVertically) {
            TextButton(onClick={vm.move(s.pos-1)},enabled=s.pos>0,modifier=Modifier.weight(1f),contentPadding=PaddingValues(0.dp)){
                Text("上一题",fontSize=15.sp)
            }
            TextButton(onClick=vm::toggleAnswer,modifier=Modifier.weight(1f),contentPadding=PaddingValues(1.dp)){
                Text(if(s.revealed)"重做" else "看答案",color=Ink,fontSize=15.sp)
            }
            Button(onClick={if(s.pos<s.slots.lastIndex)vm.move(s.pos+1) else end=true},shape=controlShape,
                contentPadding=PaddingValues(horizontal=5.dp,vertical=10.dp),modifier=Modifier.weight(1.38f).heightIn(min=50.dp)){
                Text(if(s.pos<s.slots.lastIndex)"下一题" else "完成",fontWeight=FontWeight.SemiBold,fontSize=16.sp)
            }
        }
    }
    if(grid)NumberDialog(s.pos,s.slots.indices.map{s.resultAt(it,vm.subject!!.keys)},false,
        onPick={grid=false;vm.move(it)},dismiss={grid=false})
    if(end){
        val answered=s.answered
        val missed=s.slots.indices.filter{s.resultAt(it,vm.subject!!.keys)==2}
        val unseen=s.slots.indices.firstOrNull {s.attempts[it].isNullOrEmpty()}
        val left=missed.map{s.slots[it]}
        AlertDialog(onDismissRequest={end=false},title={Text("本轮小结")},
            text={Column {
                Text("已答 "+answered+" / "+s.slots.size+" 题，需巩固 "+left.size+" 题。")
                if(unseen!=null)TextButton(onClick={end=false;vm.move(unseen)}){Text("补练未答题")}
            }},
            confirmButton={TextButton(onClick={end=false;vm.back()}){Text("返回目录")}},
            dismissButton={TextButton(onClick={end=false;if(left.isEmpty())vm.practice(s.title,s.slots) else vm.practice("巩固练习",left)}){Text(if(left.isEmpty())"再练一遍" else "重练错题")}})
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun NumberDialog(selected:Int,codes:List<Int>,exam:Boolean,onPick:(Int)->Unit,dismiss:()->Unit){
    val scroll=rememberLazyGridState(initialFirstVisibleItemIndex=(selected-6).coerceAtLeast(0))
    ModalBottomSheet(onDismissRequest=dismiss,containerColor=SurfaceBase,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)){
        Column(Modifier.fillMaxWidth().padding(start=20.dp,end=20.dp,bottom=18.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.weight(1f)){Heading("答题卡",22)}
                Tool(StudyIcons.close,"关闭",Muted,dismiss)
            }
            Spacer(Modifier.height(9.dp))
            if(exam)Hint("已选 "+codes.count{it==1}+" / "+codes.size+" 题")
            else Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                listOf("答对" to Good,"答错" to Coral,"已看" to Pine,"未答" to Muted).forEachIndexed{i,(title,color)->
                    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                        Text(codes.count{it==(i+1)%4}.toString(),fontWeight=FontWeight.Bold,fontSize=22.sp,color=color)
                        Hint(title,color=color)
                    }
                }
            }
            val nextEmpty=(1..codes.size).asSequence().map{(selected+it)%codes.size}.firstOrNull{codes[it]==0&&it!=selected}
            if(nextEmpty!=null)TextButton(onClick={onPick(nextEmpty)},modifier=Modifier.align(Alignment.CenterHorizontally)){
                Text("跳到下一道未答题 · 第 ${nextEmpty+1} 题")
                Spacer(Modifier.width(5.dp));Icon(StudyIcons.arrowRight,null,Modifier.size(16.dp))
            }
            Spacer(Modifier.height(6.dp))
            LazyVerticalGrid(state=scroll,columns=GridCells.Adaptive(49.dp),modifier=Modifier.fillMaxWidth().heightIn(max=386.dp),
                horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(10.dp),
                contentPadding=PaddingValues(vertical=12.dp)){
                itemsIndexed(codes){i,v->
                    val shape=RoundedCornerShape(13.dp)
                    Box(Modifier.heightIn(min=49.dp).semantics{stateDescription=when(v){1->if(exam)"已选" else "答对";2->"答错";3->"看过解析";else->"未答"}}
                        .clip(shape).background(when(v){1->RightBg;2->Peach;3->Mist;else->Wash})
                        .then(if(selected==i)Modifier.border(2.dp,Pine,shape) else Modifier)
                        .clickable {onPick(i)},contentAlignment=Alignment.Center){
                        Text((i+1).toString(),color=when(v){1->Good;2->Coral;3->Pine;else->Ink},fontSize=15.sp,fontWeight=FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable fun ExamScreen(vm:StudyModel) {
    val e=vm.coach.exam?:return
    val q=vm.examQuestion?:return
    var seconds by remember{mutableLongStateOf(((e.until-System.currentTimeMillis()+999)/1000).coerceAtLeast(0))}
    var ask by remember{mutableStateOf(false)}
    var grid by remember{mutableStateOf(false)}
    LaunchedEffect(e.until){
        while(true){
            seconds=((e.until-System.currentTimeMillis()+999)/1000).coerceAtLeast(0)
            if(seconds==0L&&!vm.busy){vm.finishExam();break}
            delay(400)
        }
    }
    Column{
        Top("限时模拟",vm::back,"已选 "+e.picks.size+" / "+e.ids.size){
            Text("%02d:%02d".format(seconds/60,seconds%60),fontWeight=FontWeight.Bold,color=if(seconds<120)Coral else Pine)
            Tool(StudyIcons.layoutGrid,"选题卡"){grid=true}
            TextButton({ask=true}){Text("结束")}
        }
        Track((e.pos+1).toFloat()/e.ids.size,height=4)
        key(e.pos){LazyColumn(Modifier.weight(1f),contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(12.dp)){
            item {Hint("第 "+(e.pos+1)+" 题   /   "+e.ids.size+" 题    ·    本机模拟")}
            item {QuestionCard(vm,q,e.picks[e.pos],false,vm::examSelect)}
        }}
        HorizontalDivider(color=Line)
        Row(Modifier.padding(16.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)){
            OutlinedButton(onClick={vm.examPage(e.pos-1)},enabled=e.pos>0,shape=controlShape,modifier=Modifier.weight(1f).heightIn(min=50.dp)){Text("上一题")}
            Button(onClick={if(e.pos==e.ids.lastIndex)ask=true else vm.examPage(e.pos+1)},shape=controlShape,modifier=Modifier.weight(1f).heightIn(min=50.dp)){Text(if(e.pos==e.ids.lastIndex)"完成模拟" else "下一题")}
        }
    }
    if(ask)AlertDialog(onDismissRequest={ask=false},title={Text("结束本次模拟？")},
        text={Text("还有 "+(e.ids.size-e.picks.size)+" 题未选。未答题不计分，也不会作为错题写入。")},
        confirmButton={TextButton({ask=false;vm.finishExam()}){Text("查看成绩")}},dismissButton={TextButton({ask=false}){Text("继续作答")}})
    if(grid)NumberDialog(e.pos,e.ids.indices.map{if(it in e.picks)1 else 0},true,{grid=false;vm.examPage(it)},{grid=false})
}
@Composable fun ResultScreen(vm:StudyModel){
    val e=vm.coach.exam?:return
    val questions=vm.subject!!.byId
    Column {
        Top("模拟复盘",vm::back)
        LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(12.dp)){
            item{WhiteCard{
                Text("本次得分",color=Muted)
                Text((100*e.hits/e.ids.size).toString()+" 分",fontSize=36.sp,fontWeight=FontWeight.Bold,color=Pine)
                Hint("正确 "+e.hits+" 题   ·   答错 "+(e.picks.size-e.hits)+" 题   ·   未做 "+(e.ids.size-e.picks.size)+" 题")
                Spacer(Modifier.height(16.dp))
                Primary(if(e.hits==e.ids.size)"查看全部解析" else "练习错题和未答题",{vm.reviewExam(e.hits<e.ids.size)})
            }}
            itemsIndexed(e.ids){i,id->
                val correct=e.keys[i]==e.picks[i]
                Group{
                    EntryRow((i+1).toString()+". "+questions[id]!!.short, "我的选择 "+(e.picks[i]?:"未答")+"  ·  答案 "+e.keys[i],
                        badge={BadgeIcon(if(correct)StudyIcons.check else StudyIcons.close,if(correct)RightBg else Peach,if(correct)Good else Coral,34)}){
                        vm.reviewExam(false,i)
                    }
                }
            }
        }
    }
}
