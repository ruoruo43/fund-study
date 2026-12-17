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
import androidx.activity.compose.LocalActivity
import android.content.Intent
import androidx.core.net.toUri
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import java.net.URI
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

@Composable fun SettingsScreen(vm:StudyModel){
    var legal by remember{mutableStateOf(false)}
    var privacy by remember{mutableStateOf(false)}
    val context=LocalContext.current
    val exchange=rememberAtlasExchange(vm)
    Column{
        Top("设置",vm::back)
        LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(14.dp)){
            item{
                Row(Modifier.fillMaxWidth().clip(cardShape).background(Mist).padding(18.dp),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){
                        Heading(if(BuildConfig.ATLAS_PREVIEW)"知屿 · 图解体验" else "知屿 · 基金从业",20)
                        Hint("Android 版 "+BuildConfig.VERSION_NAME,Modifier.padding(top=4.dp),Pine)
                        Hint("75 幅图解 · 260 个考点 · "+AtlasLab.entries.size+" 组实验",Modifier.padding(top=10.dp))
                        vm.subject?.let { Hint("本科 ${it.all.size} 道试题 · ${it.topics.size} 条讲义") }
                    }
                    Icon(StudyIcons.graduationCap,null,Modifier.size(41.dp),tint=Pine)
                }
            }
            if(!BuildConfig.ATLAS_PREVIEW)item{
                Column{
                    if(vm.installed)StudyLine("AI 答疑与带学",if(vm.api.hasKey)URI(vm.api.url).host else "配置服务地址、模型和令牌",
                        StudyIcons.spark,Plum,lilac){vm.push(Screen.Api)}
                    if(vm.installed)HorizontalDivider(color=Line)
                    StudyLine("应用更新","检查新版本或验证本地安装包",StudyIcons.arrowUpRight){vm.push(Screen.Update)}
                }
            }
            item{StudyLine("图解记录备份","导出或导入两科自评、收藏和笔记",StudyIcons.files,Good,RightBg){exchange()}}
            item{WhiteCard{DisplayControls(vm)}}
            item{FontControls(vm)}
            item{
                Column{
                    StudyLine("数据与隐私",if(BuildConfig.ATLAS_PREVIEW)"本机记录与外部链接" else "学习记录、AI 发送范围与应用权限",StudyIcons.fileText,Ocean,Sky){privacy=true}
                    HorizontalDivider(color=Line)
                    StudyLine("使用的开源组件","AndroidX、Lucide、OpenMAIC 与字体许可",StudyIcons.libraryBig){legal=true}
                }
            }
        }
    }
    if(privacy)AlertDialog(onDismissRequest={privacy=false},title={Heading("数据与隐私")},
        text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(13.dp)){
            Text("图解自评、收藏和笔记默认仅存本机，不发送给 AI。手动导出的备份是明文，所选位置可能由云盘提供。浏览或查看答案不增加做题次数。卸载或清除数据会移除本机资料和进度。")
            Text("点击核对来源时，会将对应公开网址交给外部浏览器打开，不会附带学习记录。")
            if(BuildConfig.ATLAS_PREVIEW)Text("这是独立安装的图解体验版，不含个人学习库，不申请联网或安装更新权限。记录与正式版分开，可手动备份和导入。")
            else {
            Text("开始带学或主动提问后才会将相应讲义、问题和本次对话发往所选服务。不会截屏，也不会读取其他应用。你可以在发送之前预览材料。")
            Text("学习资料只供本人使用。请仅向有权处理这些内容的服务发送材料。AI 可能出错，数字、公式和法规请核对资料原文与现行考纲。")
            Text("检查版本与下载时才访问 GitHub，不需要更新令牌。安装须经 Android 确认。")
            }
        }},confirmButton={TextButton({privacy=false}){Text("知道了")}})
    if(legal)AlertDialog(onDismissRequest={legal=false},title={Heading("开源许可")},
        text={Column(Modifier.verticalScroll(rememberScrollState())){
            val licenses=remember{
                listOf(R.raw.lucide_license,R.raw.apache_license,R.raw.openmaic_license,R.raw.wenkai_license,R.raw.tinos_license).map{id->
                    context.resources.openRawResource(id).bufferedReader().use{it.readText()}
                }
            }
            Text("Lucide Icons",fontWeight=FontWeight.Bold)
            Text(licenses[0],fontSize=13.sp,lineHeight=20.sp)
            Spacer(Modifier.height(16.dp))
            Text("AndroidX · Jetpack Compose · Material 3 · Kotlin · kotlinx.coroutines",fontWeight=FontWeight.Bold)
            Text(licenses[1],fontSize=13.sp,lineHeight=20.sp)
            Spacer(Modifier.height(16.dp))
            Text("OpenMAIC",fontWeight=FontWeight.Bold)
            Text(licenses[2],fontSize=13.sp,lineHeight=20.sp)
            for(n in 3..4){Spacer(Modifier.height(16.dp));Text(if(n==3)"霞鹜文楷屏幕阅读版" else "Tinos",fontWeight=FontWeight.Bold);Text(licenses[n],fontSize=13.sp,lineHeight=20.sp)}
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
    },confirmButton={TextButton({ask=false;choose.launch(arrayOf("*/*"))}){Text("选择字体文件")}},dismissButton={TextButton({ask=false}){Text("取消")}})
    if(remove)AlertDialog(onDismissRequest={remove=false},title={Heading("移除本机副本？",19)},text={Text("将重新检测手机上的 Times New Roman，没有时使用 Tinos。")},confirmButton={
        TextButton({remove=false;holder.remove()}){Text("移除")}},dismissButton={TextButton({remove=false}){Text("取消")}})
}

