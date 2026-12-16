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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import kotlinx.coroutines.*

@Composable fun StudyImage(vm:StudyModel,part:PagePart,index:Int=0){
    val bmp by produceState<ImageBitmap?>(null,part){
        value=withContext(Dispatchers.IO){runCatching {decodePart(vm.library.image(part),part).asImageBitmap()}.getOrNull()}
    }
    val b=bmp
    var open by remember(part){mutableStateOf(false)}
    if(b==null)Box(Modifier.fillMaxWidth().height(64.dp),contentAlignment=Alignment.Center){Hint("正在读取配图…")}
    else {
        Image(bitmap=b,contentDescription="查看配图 "+(index+1),modifier=Modifier.fillMaxWidth()
            .aspectRatio(b.width.toFloat()/b.height).clip(RoundedCornerShape(5.dp)).clickable{open=true},contentScale=ContentScale.FillWidth)
        if(open)Dialog(onDismissRequest={open=false},properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) {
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
                IconButton(onClick={open=false},modifier=Modifier.align(Alignment.TopEnd).padding(10.dp).background(Ink,CircleShape)){
                    Icon(Icons.Default.Close,"关闭大图",tint=Color.White)
                }
                Row(Modifier.align(Alignment.BottomCenter).padding(12.dp).clip(CircleShape).background(Ink)){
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
    IconButton({show=true}){Icon(Icons.Default.Edit,"笔记",tint=if(id in vm.coach.notes)Amber else Pine)}
    if(show)NoteEditor(vm,id){show=false}
}
@Composable fun MyNote(vm:StudyModel,id:String){
    vm.coach.notes[id]?.let { note->
        WhiteCard { Text("我的笔记",fontWeight=FontWeight.SemiBold,color=Amber)
            Spacer(Modifier.height(7.dp));SelectionContainer{Text(note,fontSize=16.sp,lineHeight=25.sp)} }
    }
}
@Composable fun QuestionCard(vm:StudyModel,q:Question,answer:String?,shown:Boolean,pick:(String)->Unit){
    WhiteCard {
        Hint("单选题",color=Pine)
        Spacer(Modifier.height(7.dp))
        SelectionContainer{Text(q.stem,lineHeight=29.sp,fontSize=18.sp,fontWeight=FontWeight.Medium)}
        q.stemImages.forEachIndexed {i,img->Spacer(Modifier.height(10.dp));StudyImage(vm,img,i)}
        Spacer(Modifier.height(9.dp))
        q.options.forEachIndexed { i,value->
            val key=('A'+i).toString()
            val active=key==answer
            val correct=shown&&key==q.answer
            val tint=when{correct->Pine;shown&&active->Coral;active->Ocean;else->Muted}
            val surface=when{correct->Mist;shown&&active->Peach;active->Sky;else->Color.White}
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(surface)
                .border(1.dp,if(correct||active)tint else Line,RoundedCornerShape(14.dp))
                .clickable(enabled=!shown){pick(key)}.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.size(29.dp).background(if(correct||active)tint else Paper,CircleShape),contentAlignment=Alignment.Center){
                    Text(key,fontSize=15.sp,color=if(correct||active)Color.White else Ink,fontWeight=FontWeight.SemiBold)
                }
                Spacer(Modifier.width(11.dp))
                Text(value,Modifier.weight(1f),fontSize=16.sp,lineHeight=24.sp,color=if(correct||active)tint else Ink)
                if(correct)Icon(Icons.Default.Check,"正确选项",tint=Pine,modifier=Modifier.size(20.dp))
            }
        }
    }
}
@Composable fun Explanation(vm:StudyModel,s:Session){
    val q=s.question
    val correct=s.choice==q.answer
    WhiteCard {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text(if(s.choice==null)"正确答案 "+q.answer else if(correct)"回答正确" else "正确答案 "+q.answer,
                color=Pine,fontSize=18.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
            if(s.choice!=null&&!correct)Text("你选了 "+s.choice,fontSize=15.sp,color=Coral)
        }
        if(s.spot.previous.isNotBlank())Hint((if(s.title=="模拟复盘")"模拟作答 " else "站内作答 ")+s.spot.previous,Modifier.padding(top=6.dp))
        if(q.topic.isNotBlank())Hint(q.topic.replace(">"," › "),Modifier.padding(top=10.dp),Pine)
        HorizontalDivider(Modifier.padding(vertical=13.dp),color=Line)
        Text("题库解析",fontSize=16.sp,fontWeight=FontWeight.Bold)
        if(q.note.isNotBlank())SelectionContainer {Text(q.note,Modifier.padding(top=8.dp),lineHeight=26.sp,fontSize=16.sp)}
        if(q.note.isBlank()&&q.noteImages.isEmpty())Hint("原题未提供解析，可向 AI 追问。")
        q.noteImages.forEachIndexed {i,p->Spacer(Modifier.height(8.dp));StudyImage(vm,p,i)}
        val phrase=q.topic.lineSequence().first().substringAfterLast(">").trim()
        if(phrase.isNotEmpty())TextButton(onClick={vm.relatedQuestions(phrase)}){Text("再练同考点")}
        TextButton(onClick={vm.draft=if(s.choice!=null&&!correct)"我错在哪里？请帮我区分易混选项。" else "请用容易理解的方式解析本题。";vm.chatOpen=true}){
            Text(if(s.choice!=null&&!correct)"问 AI · 分析错因" else "问 AI · 讲解这道题")
        }
    }
}

@Composable fun QuestionScreen(vm:StudyModel){
    val s=vm.session?:return
    val q=s.question
    val rec=vm.records[q.qid]
    var grid by remember{mutableStateOf(false)}
    var end by remember{mutableStateOf(false)}
    val state=rememberLazyListState()
    LaunchedEffect(q.source,q.number){state.scrollToItem(0)}
    LaunchedEffect(s.choice){if(s.choice!=null&&s.revealed&&state.layoutInfo.totalItemsCount>1){
        val info=state.layoutInfo.visibleItemsInfo.firstOrNull{it.index==1}
        if(info==null||info.offset>state.layoutInfo.viewportEndOffset-300) state.animateScrollToItem(1)
    }}
    Column {
        Top(s.title,vm::back,"第 "+(s.pos+1)+" / "+s.slots.size+" 题"){
            NoteAction(vm,q.qid)
            IconButton(onClick=vm::star){Icon(if(rec?.star==true)Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                if(rec?.star==true)"取消收藏" else "收藏",tint=if(rec?.star==true)Coral else Pine)}
            IconButton(onClick={grid=true}){Icon(Icons.AutoMirrored.Filled.List,"答题卡")}
        }
        LinearProgressIndicator(progress={(s.pos+1f)/s.slots.size},modifier=Modifier.fillMaxWidth(),trackColor=Mist)
        LazyColumn(state=state,modifier=Modifier.weight(1f),contentPadding=PaddingValues(15.dp,14.dp,15.dp,26.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            item {QuestionCard(vm,q,s.choice,s.revealed,vm::answer)}
            if(s.revealed)item {Explanation(vm,s)}
            else item { Hint("选择后查看解析。需要思路时，可以先问 AI。",Modifier.padding(horizontal=4.dp)) }
            if(q.qid in vm.coach.notes)item{MyNote(vm,q.qid)}
        }
        Row(Modifier.background(Color.White).fillMaxWidth().padding(start=5.dp,end=99.dp,top=10.dp,bottom=10.dp),horizontalArrangement=Arrangement.spacedBy(3.dp),verticalAlignment=Alignment.CenterVertically) {
            TextButton(onClick={vm.move(s.pos-1)},enabled=s.pos>0,modifier=Modifier.weight(1f)){Text("上一题")}
            TextButton(onClick=vm::toggleAnswer,modifier=Modifier.weight(1f)){Text(if(s.revealed)"重做" else "看答案")}
            Button(onClick={if(s.pos<s.slots.lastIndex)vm.move(s.pos+1) else end=true},
                shape=RoundedCornerShape(14.dp),contentPadding=PaddingValues(horizontal=5.dp),modifier=Modifier.weight(1.24f).heightIn(min=47.dp)){
                Text(if(s.pos<s.slots.lastIndex)"下一题" else "完成")
            }
        }
    }
    if(grid)NumberDialog(s.pos,s.slots.map{sp->vm.records[sp.qid]?.let { if(it.times==0)0 else if(it.pending)2 else 1 }?:0},false,
        onPick={grid=false;vm.move(it)},dismiss={grid=false})
    if(end){
        val answered=s.slots.count{(vm.records[it.qid]?.times?:0)>0}
        val left=s.slots.filter{vm.records[it.qid]?.pending==true}
        AlertDialog(onDismissRequest={end=false},title={Text("本组学习情况")},
            text={Text("本组共 "+s.slots.size+" 题，本机练过 "+answered+" 题，待巩固 "+left.size+" 题。")},
            confirmButton={TextButton(onClick={end=false;vm.back()}){Text("返回目录")}},
            dismissButton={TextButton(onClick={end=false;if(left.isEmpty())vm.move(0) else vm.practice("巩固练习",left)}){Text(if(left.isEmpty())"再练一遍" else "重练错题")}})
    }
}

@Composable fun NumberDialog(selected:Int,codes:List<Int>,exam:Boolean,onPick:(Int)->Unit,dismiss:()->Unit){
    AlertDialog(onDismissRequest=dismiss,title={Text("答题卡")},text={
        Column {
            Hint(if(exam)"绿色为已选择，灰色为未选择" else "绿色为已练，橙色为待巩固，灰色为未练")
            LazyVerticalGrid(columns=GridCells.Fixed(5),modifier=Modifier.fillMaxWidth().heightIn(max=360.dp),
                horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(7.dp),
                contentPadding=PaddingValues(vertical=12.dp)){
                itemsIndexed(codes){i,v->
                    Box(Modifier.height(44.dp).clip(RoundedCornerShape(10.dp)).background(when(v){1->Mist;2->Peach;else->Paper})
                        .then(if(selected==i)Modifier.border(2.dp,Pine,RoundedCornerShape(10.dp)) else Modifier)
                        .clickable {onPick(i)},contentAlignment=Alignment.Center){
                        Text((i+1).toString(),color=if(v==2)Coral else Ink,fontSize=14.sp)
                    }
                }
            }
        }
    },confirmButton={TextButton(onClick=dismiss){Text("关闭")}})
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
            IconButton({grid=true}){Icon(Icons.AutoMirrored.Filled.List,"选题卡")}
            TextButton({ask=true}){Text("结束")}
        }
        key(e.pos){LazyColumn(Modifier.weight(1f),contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(12.dp)){
            item {Hint("第 "+(e.pos+1)+" 题  ·  仅本机计分")}
            item {QuestionCard(vm,q,e.picks[e.pos],false,vm::examSelect)}
        }}
        Row(Modifier.padding(14.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)){
            OutlinedButton(onClick={vm.examPage(e.pos-1)},enabled=e.pos>0,modifier=Modifier.weight(1f)){Text("上一题")}
            Button(onClick={if(e.pos==e.ids.lastIndex)ask=true else vm.examPage(e.pos+1)},modifier=Modifier.weight(1f)){Text(if(e.pos==e.ids.lastIndex)"完成模拟" else "下一题")}
        }
    }
    if(ask)AlertDialog(onDismissRequest={ask=false},title={Text("结束本次模拟？")},
        text={Text("还有 "+(e.ids.size-e.picks.size)+" 题未选。未答题不计分，也不会作为错题写入。")},
        confirmButton={TextButton({ask=false;vm.finishExam()}){Text("查看成绩")}},dismissButton={TextButton({ask=false}){Text("继续作答")}})
    if(grid)NumberDialog(e.pos,e.ids.indices.map{if(it in e.picks)1 else 0},true,{grid=false;vm.examPage(it)},{grid=false})
}
@Composable fun ResultScreen(vm:StudyModel){
    val e=vm.coach.exam?:return
    val questions=remember(e){vm.subject!!.all.associateBy{it.qid}}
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
                        badge={BadgeIcon(if(correct)Icons.Default.Check else Icons.Default.Close,if(correct)Mist else Peach,if(correct)Pine else Coral,34)}){
                        vm.reviewExam(false,i)
                    }
                }
            }
        }
    }
}
