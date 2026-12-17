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
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.activity.compose.ReportDrawnWhen
import android.content.ComponentCallbacks2
import kotlinx.coroutines.delay

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size

val Deep=Color(0xff07575b)
val Sun=Color(0xffffca60)
private val LocalNight=staticCompositionLocalOf{false}
val isNight:Boolean @Composable get()=LocalNight.current
val Paper:Color @Composable get()=MaterialTheme.colorScheme.background
val SurfaceBase:Color @Composable get()=MaterialTheme.colorScheme.surface
val Ink:Color @Composable get()=MaterialTheme.colorScheme.onSurface
val OnPine:Color @Composable get()=MaterialTheme.colorScheme.onPrimary
val Pine:Color @Composable get()=MaterialTheme.colorScheme.primary
val Muted:Color @Composable get()=MaterialTheme.colorScheme.onSurfaceVariant
val Line:Color @Composable get()=MaterialTheme.colorScheme.outlineVariant
val Mist:Color @Composable get()=MaterialTheme.colorScheme.primaryContainer
val Wash:Color @Composable get()=MaterialTheme.colorScheme.surfaceVariant
val Amber:Color @Composable get()=if(isNight)Color(0xffffcb88) else Color(0xffa45205)
val Coral:Color @Composable get()=if(isNight)Color(0xffffa7aa) else Color(0xffc03248)
val Good:Color @Composable get()=if(isNight)Color(0xff75e2bc) else Color(0xff087955)
val RightBg:Color @Composable get()=if(isNight)Color(0xff173d36) else Color(0xffe6f8f0)
val Plum:Color @Composable get()=if(isNight)Color(0xffccadff) else Color(0xff7a42c5)
val Peach:Color @Composable get()=if(isNight)Color(0xff47262f) else Color(0xffffecf0)
val Sky:Color @Composable get()=if(isNight)Color(0xff172f51) else Color(0xffe9f3ff)
val Ocean:Color @Composable get()=if(isNight)Color(0xff8bcbff) else Color(0xff1766b9)
val cream:Color @Composable get()=if(isNight)Color(0xff463321) else Color(0xfffff3dd)
val lilac:Color @Composable get()=if(isNight)Color(0xff34254b) else Color(0xfff3edff)
val cardShape=RoundedCornerShape(19.dp)
val controlShape=RoundedCornerShape(14.dp)
val neutralInsets=WindowInsets(0,0,0,0)
internal val studyType=Typography(
    headlineLarge=TextStyle(fontSize=29.sp,lineHeight=38.sp,fontWeight=FontWeight.Bold,letterSpacing=(-.35).sp),
    headlineMedium=TextStyle(fontSize=24.sp,lineHeight=33.sp,fontWeight=FontWeight.Bold),
    titleLarge=TextStyle(fontSize=20.sp,lineHeight=29.sp,fontWeight=FontWeight.SemiBold),
    titleMedium=TextStyle(fontSize=17.sp,lineHeight=25.sp,fontWeight=FontWeight.SemiBold),
    bodyLarge=TextStyle(fontSize=17.sp,lineHeight=28.sp),
    bodyMedium=TextStyle(fontSize=15.sp,lineHeight=24.sp),
    labelLarge=TextStyle(fontSize=15.sp,lineHeight=21.sp,fontWeight=FontWeight.Medium)
)
private fun palette(dark:Boolean):ColorScheme {
    val paper=if(dark)Color(0xff0d1d22) else Color(0xfff7fbf9)
    val panel=if(dark)Color(0xff142a31) else Color.White
    val wash=if(dark)Color(0xff1e373d) else Color(0xffeaf3f0)
    val ink=if(dark)Color(0xfff1f9f6) else Color(0xff122f35)
    val muted=if(dark)Color(0xffaec9c9) else Color(0xff506c70)
    val border=if(dark)Color(0xff304d53) else Color(0xffdce9e4)
    val accent=if(dark)Color(0xff82ded1) else Color(0xff006965)
    val soft=if(dark)Color(0xff174643) else Color(0xffd8f3e9)
    val onAccent=if(dark)Color(0xff05352f) else Color.White
    val base=if(dark)darkColorScheme() else lightColorScheme()
    return base.copy(primary=accent,onPrimary=onAccent,primaryContainer=soft,onPrimaryContainer=accent,
        secondary=accent,onSecondary=onAccent,secondaryContainer=soft,onSecondaryContainer=accent,
        background=paper,onBackground=ink,surface=panel,onSurface=ink,surfaceVariant=wash,onSurfaceVariant=muted,
        surfaceContainer=panel,surfaceContainerLow=panel,surfaceContainerHigh=panel,surfaceContainerHighest=wash,
        surfaceBright=panel,surfaceTint=Color.Transparent,outline=muted,outlineVariant=border,
        error=if(dark)Color(0xffffa7aa)else Color(0xffbd273f))
}

