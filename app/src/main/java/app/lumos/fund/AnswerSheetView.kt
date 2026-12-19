package app.lumos.fund

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable
internal fun RoundSummary(
    sheet: AnswerSheet,
    daily: Boolean,
    nested: Boolean,
    close: () -> Unit,
    returnToList: () -> Unit,
    fillGap: (Int) -> Unit,
    review: () -> Unit,
    practice: () -> Unit
) {
    AlertDialog(
        onDismissRequest = close,
        title = { Heading(if (daily) "每日一练小结" else "本轮小结", 21) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("已答 ${sheet.answered} / ${sheet.codes.size} 题", fontSize = 17.sp)
                Row(Modifier.fillMaxWidth().padding(vertical = 13.dp)
                    .clip(RoundedCornerShape(5.dp)).height(7.dp).background(Line),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    val portions = listOf(sheet.correct to Good, sheet.missed.size to Coral,
                        sheet.viewed to Pine, sheet.unseen to Line)
                    portions.forEach { (amount, tint) ->
                        if (amount > 0) Spacer(Modifier.weight(amount.toFloat()).fillMaxHeight().background(tint))
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("答对 ${sheet.correct} 题" to Good, "答错 ${sheet.missed.size} 题" to Coral)
                        .forEachIndexed { index, (caption, tint) ->
                            Box(Modifier.weight(1f).clip(controlShape).background(if (index == 0) RightBg else Peach)
                                .padding(vertical = 13.dp), contentAlignment = Alignment.Center) {
                                Text(caption, color = tint, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                }
                if (sheet.viewed > 0) Hint("另有 ${sheet.viewed} 题只看过答案，未计入作答。", Modifier.padding(top = 8.dp))
                sheet.firstUnanswered?.let { index ->
                    TextButton(onClick = { fillGap(index) }) { Text("补练未答题") }
                }
                TextButton(onClick = review) { Text("查看答题卡") }
            }
        },
        confirmButton = {
            Button(onClick = returnToList, shape = controlShape) { Text(if (nested) "返回原题" else "返回目录") }
        },
        dismissButton = {
            if (sheet.missed.isNotEmpty()) TextButton(onClick = practice) { Text("重练错题") }
            else if (!daily && sheet.answered == sheet.codes.size)
                TextButton(onClick = practice) { Text("再练一遍") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun NumberDialog(sheet: AnswerSheet, onPick: (Int) -> Unit, dismiss: () -> Unit) {
    val selected = sheet.current
    val codes = sheet.codes
    val counts = listOf(sheet.correct, sheet.missed.size, sheet.viewed, sheet.unseen)
    val scroll=rememberLazyGridState(initialFirstVisibleItemIndex=(selected-6).coerceAtLeast(0))
    ModalBottomSheet(onDismissRequest=dismiss,containerColor=SurfaceBase,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)){
        Column(Modifier.fillMaxWidth().padding(start=20.dp,end=20.dp,bottom=18.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.weight(1f)){Heading("答题卡",22)}
                Tool(StudyIcons.close,"关闭",Muted,dismiss)
            }
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth().background(Paper, controlShape).padding(horizontal = 6.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("答对" to Good,"答错" to Coral,"已看" to Pine,"未答" to Muted).forEachIndexed{i,(title,color)->
                    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                        Text(counts[i].toString(),fontWeight=FontWeight.Bold,fontSize=22.sp,color=color)
                        Hint(title,color=color)
                    }
                }
            }
            val nextEmpty = sheet.nextUnseen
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
                    Box(Modifier.heightIn(min=49.dp).semantics{this.selected = i == selected; stateDescription=when(v){1->"答对";2->"答错";3->"看过解析";else->"未答"}}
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
