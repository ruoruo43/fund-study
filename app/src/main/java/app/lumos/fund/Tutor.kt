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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import java.net.URI
import kotlin.math.roundToInt

@Composable fun TutorFab(vm:StudyModel){
    if(vm.screen==Screen.Lesson&&vm.recall)return
    val density=LocalDensity.current
    var delta by remember{mutableStateOf(Offset.Zero)}
    BoxWithConstraints(Modifier.fillMaxSize()){
        val x=with(density){(maxWidth-66.dp).toPx().coerceAtLeast(0f)}
        val y=with(density){(maxHeight-61.dp).toPx().coerceAtLeast(0f)}
        val effective=Offset((x+delta.x).coerceIn(0f,x),(y+delta.y).coerceIn(0f,y))
        Surface(onClick={if(!vm.busy)vm.chatOpen=true},modifier=Modifier
            .offset{IntOffset(effective.x.roundToInt(),effective.y.roundToInt())}
            .size(50.dp).semantics{contentDescription="问 AI"}
            .pointerInput(x,y){detectDragGestures{change,amount->
                change.consume()
                delta=Offset((delta.x+amount.x).coerceIn(-x,0f),(delta.y+amount.y).coerceIn(-y,0f))
            }},shape=CircleShape,color=Color.Transparent,shadowElevation=3.dp){
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xff576aff),Color(0xff7538d9)))),
                contentAlignment=Alignment.Center){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Icon(StudyIcons.spark,null,Modifier.size(15.dp),tint=Color.White)
                    Spacer(Modifier.width(2.dp))
                    Text("AI",fontSize=13.sp,lineHeight=17.sp,fontWeight=FontWeight.Bold,color=Color.White,
                        maxLines=1,softWrap=false)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun TutorSheet(vm:StudyModel){
    val clip=remember(vm.screen,vm.lesson,vm.session){vm.currentClip()}?:return
    val modal=rememberModalBottomSheetState(skipPartiallyExpanded=true)
    val history=vm.chat
    val focus=LocalFocusManager.current
    val state=rememberLazyListState()
    var contextOpen by remember(clip.id){mutableStateOf(false)}
    var pickImage by remember(clip.id){mutableStateOf(false)}
    val config=vm.api
    val enabled=config.hasKey&&config.url.isNotEmpty()
    val domain=if(enabled)URI(config.url).host else ""
    val question=vm.screen in listOf(Screen.Question,Screen.AiPaper,Screen.RetryAi)
    val prompts=when{
        !question->listOf("通俗讲解" to "请用通俗的话讲解这条知识点，并给出一个具体例子。",
            "记忆方法" to "用一个口诀帮我记住关键区别，注明容易混淆的地方。",
            "出题考我" to "根据这个知识点出一道新题，等我作答后再公布答案。")
        !clip.answered->listOf("给我提示" to "只给我一个判断线索，不要透露正确答案。",
            "题干关键词" to "帮我圈出题干里的关键条件，不要透露答案。")
        else->listOf("解析本题" to "请逐步解释本题的考点与解法，说明每个选项为什么对或错。",
            "分析错因" to "对照我这次的选择和标准答案，帮我找出误区和判断方法。",
            "再考一道" to "换一个场景出一道类似题，先不要公布答案。")
    }
    ModalBottomSheet(onDismissRequest={vm.chatOpen=false},sheetState=modal,containerColor=SurfaceBase,
        contentWindowInsets={WindowInsets.safeDrawing},dragHandle=null) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.91f).imePadding().padding(horizontal=16.dp)) {
            Box(Modifier.padding(top=9.dp,bottom=6.dp).size(38.dp,4.dp).align(Alignment.CenterHorizontally).background(Line,CircleShape))
            Row(verticalAlignment=Alignment.CenterVertically) {
                BadgeIcon(StudyIcons.spark,Mist,Pine,31)
                Spacer(Modifier.width(9.dp));Heading("随题答疑",20)
                Spacer(Modifier.weight(1f))
                if(history.isNotEmpty()||vm.sending)TextButton(vm::clearDiscussion){Text("清空对话")}
                Tool(StudyIcons.close,"收起答疑",Muted){vm.chatOpen=false}
            }
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Wash).clickable{contextOpen=true}.padding(12.dp),
                verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text(clip.title,fontSize=14.sp,fontWeight=FontWeight.SemiBold,color=Pine,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(clip.text.compact(68),fontSize=14.sp,lineHeight=21.sp,color=Ink,maxLines=2,overflow=TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(10.dp))
                Text("预览",color=Pine,fontSize=13.sp)
            }
            LazyColumn(Modifier.weight(1f),state=state,verticalArrangement=Arrangement.spacedBy(14.dp),
                contentPadding=PaddingValues(top=14.dp,bottom=18.dp)) {
                if(history.isEmpty()&&!vm.sending) item {
                    Column(Modifier.padding(horizontal=4.dp,vertical=9.dp)) {
                        if(!enabled){
                            Heading("连接你的 AI 服务",21)
                            Spacer(Modifier.height(9.dp))
                            Text("配置接口和模型后，就能围绕这道题或当前考点继续追问。",fontSize=15.sp,lineHeight=24.sp,color=Muted)
                            Spacer(Modifier.height(15.dp))
                            FilledTonalButton(onClick=vm::openConfig,shape=controlShape,modifier=Modifier.heightIn(min=48.dp)){
                                Text("配置答疑服务",fontSize=15.sp);Spacer(Modifier.width(9.dp));Icon(StudyIcons.arrowRight,null,Modifier.size(17.dp))
                            }
                        }else Heading(when{!question->"想怎么理解这个考点？";clip.answered->"想从哪一步开始讲？";else->"需要一点提示吗？"},19)
                        Spacer(Modifier.height(15.dp))
                        Hint("点击发送后才会提供当前材料。不会截屏、读取其他应用或附带个人笔记。")
                        if(clip.images.isNotEmpty())Hint("本次默认只发文字，可以手动附带一张图。",Modifier.padding(top=6.dp))
                    }
                }
                items(history){turn->
                    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)){
                        Bubble(turn.question,true)
                        Bubble(turn.answer,false)
                    }
                }
                if(vm.sending)item{
                    Column {
                        Bubble(vm.sent,true)
                        LinearProgressIndicator(Modifier.fillMaxWidth().padding(top=15.dp))
                        Hint("正在等待服务回复…")
                    }
                }
                if(vm.chatError.isNotEmpty())item{Hint(vm.chatError,color=Coral)}
            }
            LaunchedEffect(history,vm.sending,vm.chatError){
                if(history.isNotEmpty()||vm.sending||vm.chatError.isNotBlank())state.scrollToItem((history.size-1+(if(vm.sending||vm.chatError.isNotBlank())1 else 0)).coerceAtLeast(0))
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                prompts.forEach{(label,prompt)->AssistChip(onClick={vm.draft=prompt},enabled=!vm.sending,label={Text(label,fontSize=13.sp)})}
                if(clip.images.isNotEmpty())AssistChip(onClick={pickImage=true},enabled=!vm.sending,
                    label={Text(if(vm.imageIndex<0)"选配图" else "配图 "+(vm.imageIndex+1))})
            }
            Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth()) {
                OutlinedTextField(value=vm.draft,onValueChange={vm.draft=it.take(2000)},enabled=!vm.sending,
                    modifier=Modifier.weight(1f),maxLines=4,shape=RoundedCornerShape(17.dp),
                    textStyle=LocalTextStyle.current.copy(fontSize=15.sp),placeholder={Text("输入问题，继续追问…",fontSize=14.sp)})
                Spacer(Modifier.width(8.dp))
                FilledIconButton(onClick={
                    focus.clearFocus()
                    if(vm.sending)vm.stopSend() else if(!enabled)vm.openConfig() else vm.send()
                },enabled=!enabled||vm.sending||vm.draft.isNotBlank(),modifier=Modifier.size(48.dp)){
                    Icon(if(vm.sending)StudyIcons.close else if(!enabled)StudyIcons.settings else StudyIcons.send,
                        if(vm.sending)"停止" else if(enabled)"发送问题" else "设置服务")
                }
            }
            Text(if(enabled)"发送至 "+domain+" · 本页与最近 4 轮 · "+(if(vm.imageIndex<0)"仅文字" else "含 1 张图")+"。AI 回答请核对原文。" else "未连接服务 · 对话只在当前内容中保留",
                color=Muted,fontSize=12.sp,lineHeight=18.sp,modifier=Modifier.fillMaxWidth().padding(vertical=9.dp))
        }
    }
    if(contextOpen)AlertDialog(onDismissRequest={contextOpen=false},title={Text("本次发送范围")},
        text={Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState())){
            if(enabled)Hint("接收方 "+domain+" · 模型 "+config.model)
            Hint("包括当前材料、你发送的问题，以及本页最近 "+minOf(4,history.size)+" 轮对话。"+if(vm.imageIndex>=0)"另含所选图片。" else "不含配图。")
            Spacer(Modifier.height(10.dp))
            SelectionContainer { Text(clip.text,fontSize=15.sp,lineHeight=24.sp) }
            clip.images.getOrNull(vm.imageIndex)?.let{StudyImage(vm,it)}
        }},
        confirmButton={TextButton({contextOpen=false}){Text("知道了")}})
    if(pickImage)AlertDialog(onDismissRequest={pickImage=false},title={Text("选择一张配图")},
        text={LazyColumn(Modifier.heightIn(max=430.dp)){
            itemsIndexed(clip.images){i,img->
                StudyImage(vm,img,i)
                TextButton(onClick={vm.imageIndex=i;pickImage=false}){Text("附带第 "+(i+1)+" 张图")}
            }
        }},confirmButton={TextButton({vm.imageIndex=-1;pickImage=false}){Text("仅发送文字")}})
}
@Composable fun Bubble(value:String,mine:Boolean) {
    Column(Modifier.fillMaxWidth(),horizontalAlignment=if(mine)Alignment.End else Alignment.Start) {
        if(!mine)Hint("AI 讲解",Modifier.padding(bottom=6.dp),Pine)
        Box(Modifier.widthIn(max=520.dp).clip(RoundedCornerShape(15.dp)).background(if(mine)Pine else Wash).padding(13.dp)){
            SelectionContainer{Text(value,fontSize=16.sp,lineHeight=25.sp,color=if(mine)OnPine else Ink)}
        }
    }
}
