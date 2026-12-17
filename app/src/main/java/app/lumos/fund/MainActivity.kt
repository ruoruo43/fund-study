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

val Deep=Color(0xff123b40)
val Sun=Color(0xffffd58b)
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
val Amber:Color @Composable get()=if(isNight) Color(0xffffcb87) else Color(0xff94470f)
val Coral:Color @Composable get()=if(isNight) Color(0xffffb6a7) else Color(0xffa93426)
val Plum:Color @Composable get()=if(isNight) Color(0xffd4c5fe) else Color(0xff614192)
val Peach:Color @Composable get()=if(isNight) Color(0xff482b2b) else Color(0xffffece7)
val Sky:Color @Composable get()=if(isNight) Color(0xff213a51) else Color(0xffe6eefb)
val Ocean:Color @Composable get()=if(isNight) Color(0xffa2d5ff) else Color(0xff235c89)
val cream:Color @Composable get()=if(isNight) Color(0xff443423) else Color(0xfffff0d9)
val lilac:Color @Composable get()=if(isNight) Color(0xff352d49) else Color(0xffeeeafb)
val cardShape=RoundedCornerShape(21.dp)
val neutralInsets=WindowInsets(0,0,0,0)

private fun palette(dark:Boolean,blue:Boolean): ColorScheme {
    val bg=if(dark)Color(0xff0e191c)else if(blue)Color(0xfff3f6fb) else Color(0xfff4f7f5)
    val panel=if(dark)Color(0xff18272b) else Color.White
    val ink=if(dark)Color(0xffedf5f5) else Color(0xff152e35)
    val subtle=if(dark)Color(0xffb2c5c9) else Color(0xff53676d)
    val primary=when {
        blue&&dark->Color(0xff9ecdf9)
        dark->Color(0xff87ddc8)
        blue->Color(0xff265e92)
        else->Color(0xff00665e)
    }
    val soft=when {
        blue&&dark->Color(0xff203c55)
        dark->Color(0xff154741)
        blue->Color(0xffdfecfa)
        else->Color(0xffdcf1e9)
    }
    val base=if(dark) darkColorScheme() else lightColorScheme()
    return base.copy(primary=primary,onPrimary=if(dark)Deep else Color.White,primaryContainer=soft,onPrimaryContainer=primary,
        secondary=primary,secondaryContainer=soft,onSecondaryContainer=primary,background=bg,onBackground=ink,
        surface=panel,onSurface=ink,surfaceVariant=bg,onSurfaceVariant=subtle,outline=subtle,
        surfaceContainer=panel,surfaceContainerLow=panel,surfaceContainerHigh=panel,surfaceContainerHighest=bg,
        surfaceTint=Color.Transparent,outlineVariant=if(dark)Color(0xff365056)else Color(0xffdce5e4),
        error=if(dark)Color(0xffffb6a7)else Color(0xffad3929))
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
            ReportDrawnWhen { !vm.loading }
            val scheme=remember(dark,vm.course){palette(dark,vm.course==3)}
            MaterialTheme(colorScheme=scheme) {
                CompositionLocalProvider(LocalNight provides dark,LocalContentColor provides scheme.onBackground){ App(vm) }
            }
        }
    }
    override fun onResume(){super.onResume();vm.syncDate()}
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
            if(vm.loading && vm.percent==0)Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){CircularProgressIndicator(Modifier.size(30.dp))}
            else Welcome(vm)
        }else{
            Row(Modifier.fillMaxSize().imePadding()){
              if(main&&expanded)AppNavigation(vm,tab,tabs,true)
              Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment=Alignment.CenterHorizontally){
                if(main)SubjectBar(vm)
                Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.TopCenter) {
                    Box(Modifier.widthIn(max=if(tab==Screen.Home||tab==Screen.Bank)1000.dp else 820.dp).fillMaxSize()){
                        key(vm.course){
                            holder.SaveableStateProvider(vm.course.toString()+"-"+tab.name+
                                when(tab){Screen.PaperList->vm.category;Screen.Review->"";else->""}) {
                                when(tab){
                                    Screen.Home->Dashboard(vm)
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

@Composable private fun AppNavigation(vm:StudyModel,tab:Screen,tabs:List<Screen>,rail:Boolean){
    val labels=listOf("学习","题库","知识点","复习")
    val icons=listOf(Icons.Default.Home,StudyIcons.quiz,StudyIcons.book,StudyIcons.review)
    if(rail){
        NavigationRail(containerColor=SurfaceBase,windowInsets=neutralInsets){
            tabs.forEachIndexed {i,t->
                NavigationRailItem(selected=tab==t,onClick={vm.home(t)},icon={Icon(icons[i],null)},label={Text(labels[i])})
            }
        }
    } else {
        HorizontalDivider(color=Line.copy(alpha=.65f))
        NavigationBar(containerColor=SurfaceBase,windowInsets=neutralInsets,tonalElevation=0.dp,modifier=Modifier.heightIn(min=66.dp)){
            tabs.forEachIndexed{i,t->
                NavigationBarItem(selected=tab==t,onClick={vm.home(t)},icon={Icon(icons[i],null)},
                    label={Text(labels[i],fontWeight=if(tab==t)FontWeight.Bold else FontWeight.Normal)},
                    colors=NavigationBarItemDefaults.colors(indicatorColor=Mist,selectedIconColor=Pine,
                        selectedTextColor=Pine,unselectedTextColor=Muted,unselectedIconColor=Muted))
            }
        }
    }
}

@Composable fun Welcome(vm:StudyModel){
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally){
        Box(Modifier.fillMaxWidth().heightIn(min=174.dp,max=310.dp).aspectRatio(1.88f).clip(RoundedCornerShape(bottomStart=30.dp,bottomEnd=30.dp))) {
            Image(painterResource(R.drawable.lighthouse),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop,
                alignment=Alignment.CenterEnd)
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xc0023539),Color.Transparent))))
            Column(Modifier.align(Alignment.CenterStart).padding(28.dp)) {
                Text("知屿",fontSize=36.sp,fontWeight=FontWeight.Bold,color=Color.White)
                Spacer(Modifier.height(6.dp))
                Text("基金从业  /  个人学习",fontSize=14.sp,color=Color(0xffd6ede3))
            }
        }
        Column(Modifier.widthIn(max=550.dp).padding(horizontal=24.dp,vertical=28.dp)){
            if(vm.loading) {
                Heading(if(vm.percent>0)"正在准备内置学习库" else "正在打开学习库")
                Spacer(Modifier.height(20.dp))
                if(vm.percent>0){
                    LinearProgressIndicator(progress={vm.percent/100f},modifier=Modifier.fillMaxWidth())
                    Hint("已完成 "+vm.percent+"%  ·  首次准备完成后自动进入")
                }else LinearProgressIndicator(Modifier.fillMaxWidth())
            }else{
                if(vm.library.bundled){
                    Heading("学习库暂时无法打开")
                    Hint(vm.loadError,Modifier.padding(vertical=15.dp))
                    Primary("重新准备",vm::openLibrary)
                } else {
                    Heading("此安装包仅用于更新")
                    Spacer(Modifier.height(12.dp))
                    Text("本机尚无学习资料。首次使用请直接安装你自己的内置学习库版，启动后会自动准备资料。",fontSize=16.sp,lineHeight=26.sp,color=Ink)
                    Spacer(Modifier.height(15.dp))
                    Hint("公开安装包不包含讲义和个人记录。如果以前用过本应用，请勿卸载或清除数据。")
                    if(vm.loadError.isNotEmpty())Hint(vm.loadError,color=Coral)
                }
                TextButton(onClick={vm.push(Screen.Settings)}){Text("设置与更新")}
            }
        }
    }
}