class MainActivity:ComponentActivity(){
    private val vm: StudyModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?){
        super.onCreate(savedInstanceState)
        val model=vm
        enableEdgeToEdge()
        if(Build.VERSION.SDK_INT>=29)window.isNavigationBarContrastEnforced=false
        setContent {
            val dark=when(model.themeMode){1->false;2->true;else->isSystemInDarkTheme()}
            val view=LocalView.current
            SideEffect {
                val system=WindowCompat.getInsetsController(window,view)
                system.isAppearanceLightStatusBars=!dark
                system.isAppearanceLightNavigationBars=!dark
            }
            val loaded=!vm.loading&&!vm.fonts.busy
            ReportDrawnWhen { loaded }
            val scheme=remember(dark){palette(dark)}
            val pack=vm.fonts.pack
            val style=remember(pack){studyType.withStudyFont(pack)}
            MaterialTheme(colorScheme=scheme,typography=style) {
                CompositionLocalProvider(LocalNight provides dark,LocalContentColor provides scheme.onBackground,LocalPack provides pack){App(vm)}
            }
        }
    }
    override fun onResume(){super.onResume();vm.syncDate()}
    override fun onStop(){if(!isChangingConfigurations)vm.mocks.pause();super.onStop()}
    override fun onTrimMemory(level:Int){super.onTrimMemory(level);if(level>=ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)vm.releaseImages()}
}

