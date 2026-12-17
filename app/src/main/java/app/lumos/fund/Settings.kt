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

@Composable fun SettingsScreen(vm:StudyModel) {
    Column{
        Top("设置",vm::back)
        LazyColumn(contentPadding=feedPadding,verticalArrangement=Arrangement.spacedBy(15.dp)){
            item {
                WhiteCard{
                    Heading("知屿 · 基金从业",21)
                    Hint("Android 版 "+BuildConfig.VERSION_NAME,Modifier.padding(top=3.dp))
                    if(vm.installed){
                        HorizontalDivider(Modifier.padding(vertical=13.dp),color=Line)
                        Text("学习资料已就绪",color=Pine,fontWeight=FontWeight.SemiBold)
                        Hint("5,251 道试题 · 784 条考点")
                        Hint("分类内保留原始试卷顺序，跨卷学习情况按同题统计。")
                    }
                }
            }
            item{WhiteCard{DisplayControls(vm)}}
            item{
                Group{
                    EntryRow("AI 答疑",if(vm.api.hasKey)URI(vm.api.url).host else "配置服务地址、模型和令牌",
                        badge={BadgeIcon(Icons.Default.Star,cream,Amber)}){vm.push(Screen.Api)}
                    DividerLine()
                    EntryRow("应用更新","免登录检查新版本或验证本地安装包",badge={BadgeIcon(Icons.Default.Refresh)}){vm.push(Screen.Update)}
                }
            }
            item {
                WhiteCard {
                    Heading("数据与隐私",17)
                    Spacer(Modifier.height(10.dp))
                    Text("学习记录、收藏和笔记留在本机。应用不会自动登录希赛，不会向原站交卷。卸载或清除数据将移除本机记录。",fontSize=15.sp,lineHeight=24.sp)
                    Spacer(Modifier.height(10.dp))
                    Text("问 AI 时只在你点击发送后联系指定服务。试题和讲义仅供私人学习，请使用你有权提供的内容并选择可信的服务。解析可能有误，过往法规题请核对考试大纲。",fontSize=15.sp,lineHeight=24.sp)
                    Spacer(Modifier.height(10.dp))
                    Text("仅在你主动检查或下载更新时访问 GitHub。应用内悬浮按钮不需要悬浮窗、录屏或无障碍权限。",fontSize=15.sp,lineHeight=24.sp)
                }
            }
            item {
                WhiteCard{
                    Heading("使用的开源组件",16)
                    Hint("AndroidX · Jetpack Compose · Material 3 · Kotlin · kotlinx.coroutines")
                    Hint("Apache License 2.0 · Google、Android Open Source Project、JetBrains 及贡献者")
                    var license by remember{mutableStateOf(false)}
                    val c=LocalContext.current
                    TextButton(onClick={license=true}){Text("查看许可")}
                    if(license)AlertDialog(onDismissRequest={license=false},title={Text("Apache License 2.0")},text={
                        val t=remember{ c.resources.openRawResource(R.raw.apache_license).bufferedReader().use{it.readText()} }
                        Text(t,fontSize=13.sp,modifier=Modifier.verticalScroll(rememberScrollState()))
                    },confirmButton={TextButton({license=false}){Text("关闭")}})
                }
            }
        }
    }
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
        text={Text("将来点击发送时，问题和所选内容将交给这个地址：\n\n"+confirm+"\n\n请核对域名。保存配置不会发出测试请求。")},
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
                Text("应用更新",fontSize=16.sp,fontWeight=FontWeight.SemiBold)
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
        Text("Aa",fontWeight=FontWeight.Bold,modifier=Modifier.semantics{contentDescription="字号与外观"})
    }
}

@Composable fun DisplayControls(vm:StudyModel){
    Text("外观",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Paper).padding(4.dp)) {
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
    Row(Modifier.fillMaxWidth().padding(top=12.dp),verticalAlignment=Alignment.CenterVertically){
        Text("优先阅读文字版",modifier=Modifier.weight(1f),fontSize=15.sp)
        Switch(checked=vm.preferText,onCheckedChange=vm::setTextMode)
    }
}
@Composable fun ReadingOptions(vm:StudyModel,close:()->Unit){
    AlertDialog(onDismissRequest=close,text={Column(Modifier.verticalScroll(rememberScrollState())){DisplayControls(vm)}},
        confirmButton={TextButton(onClick=close){Text("完成")}},dismissButton={TextButton(onClick={vm.setReading(17);vm.setTheme(0);vm.setTextMode(true)}){Text("恢复默认")}})
}