@Composable fun SubjectBar(vm:StudyModel){
    var open by remember {mutableStateOf(false)}
    Row(Modifier.fillMaxWidth().padding(start=20.dp,end=8.dp,top=6.dp,bottom=5.dp),verticalAlignment=Alignment.CenterVertically) {
        Text("知屿",fontSize=24.sp,color=Ink,fontWeight=FontWeight.Bold)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)){
            Row(Modifier.heightIn(min=48.dp).clickable{open=true}.padding(vertical=7.dp).clip(CircleShape).background(Mist).padding(horizontal=11.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically){
                Text(Course.label(vm.course),color=Pine,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
                Icon(Icons.Default.ArrowDropDown,null,Modifier.size(19.dp),tint=Pine)
            }
            DropdownMenu(expanded=open,onDismissRequest={open=false},containerColor=SurfaceBase) {
                Course.names.forEach{(s,n)->DropdownMenuItem(text={Column{Text(Course.label(s),fontWeight=FontWeight.Bold);Hint(n)}},
                    onClick={open=false;vm.choose(s)},trailingIcon={if(vm.course==s)Icon(Icons.Default.Check,null,tint=Pine)})}
            }
        }
        IconButton(onClick={vm.push(Screen.Finder)}){Icon(Icons.Default.Search,"搜题和考点",tint=Ink)}
        IconButton(onClick={vm.push(Screen.Settings)}){Icon(Icons.Default.Settings,"设置",tint=Ink)}
    }
}