@Composable
fun App(vm:StudyModel){
    val snack=remember{SnackbarHostState()}
    val size=LocalWindowInfo.current.containerSize
    val expanded=with(LocalDensity.current){size.width.toDp()>=720.dp&&size.height.toDp()>=350.dp}
    val holder=rememberSaveableStateHolder()
    val tab=vm.screen
    val tabs=listOf(Screen.Home,Screen.Bank,Screen.Read,Screen.Review)
    val main=tab in tabs&&vm.installed
    BackHandler(enabled=tab!=Screen.Home||vm.chatOpen){
        when{
            vm.chatOpen->vm.chatOpen=false
            main->vm.home(Screen.Home)
            else->vm.back()
        }
    }
    val message=vm.alert
    LaunchedEffect(message) {
        if(message!=null){
            snack.currentSnackbarData?.dismiss()
            snack.showSnackbar(message,duration=SnackbarDuration.Short)
            if(vm.alert==message)vm.alert=null
        }
    }
    LaunchedEffect(vm.course) {
        while(true){delay(60000);vm.syncDate()}
    }
    Box(Modifier.fillMaxSize().background(Paper).safeDrawingPadding()){
        if(vm.loading || (!vm.installed&&tab==Screen.Home)){
            when {
                vm.loading && vm.percent==0 -> Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
                    CircularProgressIndicator(Modifier.size(30.dp))
                }
                !vm.loading && !vm.library.bundled && vm.loadError.isBlank() -> Box(
                    Modifier.fillMaxSize().imePadding(), contentAlignment=Alignment.TopCenter
                ){
                    Box(Modifier.widthIn(max=796.dp).fillMaxSize()){AtlasScreen(vm,standalone=true)}
                }
                else -> Welcome(vm)
            }
        }else{
            Row(Modifier.fillMaxSize().imePadding()){
              if(main&&expanded)AppNavigation(vm,tab,tabs,true)
              Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment=Alignment.CenterHorizontally){
                if(main)Box(Modifier.widthIn(max=1000.dp).fillMaxWidth()){SubjectBar(vm)}
                Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.TopCenter) {
                    Box(Modifier.widthIn(max=if(main)1000.dp else 796.dp).fillMaxSize()){
                        key(vm.course){
                            holder.SaveableStateProvider(vm.course.toString()+"-"+tab.name+
                                when(tab){Screen.PaperList->vm.category;Screen.Review->"";else->""}) {
                                when(tab){
                                    Screen.Home->CompositionLocalProvider(
                                        LocalTextStyle provides studyType.bodyLarge.copy(fontFamily=androidx.compose.ui.text.font.FontFamily.SansSerif),
                                        LocalPack provides null
                                    ){Dashboard(vm)}
                                    Screen.Bank->Bank(vm)
                                    Screen.Read->ReaderList(vm)
                                    Screen.Review->ReviewScreen(vm)
                                    Screen.PaperList->PapersScreen(vm)
                                    Screen.Question->QuestionScreen(vm)
                                    Screen.Lesson->LessonScreen(vm)
                                    Screen.Finder->FinderScreen(vm)
                                    Screen.Settings->SettingsScreen(vm)
                                    Screen.Api->ApiScreen(vm)
                                    Screen.Update->UpdateScreen(vm)
                                    Screen.Plan->PlanScreen(vm)
                                    Screen.Exam->ExamScreen(vm)
                                    Screen.Result->ResultScreen(vm)
                                    Screen.Notes->NotesScreen(vm)
                                    Screen.Chapters->ChapterPicker(vm)
                                    Screen.Classroom->LiveLesson(vm)
                                    Screen.MockHub->MockHub(vm)
                                    Screen.AiPaper->AiPaperView(vm)
                                    Screen.MistakeTopics->WeakTopics(vm)
                                    Screen.RetryAi->RetryAi(vm)
                                    Screen.Outline->OutlineView(vm)
                                    Screen.Atlas->AtlasScreen(vm)
                                }
                            }
                        }
                        if(tab==Screen.Question||tab==Screen.Lesson)TutorFab(vm)
                    }
                    if(vm.busy){
                        var slow by remember { mutableStateOf(false) }
                        LaunchedEffect(Unit) { delay(170);slow=true }
                        if(slow)LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
                if(main&&!expanded)AppNavigation(vm,tab,tabs,false)
              }
            }
            if(vm.chatOpen)TutorSheet(vm)
        }
        SnackbarHost(snack,Modifier.align(Alignment.BottomCenter).padding(bottom=if(main&&!expanded)76.dp else 10.dp))
    }
}

@Composable fun compactStudyWidth()=with(LocalDensity.current){LocalWindowInfo.current.containerSize.width.toDp()<355.dp||fontScale>1.18f}