@Composable fun SecureForm(){
    val activity=LocalActivity.current ?: return
    DisposableEffect(activity){
        val f=WindowManager.LayoutParams.FLAG_SECURE
        val was=activity.window.attributes.flags and f!=0
        activity.window.addFlags(f)
        onDispose{if(!was)activity.window.clearFlags(f)}
    }
}

@Composable fun EditField(label:String,value:String,hint:String,secret:Boolean=false,onEdit:(String)->Unit) {
    OutlinedTextField(value,{onEdit(it.take(if(secret)2048 else 400))},label={Text(label)},placeholder={Text(hint,fontSize=13.sp)},
        modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(13.dp),singleLine=true,
        keyboardOptions=KeyboardOptions(keyboardType=if(secret)KeyboardType.Password else KeyboardType.Ascii,autoCorrectEnabled=false),
        visualTransformation=if(secret)PasswordVisualTransformation() else VisualTransformation.None)
}
@Composable fun StorageSwitch(value:Boolean,change:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth().clickable{change(!value)}.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f)){
            Text("在本机加密保存",fontWeight=FontWeight.Medium)
            Hint(if(value)"使用系统密钥库保护" else "仅保留至应用进程结束")
        }
        Switch(checked=value,onCheckedChange=change)
    }
}
@Composable fun ApiScreen(vm:StudyModel){
    SecureForm()
    val config=vm.api
    var url by remember(config){mutableStateOf(config.url)}
    var model by remember(config){mutableStateOf(config.model)}
    var apiKey by remember(config){mutableStateOf("")}
    var persist by remember(config){mutableStateOf(config.saved)}
    var confirm by remember{mutableStateOf("")}
    var warn by remember{mutableStateOf("")}
    Column{
        Top("配置 AI 答疑",vm::back)
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).imePadding().padding(feedPadding),verticalArrangement=Arrangement.spacedBy(14.dp)){
            WhiteCard{
                Text("兼容 OpenAI 协议",fontWeight=FontWeight.Bold,color=Pine,fontSize=17.sp)
                Hint("支持 Chat Completions 和 Responses。地址填到 /v1 时默认补全 /chat/completions，也可以填写以 /responses 结尾的完整地址。",Modifier.padding(top=7.dp))
                Spacer(Modifier.height(12.dp))
                EditField("HTTPS 服务地址",url,"https://你的域名/v1"){url=it;warn=""}
                Spacer(Modifier.height(9.dp))
                EditField("模型 ID",model,"填写服务商提供的模型名称"){model=it;warn=""}
                Spacer(Modifier.height(9.dp))
                EditField("API 令牌",apiKey,if(config.hasKey)"已配置，留空沿用" else "建议使用短期、限额令牌",true){apiKey=it;warn=""}
                StorageSwitch(persist){persist=it}
                if(warn.isNotEmpty())Hint(warn,color=Coral)
                Spacer(Modifier.height(10.dp))
                Primary("保存配置",{
                    try{
                        val endpoint=Policy.endpoint(url)
                        Policy.model(model)
                        if(apiKey.isBlank()&&(!config.hasKey||endpoint!=config.url))throw UserError("请填写与当前地址匹配的 API 令牌")
                        if(apiKey.trim().startsWith("github_pat_")||apiKey.trim().startsWith("ghp_"))throw UserError("此处不接受 GitHub 令牌")
                        Policy.credential(apiKey.trim())
                        confirm=endpoint
                    }catch(e:UserError){warn=e.explanation}
                },enabled=!vm.busy)
                if(config.url.isNotBlank())TextButton({vm.clearApi();apiKey="";url="";model=""}){Text("移除配置",color=Coral)}
            }
            Hint("优先使用自己的 API 网关，长期主密钥应留在服务端。发送前可预览材料，图片需另选。接收方可能留存请求或按用量计费。更换服务会清空当前对话。")
        }
    }
    if(confirm.isNotEmpty())AlertDialog(onDismissRequest={confirm=""},title={Text("确认答疑服务")},
        text={Text("请核对服务端点\n\n"+confirm+"\n\n主动提问、开讲或确认组卷后，相关文字才会发给该服务。保存配置不会发出测试请求。")},
        confirmButton={TextButton(onClick={val address=confirm;confirm="";vm.saveConfig(address,model,apiKey,persist)}){Text("确认保存")}},
        dismissButton={TextButton({confirm=""}){Text("返回修改")}})
}

