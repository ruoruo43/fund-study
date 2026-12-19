package app.lumos.fund

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign

@Composable fun Tool(icon:ImageVector,label:String,tint:Color=Ink,click:()->Unit){
    IconButton(onClick=click,modifier=Modifier.size(48.dp)){Icon(icon,label,Modifier.size(22.dp),tint=tint)}
}

@Composable fun Top(title:String,back:()->Unit,detail:String="",actions:@Composable RowScope.()->Unit={}){
    Row(Modifier.fillMaxWidth().heightIn(min=60.dp).padding(start=3.dp,end=7.dp,top=2.dp,bottom=2.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Tool(StudyIcons.arrowLeft,"返回",click=back)
        Column(Modifier.weight(1f).padding(horizontal=2.dp,vertical=5.dp)){
            Text(title,fontWeight=FontWeight.SemiBold,fontSize=if(detail.isBlank())19.sp else 16.sp,
                maxLines=1,lineHeight=23.sp,overflow=TextOverflow.Ellipsis,color=Ink)
            if(detail.isNotBlank())Text(detail,fontSize=12.sp,color=Muted,maxLines=1,lineHeight=18.sp,overflow=TextOverflow.Ellipsis)
        }
        actions()
    }
}

@Composable fun Track(value:Float,modifier:Modifier=Modifier,tint:Color=Pine,base:Color=Line,height:Int=6){
    val fraction by androidx.compose.animation.core.animateFloatAsState(value.coerceIn(0f,1f),label="progress")
    Box(modifier.fillMaxWidth().height(height.dp).clip(CircleShape).background(base)
        .semantics { progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(0f, 1f), 0f..1f) }) {
        if(fraction>0f)Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f,1f)).clip(CircleShape).background(tint))
    }
}
@Composable
internal fun StudyPanel(
    modifier: Modifier = Modifier, action: (() -> Unit)? = null, shade: Color = SurfaceBase,
    content: @Composable ColumnScope.() -> Unit
) {
    val click = if (action != null) Modifier.clickable(role = Role.Button, onClick = action) else Modifier
    Column(modifier.fillMaxWidth().clip(cardShape).background(shade)
        .border(.65.dp, Line.copy(alpha = if (isNight) .92f else .68f), cardShape).then(click), content = content)
}

@Composable
fun WhiteCard(modifier: Modifier = Modifier, action: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    StudyPanel(modifier, action) { Column(Modifier.fillMaxWidth().padding(18.dp), content = content) }
}

