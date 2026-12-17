package app.lumos.fund

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*

/** Stay on the source question when consulting a reference. Only an explicit practice action
 * opens a new session. This sheet never sends context to the AI service. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun References(vm:StudyModel,source:Lesson?=null,question:Question?=null,dismiss:()->Unit){
    val data=vm.subject?:return
    val sheet=rememberModalBottomSheetState(skipPartiallyExpanded=true)
    var chosen by remember{mutableStateOf<Topic?>(null)}
    var retry by remember{mutableIntStateOf(0)}
    val rows by produceState<Result<ResultSet>?>(null,source,question,retry){
        value=null
        value=try {
            withContext(Dispatchers.Default){
                Result.success(if(source!=null) ResultSet(vm.library.matchPractice(data,source),emptyList())
                else ResultSet(emptyList(),vm.library.matchNotes(data,requireNotNull(question))))
            }
        }catch(e:CancellationException){throw e}
        catch(e:Exception){Result.failure(e)}
    }
    ModalBottomSheet(onDismissRequest=dismiss,containerColor=Paper,sheetState=sheet,
        contentWindowInsets={WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal+WindowInsetsSides.Bottom)}){
        val topic=chosen
        BackHandler(enabled=topic!=null){chosen=null}
        Column(Modifier.fillMaxWidth().heightIn(min=240.dp).fillMaxHeight(.84f)){
            Row(Modifier.fillMaxWidth().padding(start=if(topic==null)18.dp else 3.dp,end=7.dp),verticalAlignment=Alignment.CenterVertically){
                if(topic!=null)IconButton({chosen=null}){Icon(Icons.AutoMirrored.Filled.ArrowBack,"考点列表",tint=Ink)}
                Box(Modifier.weight(1f)){Heading(if(source!=null)"相关试题" else if(topic!=null)"对照讲义" else "相关考点",20)}
                IconButton(dismiss){Icon(Icons.Default.Close,"关闭对照",tint=Ink)}
            }
            val hits=rows?.getOrNull()
            when {
                topic!=null->key(topic.id){ReferenceBody(vm,topic)}
                rows==null->LinearProgressIndicator(modifier=Modifier.fillMaxWidth())
                hits==null->TextButton({retry++},Modifier.padding(horizontal=14.dp)){Text("加载未完成，点此重试")}
                hits.queries.isEmpty()&&hits.lessons.isEmpty()->Placeholder("没有匹配项","可以在搜索中用较短的关键词查找。")
                else->{
                    val questions=hits.queries
                    val lessons=hits.lessons
                    Hint("按本科目标题和正文关键词匹配，可先核对内容。",Modifier.padding(horizontal=18.dp,vertical=4.dp))
                    LazyColumn(Modifier.weight(1f),contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(9.dp)){
                        itemsIndexed(questions,key={_,item->item.qid}){i,item->
                            Group{EntryRow(item.short,item.hint){
                                dismiss()
                                vm.practice("关联练习",questions,i)
                            }}
                        }
                        items(lessons,key={it.id}){lesson->
                            Group{EntryRow(lesson.title,data.books.first{it.id==lesson.doc}.title+" · "+lesson.pages){chosen=lesson}}
                        }
                    }
                    if(questions.isNotEmpty())Primary("开始练习 · "+questions.size+" 题",{
                        dismiss()
                        vm.practice("关联练习",questions)
                    },Modifier.padding(start=16.dp,end=16.dp,top=8.dp,bottom=12.dp))
                }
            }
        }
    }
}

@Composable private fun ReferenceBody(vm:StudyModel,topic:Topic) {
    val lesson by produceState<Result<Lesson>?>(null,topic.id){
        value=try{Result.success(withContext(Dispatchers.IO){vm.library.lesson(topic)})}
        catch(e:CancellationException){throw e}
        catch(e:Exception){Result.failure(e)}
    }
    val note=lesson?.getOrNull()
    var image by remember{mutableStateOf(!vm.preferText)}
    if(lesson==null) LinearProgressIndicator(modifier=Modifier.fillMaxWidth())
    else if(note==null)Placeholder("讲义暂时无法读取","返回列表后重试。")
    else LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(11.dp)){
        item{
            Heading(topic.title,20)
            Hint(topic.pages,color=Pine)
            ChipRail(listOf("文字","原版"),if(image)1 else 0){image=it==1}
        }
        if(image)itemsIndexed(note.images){i,part->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White).padding(8.dp)){
                StudyImage(vm,part,i)
            }
        }else {
            item{Hint("数字和公式请核对原版。",color=Amber)}
            readingBlocks(note,vm.readingSize)
        }
    }
}
