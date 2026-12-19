package app.lumos.fund

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import android.content.Intent
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

@Composable fun SettingsScreen(vm:StudyModel){
    var legal by remember{mutableStateOf(false)}
    var privacy by remember{mutableStateOf(false)}
    val context=LocalContext.current
    Column{
        Top("设置",vm::back)
        LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(14.dp)){
            item {
                StudyPanel {
                    Row(Modifier.fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(Mist, if (isNight) Lagoon else Sky)))
                        .padding(start = 17.dp, end = 10.dp, top = 15.dp, bottom = 15.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Heading("知屿 · 基金从业", 20)
                            Hint("Android 版 " + BuildConfig.VERSION_NAME, Modifier.padding(top = 4.dp), Pine)
                            vm.subject?.let {
                                Hint("${Course.label(it.course)} · ${it.all.size} 题 · ${it.topics.size} 条知识点",
                                    Modifier.padding(top = 7.dp))
                            }
                        }
                        Image(painterResource(R.drawable.island_book), null, Modifier.width(90.dp).height(72.dp),
                            contentScale = ContentScale.Fit)
                    }
                    Box(Modifier.padding(horizontal = 14.dp)) {
                        StudyLine("应用更新", "检查新版本或验证本地安装包", StudyIcons.arrowUpRight) {
                            vm.push(Screen.Update)
                        }
                    }
                }
            }
            item { WhiteCard { DisplayControls(vm) } }
            item { FontControls(vm) }
            item {
                StudyPanel {
                    Column(Modifier.padding(horizontal = 15.dp)) {
                        StudyLine("数据与隐私", "本机资料和应用权限", StudyIcons.fileText, Seaglass, Lagoon) { privacy = true }
                        HorizontalDivider(color = Line, thickness = .7.dp)
                        StudyLine("使用的开源组件", "AndroidX、Lucide 与字体许可", StudyIcons.libraryBig) { legal = true }
                    }
                }
            }
        }
    }
    if(privacy)AlertDialog(onDismissRequest={privacy=false},title={Heading("数据与隐私")},
        text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(13.dp)){
            Text("练习记录、收藏、笔记、阅读位置和重点保存在本机。卸载或清除数据会移除资料和进度。")
            Text("答题和阅读可离线使用。点开解析中的外部依据时，会交给浏览器打开。")
            Text("检查版本与下载时才访问 GitHub，不需要更新令牌。安装须经 Android 确认。")
        }},confirmButton={TextButton({privacy=false}){Text("知道了")}})
    if(legal)AlertDialog(onDismissRequest={legal=false},title={Heading("开源许可")},
        text={Column(Modifier.verticalScroll(rememberScrollState())){
            val licenses=remember{
                listOf(R.raw.lucide_license,R.raw.apache_license,R.raw.wenkai_license,R.raw.tinos_license).map{id->
                    context.resources.openRawResource(id).bufferedReader().use{it.readText()}
                }
            }
            Text("Lucide Icons",fontWeight=FontWeight.Bold)
            Text(licenses[0],fontSize=13.sp,lineHeight=20.sp)
            Spacer(Modifier.height(16.dp))
            Text("AndroidX · Jetpack Compose · Material 3 · Kotlin · kotlinx.coroutines",fontWeight=FontWeight.Bold)
            Text(licenses[1],fontSize=13.sp,lineHeight=20.sp)
            Spacer(Modifier.height(16.dp))
            for(n in 2..3){Spacer(Modifier.height(16.dp));Text(if(n==2)"霞鹜文楷屏幕阅读版" else "Tinos",fontWeight=FontWeight.Bold);Text(licenses[n],fontSize=13.sp,lineHeight=20.sp)}
        }},confirmButton={TextButton({legal=false}){Text("关闭")}})
}

@Composable private fun FontControls(vm:StudyModel){
    val holder=vm.fonts
    val pack=holder.pack
    var ask by remember{mutableStateOf(false)}
    var remove by remember{mutableStateOf(false)}
    val choose=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)holder.importRoman(uri)}
    WhiteCard{
        Heading("学习字体",18)
        Spacer(Modifier.height(10.dp))
        Text("中文 · 霞鹜文楷",fontSize=17.sp)
        Hint("字母和数字 · "+(pack?.source?:if(holder.busy)"正在识别" else "系统默认"),Modifier.padding(top=4.dp))
        Box(Modifier.fillMaxWidth().padding(top=12.dp).background(Wash,controlShape).padding(13.dp)){
            Text("知屿  ABC  123  +  8.6%",fontSize=18.sp,lineHeight=28.sp,color=Ink)
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            TextButton(onClick={ask=true},enabled=!holder.busy,modifier=Modifier.weight(1f),contentPadding=PaddingValues(1.dp)){Text("导入 Times New Roman")}
            if(pack?.installed!=true)TextButton(onClick=holder::detect,enabled=!holder.busy,contentPadding=PaddingValues(4.dp)){Text("重新检测")}
        }
        if(pack?.installed==true)TextButton(onClick={remove=true},contentPadding=PaddingValues(0.dp)){Text("移除导入的字体",color=Coral)}
    }
    if(ask)AlertDialog(onDismissRequest={ask=false},title={Heading("导入正版常规体",19)},text={
        Text("请选择你有权在此设备使用的 Times New Roman 常规体 TTF 或 OTF 文件，最大 8 MiB。只在本机保存副本。导入后优先使用，不影响原文件和系统设置。")
    },confirmButton={TextButton({ask=false;runCatching { choose.launch(arrayOf("*/*")) }.onFailure { vm.alert = "无法打开系统文件选择器" }}){Text("选择字体文件")}},dismissButton={TextButton({ask=false}){Text("取消")}})
    if(remove)AlertDialog(onDismissRequest={remove=false},title={Heading("移除本机副本？",19)},text={Text("将重新检测手机上的 Times New Roman，没有时使用 Tinos。")},confirmButton={
        TextButton({remove=false;holder.remove()}){Text("移除")}},dismissButton={TextButton({remove=false}){Text("取消")}})
}