@Composable fun Heading(label:String,sz:Int=21){
    Text(label,Modifier.semantics{heading()},color=Ink,fontSize=sz.sp,fontWeight=FontWeight.Bold,
        style=LocalTextStyle.current.copy(lineBreak=LineBreak.Heading),lineHeight=(sz+9).sp)
}
@Composable fun Hint(text:String,modifier:Modifier=Modifier,color:Color=Muted){
    Text(text,modifier,color=color,fontSize=13.sp,lineHeight=20.sp)
}
@Composable fun BadgeIcon(icon:ImageVector,bg:Color=Mist,fg:Color=Pine,size:Int=42){
    Box(Modifier.size(size.dp).background(bg,RoundedCornerShape((size*.32).dp)),contentAlignment=Alignment.Center){
        Icon(icon,null,Modifier.size((size*.52).dp),tint=fg)
    }
}
@Composable fun Primary(label:String,action:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true){
    Button(onClick=action,enabled=enabled,modifier=modifier.fillMaxWidth().heightIn(min=52.dp),
        contentPadding=PaddingValues(horizontal=13.dp,vertical=12.dp),shape=controlShape){
        Text(label,fontWeight=FontWeight.SemiBold,fontSize=16.sp,lineHeight=23.sp,textAlign=TextAlign.Center)
    }
}
@Composable fun Subhead(title:String,label:String="",action:(()->Unit)?=null){
    Row(Modifier.fillMaxWidth().heightIn(min=37.dp),verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.weight(1f)){Heading(title,19)}
        if(action!=null)TextButton(action,contentPadding=PaddingValues(horizontal=2.dp)){
            Text(label,fontSize=14.sp);Icon(StudyIcons.chevronRight,null,Modifier.size(15.dp))
        }else if(label.isNotBlank())Hint(label)
    }
}
@Composable fun StudyLine(title:String,detail:String,icon:ImageVector,fg:Color=Pine,bg:Color=Mist,click:()->Unit){
    Row(Modifier.fillMaxWidth().clip(controlShape).clickable(onClick=click).padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
        BadgeIcon(icon,bg,fg,41)
        Column(Modifier.weight(1f).padding(horizontal=13.dp)){
            Text(title,fontSize=16.sp,lineHeight=23.sp,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis,color=Ink)
            Text(detail,Modifier.padding(top=3.dp),fontSize=13.sp,lineHeight=19.sp,color=Muted,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        Icon(StudyIcons.chevronRight,null,Modifier.size(18.dp),tint=Muted)
    }
}

@Composable fun EntryRow(title:String,description:String="",badge:@Composable (()->Unit)?=null,
                         trailing:String="",onClick:()->Unit){
    Row(Modifier.fillMaxWidth().heightIn(min=58.dp).clickable(onClick=onClick)
        .padding(start=15.dp,end=12.dp,top=14.dp,bottom=14.dp),verticalAlignment=Alignment.CenterVertically){
        if(badge!=null){badge();Spacer(Modifier.width(13.dp))}
        Column(Modifier.weight(1f)){
            Text(title,color=Ink,fontSize=16.sp,fontWeight=FontWeight.Medium,lineHeight=24.sp,maxLines=3,overflow=TextOverflow.Ellipsis)
            if(description.isNotEmpty())Text(description,Modifier.padding(top=4.dp),fontSize=13.sp,lineHeight=20.sp,color=Muted,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        if(trailing.isNotBlank())Hint(trailing,Modifier.padding(start=7.dp),Pine)
        Icon(StudyIcons.chevronRight,null,Modifier.padding(start=4.dp).size(17.dp),tint=Muted)
    }
}
@Composable
fun Group(content: @Composable ColumnScope.() -> Unit) = StudyPanel(content = content)

@Composable
fun SearchBox(value: String, label: String, change: (String) -> Unit) {
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val border by androidx.compose.animation.animateColorAsState(if (focused) Pine else Line, label = "focus")
    androidx.compose.foundation.text.BasicTextField(
        value = value, onValueChange = { change(it.take(120)) }, singleLine = true,
        modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = label },
        textStyle = LocalTextStyle.current.copy(color = Ink, fontSize = 16.sp, lineHeight = 22.sp),
        cursorBrush = SolidColor(Pine), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            imeAction = androidx.compose.ui.text.input.ImeAction.Search
        ),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { focus.clearFocus() }),
        decorationBox = { inner ->
            Row(Modifier.fillMaxWidth().clip(controlShape).background(SurfaceBase)
                .border(if (focused) 1.4.dp else .9.dp, border, controlShape).heightIn(min = 48.dp)
                .padding(start = 14.dp, end = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(StudyIcons.search, null, tint = if (focused) Pine else Muted, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f).padding(vertical = 10.dp), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(label, fontSize = 14.sp, lineHeight = 21.sp, color = Muted,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
                if (value.isNotEmpty()) Tool(StudyIcons.close, "清空搜索", Muted) { change("") }
            }
        }
    )
}

/** A compact text tab with a visible underline, also recognizable without color. */
@Composable
internal fun StudyTab(label: String, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
                      showMenu: Boolean = false) {
    val tint = if (active) Pine else Muted
    val width by androidx.compose.animation.core.animateDpAsState(if (active) 20.dp else 0.dp, label = "selection")
    Box(modifier.heightIn(min = 48.dp).clip(controlShape)
        .selectable(active, role = Role.Tab, onClick = onClick), contentAlignment = Alignment.Center) {
        Row(Modifier.padding(horizontal = 5.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 15.sp, lineHeight = 22.sp, color = tint,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
            if (showMenu) {
                Spacer(Modifier.width(4.dp))
                Icon(StudyIcons.chevronDown, "选择资料", Modifier.size(15.dp), tint = tint)
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
            .width(width).height(3.dp).background(Pine, CircleShape))
    }
}

@Composable
fun ChipRail(options: List<String>, chosen: Int, onPick: (Int) -> Unit) {
    if (chosen < 0) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, label ->
                Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { onPick(i) },
                    contentAlignment = Alignment.Center) {
                    Text(label, Modifier.background(Mist, CircleShape).padding(horizontal = 13.dp, vertical = 8.dp),
                        fontSize = 14.sp, lineHeight = 21.sp, color = Pine)
                }
            }
        }
        return
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(if (compactStudyWidth()) 9.dp else 15.dp)) {
        options.forEachIndexed { i, label -> StudyTab(label, i == chosen, { onPick(i) }) }
    }
}
@Composable fun Placeholder(title:String,extra:String=""){
    Column(Modifier.fillMaxWidth().padding(vertical=29.dp,horizontal=18.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Text(title,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp,textAlign=TextAlign.Center)
        if(extra.isNotBlank())Hint(extra,Modifier.padding(top=8.dp))
    }
}
val feedPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp)