@Composable fun Top(title:String,back:()->Unit,detail:String="",actions:@Composable RowScope.()->Unit={}){
    Row(Modifier.fillMaxWidth().heightIn(min=56.dp).padding(end=8.dp),verticalAlignment=Alignment.CenterVertically) {
        IconButton(onClick=back){Icon(Icons.AutoMirrored.Filled.ArrowBack,"返回",tint=Ink)}
        Column(Modifier.weight(1f).padding(vertical=6.dp)){
            Text(title,fontWeight=FontWeight.SemiBold,fontSize=if(detail.isBlank())18.sp else 16.sp,lineHeight=21.sp,style=LocalTextStyle.current.copy(lineBreak=androidx.compose.ui.text.style.LineBreak.Heading),maxLines=2,overflow=TextOverflow.Ellipsis,color=Ink)
            if(detail.isNotBlank())Text(detail,fontSize=12.sp,color=Muted,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
        actions()
    }
}
@Composable fun WhiteCard(modifier:Modifier=Modifier,action:(()->Unit)?=null,content:@Composable ColumnScope.()->Unit){
    Column(modifier.fillMaxWidth().clip(cardShape).background(SurfaceBase)
        .then(if(action!=null) Modifier.clickable(onClick=action) else Modifier).padding(17.dp),content=content)
}
@Composable fun Heading(label:String,sz:Int=21){Text(label,color=Ink,fontSize=sz.sp,fontWeight=FontWeight.Bold,lineHeight=(sz+9).sp)}
@Composable fun Hint(text:String,modifier:Modifier=Modifier,color:Color=Muted){
    Text(text,modifier,color=color,fontSize=13.sp,lineHeight=20.sp)
}
@Composable fun DataPoint(value:String,label:String,light:Boolean=false) {
    Column{
        Text(value,fontSize=23.sp,fontWeight=FontWeight.SemiBold,color=if(light)Color.White else Ink)
        Hint(label,color=if(light)Color(0xffd5eee8) else Muted)
    }
}
@Composable fun BadgeIcon(icon:ImageVector,bg:Color=Mist,fg:Color=Pine,size:Int=42){
    Box(Modifier.size(size.dp).background(bg,RoundedCornerShape((size/3).dp)),contentAlignment=Alignment.Center){
        Icon(icon,null,Modifier.size((size*0.54).dp),tint=fg)
    }
}
@Composable fun Primary(label:String,action:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true){
    Button(onClick=action,enabled=enabled,modifier=modifier.fillMaxWidth().heightIn(min=49.dp),shape=RoundedCornerShape(16.dp)){
        Text(label,fontWeight=FontWeight.Bold,fontSize=15.sp)
    }
}
@Composable fun Subhead(title:String,label:String="",action:(()->Unit)?=null){
    Row(Modifier.fillMaxWidth().heightIn(min=36.dp),verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.weight(1f)){Heading(title,18)}
        if(action!=null)TextButton(action){Text(label)} else if(label.isNotEmpty())Hint(label)
    }
}
@Composable fun EntryRow(title:String,description:String="",badge:@Composable (()->Unit)?=null,
                         trailing:String="",onClick:()->Unit){
    Row(Modifier.fillMaxWidth().clickable(onClick=onClick).padding(horizontal=14.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically){
        if(badge!=null){badge();Spacer(Modifier.width(12.dp))}
        Column(Modifier.weight(1f)){
            Text(title,color=Ink,fontSize=15.sp,fontWeight=FontWeight.Medium,lineHeight=23.sp,maxLines=3,overflow=TextOverflow.Ellipsis)
            if(description.isNotEmpty())Hint(description,Modifier.padding(top=4.dp))
        }
        if(trailing.isNotBlank())Hint(trailing,Modifier.padding(start=6.dp),Pine)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,null,Modifier.size(20.dp),tint=Muted)
    }
}
@Composable fun Group(content:@Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxWidth().clip(cardShape).background(SurfaceBase),content=content)
}
@Composable fun DividerLine(){HorizontalDivider(Modifier.padding(horizontal=15.dp),color=Line.copy(alpha=.65f))}
@Composable fun SearchBox(value:String,label:String,change:(String)->Unit){
    OutlinedTextField(value=value,onValueChange={change(it.take(120))},placeholder={Text(label,fontSize=15.sp)},leadingIcon={Icon(Icons.Default.Search,null)},
        trailingIcon=if(value.isEmpty())null else {{IconButton({change("")}){Icon(Icons.Default.Close,"清空搜索")}}},
        singleLine=true,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(17.dp),
        colors=OutlinedTextFieldDefaults.colors(unfocusedContainerColor=SurfaceBase,focusedContainerColor=SurfaceBase,unfocusedBorderColor=Line))
}
@Composable fun ChipRail(options:List<String>,chosen:Int,onPick:(Int)->Unit){
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed {index,label->
            val on=chosen==index
            Box(Modifier.heightIn(min=48.dp).clip(CircleShape).background(if(on)Pine else SurfaceBase)
                .clickable{onPick(index)}.padding(horizontal=15.dp,vertical=10.dp),contentAlignment=Alignment.Center){
                Text(label,fontSize=14.sp,color=if(on)OnPine else Ink,fontWeight=if(on)FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}
@Composable fun Placeholder(title:String,extra:String=""){
    Column(Modifier.fillMaxWidth().padding(vertical=32.dp,horizontal=12.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Text(title,color=Ink,fontWeight=FontWeight.SemiBold,fontSize=16.sp)
        if(extra.isNotBlank())Hint(extra,Modifier.padding(top=7.dp))
    }
}
val feedPadding=PaddingValues(start=17.dp,end=17.dp,top=8.dp,bottom=32.dp)
