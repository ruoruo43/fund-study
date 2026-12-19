package app.lumos.fund

import android.content.Intent
import androidx.core.net.toUri
import java.net.URI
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.text.selection.SelectionContainer

@Composable fun QuestionCard(vm:StudyModel,q:Question,answer:String?,shown:Boolean,pick:(String)->Unit){
    var showNote by rememberSaveable(q.qid){mutableStateOf(false)}
    if(showNote)NoteEditor(vm,q.qid){showNote=false}
    Column(Modifier.fillMaxWidth()){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text("单选题",modifier=Modifier.background(Mist,RoundedCornerShape(7.dp)).padding(horizontal=10.dp,vertical=5.dp),
                fontSize=13.sp,lineHeight=19.sp,fontWeight=FontWeight.SemiBold,color=Pine)
            Spacer(Modifier.weight(1f))
            TextButton(onClick={showNote=true},contentPadding=PaddingValues(horizontal=1.dp)){
                Icon(StudyIcons.pencilLine,null,Modifier.size(16.dp),tint=Muted)
                Spacer(Modifier.width(6.dp));Text(if(q.qid in vm.notes.entries)"编辑笔记" else "记笔记",color=Muted,fontSize=14.sp)
            }
        }
        Spacer(Modifier.height(7.dp))
        vm.subject?.flags?.get(q.qid)?.let{Hint(it,Modifier.padding(bottom=10.dp),Amber)}
        SelectionContainer{
            Text(q.stem,lineHeight=readingLine(vm.readingSize+1),fontSize=(vm.readingSize+1).sp,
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
                Text(value,Modifier.weight(1f),fontSize=vm.readingSize.sp,lineHeight=readingLine(vm.readingSize, compact = true),color=if(selected)tint else Ink)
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
            if(s.spot.previous.isNotBlank())Hint("历史作答 "+s.spot.previous,Modifier.padding(start=25.dp,top=3.dp))
        }
        Row(verticalAlignment=Alignment.CenterVertically){
            Text(if(explaining)"回看题干" else "查看解析",fontSize=14.sp,color=tone,fontWeight=FontWeight.SemiBold)
            Icon(StudyIcons.chevronRight,null,Modifier.size(16.dp),tint=tone)
        }
    }
}

@Composable fun Explanation(vm:StudyModel,s:Session){
    val q=s.question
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
            Text(q.note,lineHeight=readingLine(vm.readingSize),fontSize=vm.readingSize.sp,color=Ink)
        }
        if(q.note.isBlank()&&q.noteImages.isEmpty()){
            val note=supplement(q)
            if(note==null)Hint("原题未提供解析，可点「对照讲义」查找相关考点。")
            else{
                Text(note.title,color=Pine,fontWeight=FontWeight.Bold,fontSize=16.sp)
                Text(note.body,Modifier.padding(top=8.dp),fontSize=vm.readingSize.sp,lineHeight=readingLine(vm.readingSize))
                SourceLink("核对依据",note.link)
            }
        }
        q.noteImages.forEachIndexed{i,p->Spacer(Modifier.height(10.dp));StudyImage(vm,p,i)}
        if (vm.records[q.qid]?.pending == true) {
            Hint("已收录在错题本，连续答对两次后自动移出。", Modifier.padding(top = 14.dp))
        }
        val phrase = tagTitle(q.topic)
        if (phrase.isNotEmpty()) {
            OutlinedButton(onClick = { vm.relatedQuestions(phrase) },
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp).heightIn(min = 48.dp), shape = controlShape) {
                Icon(StudyIcons.cards, null, Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("再练同考点")
            }
        }
    }
}

@Composable fun QuestionScreen(vm:StudyModel){
    val s=vm.session?:return
    val q=s.question
    val rec=vm.records[q.qid]
    var fontPanel by rememberSaveable { mutableStateOf(false) }
    if(fontPanel)ReadingOptions(vm){fontPanel=false}
    var grid by rememberSaveable { mutableStateOf(false) }
    var end by rememberSaveable(s.title, s.day) {
        mutableStateOf(s.day != null && s.answered == s.slots.size)
    }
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
            if(q.qid in vm.notes.entries)item(key="note"){MyNote(vm,q.qid)}
        }
        HorizontalDivider(color=Line)
        Row(Modifier.background(Paper).fillMaxWidth().padding(start=9.dp,end=12.dp,top=11.dp,bottom=11.dp),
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
    if (grid || end) {
        val keys = vm.subject?.keys ?: return
        val sheet = remember(s, keys) { s.summary(keys) }
        if (grid) NumberDialog(sheet, { grid = false; vm.move(it) }, { grid = false })
        if (end) RoundSummary(
            sheet, daily = s.day != null, nested = vm.nested, close = { end = false },
            returnToList = { end = false; vm.back() },
            fillGap = { end = false; vm.move(it, retryViewed = true) },
            review = { end = false; grid = true },
            practice = {
                end = false
                if (sheet.missed.isEmpty()) vm.repeatRound()
                else vm.practice("巩固练习", sheet.missed.map(s.slots::get))
            }
        )
    }
}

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