@Composable fun UpdateScreen(vm: StudyModel) {
    val context = LocalContext.current
    val updates = vm.updates
    val state = updates.state
    val choose = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(updates::importApk)
    }
    LaunchedEffect(updates) { updates.inspect() }
    Column {
        Top("应用更新", vm::back)
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(feedPadding),
            verticalArrangement = Arrangement.spacedBy(15.dp)) {
            WhiteCard {
                Heading("知屿 " + BuildConfig.VERSION_NAME, 20)
                Hint(Policy.repository, Modifier.padding(top = 5.dp))
                Hint("从 GitHub 获取程序更新，无需登录。覆盖安装会保留学习资料与记录。",
                    Modifier.padding(top = 12.dp, bottom = 14.dp))
                Primary("检查新版本", updates::check, enabled = !state.busy)
                if (state.busy) {
                    Spacer(Modifier.height(10.dp))
                    if (state.percent != null) {
                        LinearProgressIndicator(progress = { state.percent / 100f }, modifier = Modifier.fillMaxWidth())
                    } else LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if (state.status.isNotBlank()) Text(state.status, Modifier.padding(top = 10.dp), color = Ink)
                if (state.offer != null && !state.busy) {
                    Spacer(Modifier.height(12.dp))
                    Primary("下载并校验", updates::download)
                }
                if (state.staged != null && !state.busy) {
                    Spacer(Modifier.height(10.dp))
                    Primary("继续安装 " + state.staged, { updates.install(context) })
                    Hint("如系统要求，请允许知屿安装更新，再返回这里继续。安装前需由你确认。", Modifier.padding(top = 10.dp))
                }
            }
            WhiteCard {
                Heading("手动更新", 17)
                Spacer(Modifier.height(6.dp))
                Hint("仅接受同包名、同签名且版本更高的 APK。")
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW,
                            ("https://github.com/" + Policy.repository + "/releases/latest").toUri()))
                    }.onFailure { vm.alert = "未找到浏览器" }
                }) { Text("打开公开发布页") }
                OutlinedButton(onClick = {
                    runCatching { choose.launch(arrayOf("*/*")) }.onFailure { vm.alert = "无法打开系统文件选择器" }
                }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text("选择本地 APK 并验证") }
            }
        }
    }
}

@Composable fun TypeControl(action:()->Unit){
    TextButton(onClick=action,modifier=Modifier.width(48.dp),contentPadding=PaddingValues(0.dp)){
        Text("Aa",color=Ink,fontSize=17.sp,fontWeight=FontWeight.Bold,modifier=Modifier.semantics{contentDescription="字号与外观"})
    }
}

@Composable
private fun OptionRow(labels: List<String>, active: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(controlShape).background(Wash).padding(4.dp).selectableGroup()) {
        labels.forEachIndexed { index, label ->
            val selected = index == active
            Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                .background(if (selected) SurfaceBase else Color.Transparent)
                .then(if (selected) Modifier.border(1.dp, Pine, RoundedCornerShape(10.dp)) else Modifier)
                .selectable(selected, role = Role.RadioButton, onClick = { onSelect(index) })
                .padding(3.dp), contentAlignment = Alignment.Center) {
                Text(label, fontSize = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) Pine else Muted)
            }
        }
    }
}

@Composable fun DisplayControls(vm: StudyModel) {
    Text("外观", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    OptionRow(listOf("跟随系统", "浅色", "深色"), vm.themeMode, vm::setTheme)
    Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("正文字号", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
        IconButton(onClick = { vm.setReading(vm.readingSize - 1) }, enabled = vm.readingSize > 15) {
            Text("−", fontSize = 23.sp, modifier = Modifier.semantics { contentDescription = "减小字号" })
        }
        Text(vm.readingSize.toString(), color = Pine, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        IconButton(onClick = { vm.setReading(vm.readingSize + 1) }, enabled = vm.readingSize < 26) {
            Icon(Icons.Default.Add, "增大字号")
        }
    }
    Text("行距", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    OptionRow(listOf("紧凑", "舒适", "宽松"), vm.spacing, vm::changeSpacing)
    Spacer(Modifier.height(16.dp))
    Column(Modifier.fillMaxWidth().background(Paper, controlShape).padding(14.dp)) {
        Hint("阅读预览", color = Pine)
        Spacer(Modifier.height(5.dp))
        ReadingText("试题、解析和知识点共用此排版。", InkStyle(), vm.readingSize)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ReadingOptions(vm: StudyModel, close: () -> Unit) {
    ModalBottomSheet(onDismissRequest = close, containerColor = SurfaceBase,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 22.dp, end = 22.dp, bottom = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Heading("阅读设置", 21) }
                TextButton(onClick = { vm.setReading(18); vm.changeSpacing(1); vm.setTheme(0) }) { Text("恢复默认") }
                TextButton(onClick = close) { Text("完成") }
            }
            Spacer(Modifier.height(12.dp))
            DisplayControls(vm)
        }
    }
}