@Composable fun UpdateScreen(vm:StudyModel){
    val context=LocalContext.current
    val choose=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->uri?.let(vm::importUpdate)}
    Column {
        Top("应用更新",vm::back)
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).imePadding().padding(feedPadding),verticalArrangement=Arrangement.spacedBy(15.dp)){
            WhiteCard{
                Heading("知屿 "+BuildConfig.VERSION_NAME,20)
                Hint(Policy.repository,Modifier.padding(top=5.dp))
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color=Line)
                Hint("从 GitHub 公开发布页获取程序更新，无需登录。更新会保留手机里的资料和学习记录。",Modifier.padding(top=6.dp,bottom=14.dp))
                Primary("检查新版本",vm::checkRelease,enabled=!vm.checking)
                if(vm.checking) {
                    Spacer(Modifier.height(10.dp))
                    if(vm.updateProgress>0)LinearProgressIndicator(progress={vm.updateProgress/100f},modifier=Modifier.fillMaxWidth())
                    else LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if(vm.updateStatus.isNotBlank())Text(vm.updateStatus,Modifier.padding(top=10.dp),color=Ink)
                if(vm.release!=null&&!vm.checking&&vm.staged.isEmpty())Primary("下载并校验",vm::getRelease)
                if(vm.staged.isNotBlank()&&!vm.checking) {
                    Spacer(Modifier.height(9.dp))
                    Primary("继续安装 "+vm.staged,{
                        runCatching{Updates.install(context)}.onFailure{vm.alert=it.readable("无法启动系统安装程序")}
                    })
                    Hint("如系统要求，请允许本应用安装更新，然后返回再次点击。安装需由你在系统界面确认。")
                }
            }
            WhiteCard{
                Heading("手动更新",17)
                Spacer(Modifier.height(6.dp))
                Hint("仅接受同包名、同签名且版本更高的 APK。应用不会自动安装。")
                TextButton(onClick={
                    runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,("https://github.com/"+Policy.repository+"/releases/latest").toUri()))}
                        .onFailure{vm.alert="未找到浏览器"}
                }) {Text("打开公开发布页")}
                OutlinedButton(onClick={choose.launch(arrayOf("*/*"))},enabled=!vm.checking,modifier=Modifier.fillMaxWidth()){
                    Text("选择本地 APK 并验证")
                }
            }
        }
    }
}

@Composable fun TypeControl(action:()->Unit){
    TextButton(onClick=action,modifier=Modifier.width(48.dp),contentPadding=PaddingValues(0.dp)){
        Text("Aa",color=Ink,fontSize=17.sp,fontWeight=FontWeight.Bold,modifier=Modifier.semantics{contentDescription="字号与外观"})
    }
}

@Composable fun DisplayControls(vm:StudyModel){
    Text("外观",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Wash).padding(4.dp)) {
        listOf("跟随系统","浅色","深色").forEachIndexed { i,label->
            val selected=vm.themeMode==i
            Box(Modifier.weight(1f).heightIn(min=48.dp).clip(RoundedCornerShape(12.dp))
                .background(if(selected)Pine else Color.Transparent).clickable{vm.setTheme(i)}.padding(4.dp),
                contentAlignment=Alignment.Center){
                Text(label,fontSize=14.sp,color=if(selected)OnPine else Ink)
            }
        }
    }
    Spacer(Modifier.height(15.dp))
    Row(verticalAlignment=Alignment.CenterVertically){
        Text("正文字号",style=MaterialTheme.typography.titleMedium,modifier=Modifier.weight(1f),fontWeight=FontWeight.Bold)
        IconButton(onClick={vm.setReading(vm.readingSize-1)},enabled=vm.readingSize>15){Text("−",fontSize=22.sp)}
        Text(vm.readingSize.toString(),color=Pine,fontWeight=FontWeight.Bold)
        IconButton(onClick={vm.setReading(vm.readingSize+1)},enabled=vm.readingSize<23){Icon(Icons.Default.Add,"增大字号")}
    }
    Text("适用于试题、讲义文字和解析。",color=Muted,fontSize=vm.readingSize.sp,lineHeight=(vm.readingSize+9).sp)
    Hint("讲义保留重点色。浅色与深色会使用不同的标注颜色。",Modifier.padding(top=10.dp))
}
@Composable fun ReadingOptions(vm:StudyModel,close:()->Unit){
    AlertDialog(onDismissRequest=close,text={Column(Modifier.verticalScroll(rememberScrollState())){DisplayControls(vm)}},
        confirmButton={TextButton(onClick=close){Text("完成")}},dismissButton={TextButton(onClick={vm.setReading(17);vm.setTheme(0)}){Text("恢复默认")}})
}