@Composable private fun AppNavigation(vm:StudyModel,tab:Screen,tabs:List<Screen>,rail:Boolean){
    val labels=listOf("学习","题库","知识点","复习")
    val icons=listOf(StudyIcons.home,StudyIcons.quiz,StudyIcons.book,StudyIcons.review)
    if(rail){
        NavigationRail(containerColor=Paper,windowInsets=neutralInsets){
            Spacer(Modifier.height(12.dp))
            tabs.forEachIndexed{i,t->
                NavigationRailItem(selected=tab==t,onClick={vm.home(t)},
                    icon={Icon(icons[i],null)},label={Text(labels[i],fontSize=13.sp)})
            }
        }
        VerticalDivider(color=Line)
    }else{
        HorizontalDivider(color=Line,thickness=.8.dp)
        Row(Modifier.fillMaxWidth().background(Paper).selectableGroup().heightIn(min=64.dp)){
            tabs.forEachIndexed{i,t->
                val on=tab==t
                val color=if(on)Pine else Muted
                Column(Modifier.weight(1f).selectable(on,role=Role.Tab,onClick={vm.home(t)})
                    .padding(top=8.dp,bottom=6.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    Icon(icons[i],null,tint=color,modifier=Modifier.size(24.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(labels[i],fontSize=12.sp,lineHeight=18.sp,color=color,fontWeight=if(on)FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable internal fun BrandMark(){
    Canvas(Modifier.size(30.dp)){
        val d=size.width/32f
        drawRoundRect(Brush.linearGradient(listOf(Color(0xff20aa9e),Color(0xff07545a))),
            cornerRadius=androidx.compose.ui.geometry.CornerRadius(d*9))
        val left=Path().apply{moveTo(5*d,9*d);quadraticTo(11*d,9*d,15*d,13*d);lineTo(15*d,25*d);quadraticTo(11*d,21*d,5*d,21*d);close()}
        val right=Path().apply{moveTo(17*d,13*d);quadraticTo(22*d,9*d,27*d,9*d);lineTo(27*d,21*d);quadraticTo(22*d,21*d,17*d,25*d);close()}
        drawPath(left,Color(0xffc3f6e4));drawPath(right,Color.White)
        drawCircle(Sun,2.1f*d,Offset(16*d,7.8f*d))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun SubjectBar(vm:StudyModel){
    var open by remember{mutableStateOf(false)}
    Row(Modifier.fillMaxWidth().padding(start=19.dp,end=8.dp,top=3.dp,bottom=4.dp).heightIn(min=53.dp),
        verticalAlignment=Alignment.CenterVertically) {
        BrandMark()
        Spacer(Modifier.width(8.dp))
        Text("知屿",fontSize=21.sp,lineHeight=27.sp,fontWeight=FontWeight.Bold,color=Ink)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.width(1.dp).height(18.dp).background(Line))
        Row(Modifier.weight(1f).heightIn(min=48.dp).clickable{open=true}.padding(start=12.dp),
            verticalAlignment=Alignment.CenterVertically){
            Text(Course.label(vm.course),color=Ink,fontWeight=FontWeight.Medium,fontSize=15.sp,maxLines=1)
            Spacer(Modifier.width(3.dp));Icon(StudyIcons.chevronDown,null,Modifier.size(16.dp),tint=Muted)
        }
        Tool(StudyIcons.search,"搜题和考点"){vm.push(Screen.Finder)}
        Tool(StudyIcons.settings,"设置"){vm.push(Screen.Settings)}
    }
    if(open)ModalBottomSheet(onDismissRequest={open=false},containerColor=SurfaceBase,
        sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)){
        Column(Modifier.fillMaxWidth().padding(start=21.dp,end=21.dp,bottom=26.dp)){
            Heading("切换科目",22)
            Spacer(Modifier.height(16.dp))
            Course.names.forEach{(n,title)->
                val on=n==vm.course
                Row(Modifier.fillMaxWidth().clip(controlShape).background(if(on)Mist else SurfaceBase)
                    .selectable(on,role=Role.RadioButton,onClick={open=false;vm.choose(n)}).padding(16.dp),
                    verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){
                        Text(Course.label(n),fontSize=17.sp,fontWeight=FontWeight.SemiBold,color=if(on)Pine else Ink)
                        Spacer(Modifier.height(4.dp));Hint(title)
                    }
                    if(on)Icon(StudyIcons.circleCheck,null,tint=Pine)
                }
            }
        }
    }
}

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

@Composable fun Welcome(vm:StudyModel){
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=26.dp),
        horizontalAlignment=Alignment.CenterHorizontally){
        Spacer(Modifier.height(36.dp))
        Row(verticalAlignment=Alignment.CenterVertically){
            BrandMark();Spacer(Modifier.width(10.dp));Heading("知屿",24)
        }
        Spacer(Modifier.height(30.dp))
        Image(painterResource(R.drawable.planner),null,Modifier.size(156.dp),contentScale=ContentScale.Fit)
        Column(Modifier.widthIn(max=500.dp).padding(vertical=28.dp)){
            if(vm.loading){
                Heading("正在准备学习库",23)
                Hint("首次准备只需一次，完成后可离线学习。",Modifier.padding(vertical=10.dp))
                Track(vm.percent/100f)
                Hint("已完成 "+vm.percent+"%",Modifier.padding(top=7.dp))
            }else{
                Heading("学习库暂时无法打开")
                Hint(vm.loadError,Modifier.padding(vertical=15.dp))
                Primary("重新准备",vm::openLibrary)
                TextButton(onClick={vm.openAtlas()}){Text("先看离线图解")}
                TextButton(onClick={vm.push(Screen.Settings)}){Text("设置与更新")}
            }
        }
    }
}

@Composable fun Track(value:Float,modifier:Modifier=Modifier,tint:Color=Pine,base:Color=Line,height:Int=6){
    val fraction by androidx.compose.animation.core.animateFloatAsState(value.coerceIn(0f,1f),label="progress")
    Box(modifier.fillMaxWidth().height(height.dp).clip(CircleShape).background(base)){
        if(fraction>0f)Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f,1f)).clip(CircleShape).background(tint))
    }
}
@Composable fun WhiteCard(modifier:Modifier=Modifier,action:(()->Unit)?=null,content:@Composable ColumnScope.()->Unit){
    Column(modifier.fillMaxWidth().clip(cardShape).background(SurfaceBase).border(1.dp,Line,cardShape)
        .then(if(action==null)Modifier else Modifier.clickable(onClick=action)).padding(18.dp),content=content)
}
@Composable fun Heading(label:String,sz:Int=21){
    Text(label,Modifier.semantics{heading()},color=Ink,fontSize=sz.sp,fontWeight=FontWeight.Bold,
        style=LocalTextStyle.current.copy(lineBreak=LineBreak.Heading),lineHeight=(sz+9).sp)
}
@Composable fun Hint(text:String,modifier:Modifier=Modifier,color:Color=Muted){
    Text(text,modifier,color=color,fontSize=13.sp,lineHeight=20.sp)
}
@Composable fun DataPoint(value:String,label:String,light:Boolean=false){
    Column{
        Text(value,fontSize=23.sp,lineHeight=31.sp,fontWeight=FontWeight.Bold,color=if(light)Color.White else Ink)
        Hint(label,color=if(light)Color(0xffd8f8f0) else Muted)
    }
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
@Composable fun Group(content:@Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxWidth().clip(cardShape).background(SurfaceBase).border(1.dp,Line,cardShape),content=content)
}
@Composable fun DividerLine(){HorizontalDivider(Modifier.padding(horizontal=16.dp),color=Line,thickness=.8.dp)}
@Composable fun SearchBox(value:String,label:String,change:(String)->Unit){
    androidx.compose.foundation.text.BasicTextField(value=value,onValueChange={change(it.take(120))},singleLine=true,
        modifier=Modifier.fillMaxWidth(),textStyle=LocalTextStyle.current.copy(color=Ink,fontSize=16.sp,lineHeight=22.sp),
        cursorBrush=SolidColor(Pine),keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(
            imeAction=androidx.compose.ui.text.input.ImeAction.Search),
        decorationBox={inner->
            Row(Modifier.fillMaxWidth().clip(controlShape).background(Wash).heightIn(min=49.dp)
                .padding(start=14.dp,end=5.dp),verticalAlignment=Alignment.CenterVertically){
                Icon(StudyIcons.search,null,tint=Muted,modifier=Modifier.size(19.dp));Spacer(Modifier.width(9.dp))
                Box(Modifier.weight(1f).padding(vertical=10.dp),contentAlignment=Alignment.CenterStart){
                    if(value.isEmpty())Text(label,fontSize=14.sp,lineHeight=21.sp,color=Muted,maxLines=1,overflow=TextOverflow.Ellipsis)
                    inner()
                }
                if(value.isNotEmpty())Tool(StudyIcons.close,"清空搜索",Muted){change("")}
            }
        })
}
@Composable fun ChipRail(options:List<String>,chosen:Int,onPick:(Int)->Unit){
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        options.forEachIndexed{n,label->
            val on=n==chosen
            Box(Modifier.heightIn(min=48.dp).selectable(on,role=Role.Tab,onClick={onPick(n)}),contentAlignment=Alignment.Center){
                Text(label,modifier=Modifier.clip(CircleShape).background(if(on)Mist else Wash).padding(horizontal=15.dp,vertical=8.dp),
                    fontSize=14.sp,lineHeight=21.sp,color=if(on)Pine else Ink,fontWeight=if(on)FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}
@Composable fun Placeholder(title:String,extra:String=""){
    Column(Modifier.fillMaxWidth().padding(vertical=29.dp,horizontal=18.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Text(title,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp,textAlign=TextAlign.Center)
        if(extra.isNotBlank())Hint(extra,Modifier.padding(top=8.dp))
    }
}
val feedPadding=PaddingValues(start=19.dp,end=19.dp,top=8.dp,bottom=30.dp)
